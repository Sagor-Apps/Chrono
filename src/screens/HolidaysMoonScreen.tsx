import React, { useMemo, useState } from 'react';
import { ChevronLeft, ChevronRight, Menu, Moon, Sparkles } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { OFFLINE_HOLIDAYS } from '../data/holidaysOffline';
import { buildCompactMonthGrid, orderedDaysOfWeek } from '../domain/calendarMath';
import {
  WEEKDAY_NAMES_SHORT,
  daysBetween,
  formatDateFull,
  formatDateShort,
  formatMonthYear,
  parseIsoDate,
  shiftYearMonth,
} from '../domain/dateUtils';
import type { IsoDate } from '../domain/models';
import { calculateMoonPhase, toHijri } from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';

interface HolidaysMoonScreenProps {
  onOpenDrawer: () => void;
}

const MoonOrbSvg: React.FC<{ hijriDay: number; size?: number }> = ({ hijriDay, size = 84 }) => {
  const phase = (Math.max(1, Math.min(30, hijriDay)) - 1) / 29; // 0 = new, 0.5 = full
  const r = 42;
  const cx = 50;
  const cy = 50;
  const isWaxing = phase <= 0.5;
  const k = Math.cos(phase * 2 * Math.PI); // 1 at new, 0 at quarter, -1 at full
  const rx = Math.abs(k) * r;
  // Lit semicircle + ellipse terminator
  const sweepOuter = isWaxing ? 1 : 0;
  const sweepInner = isWaxing ? (k > 0 ? 0 : 1) : k > 0 ? 1 : 0;
  const d =
    phase < 0.02 || phase > 0.98
      ? ''
      : phase > 0.47 && phase < 0.53
        ? `M ${cx} ${cy - r} A ${r} ${r} 0 1 1 ${cx} ${cy + r} A ${r} ${r} 0 1 1 ${cx} ${cy - r}`
        : `M ${cx} ${cy - r} A ${r} ${r} 0 0 ${sweepOuter} ${cx} ${cy + r} A ${rx} ${r} 0 0 ${sweepInner} ${cx} ${cy - r}`;

  return (
    <svg width={size} height={size} viewBox="0 0 100 100" aria-hidden="true">
      <circle cx={cx} cy={cy} r={r} fill="var(--c-surface-highest)" stroke="var(--c-outline)" strokeWidth="1.5" />
      {d && <path d={d} fill="var(--c-primary)" />}
    </svg>
  );
};

export const HolidaysMoonScreen: React.FC<HolidaysMoonScreenProps> = ({ onOpenDrawer }) => {
  const { today, preferences, jumpToCalendarDate } = useChrono();
  const [tab, setTab] = useState<'lunar' | 'holidays'>('lunar');
  const [selectedDate, setSelectedDate] = useState<IsoDate>(today);
  const [ym, setYm] = useState(() => {
    const p = parseIsoDate(today);
    return { year: p.year, month: p.month };
  });
  const [holidayYear, setHolidayYear] = useState(() => parseIsoDate(today).year);

  const weekdays = useMemo(() => orderedDaysOfWeek(preferences.weekStartDay), [preferences.weekStartDay]);
  const gridDays = useMemo(
    () => buildCompactMonthGrid(ym.year, ym.month, preferences.weekStartDay),
    [ym, preferences.weekStartDay]
  );

  const selHijri = useMemo(
    () => toHijri(selectedDate, preferences.hijriOffsetDays),
    [selectedDate, preferences.hijriOffsetDays]
  );
  const selMoon = useMemo(() => calculateMoonPhase(selHijri.day), [selHijri.day]);

  const yearHolidays = useMemo(
    () => OFFLINE_HOLIDAYS.filter((h) => h.date.startsWith(`${holidayYear}-`)),
    [holidayYear]
  );

  const monthPrefix = `${String(ym.year).padStart(4, '0')}-${String(ym.month).padStart(2, '0')}-`;

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 items-center justify-between gap-2 px-4 py-3 sm:px-6">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-secondary-container text-on-secondary-container">
            <Sparkles className="h-5 w-5" />
          </div>
          <h1 className="text-[20px] font-bold text-on-surface">Holidays & Moon</h1>
        </div>

        <div className="inline-grid grid-cols-2 rounded-2xl bg-surface-container/85 p-1">
          <button
            type="button"
            onClick={() => setTab('lunar')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
              tab === 'lunar' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            <Moon className="h-3.5 w-3.5" />
            Lunar
          </button>
          <button
            type="button"
            onClick={() => setTab('holidays')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
              tab === 'holidays' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            <Sparkles className="h-3.5 w-3.5" />
            Holidays
          </button>
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        {tab === 'lunar' ? (
          <div className="mx-auto flex max-w-4xl flex-col gap-4">
            {/* Featured Moon Orb */}
            <GlassCard tint="primary" className="flex flex-wrap items-center gap-5 rounded-[24px] p-5">
              <MoonOrbSvg hijriDay={selHijri.day} size={88} />
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                    {formatDateFull(selectedDate)}
                  </span>
                  {selMoon.isWhiteDay && (
                    <span className="rounded-lg bg-primary px-2 py-0.5 text-[10.5px] font-bold text-on-primary">
                      White Day (Ayyam al-Bid)
                    </span>
                  )}
                </div>
                <h2 className="mt-1 text-[22px] font-bold text-on-primary-container">
                  {selMoon.name}
                </h2>
                <p className="mt-0.5 text-[13.5px] font-medium text-on-primary-container/85">
                  {selMoon.illuminationPercent}% illuminated • {selHijri.day} {selHijri.monthName}{' '}
                  {selHijri.year} AH
                </p>
              </div>
            </GlassCard>

            {/* Monthly Lunar Grid */}
            <GlassCard className="p-4">
              <div className="mb-3 flex items-center justify-between">
                <h3 className="text-[17px] font-bold text-on-surface">
                  {formatMonthYear(ym.year, ym.month)}
                </h3>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => setYm((p) => shiftYearMonth(p.year, p.month, -1))}
                    aria-label="Previous month"
                    className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-surface-container"
                  >
                    <ChevronLeft className="h-4.5 w-4.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      const p = parseIsoDate(today);
                      setYm({ year: p.year, month: p.month });
                      setSelectedDate(today);
                    }}
                    className="rounded-xl bg-surface-container px-2.5 py-1 text-[12px] font-semibold"
                  >
                    Today
                  </button>
                  <button
                    type="button"
                    onClick={() => setYm((p) => shiftYearMonth(p.year, p.month, 1))}
                    aria-label="Next month"
                    className="flex h-8 w-8 items-center justify-center rounded-full hover:bg-surface-container"
                  >
                    <ChevronRight className="h-4.5 w-4.5" />
                  </button>
                </div>
              </div>

              <div className="mb-1.5 grid grid-cols-7 text-center text-[11px] font-bold text-on-surface-variant">
                {weekdays.map((dow) => (
                  <div key={dow} className="py-1">
                    {WEEKDAY_NAMES_SHORT[dow - 1]}
                  </div>
                ))}
              </div>

              <div className="grid grid-cols-7 gap-1">
                {gridDays.map((iso) => {
                  const inMonth = iso.startsWith(monthPrefix);
                  const { day } = parseIsoDate(iso);
                  const h = toHijri(iso, preferences.hijriOffsetDays);
                  const m = calculateMoonPhase(h.day);
                  const isSelected = iso === selectedDate;
                  return (
                    <button
                      key={iso}
                      type="button"
                      onClick={() => setSelectedDate(iso)}
                      className={`flex flex-col items-center gap-0.5 rounded-2xl border py-1.5 transition-colors ${
                        isSelected
                          ? 'border-primary bg-primary-container text-on-primary-container'
                          : m.isWhiteDay && inMonth
                            ? 'border-tertiary/35 bg-tertiary-container/45 text-on-surface'
                            : inMonth
                              ? 'border-transparent text-on-surface hover:bg-surface-container'
                              : 'border-transparent text-on-surface-variant/35'
                      }`}
                    >
                      <span className="text-[12px] font-bold tabular-nums">{day}</span>
                      <MoonOrbSvg hijriDay={h.day} size={20} />
                      <span className="text-[9.5px] font-medium text-on-surface-variant tabular-nums">
                        {m.illuminationPercent}%
                      </span>
                    </button>
                  );
                })}
              </div>
            </GlassCard>
          </div>
        ) : (
          <div className="mx-auto flex max-w-3xl flex-col gap-3">
            <GlassCard className="flex items-center justify-between rounded-[20px] px-4 py-3">
              <span className="text-[14px] font-bold text-on-surface">
                Offline Public Holidays ({yearHolidays.length})
              </span>
              <div className="flex items-center gap-1 rounded-xl bg-surface-container px-1 py-0.5">
                <button
                  type="button"
                  onClick={() => setHolidayYear((y) => Math.max(2025, y - 1))}
                  className="flex h-7 w-7 items-center justify-center rounded-lg hover:bg-surface"
                >
                  <ChevronLeft className="h-4 w-4" />
                </button>
                <span className="px-2 text-[13px] font-bold tabular-nums">{holidayYear}</span>
                <button
                  type="button"
                  onClick={() => setHolidayYear((y) => Math.min(2028, y + 1))}
                  className="flex h-7 w-7 items-center justify-center rounded-lg hover:bg-surface"
                >
                  <ChevronRight className="h-4 w-4" />
                </button>
              </div>
            </GlassCard>

            {yearHolidays.length === 0 ? (
              <GlassCard className="p-8 text-center text-[13.5px] text-on-surface-variant">
                No bundled offline holidays for {holidayYear}. Bundled dates cover 2025–2028.
              </GlassCard>
            ) : (
              yearHolidays.map((h) => {
                const diff = daysBetween(today, h.date);
                const badge =
                  diff === 0
                    ? { text: 'Today', cls: 'bg-primary text-on-primary' }
                    : diff === 1
                      ? { text: 'Tomorrow', cls: 'bg-secondary text-on-secondary' }
                      : diff > 1
                        ? { text: `In ${diff}d`, cls: 'bg-secondary-container text-on-secondary-container' }
                        : { text: 'Passed', cls: 'bg-surface-high text-on-surface-variant' };

                return (
                  <GlassCard
                    key={`${h.date}-${h.title}`}
                    onClick={() => jumpToCalendarDate(h.date)}
                    className="flex items-center justify-between gap-3 rounded-[20px] px-4 py-3"
                  >
                    <div className="min-w-0">
                      <p className="text-[12px] font-bold text-secondary">{formatDateShort(h.date)}</p>
                      <p className="truncate text-[15px] font-bold text-on-surface">{h.title}</p>
                      <p className="truncate text-[12px] text-on-surface-variant">{h.description}</p>
                    </div>
                    <span className={`shrink-0 rounded-xl px-2.5 py-1 text-[11px] font-bold ${badge.cls}`}>
                      {badge.text}
                    </span>
                  </GlassCard>
                );
              })
            )}
          </div>
        )}
      </div>
    </div>
  );
};
