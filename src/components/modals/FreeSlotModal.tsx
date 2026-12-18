import React, { useMemo, useState } from 'react';
import { CalendarPlus, Clock } from 'lucide-react';
import { addDays, formatDateMedium, formatTime } from '../../domain/dateUtils';
import { findFreeSlotsForDay } from '../../domain/freeSlotFinder';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet } from '../ItemCards';

const DURATIONS = [
  { minutes: 30, label: '30m+' },
  { minutes: 60, label: '1h+' },
  { minutes: 90, label: '1.5h+' },
  { minutes: 120, label: '2h+' },
];

function formatDuration(mins: number): string {
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  if (h === 0) return `${m}m`;
  if (m === 0) return `${h}h`;
  return `${h}h ${m}m`;
}

export const FreeSlotModal: React.FC = () => {
  const { freeSlotDate, closeFreeSlotModal, getOccurrencesInRange, preferences, openEventEditor } =
    useChrono();
  const [minMinutes, setMinMinutes] = useState(60);

  const days = useMemo(
    () => (freeSlotDate ? [freeSlotDate, addDays(freeSlotDate, 1), addDays(freeSlotDate, 2)] : []),
    [freeSlotDate]
  );

  const occurrences = useMemo(() => {
    if (!freeSlotDate) return [];
    return getOccurrencesInRange(freeSlotDate, addDays(freeSlotDate, 2));
  }, [freeSlotDate, getOccurrencesInRange]);

  if (!freeSlotDate) return null;

  return (
    <ModalSheet
      open
      onClose={closeFreeSlotModal}
      title="Find Free Time"
      subtitle="Open gaps between 8:00 AM and 9:00 PM"
    >
      <div className="space-y-4">
        <div className="flex flex-wrap gap-1.5">
          {DURATIONS.map((d) => (
            <button
              key={d.minutes}
              type="button"
              onClick={() => setMinMinutes(d.minutes)}
              className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
                minMinutes === d.minutes
                  ? 'bg-primary text-on-primary'
                  : 'bg-surface-container text-on-surface-variant'
              }`}
            >
              {d.label}
            </button>
          ))}
        </div>

        <div className="space-y-3">
          {days.map((iso) => {
            const slots = findFreeSlotsForDay(iso, occurrences, minMinutes);
            return (
              <div key={iso} className="space-y-1.5">
                <p className="text-[12.5px] font-bold text-primary">{formatDateMedium(iso)}</p>
                {slots.length === 0 ? (
                  <p className="rounded-xl bg-surface-container/60 px-3 py-2 text-[12px] text-on-surface-variant">
                    No free gaps of {formatDuration(minMinutes)} or more.
                  </p>
                ) : (
                  slots.map((slot) => (
                    <button
                      key={`${slot.date}-${slot.startTime}`}
                      type="button"
                      onClick={() => {
                        closeFreeSlotModal();
                        openEventEditor(null, slot.date, slot.startTime);
                      }}
                      className="flex w-full items-center justify-between gap-2 rounded-2xl border border-outline-variant/65 bg-surface px-3.5 py-2.5 text-left hover:border-primary hover:bg-primary-container/35"
                    >
                      <div className="flex items-center gap-2 text-[13.5px] font-semibold text-on-surface tabular-nums">
                        <Clock className="h-4 w-4 text-primary" />
                        {formatTime(slot.startTime, preferences.is24HourFormat)} –{' '}
                        {formatTime(slot.endTime, preferences.is24HourFormat)}
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="rounded-lg bg-tertiary-container px-2 py-0.5 text-[11px] font-bold text-on-tertiary-container tabular-nums">
                          {formatDuration(slot.durationMinutes)}
                        </span>
                        <CalendarPlus className="h-4 w-4 text-on-surface-variant" />
                      </div>
                    </button>
                  ))
                )}
              </div>
            );
          })}
        </div>
      </div>
    </ModalSheet>
  );
};
