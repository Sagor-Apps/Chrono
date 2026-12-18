import React, { useMemo, useState } from 'react';
import { CalendarDays, Check, ChevronLeft, ChevronRight, Menu } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { ToggleSwitch } from '../components/ItemCards';
import { buildMonthGrid, orderedDaysOfWeek } from '../domain/calendarMath';
import {
  MONTH_NAMES_FULL,
  WEEKDAY_NAMES_FULL,
  WEEKDAY_NAMES_NARROW,
  dayOfWeekIso,
  formatTime,
  pad2,
  parseIsoDate,
} from '../domain/dateUtils';
import {
  ACCENT_PRESETS,
  WEEK_START_OPTIONS,
  WidgetNumberAlignment,
  WidgetThemeMode,
  type WidgetConfig,
} from '../domain/models';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import { contrastingForeground, lerpHex, rgba } from '../domain/theme';
import { useChrono } from '../state/ChronoContext';

type WidgetKind =
  | 'english_month'
  | 'bangla_month'
  | 'hijri_month'
  | 'large_month'
  | 'small_month'
  | 'schedule_agenda'
  | 'triple_today'
  | 'cute_clock'
  | 'event_countdown'
  | 'today_2x2';

const WIDGET_CATALOG: { id: WidgetKind; label: string }[] = [
  { id: 'today_2x2', label: 'Today Date (2×2)' },
  { id: 'triple_today', label: 'Today (En / Bn / Hijri)' },
  { id: 'cute_clock', label: 'Cute Clock' },
  { id: 'event_countdown', label: 'Event Countdown' },
  { id: 'english_month', label: 'English Calendar' },
  { id: 'bangla_month', label: 'বাংলা Calendar' },
  { id: 'hijri_month', label: 'Arabic (Hijri) Calendar' },
  { id: 'large_month', label: 'Full Month & Events' },
  { id: 'small_month', label: 'Compact Calendar' },
  { id: 'schedule_agenda', label: 'Schedule Agenda' },
];

interface WidgetSettingsScreenProps {
  onOpenDrawer: () => void;
}

export const WidgetSettingsScreen: React.FC<WidgetSettingsScreenProps> = ({ onOpenDrawer }) => {
  const { widgetConfig, updateWidgetConfig, preferences, today, isDark, showToast } = useChrono();

  const [previewKind, setPreviewKind] = useState<WidgetKind>('english_month');
  const [draft, setDraft] = useState<WidgetConfig>(widgetConfig);

  const useDarkPreview =
    draft.themeMode === WidgetThemeMode.SYSTEM
      ? isDark
      : draft.themeMode === WidgetThemeMode.DARK;

  const accentMeta =
    ACCENT_PRESETS.find((p) => p.value === preferences.accentPreset) ?? ACCENT_PRESETS[0];
  const accentHex = useDarkPreview
    ? lerpHex(accentMeta.primaryHex, '#FFFFFF', 0.48)
    : accentMeta.primaryHex;
  const onAccentHex = contrastingForeground(accentHex);
  const bgBase = useDarkPreview ? '#111623' : '#FFFFFF';
  const textPrimary = useDarkPreview ? '#FFFFFF' : '#0D111A';
  const textMuted = useDarkPreview ? '#C5CEE3' : '#3E475D';

  const parsedToday = parseIsoDate(today);
  const bangla = useMemo(() => toBangla(today), [today]);
  const hijri = useMemo(
    () => toHijri(today, preferences.hijriOffsetDays),
    [today, preferences.hijriOffsetDays]
  );
  const weekdays = useMemo(() => orderedDaysOfWeek(draft.weekStartDay), [draft.weekStartDay]);
  const sampleWeek = useMemo(
    () => buildMonthGrid(parsedToday.year, parsedToday.month, draft.weekStartDay).slice(7, 14),
    [parsedToday.year, parsedToday.month, draft.weekStartDay]
  );

  const alignClass =
    draft.numberAlignment === WidgetNumberAlignment.START
      ? 'justify-start'
      : draft.numberAlignment === WidgetNumberAlignment.END
        ? 'justify-end'
        : 'justify-center';

  const now = new Date();
  const clockStr = formatTime(`${pad2(now.getHours())}:${pad2(now.getMinutes())}`, preferences.is24HourFormat);

  // TODO(android-parity): OS-level AppWidgetManager.requestPinAppWidget is Android-native only.
  const handlePinWidget = (label: string) => {
    showToast(`"${label}" selected for preview. Home-screen pinning is only supported on Android.`);
  };

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 items-center gap-2 px-4 py-3 sm:px-6">
        <button
          type="button"
          onClick={onOpenDrawer}
          aria-label="Open navigation menu"
          className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
        >
          <Menu className="h-5 w-5" />
        </button>
        <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary-container text-on-primary-container">
          <CalendarDays className="h-5 w-5" />
        </div>
        <div>
          <h1 className="text-[20px] font-bold leading-tight text-on-surface">Widget Studio</h1>
          <p className="text-[11.5px] text-on-surface-variant">
            Customize appearance & preview all 10 Chrono widgets
          </p>
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto flex max-w-2xl flex-col gap-4">
          {/* Live Preview Backdrop */}
          <div
            className="rounded-[26px] p-4"
            style={{
              backgroundImage: `linear-gradient(135deg, ${rgba(accentMeta.primaryHex, 0.3)}, rgba(0,137,123,0.25))`,
            }}
          >
            <div
              className="mx-auto max-w-md rounded-[22px] p-4 transition-all"
              style={{
                backgroundColor: rgba(bgBase, draft.opacity),
                color: textPrimary,
                border: draft.glassBorder
                  ? `1.5px solid ${useDarkPreview ? 'rgba(255,255,255,0.26)' : 'rgba(255,255,255,0.9)'}`
                  : '1.5px solid transparent',
              }}
            >
              {previewKind === 'today_2x2' ? (
                <div className="flex flex-col items-center py-3 text-center">
                  <span className="text-[12px] font-bold uppercase tracking-wider" style={{ color: accentHex }}>
                    {WEEKDAY_NAMES_FULL[dayOfWeekIso(today) - 1]}
                  </span>
                  <span className="my-1 text-[52px] font-bold leading-none tabular-nums">
                    {parsedToday.day}
                  </span>
                  <span className="text-[13px] font-semibold" style={{ color: textMuted }}>
                    {MONTH_NAMES_FULL[parsedToday.month - 1]} {parsedToday.year}
                  </span>
                </div>
              ) : previewKind === 'triple_today' ? (
                <div className="space-y-1.5 py-1">
                  <p className="text-[11px] font-bold uppercase tracking-wider" style={{ color: accentHex }}>
                    {WEEKDAY_NAMES_FULL[dayOfWeekIso(today) - 1]}
                  </p>
                  <p className="text-[20px] font-bold">
                    {parsedToday.day} {MONTH_NAMES_FULL[parsedToday.month - 1]} {parsedToday.year}
                  </p>
                  <p className="text-[13px] font-semibold" style={{ color: textMuted }}>
                    {toBanglaDigits(bangla.day)} {bangla.scriptMonthName} {toBanglaDigits(bangla.year)}
                  </p>
                  <p className="text-[13px] font-semibold" style={{ color: textMuted }}>
                    {hijri.day} {hijri.scriptMonthName} {hijri.year}
                  </p>
                </div>
              ) : previewKind === 'cute_clock' ? (
                <div className="flex flex-col items-center py-3 text-center">
                  <span className="text-[38px] font-bold leading-none tabular-nums">{clockStr}</span>
                  <span className="mt-1.5 text-[12px] font-semibold" style={{ color: accentHex }}>
                    {MONTH_NAMES_FULL[parsedToday.month - 1]} {parsedToday.day} •{' '}
                    {WEEKDAY_NAMES_FULL[dayOfWeekIso(today) - 1]}
                  </span>
                </div>
              ) : previewKind === 'event_countdown' ? (
                <div className="flex items-center justify-between gap-3 py-2">
                  <div>
                    <p className="text-[11px] font-bold uppercase tracking-wider" style={{ color: accentHex }}>
                      Countdown
                    </p>
                    <p className="mt-0.5 text-[16px] font-bold">Next Upcoming Event</p>
                    <p className="text-[11.5px]" style={{ color: textMuted }}>
                      Synced from local schedule
                    </p>
                  </div>
                  <span
                    className="rounded-2xl px-3 py-2 text-[14px] font-bold tabular-nums"
                    style={{ backgroundColor: accentHex, color: onAccentHex }}
                  >
                    In 2d
                  </span>
                </div>
              ) : previewKind === 'schedule_agenda' ? (
                <div className="space-y-2 py-1">
                  <div className="flex items-center justify-between">
                    <span className="text-[14px] font-bold">Today&apos;s Agenda</span>
                    <span className="text-[11px] font-semibold" style={{ color: accentHex }}>
                      {MONTH_NAMES_FULL[parsedToday.month - 1]} {parsedToday.day}
                    </span>
                  </div>
                  <div className="rounded-xl px-2.5 py-1.5 text-[12px]" style={{ backgroundColor: rgba(accentHex, 0.14) }}>
                    <strong>09:30</strong> • Morning Planning
                  </div>
                  <div className="rounded-xl px-2.5 py-1.5 text-[12px]" style={{ backgroundColor: rgba(textMuted, 0.14) }}>
                    ○ Review weekly notes
                  </div>
                </div>
              ) : (
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="text-[15px] font-bold">
                        {previewKind === 'bangla_month'
                          ? `${bangla.scriptMonthName} ${toBanglaDigits(bangla.year)}`
                          : previewKind === 'hijri_month'
                            ? `${hijri.scriptMonthName} ${hijri.year}`
                            : MONTH_NAMES_FULL[parsedToday.month - 1]}
                      </p>
                      {draft.showSecondaryDate && (
                        <p className="text-[10.5px] font-medium" style={{ color: accentHex }}>
                          {toBanglaDigits(bangla.day)} {bangla.scriptMonthName} • {hijri.day}{' '}
                          {hijri.scriptMonthName}
                        </p>
                      )}
                    </div>
                    <div className="flex gap-1.5">
                      <span
                        className="flex h-7 w-7 items-center justify-center rounded-full"
                        style={{ backgroundColor: rgba(textPrimary, 0.08) }}
                      >
                        <ChevronLeft className="h-4 w-4" />
                      </span>
                      <span
                        className="flex h-7 w-7 items-center justify-center rounded-full"
                        style={{ backgroundColor: rgba(textPrimary, 0.08) }}
                      >
                        <ChevronRight className="h-4 w-4" />
                      </span>
                    </div>
                  </div>
                  <div className="grid grid-cols-7 text-center text-[10px] font-semibold" style={{ color: textMuted }}>
                    {weekdays.map((d, i) => (
                      <span key={i}>{WEEKDAY_NAMES_NARROW[d - 1]}</span>
                    ))}
                  </div>
                  <div className="grid grid-cols-7 items-center">
                    {sampleWeek.map((iso) => {
                      const d = parseIsoDate(iso).day;
                      const isT = iso === today;
                      return (
                        <div key={iso} className={`flex px-0.5 ${alignClass}`}>
                          <span
                            className="flex h-6 w-6 items-center justify-center rounded-full text-[11.5px] font-semibold tabular-nums"
                            style={{
                              backgroundColor: isT ? accentHex : 'transparent',
                              color: isT ? onAccentHex : textPrimary,
                            }}
                          >
                            {previewKind === 'bangla_month' ? toBanglaDigits(d) : d}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                  {previewKind === 'large_month' && (
                    <div className="mt-1 border-t pt-1.5 text-[11px]" style={{ borderColor: rgba(textMuted, 0.25), color: textMuted }}>
                      Upcoming events appear inline below the grid
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>

          {/* Controls */}
          <GlassCard className="space-y-4 rounded-[22px] p-4 sm:p-5">
            <div>
              <div className="mb-1.5 flex items-center justify-between">
                <span className="text-[13.5px] font-semibold text-on-surface">
                  Background Opacity
                </span>
                <span className="text-[13px] font-bold text-primary tabular-nums">
                  {Math.round(draft.opacity * 100)}%
                </span>
              </div>
              <input
                type="range"
                min={25}
                max={100}
                value={Math.round(draft.opacity * 100)}
                onChange={(e) => setDraft((p) => ({ ...p, opacity: Number(e.target.value) / 100 }))}
                className="w-full accent-primary"
              />
            </div>

            <div>
              <p className="mb-2 text-[13px] font-semibold text-on-surface">Widget Theme</p>
              <div className="flex flex-wrap gap-2">
                {(
                  [
                    { v: WidgetThemeMode.SYSTEM, l: 'System' },
                    { v: WidgetThemeMode.LIGHT, l: 'Light' },
                    { v: WidgetThemeMode.DARK, l: 'Dark' },
                  ] as const
                ).map((opt) => (
                  <button
                    key={opt.v}
                    type="button"
                    onClick={() => setDraft((p) => ({ ...p, themeMode: opt.v }))}
                    className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold ${
                      draft.themeMode === opt.v
                        ? 'bg-primary text-on-primary'
                        : 'bg-surface-container text-on-surface-variant'
                    }`}
                  >
                    {opt.l}
                  </button>
                ))}
              </div>
            </div>

            <div>
              <p className="mb-2 text-[13px] font-semibold text-on-surface">Week Starts On</p>
              <div className="flex flex-wrap gap-2">
                {WEEK_START_OPTIONS.map((opt) => (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => setDraft((p) => ({ ...p, weekStartDay: opt.value }))}
                    className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold ${
                      draft.weekStartDay === opt.value
                        ? 'bg-primary text-on-primary'
                        : 'bg-surface-container text-on-surface-variant'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>

            <div>
              <p className="mb-2 text-[13px] font-semibold text-on-surface">Number Alignment</p>
              <div className="flex flex-wrap gap-2">
                {(
                  [
                    { v: WidgetNumberAlignment.START, l: 'Left' },
                    { v: WidgetNumberAlignment.CENTER, l: 'Center' },
                    { v: WidgetNumberAlignment.END, l: 'Right' },
                  ] as const
                ).map((opt) => (
                  <button
                    key={opt.v}
                    type="button"
                    onClick={() => setDraft((p) => ({ ...p, numberAlignment: opt.v }))}
                    className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold ${
                      draft.numberAlignment === opt.v
                        ? 'bg-primary text-on-primary'
                        : 'bg-surface-container text-on-surface-variant'
                    }`}
                  >
                    {opt.l}
                  </button>
                ))}
              </div>
            </div>
          </GlassCard>

          <GlassCard className="divide-y divide-outline-variant/50 rounded-[22px] px-4">
            <div className="flex items-center justify-between gap-3 py-3.5">
              <div>
                <p className="text-[14px] font-semibold text-on-surface">Glass border highlight</p>
                <p className="text-[12px] text-on-surface-variant">Subtle luminous rim around widgets</p>
              </div>
              <ToggleSwitch
                checked={draft.glassBorder}
                onChange={(v) => setDraft((p) => ({ ...p, glassBorder: v }))}
              />
            </div>
            <div className="flex items-center justify-between gap-3 py-3.5">
              <div>
                <p className="text-[14px] font-semibold text-on-surface">Bangla & Hijri header</p>
                <p className="text-[12px] text-on-surface-variant">
                  Display today&apos;s cultural date on month widgets
                </p>
              </div>
              <ToggleSwitch
                checked={draft.showSecondaryDate}
                onChange={(v) => setDraft((p) => ({ ...p, showSecondaryDate: v }))}
              />
            </div>
          </GlassCard>

          <button
            type="button"
            onClick={() => updateWidgetConfig(draft)}
            className="flex h-12 w-full items-center justify-center gap-2 rounded-[18px] bg-primary text-[14px] font-semibold text-on-primary hover:opacity-95"
          >
            <Check className="h-4.5 w-4.5" />
            Save & Apply Widget Preferences
          </button>

          {/* 10 Widget Catalog */}
          <GlassCard className="rounded-[22px] p-4 sm:p-5">
            <h2 className="text-[15.5px] font-bold text-on-surface">Widget Gallery</h2>
            <p className="mt-0.5 text-[12px] text-on-surface-variant">
              Select any widget to preview it above. Pinning directly to a device home screen requires Android.
            </p>
            <div className="mt-3 flex flex-wrap gap-2">
              {WIDGET_CATALOG.map((w) => {
                const active = previewKind === w.id;
                return (
                  <button
                    key={w.id}
                    type="button"
                    onClick={() => {
                      setPreviewKind(w.id);
                      handlePinWidget(w.label);
                    }}
                    className={`rounded-xl border px-3 py-1.5 text-[12.5px] font-semibold transition-colors ${
                      active
                        ? 'border-primary bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface/80 text-on-surface hover:bg-surface-container'
                    }`}
                  >
                    + {w.label}
                  </button>
                );
              })}
            </div>
          </GlassCard>
        </div>
      </div>
    </div>
  );
};
