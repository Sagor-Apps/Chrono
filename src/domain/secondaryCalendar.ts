import {
  addDays,
  dayOfWeekIso,
  daysBetween,
  isLeapYear,
  makeIsoDate,
  parseIsoDate,
} from './dateUtils';
import { SecondaryCalendarType, type IsoDate, type IsoDayOfWeek } from './models';

export const HIJRI_MONTHS = [
  'Muharram', 'Safar', 'Rabi I', 'Rabi II',
  'Jumada I', 'Jumada II', 'Rajab', "Sha'ban",
  'Ramadan', 'Shawwal', 'Dhu al-Qadah', 'Dhu al-Hijjah',
] as const;

export const HIJRI_MONTHS_BANGLA = [
  'মহররম', 'সফর', 'রবিউল আউয়াল', 'রবিউস সানি',
  'জমাদিউল আউয়াল', 'জমাদিউস সানি', 'রজব', 'শাবান',
  'রমজান', 'শাওয়াল', 'জিলকদ', 'জিলহজ',
] as const;

export const BANGLA_MONTHS = [
  'Boishakh', 'Joishtho', 'Asharh', 'Shrabon',
  'Bhadro', 'Ashwin', 'Kartik', 'Agrahayan',
  'Poush', 'Magh', 'Falgun', 'Choitro',
] as const;

export const BANGLA_MONTHS_SCRIPT = [
  'বৈশাখ', 'জ্যৈষ্ঠ', 'আষাঢ়', 'শ্রাবণ',
  'ভাদ্র', 'আশ্বিন', 'কার্তিক', 'অগ্রহায়ণ',
  'পৌষ', 'মাঘ', 'ফাল্গুন', 'চৈত্র',
] as const;

const BANGLA_SEASONS = [
  'গ্রীষ্ম (Summer)', 'গ্রীষ্ম (Summer)',
  'বর্ষা (Monsoon)', 'বর্ষা (Monsoon)',
  'শরৎ (Autumn)', 'শরৎ (Autumn)',
  'হেমন্ত (Late Autumn)', 'হেমন্ত (Late Autumn)',
  'শীত (Winter)', 'শীত (Winter)',
  'বসন্ত (Spring)', 'বসন্ত (Spring)',
] as const;

const BANGLA_DIGITS = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'] as const;

export interface SecondaryDate {
  day: number;
  monthName: string;
  year: number;
  monthNumber: number; // 1..12
  scriptMonthName: string;
}

export interface MoonPhaseInfo {
  name: string;
  illuminationPercent: number;
  hijriDay: number;
  isWhiteDay: boolean;
}

export interface CulturalMonthDay {
  gregorianDate: IsoDate;
  dayOfMonth: number;
  banglaDate: SecondaryDate;
  hijriDate: SecondaryDate;
  inPrimaryMonth: boolean;
}

export interface BanglaMonthBundle {
  banglaYear: number;
  monthNumber: number;
  monthName: string;
  scriptMonthName: string;
  seasonName: string;
  lengthOfMonth: number;
  startGregorianDate: IsoDate;
  endGregorianDate: IsoDate;
  gridDays: CulturalMonthDay[];
}

export interface HijriMonthBundle {
  hijriYear: number;
  monthNumber: number;
  monthName: string;
  scriptMonthName: string;
  lengthOfMonth: number;
  startGregorianDate: IsoDate;
  endGregorianDate: IsoDate;
  gridDays: CulturalMonthDay[];
}

const banglaCache = new Map<string, SecondaryDate>();
const hijriCache = new Map<string, SecondaryDate>();

let ummAlQuraFormatter: Intl.DateTimeFormat | null = null;
try {
  ummAlQuraFormatter = new Intl.DateTimeFormat('en-u-ca-islamic-umalqura-nu-latn', {
    day: 'numeric',
    month: 'numeric',
    year: 'numeric',
    timeZone: 'UTC',
  });
} catch {
  ummAlQuraFormatter = null;
}

// Deterministic tabular Kuwaiti Hijri fallback if ICU islamic-umalqura is unavailable
function tabularGregorianToHijri(iso: IsoDate): { year: number; month: number; day: number } {
  const { year: y, month: m, day: d } = parseIsoDate(iso);
  const a = Math.floor((14 - m) / 12);
  const y1 = y + 4800 - a;
  const m1 = m + 12 * a - 3;
  const jd =
    d +
    Math.floor((153 * m1 + 2) / 5) +
    365 * y1 +
    Math.floor(y1 / 4) -
    Math.floor(y1 / 100) +
    Math.floor(y1 / 400) -
    32045;
  let l = jd - 1948440 + 10632;
  const n = Math.floor((l - 1) / 10631);
  l = l - 10631 * n + 354;
  const j =
    Math.floor((10985 - l) / 5316) * Math.floor((50 * l) / 17719) +
    Math.floor(l / 5670) * Math.floor((43 * l) / 15238);
  l =
    l -
    Math.floor((30 - j) / 15) * Math.floor((17719 * j) / 50) -
    Math.floor(j / 16) * Math.floor((15238 * j) / 43) +
    29;
  const month = Math.floor((24 * l) / 709);
  const day = l - Math.floor((709 * month) / 24);
  const year = 30 * n + j - 30;
  return { year, month, day };
}

function rawToHijriParts(iso: IsoDate): { year: number; month: number; day: number } {
  if (ummAlQuraFormatter) {
    try {
      const { year, month, day } = parseIsoDate(iso);
      const dt = new Date(Date.UTC(year, month - 1, day, 12, 0, 0));
      const parts = ummAlQuraFormatter.formatToParts(dt);
      const hYear = parseInt(parts.find((p) => p.type === 'year')?.value ?? '', 10);
      const hMonth = parseInt(parts.find((p) => p.type === 'month')?.value ?? '', 10);
      const hDay = parseInt(parts.find((p) => p.type === 'day')?.value ?? '', 10);
      if (hYear > 1200 && hYear < 1700 && hMonth >= 1 && hMonth <= 12 && hDay >= 1 && hDay <= 30) {
        return { year: hYear, month: hMonth, day: hDay };
      }
    } catch {
      // Fallback below
    }
  }
  return tabularGregorianToHijri(iso);
}

export function toHijri(date: IsoDate, offsetDays = 0): SecondaryDate {
  const adjusted = offsetDays === 0 ? date : addDays(date, offsetDays);
  const cached = hijriCache.get(adjusted);
  if (cached) return cached;

  const { year, month, day } = rawToHijriParts(adjusted);
  const name = HIJRI_MONTHS[month - 1] ?? '';
  const banglaName = HIJRI_MONTHS_BANGLA[month - 1] ?? name;
  const result: SecondaryDate = {
    day,
    monthName: name,
    year,
    monthNumber: month,
    scriptMonthName: banglaName,
  };
  if (hijriCache.size < 4096) hijriCache.set(adjusted, result);
  return result;
}

/**
 * Revised Bangla Solar Calendar (Bangla Academy 2019 revision, official Bangladesh standard):
 * Pohela Boishakh = April 14, months 1..6 = 31d, months 7..10 = 30d,
 * Falgun = 29d (30d in Gregorian leap year), Choitro = 30d.
 */
export function toBangla(date: IsoDate): SecondaryDate {
  const cached = banglaCache.get(date);
  if (cached) return cached;

  const { year } = parseIsoDate(date);
  const currentPohela = makeIsoDate(year, 4, 14);
  let boishakhStart: IsoDate;
  let banglaYear: number;
  if (date >= currentPohela) {
    boishakhStart = currentPohela;
    banglaYear = year - 593;
  } else {
    boishakhStart = makeIsoDate(year - 1, 4, 14);
    banglaYear = year - 594;
  }

  const falgunGregYear = parseIsoDate(boishakhStart).year + 1;
  const monthLengths = [
    31, 31, 31, 31, 31, 31,
    30, 30, 30, 30,
    isLeapYear(falgunGregYear) ? 30 : 29,
    30,
  ];

  let remaining = daysBetween(boishakhStart, date);
  let monthIndex = 0;
  while (monthIndex < monthLengths.length - 1 && remaining >= monthLengths[monthIndex]) {
    remaining -= monthLengths[monthIndex];
    monthIndex++;
  }

  const result: SecondaryDate = {
    day: remaining + 1,
    monthName: BANGLA_MONTHS[monthIndex],
    year: banglaYear,
    monthNumber: monthIndex + 1,
    scriptMonthName: BANGLA_MONTHS_SCRIPT[monthIndex],
  };
  if (banglaCache.size < 4096) banglaCache.set(date, result);
  return result;
}

export function convertSecondary(
  date: IsoDate,
  type: SecondaryCalendarType,
  hijriOffsetDays = 0
): SecondaryDate | null {
  if (type === SecondaryCalendarType.NONE) return null;
  if (type === SecondaryCalendarType.HIJRI) return toHijri(date, hijriOffsetDays);
  return toBangla(date);
}

export function formatSecondaryShort(
  date: IsoDate,
  type: SecondaryCalendarType,
  hijriOffsetDays = 0
): string {
  const sec = convertSecondary(date, type, hijriOffsetDays);
  if (!sec) return '';
  if (sec.day !== 1) return String(sec.day);
  return type === SecondaryCalendarType.HIJRI
    ? `${sec.day} ${sec.scriptMonthName}`
    : `${sec.day} ${sec.monthName.slice(0, 3)}`;
}

export function formatSecondaryFull(
  date: IsoDate,
  type: SecondaryCalendarType,
  hijriOffsetDays = 0,
  asciiOnly = false
): string {
  const sec = convertSecondary(date, type, hijriOffsetDays);
  if (!sec) return '';
  const displayMonth = !asciiOnly && type === SecondaryCalendarType.HIJRI
    ? sec.scriptMonthName
    : sec.monthName;
  return `${sec.day} ${displayMonth} ${sec.year}`;
}

export function toBanglaDigits(value: number | string): string {
  return String(value).replace(/[0-9]/g, (ch) => BANGLA_DIGITS[Number(ch)]);
}

export function getBanglaWeekday(dow: IsoDayOfWeek): string {
  const map: Record<IsoDayOfWeek, string> = {
    1: 'সোমবার',
    2: 'মঙ্গলবার',
    3: 'বুধবার',
    4: 'বৃহস্পতিবার',
    5: 'শুক্রবার',
    6: 'শনিবার',
    7: 'রবিবার',
  };
  return map[dow];
}

export function getBanglaWeekdayShort(dow: IsoDayOfWeek): string {
  const map: Record<IsoDayOfWeek, string> = {
    1: 'সোম',
    2: 'মঙ্গল',
    3: 'বুধ',
    4: 'বৃহ',
    5: 'শুক্র',
    6: 'শনি',
    7: 'রবি',
  };
  return map[dow];
}

export function getBanglaSeason(monthNumber: number): string {
  return BANGLA_SEASONS[monthNumber - 1] ?? BANGLA_SEASONS[0];
}

export function calculateMoonPhase(hijriDay: number): MoonPhaseInfo {
  const normalized = Math.max(1, Math.min(30, hijriDay));
  const illumination =
    normalized <= 15
      ? Math.max(0, Math.min(100, Math.floor(((normalized - 1) * 100) / 14)))
      : Math.max(0, Math.min(100, Math.floor(((30 - normalized) * 100) / 15)));

  let name = 'Waning Crescent';
  if (normalized === 1 || normalized === 29 || normalized === 30) name = 'New Crescent';
  else if (normalized >= 2 && normalized <= 6) name = 'Waxing Crescent';
  else if (normalized === 7 || normalized === 8) name = 'First Quarter';
  else if (normalized >= 9 && normalized <= 13) name = 'Waxing Gibbous';
  else if (normalized >= 14 && normalized <= 16) name = 'Full Moon';
  else if (normalized >= 17 && normalized <= 21) name = 'Waning Gibbous';
  else if (normalized === 22 || normalized === 23) name = 'Last Quarter';

  return {
    name,
    illuminationPercent: illumination,
    hijriDay: normalized,
    isWhiteDay: normalized >= 13 && normalized <= 15,
  };
}

export function getBanglaMonthStartGregorian(banglaYear: number, monthNumber: number): IsoDate {
  const startGregYear = banglaYear + 593;
  const pohela = makeIsoDate(startGregYear, 4, 14);
  const isLeap = isLeapYear(startGregYear + 1);
  const lengths = [31, 31, 31, 31, 31, 31, 30, 30, 30, 30, isLeap ? 30 : 29, 30];
  let offset = 0;
  const clamped = Math.max(0, Math.min(11, monthNumber - 1));
  for (let i = 0; i < clamped; i++) offset += lengths[i];
  return addDays(pohela, offset);
}

export function getBanglaMonthLength(banglaYear: number, monthNumber: number): number {
  if (monthNumber >= 1 && monthNumber <= 6) return 31;
  if (monthNumber === 11) return isLeapYear(banglaYear + 594) ? 30 : 29;
  return 30;
}

export function buildBanglaMonthBundle(
  banglaYear: number,
  monthNumber: number,
  weekStartIsoDow: IsoDayOfWeek,
  hijriOffsetDays = 0
): BanglaMonthBundle {
  const m = Math.max(1, Math.min(12, monthNumber));
  const firstGreg = getBanglaMonthStartGregorian(banglaYear, m);
  const length = getBanglaMonthLength(banglaYear, m);
  const lastGreg = addDays(firstGreg, length - 1);

  const leadingOffset = (dayOfWeekIso(firstGreg) - weekStartIsoDow + 7) % 7;
  const gridStart = addDays(firstGreg, -leadingOffset);
  const totalCells = leadingOffset + length > 35 ? 42 : 35;

  const gridDays: CulturalMonthDay[] = Array.from({ length: totalCells }, (_, idx) => {
    const gDate = addDays(gridStart, idx);
    const bDate = toBangla(gDate);
    const hDate = toHijri(gDate, hijriOffsetDays);
    return {
      gregorianDate: gDate,
      dayOfMonth: bDate.day,
      banglaDate: bDate,
      hijriDate: hDate,
      inPrimaryMonth: bDate.year === banglaYear && bDate.monthNumber === m,
    };
  });

  return {
    banglaYear,
    monthNumber: m,
    monthName: BANGLA_MONTHS[m - 1],
    scriptMonthName: BANGLA_MONTHS_SCRIPT[m - 1],
    seasonName: getBanglaSeason(m),
    lengthOfMonth: length,
    startGregorianDate: firstGreg,
    endGregorianDate: lastGreg,
    gridDays,
  };
}

// Find the exact Gregorian date matching 1st of (hijriYear, monthNumber) by inverting Umm al-Qura
function findHijriMonthStartGregorian(hijriYear: number, monthNumber: number): IsoDate {
  // Approximate epoch day: 1 Muharram 1446 ≈ 2024-07-07
  const approxGregYear = Math.floor((hijriYear - 1) * 0.970224 + 621.5643);
  const approxMonthDays = Math.floor((monthNumber - 1) * 29.53058867);
  let guess = addDays(makeIsoDate(approxGregYear, 1, 1), approxMonthDays);

  for (let i = 0; i < 40; i++) {
    const h = toHijri(guess, 0);
    const diffMonths = (hijriYear - h.year) * 12 + (monthNumber - h.monthNumber);
    if (diffMonths === 0 && h.day === 1) return guess;
    const step = Math.round(diffMonths * 29.53) - (h.day - 1);
    guess = addDays(guess, step === 0 ? (diffMonths >= 0 ? 1 : -1) : step);
  }
  return guess;
}

export function buildHijriMonthBundle(
  hijriYear: number,
  monthNumber: number,
  weekStartIsoDow: IsoDayOfWeek,
  hijriOffsetDays = 0
): HijriMonthBundle {
  const m = Math.max(1, Math.min(12, monthNumber));
  const rawFirst = findHijriMonthStartGregorian(hijriYear, m);
  const firstGreg = addDays(rawFirst, -hijriOffsetDays);

  // Measure actual length (29 or 30 days)
  let length = 29;
  const probe30 = toHijri(addDays(firstGreg, 29), hijriOffsetDays);
  if (probe30.year === hijriYear && probe30.monthNumber === m) {
    length = 30;
  }
  const lastGreg = addDays(firstGreg, length - 1);

  const leadingOffset = (dayOfWeekIso(firstGreg) - weekStartIsoDow + 7) % 7;
  const gridStart = addDays(firstGreg, -leadingOffset);
  const totalCells = leadingOffset + length > 35 ? 42 : 35;

  const gridDays: CulturalMonthDay[] = Array.from({ length: totalCells }, (_, idx) => {
    const gDate = addDays(gridStart, idx);
    const hDate = toHijri(gDate, hijriOffsetDays);
    const bDate = toBangla(gDate);
    return {
      gregorianDate: gDate,
      dayOfMonth: hDate.day,
      banglaDate: bDate,
      hijriDate: hDate,
      inPrimaryMonth: hDate.year === hijriYear && hDate.monthNumber === m,
    };
  });

  return {
    hijriYear,
    monthNumber: m,
    monthName: HIJRI_MONTHS[m - 1],
    scriptMonthName: HIJRI_MONTHS_BANGLA[m - 1],
    lengthOfMonth: length,
    startGregorianDate: firstGreg,
    endGregorianDate: lastGreg,
    gridDays,
  };
}
