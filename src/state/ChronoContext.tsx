import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { exportBackupJson, parseBackupJson, triggerFileDownload } from '../data/backupConverter';
import { getHolidaysInRange } from '../data/holidaysOffline';
import { exportEventsToIcs, parseEventsFromIcs } from '../data/icsConverter';
import { addDays, localDateTimeToMillis, formatTime, toEpochDay, todayIso } from '../domain/dateUtils';
import {
  DEFAULT_CATEGORIES,
  DEFAULT_PREFERENCES,
  DEFAULT_WIDGET_CONFIG,
  TASK_PRIORITY_OPTIONS,
  ThemeMode,
  type AppDestination,
  type CalendarCategory,
  type CalendarEvent,
  type CalendarTask,
  type EventOccurrence,
  type IsoDate,
  type IsoTime,
  type UserPreferences,
  type WidgetConfig,
} from '../domain/models';
import { expandEvents } from '../domain/recurrenceExpander';
import { applyThemeTokens, resolveIsDark } from '../domain/theme';

const STORAGE_KEYS = {
  categories: 'chrono_categories_v1',
  events: 'chrono_events_v1',
  tasks: 'chrono_tasks_v1',
  preferences: 'chrono_preferences_v1',
  widgetConfig: 'chrono_widget_config_v1',
  recentSearches: 'chrono_recent_searches_v1',
} as const;

export type PrintRequest =
  | { kind: 'month'; year: number; month: number }
  | { kind: 'event'; occurrence: EventOccurrence }
  | null;

export interface ToastMessage {
  id: number;
  text: string;
}

export interface EventEditorTarget {
  eventId: number | null;
  initialDate?: IsoDate;
  initialTime?: IsoTime | null;
}

export interface TaskEditorTarget {
  taskId: number | null;
  initialDate?: IsoDate;
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson<T>(key: string, value: T): void {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore quota / private browsing write failures
  }
}

function priorityRank(priority: CalendarTask['priority']): number {
  return TASK_PRIORITY_OPTIONS.find((p) => p.value === priority)?.rank ?? 1;
}

export interface ChronoContextValue {
  categories: CalendarCategory[];
  events: CalendarEvent[];
  tasks: CalendarTask[];
  preferences: UserPreferences;
  widgetConfig: WidgetConfig;
  recentSearches: string[];
  isDark: boolean;
  today: IsoDate;

  // Navigation & overlay state
  destination: AppDestination;
  setDestination: (dest: AppDestination) => void;
  jumpToDateRequest: { date: IsoDate; nonce: number } | null;
  jumpToCalendarDate: (date: IsoDate) => void;
  clearJumpRequest: () => void;

  selectedOccurrence: EventOccurrence | null;
  openEventDetail: (occ: EventOccurrence) => void;
  closeEventDetail: () => void;

  selectedHoliday: EventOccurrence | null;
  openHolidayDetail: (occ: EventOccurrence) => void;
  closeHolidayDetail: () => void;

  eventEditor: EventEditorTarget | null;
  openEventEditor: (eventId: number | null, initialDate?: IsoDate, initialTime?: IsoTime | null) => void;
  closeEventEditor: () => void;

  taskEditor: TaskEditorTarget | null;
  openTaskEditor: (taskId: number | null, initialDate?: IsoDate) => void;
  closeTaskEditor: () => void;

  freeSlotDate: IsoDate | null;
  openFreeSlotModal: (date: IsoDate) => void;
  closeFreeSlotModal: () => void;

  quickAddDate: IsoDate | null;
  openQuickAddModal: (date: IsoDate) => void;
  closeQuickAddModal: () => void;

  printRequest: PrintRequest;
  printMonth: (year: number, month: number) => void;
  printEvent: (occurrence: EventOccurrence) => void;

  toasts: ToastMessage[];
  showToast: (text: string) => void;
  dismissToast: (id: number) => void;

  // Queries
  getOccurrencesInRange: (start: IsoDate, end: IsoDate) => EventOccurrence[];
  getTasksInRange: (start: IsoDate, end: IsoDate) => CalendarTask[];
  getEventById: (id: number) => CalendarEvent | undefined;
  getTaskById: (id: number) => CalendarTask | undefined;
  getCategoryById: (id: number) => CalendarCategory | undefined;

  // Mutations
  saveEvent: (input: Omit<CalendarEvent, 'id' | 'createdAtMillis' | 'updatedAtMillis'>, existingId?: number | null) => CalendarEvent;
  deleteEvent: (eventId: number) => void;
  skipRecurringOccurrence: (eventId: number, occurrenceStartDate: IsoDate) => void;
  duplicateEvent: (eventId: number) => CalendarEvent | null;

  saveTask: (input: Omit<CalendarTask, 'id' | 'categoryColorArgb' | 'createdAtMillis' | 'updatedAtMillis'>, existingId?: number | null) => CalendarTask;
  deleteTask: (taskId: number) => void;
  toggleTaskCompletion: (taskId: number) => void;
  rescheduleTaskTomorrow: (taskId: number) => void;

  addCategory: (name: string, colorArgb: number) => void;
  toggleCategoryVisibility: (categoryId: number) => void;
  deleteCategory: (categoryId: number) => void;

  updatePreferences: (patch: Partial<UserPreferences>) => void;
  updateWidgetConfig: (config: WidgetConfig) => void;

  addRecentSearch: (term: string) => void;
  removeRecentSearch: (term: string) => void;
  clearRecentSearches: () => void;

  // Backup / ICS
  exportJsonBackup: () => void;
  importJsonBackup: (raw: string) => void;
  exportAllIcs: () => void;
  exportSingleEventIcs: (event: CalendarEvent) => void;
  importIcs: (raw: string) => void;
}

const ChronoContext = createContext<ChronoContextValue | null>(null);

export const ChronoProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [categories, setCategories] = useState<CalendarCategory[]>(() => {
    const saved = readJson<CalendarCategory[]>(STORAGE_KEYS.categories, DEFAULT_CATEGORIES);
    return Array.isArray(saved) && saved.length > 0 ? saved : DEFAULT_CATEGORIES;
  });
  const [events, setEvents] = useState<CalendarEvent[]>(() => readJson<CalendarEvent[]>(STORAGE_KEYS.events, []));
  const [tasks, setTasks] = useState<CalendarTask[]>(() => readJson<CalendarTask[]>(STORAGE_KEYS.tasks, []));
  const [preferences, setPreferences] = useState<UserPreferences>(() => ({
    ...DEFAULT_PREFERENCES,
    ...readJson<Partial<UserPreferences>>(STORAGE_KEYS.preferences, {}),
  }));
  const [widgetConfig, setWidgetConfig] = useState<WidgetConfig>(() => ({
    ...DEFAULT_WIDGET_CONFIG,
    ...readJson<Partial<WidgetConfig>>(STORAGE_KEYS.widgetConfig, {}),
  }));
  const [recentSearches, setRecentSearches] = useState<string[]>(() =>
    readJson<string[]>(STORAGE_KEYS.recentSearches, [])
  );

  const [today, setToday] = useState<IsoDate>(() => todayIso());
  const [systemDark, setSystemDark] = useState<boolean>(() =>
    typeof window !== 'undefined' ? window.matchMedia('(prefers-color-scheme: dark)').matches : false
  );

  const [destination, setDestination] = useState<AppDestination>('dashboard');
  const [jumpToDateRequest, setJumpToDateRequest] = useState<{ date: IsoDate; nonce: number } | null>(null);
  const [selectedOccurrence, setSelectedOccurrence] = useState<EventOccurrence | null>(null);
  const [selectedHoliday, setSelectedHoliday] = useState<EventOccurrence | null>(null);
  const [eventEditor, setEventEditor] = useState<EventEditorTarget | null>(null);
  const [taskEditor, setTaskEditor] = useState<TaskEditorTarget | null>(null);
  const [freeSlotDate, setFreeSlotDate] = useState<IsoDate | null>(null);
  const [quickAddDate, setQuickAddDate] = useState<IsoDate | null>(null);
  const [printRequest, setPrintRequest] = useState<PrintRequest>(null);
  const [toasts, setToasts] = useState<ToastMessage[]>([]);

  const toastIdRef = useRef(1);
  const firedRemindersRef = useRef<Set<string>>(new Set());

  const showToast = useCallback((text: string) => {
    const id = toastIdRef.current++;
    setToasts((prev) => [...prev.slice(-2), { id, text }]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 3200);
  }, []);

  const dismissToast = useCallback((id: number) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  // Persist to localStorage
  useEffect(() => writeJson(STORAGE_KEYS.categories, categories), [categories]);
  useEffect(() => writeJson(STORAGE_KEYS.events, events), [events]);
  useEffect(() => writeJson(STORAGE_KEYS.tasks, tasks), [tasks]);
  useEffect(() => writeJson(STORAGE_KEYS.preferences, preferences), [preferences]);
  useEffect(() => writeJson(STORAGE_KEYS.widgetConfig, widgetConfig), [widgetConfig]);
  useEffect(() => writeJson(STORAGE_KEYS.recentSearches, recentSearches), [recentSearches]);

  // Listen to OS dark mode changes
  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e: MediaQueryListEvent) => setSystemDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  const isDark = resolveIsDark(preferences.themeMode, systemDark);
  const isAmoled = preferences.themeMode === ThemeMode.AMOLED;

  useEffect(() => {
    applyThemeTokens(preferences.accentPreset, isDark, isAmoled);
  }, [preferences.accentPreset, isDark, isAmoled]);

  // Refresh today at midnight
  useEffect(() => {
    const timer = window.setInterval(() => {
      const current = todayIso();
      setToday((prev) => (prev === current ? prev : current));
    }, 30_000);
    return () => window.clearInterval(timer);
  }, []);

  // Trigger browser print when printRequest changes
  useEffect(() => {
    if (!printRequest) return;
    const id = window.setTimeout(() => {
      window.print();
      window.setTimeout(() => setPrintRequest(null), 400);
    }, 80);
    return () => window.clearTimeout(id);
  }, [printRequest]);

  const categoriesById = useMemo(() => new Map(categories.map((c) => [c.id, c])), [categories]);

  const getOccurrencesInRange = useCallback(
    (start: IsoDate, end: IsoDate): EventOccurrence[] => {
      const userOccurrences = expandEvents(events, categoriesById, start, end);
      const holidayCat = categoriesById.get(4);
      const showHolidays = preferences.showOfflineHolidays && (holidayCat ? holidayCat.isVisible : true);
      if (!showHolidays) return userOccurrences;

      const holidays = getHolidaysInRange(start, end, holidayCat?.colorArgb ?? 0xffff6b4a);
      const combined = [...userOccurrences, ...holidays];
      combined.sort((a, b) => {
        if (a.occurrenceDate !== b.occurrenceDate) return a.occurrenceDate < b.occurrenceDate ? -1 : 1;
        if (a.isAllDay !== b.isAllDay) return a.isAllDay ? -1 : 1;
        if (a.startMillis !== b.startMillis) return a.startMillis - b.startMillis;
        return a.title.localeCompare(b.title);
      });
      return combined;
    },
    [events, categoriesById, preferences.showOfflineHolidays]
  );

  const getTasksInRange = useCallback(
    (start: IsoDate, end: IsoDate): CalendarTask[] => {
      return tasks
        .filter((t) => {
          if (t.dueDate < start || t.dueDate > end) return false;
          const cat = categoriesById.get(t.categoryId);
          return cat ? cat.isVisible : true;
        })
        .map((t) => ({
          ...t,
          categoryColorArgb: categoriesById.get(t.categoryId)?.colorArgb ?? t.categoryColorArgb,
        }))
        .sort((a, b) => {
          if (a.dueDate !== b.dueDate) return a.dueDate < b.dueDate ? -1 : 1;
          if (a.isCompleted !== b.isCompleted) return a.isCompleted ? 1 : -1;
          if (a.dueTime !== b.dueTime) {
            if (!a.dueTime) return 1;
            if (!b.dueTime) return -1;
            return a.dueTime < b.dueTime ? -1 : 1;
          }
          return priorityRank(b.priority) - priorityRank(a.priority);
        });
    },
    [tasks, categoriesById]
  );

  // In-tab reminder checker (Web Notification API when permitted + in-app toast)
  // TODO(android-parity): Android exact background AlarmManager & custom notification ringtone URIs
  // are not available in standard web browsers; this checks every 30s while the tab stays open.
  useEffect(() => {
    const checkReminders = () => {
      const nowMs = Date.now();
      const tDate = todayIso();
      const occs = expandEvents(events, categoriesById, tDate, addDays(tDate, 1));
      for (const occ of occs) {
        if (occ.isAllDay || occ.isHoliday) continue;
        for (const mins of occ.reminderMinutes) {
          const fireAt = occ.startMillis - mins * 60_000;
          const key = `ev-${occ.eventId}-${occ.startDate}-${mins}`;
          if (nowMs >= fireAt && nowMs < fireAt + 60_000 && !firedRemindersRef.current.has(key)) {
            firedRemindersRef.current.add(key);
            const subtitle = `${formatTime(occ.startTime, preferences.is24HourFormat)}${occ.location ? ` • ${occ.location}` : ''}`;
            showToast(`Reminder: ${occ.title} (${subtitle})`);
            if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
              try {
                new Notification(occ.title, { body: subtitle, icon: '/assets/chrono-logo.webp' });
              } catch {
                // Ignore Notification errors inside restricted iframes
              }
            }
          }
        }
      }
      for (const task of tasks) {
        if (task.isCompleted || !task.dueTime || task.reminderMinutesBefore === null) continue;
        const dueMs = localDateTimeToMillis(task.dueDate, task.dueTime);
        const fireAt = dueMs - task.reminderMinutesBefore * 60_000;
        const key = `tk-${task.id}-${task.dueDate}-${task.reminderMinutesBefore}`;
        if (nowMs >= fireAt && nowMs < fireAt + 60_000 && !firedRemindersRef.current.has(key)) {
          firedRemindersRef.current.add(key);
          const subtitle = `Task due ${formatTime(task.dueTime, preferences.is24HourFormat)}`;
          showToast(`Reminder: ${task.title}`);
          if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
            try {
              new Notification(task.title, { body: subtitle, icon: '/assets/chrono-logo.webp' });
            } catch {
              // Ignore
            }
          }
        }
      }
    };
    const timer = window.setInterval(checkReminders, 30_000);
    return () => window.clearInterval(timer);
  }, [events, tasks, categoriesById, preferences.is24HourFormat, showToast]);

  const getEventById = useCallback((id: number) => events.find((e) => e.id === id), [events]);
  const getTaskById = useCallback((id: number) => tasks.find((t) => t.id === id), [tasks]);
  const getCategoryById = useCallback((id: number) => categoriesById.get(id), [categoriesById]);

  const saveEvent = useCallback(
    (
      input: Omit<CalendarEvent, 'id' | 'createdAtMillis' | 'updatedAtMillis'>,
      existingId?: number | null
    ): CalendarEvent => {
      const now = Date.now();
      let savedEvent: CalendarEvent | null = null;
      setEvents((prev) => {
        if (existingId != null) {
          return prev.map((e) => {
            if (e.id !== existingId) return e;
            savedEvent = { ...e, ...input, id: existingId, updatedAtMillis: now };
            return savedEvent;
          });
        }
        const nextId = prev.reduce((max, e) => Math.max(max, e.id), 0) + 1;
        savedEvent = { ...input, id: nextId, createdAtMillis: now, updatedAtMillis: now };
        return [...prev, savedEvent];
      });
      showToast(existingId != null ? 'Event updated' : 'Event saved');
      return (
        savedEvent ?? {
          ...input,
          id: existingId ?? Date.now(),
          createdAtMillis: now,
          updatedAtMillis: now,
        }
      );
    },
    [showToast]
  );

  const deleteEvent = useCallback(
    (eventId: number) => {
      setEvents((prev) => prev.filter((e) => e.id !== eventId));
      setSelectedOccurrence((prev) => (prev?.eventId === eventId ? null : prev));
      showToast('Event deleted');
    },
    [showToast]
  );

  const skipRecurringOccurrence = useCallback(
    (eventId: number, occurrenceStartDate: IsoDate) => {
      const epochDay = toEpochDay(occurrenceStartDate);
      setEvents((prev) =>
        prev.map((e) => {
          if (e.id !== eventId || !e.recurrenceRule) return e;
          const nextExceptions = e.recurrenceRule.exceptionEpochDays.includes(epochDay)
            ? e.recurrenceRule.exceptionEpochDays
            : [...e.recurrenceRule.exceptionEpochDays, epochDay];
          return {
            ...e,
            recurrenceRule: { ...e.recurrenceRule, exceptionEpochDays: nextExceptions },
            updatedAtMillis: Date.now(),
          };
        })
      );
      setSelectedOccurrence(null);
      showToast('Occurrence skipped');
    },
    [showToast]
  );

  const duplicateEvent = useCallback(
    (eventId: number): CalendarEvent | null => {
      const original = events.find((e) => e.id === eventId);
      if (!original) return null;
      const now = Date.now();
      const nextId = events.reduce((max, e) => Math.max(max, e.id), 0) + 1;
      const copy: CalendarEvent = {
        ...original,
        id: nextId,
        title: `${original.title} (Copy)`,
        recurrenceRule: original.recurrenceRule
          ? {
              ...original.recurrenceRule,
              daysOfWeek: [...original.recurrenceRule.daysOfWeek],
              exceptionEpochDays: [...original.recurrenceRule.exceptionEpochDays],
            }
          : null,
        reminderMinutes: [...original.reminderMinutes],
        createdAtMillis: now,
        updatedAtMillis: now,
      };
      setEvents((prev) => [...prev, copy]);
      showToast('Event duplicated');
      return copy;
    },
    [events, showToast]
  );

  const saveTask = useCallback(
    (
      input: Omit<CalendarTask, 'id' | 'categoryColorArgb' | 'createdAtMillis' | 'updatedAtMillis'>,
      existingId?: number | null
    ): CalendarTask => {
      const now = Date.now();
      const colorArgb = categoriesById.get(input.categoryId)?.colorArgb ?? 0xff3949ab;
      let savedTask: CalendarTask | null = null;
      setTasks((prev) => {
        if (existingId != null) {
          return prev.map((t) => {
            if (t.id !== existingId) return t;
            savedTask = { ...t, ...input, id: existingId, categoryColorArgb: colorArgb, updatedAtMillis: now };
            return savedTask;
          });
        }
        const nextId = prev.reduce((max, t) => Math.max(max, t.id), 0) + 1;
        savedTask = {
          ...input,
          id: nextId,
          categoryColorArgb: colorArgb,
          createdAtMillis: now,
          updatedAtMillis: now,
        };
        return [...prev, savedTask];
      });
      showToast(existingId != null ? 'Task updated' : 'Task saved');
      return (
        savedTask ?? {
          ...input,
          id: existingId ?? Date.now(),
          categoryColorArgb: colorArgb,
          createdAtMillis: now,
          updatedAtMillis: now,
        }
      );
    },
    [categoriesById, showToast]
  );

  const deleteTask = useCallback(
    (taskId: number) => {
      setTasks((prev) => prev.filter((t) => t.id !== taskId));
      showToast('Task deleted');
    },
    [showToast]
  );

  const toggleTaskCompletion = useCallback((taskId: number) => {
    setTasks((prev) =>
      prev.map((t) => (t.id === taskId ? { ...t, isCompleted: !t.isCompleted, updatedAtMillis: Date.now() } : t))
    );
  }, []);

  const rescheduleTaskTomorrow = useCallback(
    (taskId: number) => {
      const tomorrow = addDays(todayIso(), 1);
      setTasks((prev) =>
        prev.map((t) => (t.id === taskId ? { ...t, dueDate: tomorrow, updatedAtMillis: Date.now() } : t))
      );
      showToast('Moved task to tomorrow');
    },
    [showToast]
  );

  const addCategory = useCallback(
    (name: string, colorArgb: number) => {
      const trimmed = name.trim();
      if (!trimmed) return;
      setCategories((prev) => {
        const nextId = prev.reduce((max, c) => Math.max(max, c.id), 4) + 1;
        return [...prev, { id: nextId, name: trimmed, colorArgb, isVisible: true, isDefault: false }];
      });
      showToast(`Calendar "${trimmed}" created`);
    },
    [showToast]
  );

  const toggleCategoryVisibility = useCallback((categoryId: number) => {
    setCategories((prev) => prev.map((c) => (c.id === categoryId ? { ...c, isVisible: !c.isVisible } : c)));
  }, []);

  const deleteCategory = useCallback(
    (categoryId: number) => {
      setCategories((prev) => {
        const target = prev.find((c) => c.id === categoryId);
        if (!target || target.isDefault) return prev;
        return prev.filter((c) => c.id !== categoryId);
      });
      setEvents((prev) => prev.map((e) => (e.categoryId === categoryId ? { ...e, categoryId: 1 } : e)));
      setTasks((prev) =>
        prev.map((t) =>
          t.categoryId === categoryId ? { ...t, categoryId: 1, categoryColorArgb: 0xff3949ab } : t
        )
      );
      showToast('Calendar deleted');
    },
    [showToast]
  );

  const updatePreferences = useCallback((patch: Partial<UserPreferences>) => {
    setPreferences((prev) => ({ ...prev, ...patch }));
  }, []);

  const updateWidgetConfig = useCallback(
    (config: WidgetConfig) => {
      setWidgetConfig(config);
      showToast('Widget appearance saved');
    },
    [showToast]
  );

  const addRecentSearch = useCallback((term: string) => {
    const clean = term.trim();
    if (!clean) return;
    setRecentSearches((prev) => [clean, ...prev.filter((x) => x.toLowerCase() !== clean.toLowerCase())].slice(0, 8));
  }, []);

  const removeRecentSearch = useCallback((term: string) => {
    setRecentSearches((prev) => prev.filter((x) => x !== term));
  }, []);

  const clearRecentSearches = useCallback(() => {
    setRecentSearches([]);
  }, []);

  const exportJsonBackup = useCallback(() => {
    const json = exportBackupJson(categories, events, tasks);
    triggerFileDownload(json, `chrono-backup-${todayIso()}.json`, 'application/json;charset=utf-8');
    showToast('JSON backup exported');
  }, [categories, events, tasks, showToast]);

  const importJsonBackup = useCallback(
    (raw: string) => {
      try {
        const imported = parseBackupJson(raw);
        setCategories(imported.categories);
        setEvents(imported.events);
        setTasks(imported.tasks);
        showToast(`Restored ${imported.events.length} events & ${imported.tasks.length} tasks`);
      } catch {
        showToast('Could not read backup JSON file');
      }
    },
    [showToast]
  );

  const exportAllIcs = useCallback(() => {
    const ics = exportEventsToIcs(events);
    triggerFileDownload(ics, `chrono-calendar-${todayIso()}.ics`, 'text/calendar;charset=utf-8');
    showToast(`Exported ${events.length} events to .ics`);
  }, [events, showToast]);

  const exportSingleEventIcs = useCallback(
    (event: CalendarEvent) => {
      const ics = exportEventsToIcs([event]);
      const slug = event.title.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'event';
      triggerFileDownload(ics, `${slug}.ics`, 'text/calendar;charset=utf-8');
      showToast('Event exported as .ics');
    },
    [showToast]
  );

  const importIcs = useCallback(
    (raw: string) => {
      const parsed = parseEventsFromIcs(raw, preferences.defaultReminderMinutes);
      if (parsed.length === 0) {
        showToast('No valid events found in .ics file');
        return;
      }
      setEvents((prev) => {
        let nextId = prev.reduce((max, e) => Math.max(max, e.id), 0) + 1;
        const additions: CalendarEvent[] = parsed.map((p) => ({ ...p, id: nextId++ }));
        return [...prev, ...additions];
      });
      showToast(`Imported ${parsed.length} event${parsed.length === 1 ? '' : 's'}`);
    },
    [preferences.defaultReminderMinutes, showToast]
  );

  const jumpToCalendarDate = useCallback((date: IsoDate) => {
    setJumpToDateRequest({ date, nonce: Date.now() });
    setDestination('english_calendar');
  }, []);

  const clearJumpRequest = useCallback(() => setJumpToDateRequest(null), []);

  const openEventDetail = useCallback((occ: EventOccurrence) => {
    if (occ.isHoliday) setSelectedHoliday(occ);
    else setSelectedOccurrence(occ);
  }, []);
  const closeEventDetail = useCallback(() => setSelectedOccurrence(null), []);
  const openHolidayDetail = useCallback((occ: EventOccurrence) => setSelectedHoliday(occ), []);
  const closeHolidayDetail = useCallback(() => setSelectedHoliday(null), []);

  const openEventEditor = useCallback(
    (eventId: number | null, initialDate?: IsoDate, initialTime?: IsoTime | null) => {
      setEventEditor({ eventId, initialDate, initialTime });
    },
    []
  );
  const closeEventEditor = useCallback(() => setEventEditor(null), []);

  const openTaskEditor = useCallback((taskId: number | null, initialDate?: IsoDate) => {
    setTaskEditor({ taskId, initialDate });
  }, []);
  const closeTaskEditor = useCallback(() => setTaskEditor(null), []);

  const openFreeSlotModal = useCallback((date: IsoDate) => setFreeSlotDate(date), []);
  const closeFreeSlotModal = useCallback(() => setFreeSlotDate(null), []);

  const openQuickAddModal = useCallback((date: IsoDate) => setQuickAddDate(date), []);
  const closeQuickAddModal = useCallback(() => setQuickAddDate(null), []);

  const printMonth = useCallback((year: number, month: number) => setPrintRequest({ kind: 'month', year, month }), []);
  const printEvent = useCallback((occurrence: EventOccurrence) => setPrintRequest({ kind: 'event', occurrence }), []);

  const value: ChronoContextValue = {
    categories,
    events,
    tasks,
    preferences,
    widgetConfig,
    recentSearches,
    isDark,
    today,
    destination,
    setDestination,
    jumpToDateRequest,
    jumpToCalendarDate,
    clearJumpRequest,
    selectedOccurrence,
    openEventDetail,
    closeEventDetail,
    selectedHoliday,
    openHolidayDetail,
    closeHolidayDetail,
    eventEditor,
    openEventEditor,
    closeEventEditor,
    taskEditor,
    openTaskEditor,
    closeTaskEditor,
    freeSlotDate,
    openFreeSlotModal,
    closeFreeSlotModal,
    quickAddDate,
    openQuickAddModal,
    closeQuickAddModal,
    printRequest,
    printMonth,
    printEvent,
    toasts,
    showToast,
    dismissToast,
    getOccurrencesInRange,
    getTasksInRange,
    getEventById,
    getTaskById,
    getCategoryById,
    saveEvent,
    deleteEvent,
    skipRecurringOccurrence,
    duplicateEvent,
    saveTask,
    deleteTask,
    toggleTaskCompletion,
    rescheduleTaskTomorrow,
    addCategory,
    toggleCategoryVisibility,
    deleteCategory,
    updatePreferences,
    updateWidgetConfig,
    addRecentSearch,
    removeRecentSearch,
    clearRecentSearches,
    exportJsonBackup,
    importJsonBackup,
    exportAllIcs,
    exportSingleEventIcs,
    importIcs,
  };

  return <ChronoContext.Provider value={value}>{children}</ChronoContext.Provider>;
};

export function useChrono(): ChronoContextValue {
  const ctx = useContext(ChronoContext);
  if (!ctx) throw new Error('useChrono must be used inside ChronoProvider');
  return ctx;
}
