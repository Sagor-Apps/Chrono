import React, { useMemo } from 'react';
import { buildMonthGrid, orderedDaysOfWeek } from '../../domain/calendarMath';
import {
  MONTH_NAMES_FULL,
  WEEKDAY_NAMES_NARROW,
  parseIsoDate,
} from '../../domain/dateUtils';
import type { EventOccurrence, IsoDate, WeekStartDay } from '../../domain/models';
import { GlassCard } from '../GlassCard';

interface YearViewProps {
  year: number;
  today: IsoDate;
  weekStartDay: WeekStartDay;
  occurrences: EventOccurrence[];
  onSelectMonth: (month1Based: number) => void;
}

export const YearView: React.FC<YearViewProps> = ({
  year,
  today,
  weekStartDay,
  occurrences,
  onSelectMonth,
}) => {
  const weekdays = useMemo(() => orderedDaysOfWeek(weekStartDay), [weekStartDay]);
  const activeDates = useMemo(() => new Set(occurrences.map((o) => o.occurrenceDate)), [occurrences]);
  const todayParsed = parseIsoDate(today);

  return (
    <div className="h-full overflow-y-auto px-4 pb-20 sm:px-6">
      <div className="mx-auto grid max-w-6xl grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
        {Array.from({ length: 12 }, (_, idx) => {
          const month = idx + 1;
          const cells = buildMonthGrid(year, month, weekStartDay);
          const prefix = `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-`;
          const isCurrentMonth = todayParsed.year === year && todayParsed.month === month;

          return (
            <GlassCard
              key={month}
              onClick={() => onSelectMonth(month)}
              className="rounded-[20px] p-3.5"
            >
              <div className="mb-2 flex items-center justify-between">
                <h3
                  className={`text-[14px] font-bold ${
                    isCurrentMonth ? 'text-primary' : 'text-on-surface'
                  }`}
                >
                  {MONTH_NAMES_FULL[idx]}
                </h3>
              </div>

              <div className="mb-1 grid grid-cols-7 text-center text-[10px] font-semibold text-on-surface-variant">
                {weekdays.map((dow, i) => (
                  <span key={i}>{WEEKDAY_NAMES_NARROW[dow - 1]}</span>
                ))}
              </div>

              <div className="grid grid-cols-7 gap-y-0.5 text-center">
                {cells.map((iso) => {
                  const inMonth = iso.startsWith(prefix);
                  if (!inMonth) return <div key={iso} className="h-6" />;
                  const { day } = parseIsoDate(iso);
                  const isToday = iso === today;
                  const hasEvent = activeDates.has(iso);
                  return (
                    <div key={iso} className="flex h-6 flex-col items-center justify-center">
                      <span
                        className={`flex h-5 w-5 items-center justify-center rounded-full text-[11px] tabular-nums ${
                          isToday
                            ? 'bg-primary font-bold text-on-primary'
                            : 'font-medium text-on-surface'
                        }`}
                      >
                        {day}
                      </span>
                      {hasEvent && !isToday && (
                        <span className="-mt-0.5 h-1 w-1 rounded-full bg-secondary" />
                      )}
                    </div>
                  );
                })}
              </div>
            </GlassCard>
          );
        })}
      </div>
    </div>
  );
};
