import React, { useMemo, useState } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Menu,
  Moon,
  Plus,
  Sun,
} from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { EmptyScheduleView, EventAgendaCard, TaskAgendaCard } from '../components/ItemCards';
import { orderedDaysOfWeek, weekStartToIsoDow } from '../domain/calendarMath';
import {
  MONTH_NAMES_SHORT,
  WEEKDAY_NAMES_SHORT,
  formatDateFull,
  formatDateShort,
  formatDateWithWeekdayNoYear,
  parseIsoDate,
} from '../domain/dateUtils';
import type { IsoDate } from '../domain/models';
import {
  buildBanglaMonthBundle,
  buildHijriMonthBundle,
  calculateMoonPhase,
  getBanglaWeekdayShort,
  toBangla,
  toBanglaDigits,
  toHijri,
} from '../domain/secondaryCalendar';
import { argbToHex } from '../domain/theme';
import { useChrono } from '../state/ChronoContext';

interface CulturalCalendarScreenProps {
  mode: 'bangla' | 'hijri';
  onOpenDrawer: () => void;
}

export const CulturalCalendarScreen: React.FC<CulturalCalendarScreenProps> = ({
  mode,
  onOpenDrawer,
}) => {
  const {
    today,
    preferences,
    isDark,
    updatePreferences,
    getOccurrencesInRange,
    getTasksInRange,
    openEventDetail,
    openEventEditor,
    openTaskEditor,
    toggleTaskCompletion,
  } = useChrono();

  const initialBangla = useMemo(() => toBangla(today), [today]);
  const initialHijri = useMemo(
    () => toHijri(today, preferences.hijriOffsetDays),
    [today, preferences.hijriOffsetDays]
  );

  const [cursor, setCursor] = useState(() =>
    mode === 'bangla'
      ? { year: initialBangla.year, month: initialBangla.monthNumber }
      : { year: initialHijri.year, month: initialHijri.monthNumber }
  );
  const [selectedDate, setSelectedDate] = useState<IsoDate>(today);
  const [useBanglaDigits, setUseBanglaDigits] = useState(true);
  const [useBanglaHijriScript, setUseBanglaHijriScript] = useState(true);

  const weekStartDow = weekStartToIsoDow(preferences.weekStartDay);
  const weekdays = useMemo(() => orderedDaysOfWeek(preferences.weekStartDay), [preferences.weekStartDay]);

  const banglaBundle = useMemo(
    () =>
      mode === 'bangla'
        ? buildBanglaMonthBundle(cursor.year, cursor.month, weekStartDow, preferences.hijriOffsetDays)
        : null,
    [mode, cursor, weekStartDow, preferences.hijriOffsetDays]
  );

  const hijriBundle = useMemo(
    () =>
      mode === 'hijri'
        ? buildHijriMonthBundle(cursor.year, cursor.month, weekStartDow, preferences.hijriOffsetDays)
        : null,
    [mode, cursor, weekStartDow, preferences.hijriOffsetDays]
  );

  const gridDays = banglaBundle?.gridDays ?? hijriBundle?.gridDays ?? [];
  const startGreg = banglaBundle?.startGregorianDate ?? hijriBundle?.startGregorianDate ?? today;
  const endGreg = banglaBundle?.endGregorianDate ?? hijriBundle?.endGregorianDate ?? today;

  const occurrences = useMemo(() => {
    if (gridDays.length === 0) return [];
    return getOccurrencesInRange(gridDays[0].gregorianDate, gridDays[gridDays.length - 1].gregorianDate);
  }, [getOccurrencesInRange, gridDays]);

  const tasks = useMemo(() => {
    if (gridDays.length === 0) return [];
    return getTasksInRange(gridDays[0].gregorianDate, gridDays[gridDays.length - 1].gregorianDate);
  }, [getTasksInRange, gridDays]);

  const dotsByDate = useMemo(() => {
    const map = new Map<IsoDate, string[]>();
    for (const o of occurrences) {
      const list = map.get(o.occurrenceDate) ?? [];
      const hex = argbToHex(o.categoryColorArgb);
      if (list.length < 3 && !list.includes(hex)) list.push(hex);
      map.set(o.occurrenceDate, list);
    }
    return map;
  }, [occurrences]);

  const stepMonth = (delta: -1 | 1) => {
    setCursor((prev) => {
      const total = prev.year * 12 + (prev.month - 1) + delta;
      return {
        year: Math.floor(total / 12),
        month: ((total % 12) + 12) % 12 + 1,
      };
    });
  };

  const goToday = () => {
    setSelectedDate(today);
    if (mode === 'bangla') {
      const b = toBangla(today);
      setCursor({ year: b.year, month: b.monthNumber });
    } else {
      const h = toHijri(today, preferences.hijriOffsetDays);
      setCursor({ year: h.year, month: h.monthNumber });
    }
  };

  const selBangla = useMemo(() => toBangla(selectedDate), [selectedDate]);
  const selHijri = useMemo(
    () => toHijri(selectedDate, preferences.hijriOffsetDays),
    [selectedDate, preferences.hijriOffsetDays]
  );
  const selMoon = useMemo(() => calculateMoonPhase(selHijri.day), [selHijri.day]);
  const selOccurrences = useMemo(
    () => occurrences.filter((o) => o.occurrenceDate === selectedDate),
    [occurrences, selectedDate]
  );
  const selTasks = useMemo(
    () => tasks.filter((t) => t.dueDate === selectedDate),
    [tasks, selectedDate]
  );

  const fmtDay = (n: number) =>
    mode === 'bangla'
      ? useBanglaDigits
        ? toBanglaDigits(n)
        : String(n)
      : useBanglaHijriScript
        ? toBanglaDigits(n)
        : String(n);

  const fmtYear = (n: number) =>
    (mode === 'bangla' && useBanglaDigits) || (mode === 'hijri' && useBanglaHijriScript)
      ? toBanglaDigits(n)
      : String(n);

  const monthTitle =
    mode === 'bangla' && banglaBundle
      ? `${banglaBundle.scriptMonthName} ${fmtYear(banglaBundle.banglaYear)}`
      : hijriBundle
        ? `${useBanglaHijriScript ? hijriBundle.scriptMonthName : hijriBundle.monthName} ${fmtYear(hijriBundle.hijriYear)}`
        : '';

  const monthSubtitle =
    mode === 'bangla' && banglaBundle
      ? `${banglaBundle.monthName} • ${banglaBundle.seasonName} • ${formatDateShort(startGreg)} – ${formatDateShort(endGreg)}`
      : hijriBundle
        ? `${hijriBundle.monthName} AH (${hijriBundle.lengthOfMonth}d) • ${formatDateShort(startGreg)} – ${formatDateShort(endGreg)}`
        : '';

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 flex-wrap items-center justify-between gap-2 px-4 py-3 sm:px-6">
        <div className="flex min-w-0 items-center gap-2">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <div
            className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${
              mode === 'bangla'
                ? 'bg-secondary-container text-on-secondary-container'
                : 'bg-tertiary-container text-on-tertiary-container'
            }`}
          >
            {mode === 'bangla' ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
          </div>
          <div className="min-w-0">
            <h1 className="truncate text-[19px] font-bold leading-tight text-on-surface sm:text-[21px]">
              {mode === 'bangla' ? 'বাংলা Calendar' : 'Arabic (Hijri) Calendar'}
            </h1>
            <p className="truncate text-[11.5px] text-on-surface-variant">
              {mode === 'bangla'
                ? 'Bangla Academy 2019 Revised Solar'
                : 'Umm al-Qura Lunar (No Arabic script)'}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-1.5">
          {mode === 'bangla' ? (
            <button
              type="button"
              onClick={() => setUseBanglaDigits((v) => !v)}
              className="rounded-xl bg-surface-container px-3 py-1.5 text-[12.5px] font-bold text-on-surface hover:bg-secondary-container hover:text-on-secondary-container"
            >
              {useBanglaDigits ? '১২৩' : '123'}
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setUseBanglaHijriScript((v) => !v)}
              className="rounded-xl bg-surface-container px-3 py-1.5 text-[12.5px] font-bold text-on-surface hover:bg-tertiary-container hover:text-on-tertiary-container"
            >
              {useBanglaHijriScript ? 'বাং' : 'EN'}
            </button>
          )}
          <button
            type="button"
            onClick={goToday}
            className="rounded-xl bg-primary-container px-3 py-1.5 text-[12.5px] font-semibold text-on-primary-container hover:bg-primary hover:text-on-primary"
          >
            Today
          </button>
        </div>
      </header>

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-4 overflow-y-auto px-4 pb-6 sm:px-6 lg:grid-cols-12 lg:overflow-hidden">
        {/* Left: Month Card */}
        <div className="flex flex-col gap-3 lg:col-span-7 lg:overflow-y-auto">
          {mode === 'hijri' && (
            <GlassCard className="flex flex-wrap items-center justify-between gap-2 rounded-[20px] px-4 py-2.5">
              <span className="text-[12.5px] font-semibold text-on-surface">
                Moon Sighting Offset
              </span>
              <div className="flex items-center gap-1.5">
                {[
                  { val: -1, label: '-1d (BD)' },
                  { val: 0, label: 'Standard' },
                  { val: 1, label: '+1d' },
                ].map((opt) => (
                  <button
                    key={opt.val}
                    type="button"
                    onClick={() => updatePreferences({ hijriOffsetDays: opt.val })}
                    className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold transition-colors ${
                      preferences.hijriOffsetDays === opt.val
                        ? 'bg-tertiary text-on-tertiary'
                        : 'bg-surface-container text-on-surface-variant hover:bg-surface-high'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </GlassCard>
          )}

          <GlassCard className="flex flex-col p-4">
            <div className="mb-3 flex items-center justify-between gap-2">
              <div className="min-w-0">
                <h2 className="truncate text-[19px] font-bold text-on-surface">{monthTitle}</h2>
                <p className="truncate text-[12px] text-on-surface-variant">{monthSubtitle}</p>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <button
                  type="button"
                  onClick={() => stepMonth(-1)}
                  aria-label="Previous month"
                  className="flex h-9 w-9 items-center justify-center rounded-full hover:bg-surface-container"
                >
                  <ChevronLeft className="h-5 w-5" />
                </button>
                <button
                  type="button"
                  onClick={() => stepMonth(1)}
                  aria-label="Next month"
                  className="flex h-9 w-9 items-center justify-center rounded-full hover:bg-surface-container"
                >
                  <ChevronRight className="h-5 w-5" />
                </button>
              </div>
            </div>

            <div className="mb-1.5 grid grid-cols-7 text-center">
              {weekdays.map((dow) => (
                <div
                  key={dow}
                  className="py-1 text-[11px] font-bold text-on-surface-variant"
                >
                  {mode === 'bangla' && useBanglaDigits
                    ? getBanglaWeekdayShort(dow)
                    : WEEKDAY_NAMES_SHORT[dow - 1]}
                </div>
              ))}
            </div>

            <div className="grid grid-cols-7 gap-1">
              {gridDays.map((cell) => {
                const isToday = cell.gregorianDate === today;
                const isSelected = cell.gregorianDate === selectedDate;
                const isWhiteDay =
                  mode === 'hijri' && cell.inPrimaryMonth && cell.hijriDate.day >= 13 && cell.hijriDate.day <= 15;
                const gParsed = parseIsoDate(cell.gregorianDate);
                const gLabel =
                  gParsed.day === 1
                    ? `${gParsed.day} ${MONTH_NAMES_SHORT[gParsed.month - 1]}`
                    : String(gParsed.day);
                const dots = dotsByDate.get(cell.gregorianDate) ?? [];

                return (
                  <button
                    key={cell.gregorianDate}
                    type="button"
                    onClick={() => setSelectedDate(cell.gregorianDate)}
                    className={`flex min-h-[58px] flex-col items-center justify-center rounded-2xl border px-1 py-1.5 transition-all sm:min-h-[66px] ${
                      isSelected
                        ? mode === 'bangla'
                          ? 'border-secondary bg-secondary text-on-secondary'
                          : 'border-tertiary bg-tertiary text-on-tertiary'
                        : isToday
                          ? 'border-primary/60 bg-primary-container/75 text-on-primary-container'
                          : isWhiteDay
                            ? 'border-tertiary/30 bg-tertiary-container/45 text-on-surface'
                            : cell.inPrimaryMonth
                              ? 'border-transparent text-on-surface hover:bg-surface-container/80'
                              : 'border-transparent text-on-surface-variant/40 hover:bg-surface-container/35'
                    }`}
                  >
                    <span className="text-[15px] font-bold leading-none tabular-nums">
                      {fmtDay(cell.dayOfMonth)}
                    </span>
                    <span
                      className={`mt-1 truncate text-[9.5px] leading-none tabular-nums ${
                        isSelected ? 'opacity-85' : 'text-on-surface-variant'
                      }`}
                    >
                      {gLabel}
                    </span>
                    <div className="mt-1 flex h-1.5 items-center gap-0.5">
                      {dots.map((hex, i) => (
                        <span
                          key={i}
                          className="h-1.5 w-1.5 rounded-full"
                          style={{ backgroundColor: isSelected ? '#FFFFFF' : hex }}
                        />
                      ))}
                    </div>
                  </button>
                );
              })}
            </div>

            {mode === 'hijri' && (
              <div className="mt-3 flex items-center gap-2 text-[11.5px] text-on-surface-variant">
                <span className="h-3 w-3 rounded border border-tertiary/40 bg-tertiary-container/60" />
                <span>Highlighted days 13–15 are White Days (Ayyam al-Bid)</span>
              </div>
            )}
          </GlassCard>
        </div>

        {/* Right: Bridge Card & Day Schedule */}
        <div className="flex flex-col gap-3 lg:col-span-5 lg:overflow-hidden">
          <GlassCard tint={mode === 'bangla' ? 'secondary' : 'tertiary'} className="shrink-0 rounded-[22px] p-4">
            <div className="flex items-start justify-between gap-2">
              <div>
                <p className="text-[11px] font-bold uppercase tracking-wider opacity-80">
                  Selected Date Bridge
                </p>
                <h3 className="mt-1 text-[17px] font-bold">
                  {formatDateFull(selectedDate)}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => openEventEditor(null, selectedDate, null)}
                className="inline-flex shrink-0 items-center gap-1 rounded-xl bg-surface/85 px-2.5 py-1.5 text-[12px] font-semibold text-on-surface hover:bg-surface"
              >
                <Plus className="h-3.5 w-3.5" />
                Add Event
              </button>
            </div>
            <div className="mt-3 grid grid-cols-2 gap-2 text-[12.5px]">
              <div className="rounded-xl bg-surface/70 px-3 py-2 text-on-surface">
                <p className="text-[10.5px] font-bold uppercase text-on-surface-variant">বাংলা</p>
                <p className="mt-0.5 font-bold">
                  {toBanglaDigits(selBangla.day)} {selBangla.scriptMonthName}{' '}
                  {toBanglaDigits(selBangla.year)}
                </p>
              </div>
              <div className="rounded-xl bg-surface/70 px-3 py-2 text-on-surface">
                <p className="text-[10.5px] font-bold uppercase text-on-surface-variant">Hijri</p>
                <p className="mt-0.5 font-bold">
                  {selHijri.day} {selHijri.monthName} {selHijri.year}
                </p>
              </div>
            </div>
            <p className="mt-2 text-[11.5px] font-medium opacity-85">
              {selMoon.name} • {selMoon.illuminationPercent}% illuminated
              {selMoon.isWhiteDay ? ' • White Day' : ''}
            </p>
          </GlassCard>

          <GlassCard className="flex flex-1 flex-col p-4 lg:overflow-hidden">
            <h3 className="mb-2.5 shrink-0 text-[15px] font-bold text-on-surface">
              {formatDateWithWeekdayNoYear(selectedDate)}
            </h3>
            <div className="flex-1 space-y-2 overflow-y-auto">
              {selOccurrences.length === 0 && selTasks.length === 0 ? (
                <EmptyScheduleView compact title="No events on this date" />
              ) : (
                <>
                  {selOccurrences.map((occ) => (
                    <EventAgendaCard
                      key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}`}
                      occurrence={occ}
                      is24Hour={preferences.is24HourFormat}
                      isDark={isDark}
                      onClick={() => openEventDetail(occ)}
                      compact
                    />
                  ))}
                  {selTasks.map((t) => (
                    <TaskAgendaCard
                      key={`t-${t.id}`}
                      task={t}
                      is24Hour={preferences.is24HourFormat}
                      isDark={isDark}
                      onToggle={() => toggleTaskCompletion(t.id)}
                      onClick={() => openTaskEditor(t.id)}
                    />
                  ))}
                </>
              )}
            </div>
          </GlassCard>
        </div>
      </div>
    </div>
  );
};
