import React, { useEffect, useMemo, useRef } from 'react';
import {
  formatDateLongWithWeekday,
  formatTime,
  pad2,
  toMinutesOfDay,
} from '../../domain/dateUtils';
import {
  SecondaryCalendarType,
  type CalendarTask,
  type EventOccurrence,
  type IsoDate,
  type IsoTime,
  type UserPreferences,
} from '../../domain/models';
import { formatSecondaryFull } from '../../domain/secondaryCalendar';
import { argbToHex, readableOnSurface, rgba } from '../../domain/theme';
import { GlassCard } from '../GlassCard';
import { EventAgendaCard, TaskAgendaCard } from '../ItemCards';

const HOUR_HEIGHT = 60;
const HOURS = Array.from({ length: 24 }, (_, i) => i);

interface DayViewProps {
  selectedDate: IsoDate;
  today: IsoDate;
  preferences: UserPreferences;
  isDark: boolean;
  occurrences: EventOccurrence[];
  tasks: CalendarTask[];
  onOpenEvent: (occ: EventOccurrence) => void;
  onOpenTask: (taskId: number) => void;
  onToggleTask: (taskId: number) => void;
  onCreateAt: (date: IsoDate, time: IsoTime) => void;
}

export const DayView: React.FC<DayViewProps> = ({
  selectedDate,
  today,
  preferences,
  isDark,
  occurrences,
  tasks,
  onOpenEvent,
  onOpenTask,
  onToggleTask,
  onCreateAt,
}) => {
  const scrollRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = 7.5 * HOUR_HEIGHT;
    }
  }, [selectedDate]);

  const allDay = useMemo(
    () => occurrences.filter((o) => o.occurrenceDate === selectedDate && o.isAllDay),
    [occurrences, selectedDate]
  );
  const timed = useMemo(
    () => occurrences.filter((o) => o.occurrenceDate === selectedDate && !o.isAllDay),
    [occurrences, selectedDate]
  );
  const dayTasks = useMemo(
    () => tasks.filter((t) => t.dueDate === selectedDate),
    [tasks, selectedDate]
  );

  const sec =
    preferences.secondaryCalendar !== SecondaryCalendarType.NONE
      ? formatSecondaryFull(selectedDate, preferences.secondaryCalendar, preferences.hijriOffsetDays)
      : '';

  const now = new Date();
  const nowMinutes = now.getHours() * 60 + now.getMinutes();

  return (
    <div className="flex h-full flex-col gap-3 overflow-hidden px-4 pb-6 sm:px-6">
      <GlassCard className="shrink-0 px-4 py-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-[16px] font-bold text-on-surface">
              {formatDateLongWithWeekday(selectedDate)}
            </h2>
            {sec && <p className="text-[12px] text-primary font-medium">{sec}</p>}
          </div>
          <span className="rounded-xl bg-surface-container px-2.5 py-1 text-[12px] font-semibold text-on-surface-variant">
            {allDay.length + timed.length} events • {dayTasks.length} tasks
          </span>
        </div>

        {(allDay.length > 0 || dayTasks.length > 0) && (
          <div className="mt-3 max-h-40 space-y-1.5 overflow-y-auto border-t border-outline-variant/50 pt-2.5">
            {allDay.map((occ) => (
              <EventAgendaCard
                key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}`}
                occurrence={occ}
                is24Hour={preferences.is24HourFormat}
                isDark={isDark}
                onClick={() => onOpenEvent(occ)}
                compact
              />
            ))}
            {dayTasks.map((t) => (
              <TaskAgendaCard
                key={`t-${t.id}`}
                task={t}
                is24Hour={preferences.is24HourFormat}
                isDark={isDark}
                onToggle={() => onToggleTask(t.id)}
                onClick={() => onOpenTask(t.id)}
              />
            ))}
          </div>
        )}
      </GlassCard>

      <GlassCard className="flex-1 overflow-hidden">
        <div ref={scrollRef} className="h-full overflow-y-auto">
        <div className="relative grid grid-cols-[64px_minmax(0,1fr)]">
          <div>
            {HOURS.map((h) => (
              <div
                key={h}
                className="pr-3 text-right text-[11px] font-medium text-on-surface-variant tabular-nums"
                style={{ height: HOUR_HEIGHT }}
              >
                <span className="relative -top-2">
                  {h === 0 ? '' : formatTime(`${pad2(h)}:00`, preferences.is24HourFormat)}
                </span>
              </div>
            ))}
          </div>

          <div className="relative border-l border-outline-variant/50" style={{ height: HOUR_HEIGHT * 24 }}>
            {HOURS.map((h) => (
              <button
                key={h}
                type="button"
                onClick={() => onCreateAt(selectedDate, `${pad2(h)}:00`)}
                className="block w-full border-b border-outline-variant/35 transition-colors hover:bg-primary/5"
                style={{ height: HOUR_HEIGHT }}
              />
            ))}

            {selectedDate === today && (
              <div
                className="pointer-events-none absolute inset-x-0 z-10 flex items-center"
                style={{ top: (nowMinutes / 60) * HOUR_HEIGHT }}
              >
                <span className="-ml-1.5 h-2.5 w-2.5 rounded-full bg-secondary" />
                <div className="h-[2px] flex-1 bg-secondary" />
              </div>
            )}

            {timed.map((occ) => {
              const startMin = occ.startDate === selectedDate ? toMinutesOfDay(occ.startTime) : 0;
              const endMin = occ.endDate === selectedDate ? toMinutesOfDay(occ.endTime) : 23 * 60 + 59;
              const duration = Math.max(30, endMin - startMin);
              const top = (startMin / 60) * HOUR_HEIGHT;
              const height = Math.max(32, (duration / 60) * HOUR_HEIGHT - 2);
              const hex = argbToHex(occ.categoryColorArgb);
              return (
                <button
                  key={`${occ.eventId}-${occ.startDate}`}
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onOpenEvent(occ);
                  }}
                  className="absolute inset-x-2 z-10 overflow-hidden rounded-xl border-l-4 px-3 py-1.5 text-left transition-opacity hover:opacity-90"
                  style={{
                    top,
                    height,
                    borderLeftColor: hex,
                    backgroundColor: rgba(hex, isDark ? 0.3 : 0.16),
                    color: readableOnSurface(hex, isDark),
                  }}
                >
                  <p className="truncate text-[13px] font-bold">{occ.title}</p>
                  <p className="truncate text-[11px] opacity-85 tabular-nums">
                    {formatTime(occ.startTime, preferences.is24HourFormat)} –{' '}
                    {formatTime(occ.endTime, preferences.is24HourFormat)}
                    {occ.location ? ` • ${occ.location}` : ''}
                  </p>
                </button>
              );
            })}
          </div>
        </div>
        </div>
      </GlassCard>
    </div>
  );
};
