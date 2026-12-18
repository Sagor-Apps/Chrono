import { fromMinutesOfDay, toMinutesOfDay } from './dateUtils';
import type { EventOccurrence, IsoDate, IsoTime } from './models';

export interface FreeTimeSlot {
  date: IsoDate;
  startTime: IsoTime;
  endTime: IsoTime;
  durationMinutes: number;
}

export function findFreeSlotsForDay(
  date: IsoDate,
  occurrences: EventOccurrence[],
  minDurationMinutes = 60,
  dayStartMin = 8 * 60,
  dayEndMin = 21 * 60
): FreeTimeSlot[] {
  const timed = occurrences
    .filter((o) => o.occurrenceDate === date && !o.isAllDay)
    .map((o) => {
      const s = Math.max(dayStartMin, Math.min(dayEndMin, toMinutesOfDay(o.startTime)));
      const e = Math.max(dayStartMin, Math.min(dayEndMin, toMinutesOfDay(o.endTime)));
      return [s, e] as [number, number];
    })
    .filter(([s, e]) => e > s)
    .sort((a, b) => a[0] - b[0]);

  const merged: [number, number][] = [];
  for (const [s, e] of timed) {
    if (merged.length === 0) {
      merged.push([s, e]);
    } else {
      const last = merged[merged.length - 1];
      if (s <= last[1]) {
        last[1] = Math.max(last[1], e);
      } else {
        merged.push([s, e]);
      }
    }
  }

  const free: FreeTimeSlot[] = [];
  let cursor = dayStartMin;
  for (const [bs, be] of merged) {
    if (bs > cursor) {
      const gap = bs - cursor;
      if (gap >= minDurationMinutes) {
        free.push({
          date,
          startTime: fromMinutesOfDay(cursor),
          endTime: fromMinutesOfDay(bs),
          durationMinutes: gap,
        });
      }
    }
    if (be > cursor) cursor = be;
  }
  if (dayEndMin > cursor) {
    const gap = dayEndMin - cursor;
    if (gap >= minDurationMinutes) {
      free.push({
        date,
        startTime: fromMinutesOfDay(cursor),
        endTime: fromMinutesOfDay(dayEndMin),
        durationMinutes: gap,
      });
    }
  }
  return free;
}
