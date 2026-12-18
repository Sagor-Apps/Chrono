import {
  MONTH_NAMES_FULL,
  addDays,
  dayOfWeekIso,
  daysBetween,
  fromEpochDay,
  getIsoWeekInfo,
  isLeapYear,
  makeIsoDate,
  pad2,
  parseIsoDate,
  toEpochDay,
} from './dateUtils';
import type { IsoDate, IsoDayOfWeek } from './models';

const PERSIAN_MONTHS = [
  'Farvardin', 'Ordibehesht', 'Khordad',
  'Tir', 'Mordad', 'Shahrivar',
  'Mehr', 'Aban', 'Azar',
  'Dey', 'Bahman', 'Esfand',
] as const;

const PERSIAN_MONTHS_BANGLA = [
  'ফারভারদিন', 'অর্দিবেহেশত', 'খোরদাদ',
  'তির', 'মোরদাদ', 'শাহরিভার',
  'মেহর', 'আবান', 'আজার',
  'দেই', 'বাহমান', 'এসফান্দ',
] as const;

const SAKA_MONTHS = [
  'Chaitra', 'Vaishakha', 'Jyaishtha',
  'Ashadha', 'Shravana', 'Bhadra',
  'Ashwin', 'Kartika', 'Agrahayana',
  'Pausha', 'Magha', 'Phalguna',
] as const;

const SAKA_MONTHS_BANGLA = [
  'চৈত্র', 'বৈশাখ', 'জ্যৈষ্ঠ',
  'আষাঢ়', 'শ্রাবণ', 'ভাদ্র',
  'আশ্বিন', 'কার্তিক', 'অগ্রহায়ণ',
  'পৌষ', 'মাঘ', 'ফাল্গুন',
] as const;

export interface WorldCalendarDate {
  year: number;
  month: number;
  day: number;
  monthName: string;
  banglaMonthName: string;
  eraLabel: string;
  extraInfo: string;
}

export interface WorldMonthCell {
  gregorianDate: IsoDate;
  dayNumber: number;
  inMonth: boolean;
}

export interface WorldMonthBundle {
  year: number;
  month: number;
  monthName: string;
  banglaMonthName: string;
  eraLabel: string;
  cells: WorldMonthCell[];
}

export function isPersianLeapYear(pYear: number): boolean {
  const breaks = [
    -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
    1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
  ];
  let bl = breaks[0];
  let jump = 0;
  for (let i = 1; i < breaks.length; i++) {
    const jm = breaks[i];
    jump = jm - bl;
    if (pYear < jm) break;
    bl = jm;
  }
  let n = pYear - bl;
  if (jump - n < 6) {
    n = n - jump + Math.trunc((jump + 4) / 33) * 33;
  }
  let leap = (((n + 1) % 33) - 1) % 4;
  if (leap === -1) leap = 4;
  return leap === 0;
}

const PERSIAN_EPOCH_1378_DAY = toEpochDay('1999-03-21');

function persianNewYearEpochDay(pYear: number): number {
  let epochDay = PERSIAN_EPOCH_1378_DAY;
  if (pYear >= 1378) {
    for (let y = 1378; y < pYear; y++) {
      epochDay += 365 + (isPersianLeapYear(y) ? 1 : 0);
    }
  } else {
    for (let y = 1377; y >= pYear; y--) {
      epochDay -= 365 + (isPersianLeapYear(y) ? 1 : 0);
    }
  }
  return epochDay;
}

export function getPersianMonthLength(pYear: number, pMonth: number): number {
  if (pMonth >= 1 && pMonth <= 6) return 31;
  if (pMonth >= 7 && pMonth <= 11) return 30;
  return isPersianLeapYear(pYear) ? 30 : 29;
}

export function toPersian(date: IsoDate): WorldCalendarDate {
  const targetDay = toEpochDay(date);
  let pYear = parseIsoDate(date).year - 621;
  let yearStart = persianNewYearEpochDay(pYear);
  while (targetDay < yearStart) {
    pYear -= 1;
    yearStart = persianNewYearEpochDay(pYear);
  }
  while (true) {
    const nextYearStart = yearStart + 365 + (isPersianLeapYear(pYear) ? 1 : 0);
    if (targetDay < nextYearStart) break;
    pYear += 1;
    yearStart = nextYearStart;
  }

  const yday = targetDay - yearStart + 1;
  const pMonth = yday <= 186 ? Math.floor((yday - 1) / 31) + 1 : Math.floor((yday - 187) / 30) + 7;
  const monthOffset = pMonth <= 6 ? (pMonth - 1) * 31 : 186 + (pMonth - 7) * 30;
  const pDay = yday - monthOffset;
  const isLeap = isPersianLeapYear(pYear);

  return {
    year: pYear,
    month: pMonth,
    day: pDay,
    monthName: PERSIAN_MONTHS[pMonth - 1] ?? '',
    banglaMonthName: PERSIAN_MONTHS_BANGLA[pMonth - 1] ?? '',
    eraLabel: 'Solar Hijri (SH)',
    extraInfo: isLeap ? 'Leap Year' : 'Solar Year',
  };
}

export function persianToGregorian(pYear: number, pMonth: number, pDay: number): IsoDate {
  const m = Math.max(1, Math.min(12, pMonth));
  const d = Math.max(1, Math.min(getPersianMonthLength(pYear, m), pDay));
  const yearStart = persianNewYearEpochDay(pYear);
  const monthOffset = m <= 6 ? (m - 1) * 31 : 186 + (m - 7) * 30;
  return fromEpochDay(yearStart + monthOffset + (d - 1));
}

export function buildPersianMonthBundle(
  pYear: number,
  pMonth: number,
  weekStartIsoDow: IsoDayOfWeek
): WorldMonthBundle {
  const m = Math.max(1, Math.min(12, pMonth));
  const firstGreg = persianToGregorian(pYear, m, 1);
  const length = getPersianMonthLength(pYear, m);
  const leadingOffset = (dayOfWeekIso(firstGreg) - weekStartIsoDow + 7) % 7;
  const gridStart = addDays(firstGreg, -leadingOffset);
  const totalCells = leadingOffset + length > 35 ? 42 : 35;

  const cells: WorldMonthCell[] = Array.from({ length: totalCells }, (_, idx) => {
    const gDate = addDays(gridStart, idx);
    const pDate = toPersian(gDate);
    return {
      gregorianDate: gDate,
      dayNumber: pDate.day,
      inMonth: pDate.year === pYear && pDate.month === m,
    };
  });

  return {
    year: pYear,
    month: m,
    monthName: PERSIAN_MONTHS[m - 1],
    banglaMonthName: PERSIAN_MONTHS_BANGLA[m - 1],
    eraLabel: 'Solar Hijri',
    cells,
  };
}

export function toSaka(date: IsoDate): WorldCalendarDate {
  const { year: gYear } = parseIsoDate(date);
  const isGLeap = isLeapYear(gYear);
  const chaitraStart = makeIsoDate(gYear, 3, isGLeap ? 21 : 22);
  let sakaYear: number;
  let startRef: IsoDate;
  let chaitraLen: number;

  if (date >= chaitraStart) {
    sakaYear = gYear - 78;
    startRef = chaitraStart;
    chaitraLen = isGLeap ? 31 : 30;
  } else {
    const prevYear = gYear - 1;
    const prevLeap = isLeapYear(prevYear);
    sakaYear = prevYear - 78;
    startRef = makeIsoDate(prevYear, 3, prevLeap ? 21 : 22);
    chaitraLen = prevLeap ? 31 : 30;
  }

  const monthLengths = [chaitraLen, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 30];
  let rem = daysBetween(startRef, date);
  let mIdx = 0;
  while (mIdx < 11 && rem >= monthLengths[mIdx]) {
    rem -= monthLengths[mIdx];
    mIdx++;
  }

  return {
    year: sakaYear,
    month: mIdx + 1,
    day: rem + 1,
    monthName: SAKA_MONTHS[mIdx],
    banglaMonthName: SAKA_MONTHS_BANGLA[mIdx],
    eraLabel: 'Saka Samvat',
    extraInfo: '',
  };
}

const JAPANESE_ERAS: { name: string; start: IsoDate; baseYear: number }[] = [
  { name: 'Reiwa', start: '2019-05-01', baseYear: 2018 },
  { name: 'Heisei', start: '1989-01-08', baseYear: 1988 },
  { name: 'Showa', start: '1926-12-25', baseYear: 1925 },
  { name: 'Taisho', start: '1912-07-30', baseYear: 1911 },
  { name: 'Meiji', start: '1868-01-25', baseYear: 1867 },
];

export function toJapaneseEra(date: IsoDate): WorldCalendarDate {
  const { year, month, day } = parseIsoDate(date);
  const era = JAPANESE_ERAS.find((e) => date >= e.start);
  const eraName = era ? era.name : 'CE';
  const yearOfEra = era ? year - era.baseYear : year;
  const monthName = MONTH_NAMES_FULL[month - 1];
  return {
    year: yearOfEra,
    month,
    day,
    monthName,
    banglaMonthName: monthName,
    eraLabel: eraName,
    extraInfo: `${eraName} ${yearOfEra}`,
  };
}

export function toIsoWeekSummary(date: IsoDate): string {
  const { week, weekYear, dayOfWeek } = getIsoWeekInfo(date);
  return `W${pad2(week)}-${dayOfWeek} • ${weekYear}`;
}
