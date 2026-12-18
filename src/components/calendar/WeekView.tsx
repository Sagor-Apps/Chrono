import React, { useEffect, useMemo, useRef } from 'react';
import { buildWeekDays } from '../../domain/calendarMath';
import {
  formatTime,
  formatWeekdayShort,
  pad2,
  parseIsoDate,
  toMinutesOfDay,
} from '../../domain/dateUtils';
import type { EventOccurrence, IsoDate, IsoTime, UserPreferences } from '../../domain/models';
import { argbToHex, readableOnSurface, rgba } from '../../domain/theme';
import { GlassCard } from '../GlassCard';

const HOUR_HEIGHT = 56;
const HOURS = Array.from({ length: 24 }, (_, i) => i);

interface WeekViewProps {
  selectedDate: IsoDate;
  today: IsoDate;
  preferences: UserPreferences;
  isDark: boolean;
  occurrences: EventOccurrence[];
  onSelectDate: (date: IsoDate) => void;
  onOpenEvent: (occ: EventOccurrence) => void;
  onCreateAt: (date: IsoDate, time: IsoTime) => void;
}

export const WeekView: React.FC<WeekViewProps> = ({
  selectedDate,
  today,
  preferences,
  isDark,
  occurrences,
  onSelectDate,
  onOpenEvent,
  onCreateAt,
}) => {
  const scrollRef = useRef<HTMLDivElement>(null);
  const weekDays = useMemo(
    () => buildWeekDays(selectedDate, preferences.weekStartDay),
    [selectedDate, preferences.weekStartDay]
  );

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = 7.5 * HOUR_HEIGHT;
    }
  }, []);

  const allDayByDate = useMemo(() => {
    const map = new Map<IsoDate, EventOccurrence[]>();
    for (const o of occurrences) {
      if (!o.isAllDay) continue;
      const list = map.get(o.occurrenceDate) ?? [];
      list.push(o);
      map.set(o.occurrenceDate, list);
    }
    return map;
  }, [occurrences]);

  const timedByDate = useMemo(() => {
    const map = new Map<IsoDate, EventOccurrence[]>();
    for (const o of occurrences) {
      if (o.isAllDay) continue;
      const list = map.get(o.occurrenceDate) ?? [];
      list.push(o);
      map.set(o.occurrenceDate, list);
    }
    return map;
  }, [occurrences]);

  const hasAnyAllDay = weekDays.some((d) => (allDayByDate.get(d)?.length ?? 0) > 0);
  const now = new Date();
  const nowMinutes = now.getHours() * 60 + now.getMinutes();

  return (
    <div className="flex h-full flex-col overflow-hidden px-4 pb-6 sm:px-6">
      <GlassCard className="flex h-full flex-col overflow-hidden">
        <div className="flex-1 overflow-auto" ref={scrollRef}>
          <div className="min-w-[680px]">
            {/* Sticky Day Header */}
            <div className="sticky top-0 z-20 border-b border-outline-variant/65 bg-surface-low/95 backdrop-blur-md">
              <div className="grid grid-cols-[56px_repeat(7,minmax(0,1fr))]">
                <div />
                {weekDays.map((iso) => {
                  const { day } = parseIsoDate(iso);
                  const isToday = iso === today;
                  const isSelected = iso === selectedDate;
                  return (
                    <button
                      key={iso}
                      type="button"
                      onClick={() => onSelectDate(iso)}
                      className="flex flex-col items-center gap-0.5 border-l border-outline-variant/40 py-2 hover:bg-surface-container/50"
                    >
                      <span
                        className={`text-[11px] font-bold uppercase ${
                          isToday ? 'text-primary' : 'text-on-surface-variant'
                        }`}
                      >
                        {formatWeekdayShort(iso)}
                      </span>
                      <span
                        className={`flex h-7 w-7 items-center justify-center rounded-full text-[13px] font-bold tabular-nums ${
                          isToday
                            ? 'bg-primary text-on-primary'
                            : isSelected
                              ? 'bg-primary-container text-on-primary-container'
                              : 'text-on-surface'
                        }`}
                      >
                        {day}
                      </span>
                    </button>
                  );
                })}
              </div>

              {/* All-day Strip */}
              {hasAnyAllDay && (
                <div className="grid grid-cols-[56px_repeat(7,minmax(0,1fr))] border-t border-outline-variant/45 bg-surface-container/40">
                  <div className="flex items-center justify-end pr-2 text-[10px] font-semibold text-on-surface-variant">
                    All day
                  </div>
                  {weekDays.map((iso) => {
                    const list = allDayByDate.get(iso) ?? [];
                    return (
                      <div
                        key={iso}
                        className="flex flex-col gap-0.5 border-l border-outline-variant/40 p-1"
                      >
                        {list.slice(0, 2).map((occ) => {
                          const hex = argbToHex(occ.categoryColorArgb);
                          return (
                            <button
                              key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}`}
                              type="button"
                              onClick={() => onOpenEvent(occ)}
                              className="truncate rounded-md px-1.5 py-0.5 text-left text-[10.5px] font-semibold"
                              style={{
                                backgroundColor: rgba(hex, isDark ? 0.28 : 0.16),
                                color: readableOnSurface(hex, isDark),
                              }}
                            >
                              {occ.title}
                            </button>
                          );
                        })}
                        {list.length > 2 && (
                          <span className="px-1 text-[10px] font-semibold text-on-surface-variant">
                            +{list.length - 2} more
                          </span>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* 24h Timeline Grid */}
            <div className="relative grid grid-cols-[56px_repeat(7,minmax(0,1fr))]">
              {/* Hour labels */}
              <div>
                {HOURS.map((h) => (
                  <div
                    key={h}
                    className="pr-2 text-right text-[10.5px] font-medium text-on-surface-variant tabular-nums"
                    style={{ height: HOUR_HEIGHT }}
                  >
                    <span className="-top-2 relative">
                      {h === 0 ? '' : formatTime(`${pad2(h)}:00`, preferences.is24HourFormat)}
                    </span>
                  </div>
                ))}
              </div>

              {/* Day columns */}
              {weekDays.map((iso) => {
                const timed = timedByDate.get(iso) ?? [];
                return (
                  <div
                    key={iso}
                    className={`relative border-l border-outline-variant/40 ${
                      iso === today ? 'bg-primary/[0.03]' : ''
                    }`}
                    style={{ height: HOUR_HEIGHT * 24 }}
                  >
                    {HOURS.map((h) => (
                      <button
                        key={h}
                        type="button"
                        aria-label={`Add event on ${iso} at ${pad2(h)}:00`}
                        onClick={() => onCreateAt(iso, `${pad2(h)}:00`)}
                        className="block w-full border-b border-outline-variant/30 transition-colors hover:bg-primary/5"
                        style={{ height: HOUR_HEIGHT }}
                      />
                    ))}

                    {iso === today && (
                      <div
                        className="pointer-events-none absolute inset-x-0 z-10 flex items-center"
                        style={{ top: (nowMinutes / 60) * HOUR_HEIGHT }}
                      >
                        <span className="-ml-1 h-2 w-2 rounded-full bg-secondary" />
                        <div className="h-[2px] flex-1 bg-secondary" />
                      </div>
                    )}

                    {timed.map((occ) => {
                      const startMin = occ.startDate === iso ? toMinutesOfDay(occ.startTime) : 0;
                      const endMin = occ.endDate === iso ? toMinutesOfDay(occ.endTime) : 23 * 60 + 59;
                      const duration = Math.max(30, endMin - startMin);
                      const top = (startMin / 60) * HOUR_HEIGHT;
                      const height = Math.max(24, (duration / 60) * HOUR_HEIGHT - 2);
                      const hex = argbToHex(occ.categoryColorArgb);
                      return (
                        <button
                          key={`${occ.eventId}-${occ.startDate}`}
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            onOpenEvent(occ);
                          }}
                          className="absolute inset-x-1 z-10 overflow-hidden rounded-lg border-l-[3px] px-1.5 py-0.5 text-left shadow-xs transition-opacity hover:opacity-90"
                          style={{
                            top,
                            height,
                            borderLeftColor: hex,
                            backgroundColor: rgba(hex, isDark ? 0.3 : 0.16),
                            color: readableOnSurface(hex, isDark),
                          }}
                        >
                          <p className="truncate text-[11px] font-bold leading-tight">{occ.title}</p>
                          {height >= 36 && (
                            <p className="truncate text-[10px] opacity-85 tabular-nums">
                              {formatTime(occ.startTime, preferences.is24HourFormat)}
                            </p>
                          )}
                        </button>
                      );
                    })}
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      </GlassCard>
    </div>
  );
};
