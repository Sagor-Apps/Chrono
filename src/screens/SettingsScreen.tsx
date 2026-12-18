import React, { useRef, useState } from 'react';
import {
  Bell,
  CalendarDays,
  Check,
  ChevronRight,
  Download,
  FileText,
  Menu,
  Palette,
  Settings,
  Upload,
} from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { ToggleSwitch } from '../components/ItemCards';
import { parseIsoDate } from '../domain/dateUtils';
import {
  ACCENT_PRESETS,
  SECONDARY_CALENDAR_OPTIONS,
  THEME_MODE_OPTIONS,
  WEEK_START_OPTIONS,
} from '../domain/models';
import { useChrono } from '../state/ChronoContext';

const REMINDER_OPTIONS = [
  { value: -1, label: 'None' },
  { value: 0, label: 'At time' },
  { value: 10, label: '10 min' },
  { value: 30, label: '30 min' },
  { value: 60, label: '1 hour' },
];

interface SettingsScreenProps {
  onOpenDrawer: () => void;
}

export const SettingsScreen: React.FC<SettingsScreenProps> = ({ onOpenDrawer }) => {
  const {
    preferences,
    updatePreferences,
    setDestination,
    exportJsonBackup,
    importJsonBackup,
    exportAllIcs,
    importIcs,
    printMonth,
    today,
    showToast,
  } = useChrono();

  const jsonInputRef = useRef<HTMLInputElement>(null);
  const icsInputRef = useRef<HTMLInputElement>(null);
  const [notifPerm, setNotifPerm] = useState<string>(() =>
    typeof Notification !== 'undefined' ? Notification.permission : 'unsupported'
  );

  const handleEnableNotifications = async () => {
    if (typeof Notification === 'undefined') {
      showToast('Browser notifications are not supported here.');
      return;
    }
    try {
      const result = await Notification.requestPermission();
      setNotifPerm(result);
      showToast(
        result === 'granted'
          ? 'Browser reminders enabled while tab is open'
          : 'Notification permission was not granted'
      );
    } catch {
      showToast('Could not request notification permission');
    }
  };

  const handleReadFile = (file: File | undefined, onText: (text: string) => void) => {
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') onText(reader.result);
    };
    reader.readAsText(file);
  };

  const { year: curYear, month: curMonth } = parseIsoDate(today);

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
          <Settings className="h-5 w-5" />
        </div>
        <h1 className="text-[20px] font-bold text-on-surface">Settings</h1>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-10 sm:px-6">
        <div className="mx-auto flex max-w-2xl flex-col gap-4">
          {/* Appearance */}
          <section>
            <p className="mb-1.5 px-2 text-[11px] font-bold uppercase tracking-wider text-primary">
              Appearance
            </p>
            <GlassCard className="space-y-4 rounded-[22px] p-4 sm:p-5">
              <div>
                <p className="mb-2 text-[13.5px] font-semibold text-on-surface">Theme Mode</p>
                <div className="flex flex-wrap gap-2">
                  {THEME_MODE_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => updatePreferences({ themeMode: opt.value })}
                      className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold transition-colors ${
                        preferences.themeMode === opt.value
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant hover:bg-surface-high'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <p className="mb-2 text-[13.5px] font-semibold text-on-surface">Accent Palette</p>
                <div className="flex flex-wrap gap-2.5">
                  {ACCENT_PRESETS.map((preset) => {
                    const selected = preferences.accentPreset === preset.value;
                    return (
                      <button
                        key={preset.value}
                        type="button"
                        onClick={() => updatePreferences({ accentPreset: preset.value })}
                        className={`flex items-center gap-2 rounded-2xl border px-3 py-2 text-[12.5px] font-semibold transition-all ${
                          selected
                            ? 'border-primary bg-primary-container text-on-primary-container'
                            : 'border-outline-variant bg-surface/80 text-on-surface hover:bg-surface-container'
                        }`}
                      >
                        <span
                          className="flex h-5 w-5 items-center justify-center rounded-full"
                          style={{
                            background: `linear-gradient(135deg, ${preset.primaryHex} 50%, ${preset.secondaryHex} 50%)`,
                          }}
                        >
                          {selected && <Check className="h-3 w-3 text-white stroke-[3]" />}
                        </span>
                        {preset.displayName}
                      </button>
                    );
                  })}
                </div>
              </div>

              <button
                type="button"
                onClick={() => setDestination('widget_settings')}
                className="flex w-full items-center justify-between rounded-2xl bg-surface-container/70 px-3.5 py-3 text-left hover:bg-surface-high"
              >
                <div className="flex items-center gap-3">
                  <CalendarDays className="h-5 w-5 text-primary" />
                  <div>
                    <p className="text-[14px] font-semibold text-on-surface">Widget Studio</p>
                    <p className="text-[12px] text-on-surface-variant">
                      Customize opacity, theme, alignment & preview widgets
                    </p>
                  </div>
                </div>
                <ChevronRight className="h-4.5 w-4.5 text-on-surface-variant" />
              </button>
            </GlassCard>
          </section>

          {/* Calendar & Regional */}
          <section>
            <p className="mb-1.5 px-2 text-[11px] font-bold uppercase tracking-wider text-primary">
              Calendar & Display
            </p>
            <GlassCard className="divide-y divide-outline-variant/50 rounded-[22px] px-4">
              <div className="flex items-center justify-between gap-3 py-3.5">
                <div>
                  <p className="text-[14px] font-semibold text-on-surface">24-hour time format</p>
                  <p className="text-[12px] text-on-surface-variant">Use 14:30 instead of 2:30 PM</p>
                </div>
                <ToggleSwitch
                  checked={preferences.is24HourFormat}
                  onChange={(v) => updatePreferences({ is24HourFormat: v })}
                />
              </div>

              <div className="py-3.5">
                <p className="mb-2 text-[14px] font-semibold text-on-surface">Week starts on</p>
                <div className="flex flex-wrap gap-2">
                  {WEEK_START_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => updatePreferences({ weekStartDay: opt.value })}
                      className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold ${
                        preferences.weekStartDay === opt.value
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="py-3.5">
                <p className="mb-2 text-[14px] font-semibold text-on-surface">Secondary calendar</p>
                <div className="flex flex-wrap gap-2">
                  {SECONDARY_CALENDAR_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => updatePreferences({ secondaryCalendar: opt.value })}
                      className={`rounded-xl px-3.5 py-1.5 text-[12.5px] font-semibold ${
                        preferences.secondaryCalendar === opt.value
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="py-3.5">
                <p className="mb-2 text-[14px] font-semibold text-on-surface">
                  Hijri date adjustment
                </p>
                <div className="flex flex-wrap gap-2">
                  {[-2, -1, 0, 1, 2].map((offset) => (
                    <button
                      key={offset}
                      type="button"
                      onClick={() => updatePreferences({ hijriOffsetDays: offset })}
                      className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold tabular-nums ${
                        preferences.hijriOffsetDays === offset
                          ? 'bg-tertiary text-on-tertiary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {offset > 0 ? `+${offset}d` : `${offset}d`}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex items-center justify-between gap-3 py-3.5">
                <div>
                  <p className="text-[14px] font-semibold text-on-surface">
                    Show offline public holidays
                  </p>
                  <p className="text-[12px] text-on-surface-variant">
                    Bundled global & observance holidays (2025–2028)
                  </p>
                </div>
                <ToggleSwitch
                  checked={preferences.showOfflineHolidays}
                  onChange={(v) => updatePreferences({ showOfflineHolidays: v })}
                />
              </div>

              <button
                type="button"
                onClick={() => setDestination('categories')}
                className="flex w-full items-center justify-between py-3.5 text-left"
              >
                <div className="flex items-center gap-3">
                  <Palette className="h-5 w-5 text-primary" />
                  <div>
                    <p className="text-[14px] font-semibold text-on-surface">Manage calendars</p>
                    <p className="text-[12px] text-on-surface-variant">
                      Create categories, pick colors & toggle visibility
                    </p>
                  </div>
                </div>
                <ChevronRight className="h-4.5 w-4.5 text-on-surface-variant" />
              </button>
            </GlassCard>
          </section>

          {/* Reminders */}
          <section>
            <p className="mb-1.5 px-2 text-[11px] font-bold uppercase tracking-wider text-primary">
              Reminders
            </p>
            <GlassCard className="space-y-4 rounded-[22px] p-4 sm:p-5">
              <div>
                <p className="mb-2 text-[14px] font-semibold text-on-surface">Default reminder</p>
                <div className="flex flex-wrap gap-2">
                  {REMINDER_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => updatePreferences({ defaultReminderMinutes: opt.value })}
                      className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold ${
                        preferences.defaultReminderMinutes === opt.value
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-surface-container/70 px-3.5 py-3">
                <div className="flex min-w-0 flex-1 items-center gap-3">
                  <Bell className="h-5 w-5 shrink-0 text-primary" />
                  <div className="min-w-0">
                    <p className="text-[13.5px] font-semibold text-on-surface">
                      Browser reminder notifications
                    </p>
                    <p className="text-[11.5px] text-on-surface-variant">
                      {/* TODO(android-parity): Custom Android ringtone picker & background exact alarms */}
                      Fires while Chrono is open. Status: {notifPerm}.
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={handleEnableNotifications}
                  className="shrink-0 rounded-xl bg-primary-container px-3 py-1.5 text-[12px] font-semibold text-on-primary-container hover:bg-primary hover:text-on-primary"
                >
                  {notifPerm === 'granted' ? 'Enabled' : 'Enable'}
                </button>
              </div>
            </GlassCard>
          </section>

          {/* Offline Backup & Export */}
          <section>
            <p className="mb-1.5 px-2 text-[11px] font-bold uppercase tracking-wider text-primary">
              Offline Backup & Export
            </p>
            <GlassCard className="grid grid-cols-1 gap-2.5 rounded-[22px] p-4 sm:grid-cols-2">
              <button
                type="button"
                onClick={exportJsonBackup}
                className="flex items-center gap-2.5 rounded-2xl bg-surface-container/80 px-3.5 py-3 text-left text-[13px] font-semibold text-on-surface hover:bg-surface-high"
              >
                <Download className="h-4.5 w-4.5 text-primary" />
                Export JSON Backup
              </button>
              <button
                type="button"
                onClick={() => jsonInputRef.current?.click()}
                className="flex items-center gap-2.5 rounded-2xl bg-surface-container/80 px-3.5 py-3 text-left text-[13px] font-semibold text-on-surface hover:bg-surface-high"
              >
                <Upload className="h-4.5 w-4.5 text-primary" />
                Import JSON Backup
              </button>
              <button
                type="button"
                onClick={exportAllIcs}
                className="flex items-center gap-2.5 rounded-2xl bg-surface-container/80 px-3.5 py-3 text-left text-[13px] font-semibold text-on-surface hover:bg-surface-high"
              >
                <Download className="h-4.5 w-4.5 text-tertiary" />
                Export Calendar (.ics)
              </button>
              <button
                type="button"
                onClick={() => icsInputRef.current?.click()}
                className="flex items-center gap-2.5 rounded-2xl bg-surface-container/80 px-3.5 py-3 text-left text-[13px] font-semibold text-on-surface hover:bg-surface-high"
              >
                <Upload className="h-4.5 w-4.5 text-tertiary" />
                Import Calendar (.ics)
              </button>
              <button
                type="button"
                onClick={() => printMonth(curYear, curMonth)}
                className="flex items-center gap-2.5 rounded-2xl bg-primary-container/80 px-3.5 py-3 text-left text-[13px] font-semibold text-on-primary-container hover:bg-primary-container sm:col-span-2"
              >
                <FileText className="h-4.5 w-4.5" />
                Export This Month as PDF (Print)
              </button>
            </GlassCard>

            <input
              ref={jsonInputRef}
              type="file"
              accept="application/json,.json"
              className="hidden"
              onChange={(e) => {
                handleReadFile(e.target.files?.[0], importJsonBackup);
                e.target.value = '';
              }}
            />
            <input
              ref={icsInputRef}
              type="file"
              accept="text/calendar,.ics"
              className="hidden"
              onChange={(e) => {
                handleReadFile(e.target.files?.[0], importIcs);
                e.target.value = '';
              }}
            />
          </section>
        </div>
      </div>
    </div>
  );
};
