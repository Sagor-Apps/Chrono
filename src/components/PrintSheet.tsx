import React from 'react';
import {
  daysInMonth,
  formatDateFull,
  formatDateLongWithWeekday,
  formatMonthYear,
  formatTimeRange,
  makeIsoDate,
} from '../domain/dateUtils';
import { formatRecurrenceSummary, formatReminderOffset } from '../domain/calendarMath';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';
import { fromEpochDay } from '../domain/dateUtils';

export const PrintSheet: React.FC = () => {
  const { printRequest, getOccurrencesInRange, getTasksInRange, getEventById, preferences } = useChrono();

  if (!printRequest) return null;

  if (printRequest.kind === 'event') {
    const occ = printRequest.occurrence;
    const rawEvent = getEventById(occ.eventId);
    const b = toBangla(occ.startDate);
    const h = toHijri(occ.startDate, preferences.hijriOffsetDays);
    return (
      <div className="print-only hidden p-8 text-black">
        <div className="border-b-2 border-black pb-3">
          <p className="text-xs uppercase tracking-widest text-neutral-600">Chrono Event Summary</p>
          <h1 className="mt-1 text-2xl font-bold">{occ.title}</h1>
          <p className="mt-0.5 text-sm text-neutral-700">{occ.categoryName}</p>
        </div>
        <div className="mt-5 space-y-3 text-sm">
          <div>
            <strong>Date:</strong> {formatDateLongWithWeekday(occ.startDate)}
            {occ.endDate !== occ.startDate ? ` – ${formatDateFull(occ.endDate)}` : ''}
          </div>
          <div>
            <strong>Time:</strong>{' '}
            {formatTimeRange(occ.startTime, occ.endTime, occ.isAllDay, preferences.is24HourFormat)}
          </div>
          <div>
            <strong>Bangla / Hijri:</strong> {toBanglaDigits(b.day)} {b.scriptMonthName} {b.year} •{' '}
            {h.day} {h.monthName} {h.year}
          </div>
          {occ.location && (
            <div>
              <strong>Location:</strong> {occ.location}
            </div>
          )}
          {rawEvent?.recurrenceRule && rawEvent.recurrenceRule.frequency !== 'NONE' && (
            <div>
              <strong>Repeats:</strong>{' '}
              {formatRecurrenceSummary(
                rawEvent.recurrenceRule.frequency,
                rawEvent.recurrenceRule.interval,
                rawEvent.recurrenceRule.daysOfWeek,
                rawEvent.recurrenceRule.endType,
                rawEvent.recurrenceRule.count,
                rawEvent.recurrenceRule.untilEpochDay !== null
                  ? formatDateFull(fromEpochDay(rawEvent.recurrenceRule.untilEpochDay))
                  : null
              )}
            </div>
          )}
          {occ.reminderMinutes.length > 0 && (
            <div>
              <strong>Reminders:</strong> {occ.reminderMinutes.map(formatReminderOffset).join(', ')}
            </div>
          )}
          {occ.description && (
            <div className="pt-2">
              <strong>Notes:</strong>
              <p className="mt-1 whitespace-pre-wrap text-neutral-800">{occ.description}</p>
            </div>
          )}
        </div>
      </div>
    );
  }

  const { year, month } = printRequest;
  const start = makeIsoDate(year, month, 1);
  const end = makeIsoDate(year, month, daysInMonth(year, month));
  const occs = getOccurrencesInRange(start, end);
  const tasks = getTasksInRange(start, end);

  const dates = Array.from(
    new Set([...occs.map((o) => o.occurrenceDate), ...tasks.map((t) => t.dueDate)])
  ).sort();

  return (
    <div className="print-only hidden p-8 text-black">
      <div className="border-b-2 border-black pb-3">
        <p className="text-xs uppercase tracking-widest text-neutral-600">Chrono Monthly Schedule</p>
        <h1 className="mt-1 text-2xl font-bold">{formatMonthYear(year, month)}</h1>
        <p className="text-xs text-neutral-600">
          {occs.length} event{occs.length === 1 ? '' : 's'} • {tasks.length} task{tasks.length === 1 ? '' : 's'}
        </p>
      </div>
      {dates.length === 0 ? (
        <p className="mt-6 text-sm text-neutral-600">No events or tasks scheduled in this month.</p>
      ) : (
        <div className="mt-5 space-y-4">
          {dates.map((d) => {
            const dayOccs = occs.filter((o) => o.occurrenceDate === d);
            const dayTasks = tasks.filter((t) => t.dueDate === d);
            return (
              <div key={d} className="break-inside-avoid border-b border-neutral-300 pb-2.5">
                <h2 className="text-sm font-bold">{formatDateLongWithWeekday(d)}</h2>
                <ul className="mt-1.5 space-y-1 text-xs">
                  {dayOccs.map((o) => (
                    <li key={`${o.eventId}-${o.startDate}`}>
                      <span className="font-semibold">
                        [{formatTimeRange(o.startTime, o.endTime, o.isAllDay, preferences.is24HourFormat)}]
                      </span>{' '}
                      {o.title} ({o.categoryName}){o.location ? ` — ${o.location}` : ''}
                    </li>
                  ))}
                  {dayTasks.map((t) => (
                    <li key={`t-${t.id}`}>
                      {t.isCompleted ? '☑' : '☐'} {t.title} {t.dueTime ? `(${t.dueTime})` : ''}
                    </li>
                  ))}
                </ul>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
