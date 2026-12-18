import React, { useMemo, useState } from 'react';
import { Calculator, CalendarPlus, Menu } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import {
  addDays,
  addMonths,
  dayOfWeekIso,
  daysBetween,
  formatDateLongWithWeekday,
  isValidIsoDate,
  periodBetween,
} from '../domain/dateUtils';
import type { IsoDate } from '../domain/models';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';

interface DateCalculatorScreenProps {
  onOpenDrawer: () => void;
}

export const DateCalculatorScreen: React.FC<DateCalculatorScreenProps> = ({ onOpenDrawer }) => {
  const { today, preferences, openEventEditor } = useChrono();
  const [tab, setTab] = useState<'diff' | 'add'>('diff');

  // Difference & Age
  const [startDate, setStartDate] = useState<IsoDate>(today);
  const [endDate, setEndDate] = useState<IsoDate>(() => addDays(today, 30));

  // Add / Subtract
  const [baseDate, setBaseDate] = useState<IsoDate>(today);
  const [op, setOp] = useState<'add' | 'sub'>('add');
  const [months, setMonths] = useState(0);
  const [weeks, setWeeks] = useState(0);
  const [days, setDays] = useState(14);

  const diffResult = useMemo(() => {
    const s = startDate <= endDate ? startDate : endDate;
    const e = startDate <= endDate ? endDate : startDate;
    const period = periodBetween(s, e);
    const totalDays = daysBetween(s, e);
    const fullWeeks = Math.floor(totalDays / 7);
    const remDays = totalDays % 7;

    // Count weekdays (Mon-Fri) inclusive of start, exclusive of end (capped loop via math)
    let weekdays = fullWeeks * 5;
    for (let i = 0; i < remDays; i++) {
      const dow = dayOfWeekIso(addDays(s, fullWeeks * 7 + i));
      if (dow >= 1 && dow <= 5) weekdays++;
    }
    return { period, totalDays, fullWeeks, remDays, weekdays, inverted: startDate > endDate };
  }, [startDate, endDate]);

  const offsetResult = useMemo(() => {
    const sign = op === 'add' ? 1 : -1;
    let res = addMonths(baseDate, sign * (Math.max(0, months) || 0));
    res = addDays(res, sign * ((Math.max(0, weeks) || 0) * 7 + (Math.max(0, days) || 0)));
    return {
      date: res,
      bangla: toBangla(res),
      hijri: toHijri(res, preferences.hijriOffsetDays),
    };
  }, [baseDate, op, months, weeks, days, preferences.hijriOffsetDays]);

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
            <Calculator className="h-5 w-5" />
          </div>
          <h1 className="text-[20px] font-bold text-on-surface">Date Calculator</h1>
        </div>

        <div className="inline-grid grid-cols-2 rounded-2xl bg-surface-container/85 p-1">
          <button
            type="button"
            onClick={() => setTab('diff')}
            className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
              tab === 'diff' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            Difference & Age
          </button>
          <button
            type="button"
            onClick={() => setTab('add')}
            className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
              tab === 'add' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            Add / Subtract
          </button>
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto flex max-w-2xl flex-col gap-4">
          {tab === 'diff' ? (
            <>
              <GlassCard className="grid grid-cols-1 gap-4 p-5 sm:grid-cols-2">
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-bold uppercase tracking-wider text-on-surface-variant">
                    Start Date
                  </span>
                  <input
                    type="date"
                    value={startDate}
                    onChange={(e) => isValidIsoDate(e.target.value) && setStartDate(e.target.value)}
                    className="rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[14px] font-semibold text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-bold uppercase tracking-wider text-on-surface-variant">
                    End Date
                  </span>
                  <input
                    type="date"
                    value={endDate}
                    onChange={(e) => isValidIsoDate(e.target.value) && setEndDate(e.target.value)}
                    className="rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[14px] font-semibold text-on-surface focus:border-primary focus:outline-none"
                  />
                </label>
              </GlassCard>

              <GlassCard tint="primary" className="p-5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                  {diffResult.inverted ? 'Duration (Reversed)' : 'Exact Duration'}
                </p>
                <p className="mt-1.5 text-[24px] font-bold text-on-primary-container tabular-nums">
                  {diffResult.period.years}y {diffResult.period.months}m {diffResult.period.days}d
                </p>

                <div className="mt-4 grid grid-cols-3 gap-2.5">
                  <div className="rounded-2xl bg-surface/75 p-3 text-on-surface">
                    <p className="text-[11px] font-semibold text-on-surface-variant">Total Days</p>
                    <p className="mt-0.5 text-[18px] font-bold tabular-nums">{diffResult.totalDays}</p>
                  </div>
                  <div className="rounded-2xl bg-surface/75 p-3 text-on-surface">
                    <p className="text-[11px] font-semibold text-on-surface-variant">Weeks</p>
                    <p className="mt-0.5 text-[18px] font-bold tabular-nums">
                      {diffResult.fullWeeks}w {diffResult.remDays}d
                    </p>
                  </div>
                  <div className="rounded-2xl bg-surface/75 p-3 text-on-surface">
                    <p className="text-[11px] font-semibold text-on-surface-variant">Weekdays</p>
                    <p className="mt-0.5 text-[18px] font-bold tabular-nums">{diffResult.weekdays}</p>
                  </div>
                </div>
              </GlassCard>
            </>
          ) : (
            <>
              <GlassCard className="flex flex-col gap-4 p-5">
                <div className="flex flex-wrap items-end gap-3">
                  <label className="flex min-w-[180px] flex-1 flex-col gap-1.5">
                    <span className="text-[12px] font-bold uppercase tracking-wider text-on-surface-variant">
                      Base Date
                    </span>
                    <input
                      type="date"
                      value={baseDate}
                      onChange={(e) => isValidIsoDate(e.target.value) && setBaseDate(e.target.value)}
                      className="rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[14px] font-semibold text-on-surface focus:border-primary focus:outline-none"
                    />
                  </label>
                  <div className="inline-grid grid-cols-2 rounded-xl bg-surface-container p-1">
                    <button
                      type="button"
                      onClick={() => setOp('add')}
                      className={`rounded-lg px-3.5 py-1.5 text-[13px] font-semibold ${
                        op === 'add' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
                      }`}
                    >
                      Add (+)
                    </button>
                    <button
                      type="button"
                      onClick={() => setOp('sub')}
                      className={`rounded-lg px-3.5 py-1.5 text-[13px] font-semibold ${
                        op === 'sub' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
                      }`}
                    >
                      Subtract (−)
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-3">
                  {[
                    { label: 'Months', val: months, set: setMonths },
                    { label: 'Weeks', val: weeks, set: setWeeks },
                    { label: 'Days', val: days, set: setDays },
                  ].map((field) => (
                    <label key={field.label} className="flex flex-col gap-1">
                      <span className="text-[12px] font-semibold text-on-surface-variant">
                        {field.label}
                      </span>
                      <input
                        type="number"
                        min={0}
                        max={9999}
                        value={field.val}
                        onChange={(e) => field.set(Math.max(0, parseInt(e.target.value || '0', 10)))}
                        className="rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[15px] font-bold text-on-surface tabular-nums focus:border-primary focus:outline-none"
                      />
                    </label>
                  ))}
                </div>
              </GlassCard>

              <GlassCard tint="primary" className="p-5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                  Result Date
                </p>
                <p className="mt-1 text-[21px] font-bold text-on-primary-container">
                  {formatDateLongWithWeekday(offsetResult.date)}
                </p>
                <p className="mt-1 text-[13px] font-medium text-on-primary-container/85">
                  {toBanglaDigits(offsetResult.bangla.day)} {offsetResult.bangla.scriptMonthName}{' '}
                  {toBanglaDigits(offsetResult.bangla.year)} • {offsetResult.hijri.day}{' '}
                  {offsetResult.hijri.monthName} {offsetResult.hijri.year} AH
                </p>
                <button
                  type="button"
                  onClick={() => openEventEditor(null, offsetResult.date, null)}
                  className="mt-4 inline-flex items-center gap-2 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
                >
                  <CalendarPlus className="h-4 w-4" />
                  Schedule Event on This Date
                </button>
              </GlassCard>
            </>
          )}
        </div>
      </div>
    </div>
  );
};
