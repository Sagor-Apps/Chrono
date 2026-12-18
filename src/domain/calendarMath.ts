import { addDays, dayOfWeekIso, makeIsoDate } from './dateUtils';
import { WeekStartDay, WEEK_START_OPTIONS, type IsoDate, type IsoDayOfWeek } from './models';

export function weekStartToIsoDow(weekStartDay: WeekStartDay): IsoDayOfWeek {
  return WEEK_START_OPTIONS.find((o) => o.value === weekStartDay)?.isoDow ?? 1;
}

export function orderedDaysOfWeek(weekStartDay: WeekStartDay): IsoDayOfWeek[] {
  const start = weekStartToIsoDow(weekStartDay);
  return Array.from({ length: 7 }, (_, i) => ((((start - 1 + i) % 7) + 1) as IsoDayOfWeek));
}

export function buildMonthGrid(year: number, month1Based: number, weekStartDay: WeekStartDay): IsoDate[] {
  const firstOfMonth = makeIsoDate(year, month1Based, 1);
  const startDow = weekStartToIsoDow(weekStartDay);
  const diff = (dayOfWeekIso(firstOfMonth) - startDow + 7) % 7;
  const gridStart = addDays(firstOfMonth, -diff);
  return Array.from({ length: 42 }, (_, i) => addDays(gridStart, i));
}

export function buildCompactMonthGrid(year: number, month1Based: number, weekStartDay: WeekStartDay): IsoDate[] {
  const all42 = buildMonthGrid(year, month1Based, weekStartDay);
  const targetPrefix = `${String(year).padStart(4, '0')}-${String(month1Based).padStart(2, '0')}-`;
  const hasRow6 = all42.slice(35).some((d) => d.startsWith(targetPrefix));
  return hasRow6 ? all42 : all42.slice(0, 35);
}

export function buildWeekDays(anchorDate: IsoDate, weekStartDay: WeekStartDay): IsoDate[] {
  const startDow = weekStartToIsoDow(weekStartDay);
  const diff = (dayOfWeekIso(anchorDate) - startDow + 7) % 7;
  const weekStart = addDays(anchorDate, -diff);
  return Array.from({ length: 7 }, (_, i) => addDays(weekStart, i));
}

export function formatReminderOffset(minutesBefore: number): string {
  if (minutesBefore <= 0) return 'At time of event';
  if (minutesBefore < 60) return `${minutesBefore} min before`;
  if (minutesBefore === 60) return '1 hour before';
  if (minutesBefore < 1440 && minutesBefore % 60 === 0) return `${minutesBefore / 60} hours before`;
  if (minutesBefore === 1440) return '1 day before';
  if (minutesBefore % 1440 === 0) return `${minutesBefore / 1440} days before`;
  return `${minutesBefore} min before`;
}

export function formatRecurrenceSummary(
  frequency: string,
  interval: number,
  daysOfWeek: IsoDayOfWeek[],
  endType: string,
  count: number | null,
  untilLabel: string | null
): string {
  if (frequency === 'NONE') return 'Does not repeat';
  const n = Math.max(1, interval);
  const dowShort = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  let base = '';
  if (frequency === 'DAILY') base = n === 1 ? 'Daily' : `Every ${n} days`;
  else if (frequency === 'WEEKLY' || frequency === 'CUSTOM') {
    const days = daysOfWeek.length > 0 ? ` on ${daysOfWeek.map((d) => dowShort[d - 1]).join(', ')}` : '';
    base = (n === 1 ? 'Weekly' : `Every ${n} weeks`) + days;
  } else if (frequency === 'MONTHLY') base = n === 1 ? 'Monthly' : `Every ${n} months`;
  else if (frequency === 'YEARLY') base = n === 1 ? 'Yearly' : `Every ${n} years`;
  else base = 'Repeats';

  if (endType === 'COUNT' && count) return `${base} • ${count} times`;
  if (endType === 'UNTIL_DATE' && untilLabel) return `${base} • until ${untilLabel}`;
  return base;
}
