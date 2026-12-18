import {
  fromEpochDay,
  fromSecondsOfDay,
  toEpochDay,
  toSecondsOfDay,
} from '../domain/dateUtils';
import {
  DEFAULT_CATEGORIES,
  RecurrenceEndType,
  RecurrenceFrequency,
  TaskPriority,
  type CalendarCategory,
  type CalendarEvent,
  type CalendarTask,
  type IsoDayOfWeek,
} from '../domain/models';

export interface CategoryBackup {
  id: number;
  name: string;
  colorArgb: number;
  isVisible: boolean;
  isDefault: boolean;
}

export interface RecurrenceRuleBackup {
  frequency: RecurrenceFrequency;
  interval: number;
  daysOfWeek: number[];
  endType: RecurrenceEndType;
  count?: number | null;
  untilEpochDay?: number | null;
  exceptionEpochDays?: number[];
}

export interface EventBackup {
  id: number;
  title: string;
  description: string;
  location: string;
  startDateEpochDay: number;
  startSecondOfDay: number;
  endDateEpochDay: number;
  endSecondOfDay: number;
  isAllDay: boolean;
  zoneId: string;
  categoryId: number;
  recurrenceRule?: RecurrenceRuleBackup | null;
  reminderMinutes?: number[];
}

export interface TaskBackup {
  id: number;
  title: string;
  notes: string;
  dueDateEpochDay: number;
  dueSecondOfDay?: number | null;
  priority: TaskPriority;
  isCompleted: boolean;
  categoryId: number;
  reminderMinutesBefore?: number | null;
}

export interface ChronoBackupPayload {
  version: number;
  exportedAtMillis: number;
  categories: CategoryBackup[];
  events: EventBackup[];
  tasks: TaskBackup[];
}

/**
 * Serializes Chrono state to the exact v2 JSON schema produced by Android BackupModels.kt.
 */
export function exportBackupJson(
  categories: CalendarCategory[],
  events: CalendarEvent[],
  tasks: CalendarTask[]
): string {
  const payload: ChronoBackupPayload = {
    version: 2,
    exportedAtMillis: Date.now(),
    categories: categories.map((c) => ({
      id: c.id,
      name: c.name,
      colorArgb: c.colorArgb,
      isVisible: c.isVisible,
      isDefault: c.isDefault,
    })),
    events: events.map((e) => ({
      id: e.id,
      title: e.title,
      description: e.description,
      location: e.location,
      startDateEpochDay: toEpochDay(e.startDate),
      startSecondOfDay: toSecondsOfDay(e.startTime),
      endDateEpochDay: toEpochDay(e.endDate),
      endSecondOfDay: toSecondsOfDay(e.endTime),
      isAllDay: e.isAllDay,
      zoneId: e.zoneId,
      categoryId: e.categoryId,
      recurrenceRule: e.recurrenceRule
        ? {
            frequency: e.recurrenceRule.frequency,
            interval: e.recurrenceRule.interval,
            daysOfWeek: [...e.recurrenceRule.daysOfWeek],
            endType: e.recurrenceRule.endType,
            count: e.recurrenceRule.count,
            untilEpochDay: e.recurrenceRule.untilEpochDay,
            exceptionEpochDays: [...e.recurrenceRule.exceptionEpochDays],
          }
        : null,
      reminderMinutes: [...e.reminderMinutes],
    })),
    tasks: tasks.map((t) => ({
      id: t.id,
      title: t.title,
      notes: t.notes,
      dueDateEpochDay: toEpochDay(t.dueDate),
      dueSecondOfDay: t.dueTime ? toSecondsOfDay(t.dueTime) : null,
      priority: t.priority,
      isCompleted: t.isCompleted,
      categoryId: t.categoryId,
      reminderMinutesBefore: t.reminderMinutesBefore,
    })),
  };
  return JSON.stringify(payload, null, 2);
}

const VALID_FREQS = new Set<string>(Object.values(RecurrenceFrequency));
const VALID_ENDS = new Set<string>(Object.values(RecurrenceEndType));
const VALID_PRIORITIES = new Set<string>(Object.values(TaskPriority));

export function parseBackupJson(raw: string): {
  categories: CalendarCategory[];
  events: CalendarEvent[];
  tasks: CalendarTask[];
} {
  const parsed = JSON.parse(raw) as Partial<ChronoBackupPayload>;
  if (!parsed || typeof parsed !== 'object') {
    throw new Error('Invalid backup file format.');
  }

  const now = Date.now();
  const categories: CalendarCategory[] =
    Array.isArray(parsed.categories) && parsed.categories.length > 0
      ? parsed.categories
          .filter((c) => c && typeof c.name === 'string')
          .map((c, idx) => ({
            id: typeof c.id === 'number' ? c.id : idx + 1,
            name: c.name,
            colorArgb: typeof c.colorArgb === 'number' ? c.colorArgb : 0xff3949ab,
            isVisible: c.isVisible !== false,
            isDefault: Boolean(c.isDefault),
          }))
      : [...DEFAULT_CATEGORIES];

  const catColorMap = new Map(categories.map((c) => [c.id, c.colorArgb]));
  const defaultZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';

  const events: CalendarEvent[] = Array.isArray(parsed.events)
    ? parsed.events
        .filter((e) => e && typeof e.title === 'string' && typeof e.startDateEpochDay === 'number')
        .map((e, idx) => {
          const ruleRaw = e.recurrenceRule;
          const recurrenceRule =
            ruleRaw && VALID_FREQS.has(ruleRaw.frequency)
              ? {
                  frequency: ruleRaw.frequency as RecurrenceFrequency,
                  interval: Math.max(1, Number(ruleRaw.interval) || 1),
                  daysOfWeek: Array.isArray(ruleRaw.daysOfWeek)
                    ? ruleRaw.daysOfWeek.filter((d): d is IsoDayOfWeek => d >= 1 && d <= 7)
                    : [],
                  endType: VALID_ENDS.has(ruleRaw.endType)
                    ? (ruleRaw.endType as RecurrenceEndType)
                    : RecurrenceEndType.NEVER,
                  count: typeof ruleRaw.count === 'number' ? ruleRaw.count : null,
                  untilEpochDay: typeof ruleRaw.untilEpochDay === 'number' ? ruleRaw.untilEpochDay : null,
                  exceptionEpochDays: Array.isArray(ruleRaw.exceptionEpochDays)
                    ? ruleRaw.exceptionEpochDays.filter((n): n is number => typeof n === 'number')
                    : [],
                }
              : null;

          const startDate = fromEpochDay(e.startDateEpochDay);
          const endDate =
            typeof e.endDateEpochDay === 'number' && e.endDateEpochDay >= e.startDateEpochDay
              ? fromEpochDay(e.endDateEpochDay)
              : startDate;

          return {
            id: typeof e.id === 'number' && e.id > 0 ? e.id : idx + 1,
            title: e.title,
            description: typeof e.description === 'string' ? e.description : '',
            location: typeof e.location === 'string' ? e.location : '',
            startDate,
            startTime: fromSecondsOfDay(typeof e.startSecondOfDay === 'number' ? e.startSecondOfDay : 0),
            endDate,
            endTime: fromSecondsOfDay(typeof e.endSecondOfDay === 'number' ? e.endSecondOfDay : 3600),
            isAllDay: Boolean(e.isAllDay),
            zoneId: typeof e.zoneId === 'string' && e.zoneId ? e.zoneId : defaultZone,
            categoryId: typeof e.categoryId === 'number' && catColorMap.has(e.categoryId) ? e.categoryId : 1,
            recurrenceRule,
            reminderMinutes: Array.isArray(e.reminderMinutes)
              ? e.reminderMinutes.filter((n): n is number => typeof n === 'number' && n >= 0)
              : [],
            createdAtMillis: now,
            updatedAtMillis: now,
          };
        })
    : [];

  const tasks: CalendarTask[] = Array.isArray(parsed.tasks)
    ? parsed.tasks
        .filter((t) => t && typeof t.title === 'string' && typeof t.dueDateEpochDay === 'number')
        .map((t, idx) => {
          const catId = typeof t.categoryId === 'number' && catColorMap.has(t.categoryId) ? t.categoryId : 1;
          return {
            id: typeof t.id === 'number' && t.id > 0 ? t.id : idx + 1,
            title: t.title,
            notes: typeof t.notes === 'string' ? t.notes : '',
            dueDate: fromEpochDay(t.dueDateEpochDay),
            dueTime: typeof t.dueSecondOfDay === 'number' ? fromSecondsOfDay(t.dueSecondOfDay) : null,
            priority: VALID_PRIORITIES.has(t.priority) ? (t.priority as TaskPriority) : TaskPriority.MEDIUM,
            isCompleted: Boolean(t.isCompleted),
            categoryId: catId,
            categoryColorArgb: catColorMap.get(catId) ?? 0xff3949ab,
            reminderMinutesBefore:
              typeof t.reminderMinutesBefore === 'number' ? t.reminderMinutesBefore : null,
            createdAtMillis: now,
            updatedAtMillis: now,
          };
        })
    : [];

  return { categories, events, tasks };
}

export function triggerFileDownload(content: string, filename: string, mimeType: string): void {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
