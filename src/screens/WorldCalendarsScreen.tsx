import React, { useMemo, useState } from 'react';
import { ChevronLeft, ChevronRight, Globe, Menu } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { orderedDaysOfWeek, weekStartToIsoDow } from '../domain/calendarMath';
import {
  WEEKDAY_NAMES_SHORT,
  formatDateLongWithWeekday,
  isValidIsoDate,
  parseIsoDate,
} from '../domain/dateUtils';
import type { IsoDate } from '../domain/models';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import {
  buildPersianMonthBundle,
  toIsoWeekSummary,
  toJapaneseEra,
  toPersian,
  toSaka,
} from '../domain/worldCalendar';
import { useChrono } from '../state/ChronoContext';

interface WorldCalendarsScreenProps {
  onOpenDrawer: () => void;
}

export const WorldCalendarsScreen: React.FC<WorldCalendarsScreenProps> = ({ onOpenDrawer }) => {
  const { today, preferences } = useChrono();
  const [selectedDate, setSelectedDate] = useState<IsoDate>(today);
  const initialPersian = useMemo(() => toPersian(today), [today]);
  const [persianCursor, setPersianCursor] = useState({
    year: initialPersian.year,
    month: initialPersian.month,
  });

  const weekdays = useMemo(() => orderedDaysOfWeek(preferences.weekStartDay), [preferences.weekStartDay]);
  const bundle = useMemo(
    () =>
      buildPersianMonthBundle(
        persianCursor.year,
        persianCursor.month,
        weekStartToIsoDow(preferences.weekStartDay)
      ),
    [persianCursor, preferences.weekStartDay]
  );

  const bridge = useMemo(() => {
    const bangla = toBangla(selectedDate);
    const hijri = toHijri(selectedDate, preferences.hijriOffsetDays);
    const persian = toPersian(selectedDate);
    const saka = toSaka(selectedDate);
    const japanese = toJapaneseEra(selectedDate);
    const isoWeek = toIsoWeekSummary(selectedDate);
    return { bangla, hijri, persian, saka, japanese, isoWeek };
  }, [selectedDate, preferences.hijriOffsetDays]);

  const handlePickDate = (iso: string) => {
    if (!isValidIsoDate(iso)) return;
    setSelectedDate(iso);
    const p = toPersian(iso);
    setPersianCursor({ year: p.year, month: p.month });
  };

  const stepPersian = (delta: -1 | 1) => {
    setPersianCursor((prev) => {
      const total = prev.year * 12 + (prev.month - 1) + delta;
      return { year: Math.floor(total / 12), month: ((total % 12) + 12) % 12 + 1 };
    });
  };

  const systems = [
    {
      label: 'বাংলা (Bangladesh 2019)',
      primary: `${toBanglaDigits(bridge.bangla.day)} ${bridge.bangla.scriptMonthName} ${toBanglaDigits(bridge.bangla.year)}`,
      secondary: `${bridge.bangla.day} ${bridge.bangla.monthName} ${bridge.bangla.year} BS`,
    },
    {
      label: 'Arabic (Hijri)',
      primary: `${bridge.hijri.day} ${bridge.hijri.scriptMonthName} ${bridge.hijri.year}`,
      secondary: `${bridge.hijri.day} ${bridge.hijri.monthName} ${bridge.hijri.year} AH`,
    },
    {
      label: 'Persian (Solar Hijri)',
      primary: `${bridge.persian.day} ${bridge.persian.monthName} ${bridge.persian.year}`,
      secondary: `${bridge.persian.banglaMonthName} • ${bridge.persian.extraInfo}`,
    },
    {
      label: 'Indian National (Saka)',
      primary: `${bridge.saka.day} ${bridge.saka.monthName} ${bridge.saka.year}`,
      secondary: `${bridge.saka.banglaMonthName} • ${bridge.saka.eraLabel}`,
    },
    {
      label: 'Japanese Imperial Era',
      primary: `${bridge.japanese.eraLabel} ${bridge.japanese.year}, ${bridge.japanese.monthName} ${bridge.japanese.day}`,
      secondary: 'Official Japanese Gengo',
    },
    {
      label: 'ISO 8601 Week Date',
      primary: bridge.isoWeek,
      secondary: formatDateLongWithWeekday(selectedDate),
    },
  ];

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 flex-wrap items-center justify-between gap-2 px-4 py-3 sm:px-6">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary-container text-on-primary-container">
            <Globe className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-[20px] font-bold leading-tight text-on-surface">World Calendars</h1>
            <p className="text-[11.5px] text-on-surface-variant">Instant 6-system offline date bridge</p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <input
            type="date"
            aria-label="Pick Gregorian date"
            value={selectedDate}
            onChange={(e) => handlePickDate(e.target.value)}
            className="rounded-xl border border-outline-variant bg-surface px-2.5 py-1.5 text-[12.5px] font-semibold text-on-surface focus:border-primary focus:outline-none"
          />
          <button
            type="button"
            onClick={() => handlePickDate(today)}
            className="rounded-xl bg-primary-container px-3 py-1.5 text-[12.5px] font-semibold text-on-primary-container"
          >
            Today
          </button>
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto grid max-w-5xl grid-cols-1 gap-4 lg:grid-cols-12">
          {/* Interactive Persian Solar Hijri Month */}
          <GlassCard className="p-4 lg:col-span-6">
            <div className="mb-3 flex items-center justify-between gap-2">
              <div>
                <p className="text-[11px] font-bold uppercase tracking-wider text-primary">
                  Persian Solar Hijri
                </p>
                <h2 className="text-[18px] font-bold text-on-surface">
                  {bundle.monthName} {bundle.year}
                </h2>
                <p className="text-[12px] text-on-surface-variant">{bundle.banglaMonthName}</p>
              </div>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => stepPersian(-1)}
                  aria-label="Previous Persian month"
                  className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-surface-container"
                >
                  <ChevronLeft className="h-4.5 w-4.5" />
                </button>
                <button
                  type="button"
                  onClick={() => stepPersian(1)}
                  aria-label="Next Persian month"
                  className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-surface-container"
                >
                  <ChevronRight className="h-4.5 w-4.5" />
                </button>
              </div>
            </div>

            <div className="mb-1 grid grid-cols-7 text-center text-[11px] font-bold text-on-surface-variant">
              {weekdays.map((dow) => (
                <div key={dow} className="py-1">
                  {WEEKDAY_NAMES_SHORT[dow - 1]}
                </div>
              ))}
            </div>

            <div className="grid grid-cols-7 gap-1">
              {bundle.cells.map((cell) => {
                const isSelected = cell.gregorianDate === selectedDate;
                const isToday = cell.gregorianDate === today;
                const gDay = parseIsoDate(cell.gregorianDate).day;
                return (
                  <button
                    key={cell.gregorianDate}
                    type="button"
                    onClick={() => setSelectedDate(cell.gregorianDate)}
                    className={`flex h-12 flex-col items-center justify-center rounded-xl transition-colors ${
                      isSelected
                        ? 'bg-primary text-on-primary'
                        : isToday
                          ? 'bg-primary-container text-on-primary-container'
                          : cell.inMonth
                            ? 'text-on-surface hover:bg-surface-container'
                            : 'text-on-surface-variant/40 hover:bg-surface-container/30'
                    }`}
                  >
                    <span className="text-[14px] font-bold leading-none tabular-nums">
                      {cell.dayNumber}
                    </span>
                    <span className={`mt-0.5 text-[9.5px] tabular-nums ${isSelected ? 'opacity-85' : 'text-on-surface-variant'}`}>
                      {gDay}
                    </span>
                  </button>
                );
              })}
            </div>
          </GlassCard>

          {/* 6-System Date Bridge */}
          <div className="flex flex-col gap-2.5 lg:col-span-6">
            <GlassCard tint="primary" className="rounded-[20px] px-4 py-3">
              <p className="text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                Gregorian Reference
              </p>
              <p className="mt-0.5 text-[17px] font-bold text-on-primary-container">
                {formatDateLongWithWeekday(selectedDate)}
              </p>
            </GlassCard>

            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-1">
              {systems.map((sys) => (
                <GlassCard key={sys.label} className="rounded-[18px] px-4 py-3">
                  <p className="text-[11px] font-bold uppercase tracking-wider text-primary">
                    {sys.label}
                  </p>
                  <p className="mt-0.5 text-[15px] font-bold text-on-surface">{sys.primary}</p>
                  <p className="text-[12px] text-on-surface-variant">{sys.secondary}</p>
                </GlassCard>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
