import React, { useMemo } from 'react';
import { Plus } from 'lucide-react';
import { buildCompactMonthGrid, orderedDaysOfWeek } from '../../domain/calendarMath';
import {
  WEEKDAY_NAMES_SHORT,
  formatDateWithWeekdayNoYear,
  parseIsoDate,
} from '../../domain/dateUtils';
import {
  SecondaryCalendarType,
  type CalendarTask,
  type EventOccurrence,
  type IsoDate,
  type UserPreferences,
} from '../../domain/models';
import { formatSecondaryFull, formatSecondaryShort } from '../../domain/secondaryCalendar';
import { argbToHex } from '../../domain/theme';
import { GlassCard } from '../GlassCard';
import { EmptyScheduleView, EventAgendaCard, TaskAgendaCard } from '../ItemCards';

interface MonthViewProps {
  year: number;
  month: number;
  selectedDate: IsoDate;
  today: IsoDate;
  preferences: UserPreferences;
  isDark: boolean;
  occurrences: EventOccurrence[];
  tasks: CalendarTask[];
  onSelectDate: (date: IsoDate) => void;
  onQuickAdd: (date: IsoDate) => void;
  onOpenEvent: (occ: EventOccurrence) => void;
  onOpenTask: (taskId: number) => void;
  onToggleTask: (taskId: number) => void;
}

export const MonthView: React.FC<MonthViewProps> = ({
  year,
  month,
  selectedDate,
  today,
  preferences,
  isDark,
  occurrences,
  tasks,
  onSelectDate,
  onQuickAdd,
  onOpenEvent,
  onOpenTask,
  onToggleTask,
}) => {
  const weekdays = useMemo(() => orderedDaysOfWeek(preferences.weekStartDay), [preferences.weekStartDay]);
  const gridDays = useMemo(
    () => buildCompactMonthGrid(year, month, preferences.weekStartDay),
    [year, month, preferences.weekStartDay]
  );

  const dotsByDate = useMemo(() => {
    const map = new Map<IsoDate, string[]>();
    for (const o of occurrences) {
      const list = map.get(o.occurrenceDate) ?? [];
      const hex = argbToHex(o.categoryColorArgb);
      if (list.length < 4 && !list.includes(hex)) list.push(hex);
      map.set(o.occurrenceDate, list);
    }
    for (const t of tasks) {
      const list = map.get(t.dueDate) ?? [];
      const hex = argbToHex(t.categoryColorArgb);
      if (list.length < 4 && !list.includes(hex)) list.push(hex);
      map.set(t.dueDate, list);
    }
    return map;
  }, [occurrences, tasks]);

  const selectedOccurrences = useMemo(
    () => occurrences.filter((o) => o.occurrenceDate === selectedDate),
    [occurrences, selectedDate]
  );
  const selectedTasks = useMemo(
    () => tasks.filter((t) => t.dueDate === selectedDate),
    [tasks, selectedDate]
  );

  const secondaryHeader =
    preferences.secondaryCalendar !== SecondaryCalendarType.NONE
      ? formatSecondaryFull(selectedDate, preferences.secondaryCalendar, preferences.hijriOffsetDays)
      : '';

  const monthPrefix = `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-`;

  return (
    <div className="grid h-full grid-cols-1 gap-4 overflow-y-auto px-4 pb-20 sm:px-6 lg:grid-cols-12 lg:overflow-hidden lg:pb-6">
      {/* Month Grid Card */}
      <GlassCard className="flex flex-col p-3.5 sm:p-4 lg:col-span-7 lg:overflow-y-auto">
        <div className="mb-1.5 grid grid-cols-7 text-center">
          {weekdays.map((dow) => (
            <div
              key={dow}
              className="py-1 text-[11.5px] font-bold uppercase tracking-wide text-on-surface-variant"
            >
              {WEEKDAY_NAMES_SHORT[dow - 1]}
            </div>
          ))}
        </div>

        <div className="grid flex-1 grid-cols-7 gap-1">
          {gridDays.map((iso) => {
            const { day } = parseIsoDate(iso);
            const inMonth = iso.startsWith(monthPrefix);
            const isToday = iso === today;
            const isSelected = iso === selectedDate;
            const dots = dotsByDate.get(iso) ?? [];
            const secLabel =
              preferences.secondaryCalendar !== SecondaryCalendarType.NONE
                ? formatSecondaryShort(iso, preferences.secondaryCalendar, preferences.hijriOffsetDays)
                : '';

            return (
              <button
                key={iso}
                type="button"
                onClick={() => onSelectDate(iso)}
                onDoubleClick={() => onQuickAdd(iso)}
                onContextMenu={(e) => {
                  e.preventDefault();
                  onQuickAdd(iso);
                }}
                title="Click to select, double-click to quick add"
                className={`flex min-h-[54px] flex-col items-center justify-center rounded-2xl border px-1 py-1.5 transition-all sm:min-h-[64px] ${
                  isSelected
                    ? 'border-primary bg-primary text-on-primary shadow-sm'
                    : isToday
                      ? 'border-primary/50 bg-primary-container/75 text-on-primary-container'
                      : inMonth
                        ? 'border-transparent hover:bg-surface-container/80 text-on-surface'
                        : 'border-transparent text-on-surface-variant/45 hover:bg-surface-container/40'
                }`}
              >
                <span className="text-[14px] font-bold leading-none tabular-nums sm:text-[15px]">
                  {day}
                </span>
                {secLabel && (
                  <span
                    className={`mt-0.5 max-w-full truncate text-[9.5px] leading-tight ${
                      isSelected ? 'text-on-primary/85' : 'text-on-surface-variant'
                    }`}
                  >
                    {secLabel}
                  </span>
                )}
                <div className="mt-1 flex h-1.5 items-center justify-center gap-0.5">
                  {dots.map((hex, i) => (
                    <span
                      key={i}
                      className="h-1.5 w-1.5 rounded-full"
                      style={{ backgroundColor: isSelected ? '#FFFFFF' : hex }}
                    />
                  ))}
                </div>
              </button>
            );
          })}
        </div>
      </GlassCard>

      {/* Selected Day Schedule Pane */}
      <GlassCard className="flex flex-col p-4 lg:col-span-5 lg:overflow-hidden">
        <div className="mb-3 flex shrink-0 items-start justify-between gap-2">
          <div className="min-w-0">
            <h2 className="truncate text-[16px] font-bold text-on-surface">
              {formatDateWithWeekdayNoYear(selectedDate)}
            </h2>
            <p className="truncate text-[12px] text-on-surface-variant">
              {secondaryHeader ||
                `${selectedOccurrences.length} event${selectedOccurrences.length === 1 ? '' : 's'} • ${selectedTasks.length} task${selectedTasks.length === 1 ? '' : 's'}`}
            </p>
          </div>
          <button
            type="button"
            onClick={() => onQuickAdd(selectedDate)}
            className="inline-flex shrink-0 items-center gap-1 rounded-xl bg-primary-container px-2.5 py-1.5 text-[12px] font-semibold text-on-primary-container hover:bg-primary hover:text-on-primary"
          >
            <Plus className="h-3.5 w-3.5" />
            Quick add
          </button>
        </div>

        <div className="flex-1 space-y-2 overflow-y-auto pr-0.5">
          {selectedOccurrences.length === 0 && selectedTasks.length === 0 ? (
            <EmptyScheduleView compact title="No plans for this day" />
          ) : (
            <>
              {selectedOccurrences.map((occ) => (
                <EventAgendaCard
                  key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}-${occ.startDate}`}
                  occurrence={occ}
                  is24Hour={preferences.is24HourFormat}
                  isDark={isDark}
                  onClick={() => onOpenEvent(occ)}
                  compact
                />
              ))}
              {selectedTasks.map((task) => (
                <TaskAgendaCard
                  key={`t-${task.id}`}
                  task={task}
                  is24Hour={preferences.is24HourFormat}
                  isDark={isDark}
                  onToggle={() => onToggleTask(task.id)}
                  onClick={() => onOpenTask(task.id)}
                />
              ))}
            </>
          )}
        </div>
      </GlassCard>
    </div>
  );
};
