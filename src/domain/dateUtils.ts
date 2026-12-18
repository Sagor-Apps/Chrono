import type { IsoDate, IsoDayOfWeek, IsoTime } from './models';

const MS_PER_DAY = 86_400_000;

export const MONTH_NAMES_FULL = [
  'January', 'February', 'March', 'April', 'May', 'June',
  'July', 'August', 'September', 'October', 'November', 'December',
] as const;

export const MONTH_NAMES_SHORT = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
] as const;

// Index 0 = Monday (ISO 1) .. 6 = Sunday (ISO 7)
export const WEEKDAY_NAMES_FULL = [
  'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday',
] as const;

export const WEEKDAY_NAMES_SHORT = [
  'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun',
] as const;

export const WEEKDAY_NAMES_NARROW = ['M', 'T', 'W', 'T', 'F', 'S', 'S'] as const;

export function pad2(n: number): string {
  return String(Math.trunc(n)).padStart(2, '0');
}

export function pad4(n: number): string {
  return String(Math.trunc(n)).padStart(4, '0');
}

export function isLeapYear(year: number): boolean {
  return (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
}

export function daysInMonth(year: number, month1Based: number): number {
  return new Date(Date.UTC(year, month1Based, 0)).getUTCDate();
}

export function daysInYear(year: number): number {
  return isLeapYear(year) ? 366 : 365;
}

export function makeIsoDate(year: number, month1Based: number, day: number): IsoDate {
  return `${pad4(year)}-${pad2(month1Based)}-${pad2(day)}`;
}

export function parseIsoDate(iso: IsoDate): { year: number; month: number; day: number } {
  const [y, m, d] = iso.split('-').map(Number);
  return { year: y || 1970, month: m || 1, day: d || 1 };
}

export function isValidIsoDate(iso: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) return false;
  const { year, month, day } = parseIsoDate(iso);
  if (month < 1 || month > 12) return false;
  return day >= 1 && day <= daysInMonth(year, month);
}

export function todayIso(): IsoDate {
  const now = new Date();
  return makeIsoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

export function nowTimeIso(): IsoTime {
  const now = new Date();
  return `${pad2(now.getHours())}:${pad2(now.getMinutes())}`;
}

export function toEpochDay(iso: IsoDate): number {
  const { year, month, day } = parseIsoDate(iso);
  return Math.floor(Date.UTC(year, month - 1, day) / MS_PER_DAY);
}

export function fromEpochDay(epochDay: number): IsoDate {
  const dt = new Date(epochDay * MS_PER_DAY);
  return makeIsoDate(dt.getUTCFullYear(), dt.getUTCMonth() + 1, dt.getUTCDate());
}

export function addDays(iso: IsoDate, delta: number): IsoDate {
  return fromEpochDay(toEpochDay(iso) + delta);
}

export function addMonths(iso: IsoDate, deltaMonths: number): IsoDate {
  const { year, month, day } = parseIsoDate(iso);
  const total = year * 12 + (month - 1) + deltaMonths;
  const newYear = Math.floor(total / 12);
  const newMonth = ((total % 12) + 12) % 12 + 1;
  const clampedDay = Math.min(day, daysInMonth(newYear, newMonth));
  return makeIsoDate(newYear, newMonth, clampedDay);
}

export function addYears(iso: IsoDate, deltaYears: number): IsoDate {
  const { year, month, day } = parseIsoDate(iso);
  const newYear = year + deltaYears;
  const clampedDay = Math.min(day, daysInMonth(newYear, month));
  return makeIsoDate(newYear, month, clampedDay);
}

export function shiftYearMonth(year: number, month: number, delta: number): { year: number; month: number } {
  const total = year * 12 + (month - 1) + delta;
  return {
    year: Math.floor(total / 12),
    month: ((total % 12) + 12) % 12 + 1,
  };
}

export function daysBetween(start: IsoDate, end: IsoDate): number {
  return toEpochDay(end) - toEpochDay(start);
}

export function compareDates(a: IsoDate, b: IsoDate): number {
  return a < b ? -1 : a > b ? 1 : 0;
}

export function dayOfWeekIso(iso: IsoDate): IsoDayOfWeek {
  const { year, month, day } = parseIsoDate(iso);
  const jsDow = new Date(Date.UTC(year, month - 1, day)).getUTCDay(); // 0=Sun..6=Sat
  return (jsDow === 0 ? 7 : jsDow) as IsoDayOfWeek;
}

export function dayOfYear(iso: IsoDate): number {
  const { year } = parseIsoDate(iso);
  return toEpochDay(iso) - toEpochDay(makeIsoDate(year, 1, 1)) + 1;
}

export function getIsoWeekInfo(iso: IsoDate): { week: number; weekYear: number; dayOfWeek: IsoDayOfWeek } {
  const { year, month, day } = parseIsoDate(iso);
  const d = new Date(Date.UTC(year, month - 1, day));
  const dow = dayOfWeekIso(iso);
  // Set to nearest Thursday: current date + 4 - current day number
  d.setUTCDate(d.getUTCDate() + 4 - dow);
  const weekYear = d.getUTCFullYear();
  const yearStart = new Date(Date.UTC(weekYear, 0, 1));
  const week = Math.ceil(((d.getTime() - yearStart.getTime()) / MS_PER_DAY + 1) / 7);
  return { week, weekYear, dayOfWeek: dow };
}

export function periodBetween(start: IsoDate, end: IsoDate): { years: number; months: number; days: number } {
  const s = parseIsoDate(start);
  const e = parseIsoDate(end);
  let years = e.year - s.year;
  let months = e.month - s.month;
  let days = e.day - s.day;

  if (days < 0) {
    months -= 1;
    const prev = shiftYearMonth(e.year, e.month, -1);
    days += daysInMonth(prev.year, prev.month);
  }
  if (months < 0) {
    years -= 1;
    months += 12;
  }
  return { years, months, days };
}

export function toMinutesOfDay(time: IsoTime): number {
  const [h, m] = time.split(':').map(Number);
  return Math.max(0, Math.min(23, h || 0)) * 60 + Math.max(0, Math.min(59, m || 0));
}

export function fromMinutesOfDay(totalMinutes: number): IsoTime {
  const clamped = Math.max(0, Math.min(23 * 60 + 59, Math.round(totalMinutes)));
  return `${pad2(Math.floor(clamped / 60))}:${pad2(clamped % 60)}`;
}

export function toSecondsOfDay(time: IsoTime): number {
  return toMinutesOfDay(time) * 60;
}

export function fromSecondsOfDay(seconds: number): IsoTime {
  return fromMinutesOfDay(Math.floor(seconds / 60));
}

export function addMinutesToTime(time: IsoTime, deltaMinutes: number): { time: IsoTime; dayOverflow: number } {
  const total = toMinutesOfDay(time) + deltaMinutes;
  const dayOverflow = Math.floor(total / 1440);
  const rem = ((total % 1440) + 1440) % 1440;
  return { time: fromMinutesOfDay(rem), dayOverflow };
}

export function localDateTimeToMillis(date: IsoDate, time: IsoTime): number {
  const { year, month, day } = parseIsoDate(date);
  const [h, m] = time.split(':').map(Number);
  return new Date(year, month - 1, day, h || 0, m || 0, 0, 0).getTime();
}

export function formatTime(time: IsoTime, is24Hour: boolean): string {
  const [hRaw, mRaw] = time.split(':').map(Number);
  const h = Math.max(0, Math.min(23, hRaw || 0));
  const m = Math.max(0, Math.min(59, mRaw || 0));
  if (is24Hour) return `${pad2(h)}:${pad2(m)}`;
  const suffix = h >= 12 ? 'PM' : 'AM';
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${pad2(m)} ${suffix}`;
}

export function formatTimeRange(start: IsoTime, end: IsoTime, isAllDay: boolean, is24Hour: boolean): string {
  if (isAllDay) return 'All day';
  return `${formatTime(start, is24Hour)} – ${formatTime(end, is24Hour)}`;
}

export function formatWeekdayFull(iso: IsoDate): string {
  return WEEKDAY_NAMES_FULL[dayOfWeekIso(iso) - 1];
}

export function formatWeekdayShort(iso: IsoDate): string {
  return WEEKDAY_NAMES_SHORT[dayOfWeekIso(iso) - 1];
}

export function formatDateShort(iso: IsoDate): string {
  const { month, day } = parseIsoDate(iso);
  return `${MONTH_NAMES_SHORT[month - 1]} ${day}`;
}

export function formatDateMedium(iso: IsoDate): string {
  const { month, day } = parseIsoDate(iso);
  return `${formatWeekdayShort(iso)}, ${MONTH_NAMES_SHORT[month - 1]} ${day}`;
}

export function formatDateFull(iso: IsoDate): string {
  const { year, month, day } = parseIsoDate(iso);
  return `${MONTH_NAMES_FULL[month - 1]} ${day}, ${year}`;
}

export function formatDateLongWithWeekday(iso: IsoDate): string {
  const { year, month, day } = parseIsoDate(iso);
  return `${formatWeekdayFull(iso)}, ${MONTH_NAMES_FULL[month - 1]} ${day}, ${year}`;
}

export function formatDateWithWeekdayNoYear(iso: IsoDate): string {
  const { month, day } = parseIsoDate(iso);
  return `${formatWeekdayFull(iso)}, ${MONTH_NAMES_FULL[month - 1]} ${day}`;
}

export function formatDateCompactFull(iso: IsoDate): string {
  const { year, month, day } = parseIsoDate(iso);
  return `${formatWeekdayShort(iso)}, ${MONTH_NAMES_SHORT[month - 1]} ${day}, ${year}`;
}

export function formatMonthYear(year: number, month1Based: number): string {
  return `${MONTH_NAMES_FULL[month1Based - 1]} ${year}`;
}
