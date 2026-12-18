import React, { useEffect, useState } from 'react';
import { Bell, Plus, X } from 'lucide-react';
import { formatReminderOffset } from '../../domain/calendarMath';
import {
  WEEKDAY_NAMES_NARROW,
  addDays,
  addMinutesToTime,
  dayOfWeekIso,
  fromEpochDay,
  isValidIsoDate,
  toEpochDay,
} from '../../domain/dateUtils';
import {
  RECURRENCE_END_OPTIONS,
  RECURRENCE_FREQUENCY_OPTIONS,
  RecurrenceEndType,
  RecurrenceFrequency,
  type IsoDate,
  type IsoDayOfWeek,
  type IsoTime,
} from '../../domain/models';
import { argbToHex, contrastingForeground } from '../../domain/theme';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet, ToggleSwitch } from '../ItemCards';

const REMINDER_PRESETS = [0, 5, 10, 15, 30, 60, 1440];
const ALL_DOWS: IsoDayOfWeek[] = [1, 2, 3, 4, 5, 6, 7];

export const EventEditorModal: React.FC = () => {
  const {
    eventEditor,
    closeEventEditor,
    getEventById,
    categories,
    preferences,
    today,
    saveEvent,
  } = useChrono();

  const existing = eventEditor?.eventId != null ? getEventById(eventEditor.eventId) : undefined;
  const editableCategories = categories.filter((c) => c.id !== 4);

  const [title, setTitle] = useState('');
  const [titleError, setTitleError] = useState(false);
  const [categoryId, setCategoryId] = useState<number>(1);
  const [isAllDay, setIsAllDay] = useState(false);
  const [startDate, setStartDate] = useState<IsoDate>(today);
  const [startTime, setStartTime] = useState<IsoTime>('09:00');
  const [endDate, setEndDate] = useState<IsoDate>(today);
  const [endTime, setEndTime] = useState<IsoTime>('10:00');
  const [location, setLocation] = useState('');
  const [description, setDescription] = useState('');

  const [frequency, setFrequency] = useState<RecurrenceFrequency>(RecurrenceFrequency.NONE);
  const [interval, setInterval] = useState(1);
  const [daysOfWeek, setDaysOfWeek] = useState<IsoDayOfWeek[]>([]);
  const [endType, setEndType] = useState<RecurrenceEndType>(RecurrenceEndType.NEVER);
  const [count, setCount] = useState(10);
  const [untilDate, setUntilDate] = useState<IsoDate>(() => addDays(today, 30));

  const [reminders, setReminders] = useState<number[]>([]);
  const [customReminder, setCustomReminder] = useState('');

  useEffect(() => {
    if (!eventEditor) return;
    setTitleError(false);
    if (existing) {
      setTitle(existing.title);
      setCategoryId(existing.categoryId === 4 ? 1 : existing.categoryId);
      setIsAllDay(existing.isAllDay);
      setStartDate(existing.startDate);
      setStartTime(existing.startTime);
      setEndDate(existing.endDate);
      setEndTime(existing.endTime);
      setLocation(existing.location);
      setDescription(existing.description);
      const r = existing.recurrenceRule;
      setFrequency(r?.frequency ?? RecurrenceFrequency.NONE);
      setInterval(r?.interval ?? 1);
      setDaysOfWeek(r?.daysOfWeek ?? [dayOfWeekIso(existing.startDate)]);
      setEndType(r?.endType ?? RecurrenceEndType.NEVER);
      setCount(r?.count ?? 10);
      setUntilDate(r?.untilEpochDay != null ? fromEpochDay(r.untilEpochDay) : addDays(existing.startDate, 30));
      setReminders([...existing.reminderMinutes]);
    } else {
      const initDate = eventEditor.initialDate ?? today;
      const initTime = eventEditor.initialTime ?? '09:00';
      const plus = addMinutesToTime(initTime, 60);
      setTitle('');
      setCategoryId(editableCategories[0]?.id ?? 1);
      setIsAllDay(false);
      setStartDate(initDate);
      setStartTime(initTime);
      setEndDate(addDays(initDate, plus.dayOverflow));
      setEndTime(plus.time);
      setLocation('');
      setDescription('');
      setFrequency(RecurrenceFrequency.NONE);
      setInterval(1);
      setDaysOfWeek([dayOfWeekIso(initDate)]);
      setEndType(RecurrenceEndType.NEVER);
      setCount(10);
      setUntilDate(addDays(initDate, 30));
      setReminders(preferences.defaultReminderMinutes >= 0 ? [preferences.defaultReminderMinutes] : []);
    }
    setCustomReminder('');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [eventEditor]);

  if (!eventEditor) return null;

  const toggleDow = (dow: IsoDayOfWeek) => {
    setDaysOfWeek((prev) =>
      prev.includes(dow)
        ? prev.length > 1
          ? prev.filter((d) => d !== dow)
          : prev
        : [...prev, dow].sort((a, b) => a - b)
    );
  };

  const toggleReminder = (mins: number) => {
    setReminders((prev) =>
      prev.includes(mins) ? prev.filter((m) => m !== mins) : [...prev, mins].sort((a, b) => a - b)
    );
  };

  const addCustomReminder = () => {
    const val = parseInt(customReminder, 10);
    if (!Number.isFinite(val) || val < 0) return;
    if (!reminders.includes(val)) {
      setReminders((prev) => [...prev, val].sort((a, b) => a - b));
    }
    setCustomReminder('');
  };

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setTitleError(true);
      return;
    }
    const safeEndDate = endDate < startDate ? startDate : endDate;
    const safeEndTime =
      !isAllDay && safeEndDate === startDate && endTime <= startTime
        ? addMinutesToTime(startTime, 60).time
        : endTime;

    const recurrenceRule =
      frequency === RecurrenceFrequency.NONE
        ? null
        : {
            frequency,
            interval: Math.max(1, interval),
            daysOfWeek:
              frequency === RecurrenceFrequency.WEEKLY || frequency === RecurrenceFrequency.CUSTOM
                ? daysOfWeek.length > 0
                  ? daysOfWeek
                  : [dayOfWeekIso(startDate)]
                : [],
            endType,
            count: endType === RecurrenceEndType.COUNT ? Math.max(1, count) : null,
            untilEpochDay: endType === RecurrenceEndType.UNTIL_DATE ? toEpochDay(untilDate) : null,
            exceptionEpochDays: existing?.recurrenceRule?.exceptionEpochDays ?? [],
          };

    saveEvent(
      {
        title: title.trim(),
        description: description.trim(),
        location: location.trim(),
        startDate,
        startTime: isAllDay ? '00:00' : startTime,
        endDate: safeEndDate,
        endTime: isAllDay ? '23:59' : safeEndTime,
        isAllDay,
        zoneId: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
        categoryId,
        recurrenceRule,
        reminderMinutes: reminders,
      },
      eventEditor.eventId
    );
    closeEventEditor();
  };

  return (
    <ModalSheet
      open
      onClose={closeEventEditor}
      title={existing ? 'Edit Event' : 'New Event'}
      maxWidthClass="max-w-xl"
      footer={
        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={closeEventEditor}
            className="rounded-2xl px-4 py-2.5 text-[13px] font-semibold text-on-surface-variant hover:bg-surface-container"
          >
            Cancel
          </button>
          <button
            type="submit"
            form="chrono-event-form"
            className="rounded-2xl bg-primary px-6 py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
          >
            {existing ? 'Save Changes' : 'Create Event'}
          </button>
        </div>
      }
    >
      <form id="chrono-event-form" onSubmit={handleSave} className="space-y-4">
        <div>
          <input
            type="text"
            autoFocus
            value={title}
            onChange={(e) => {
              setTitle(e.target.value);
              if (titleError) setTitleError(false);
            }}
            placeholder="Event title"
            className={`w-full rounded-2xl border bg-surface px-4 py-3 text-[16px] font-semibold text-on-surface placeholder:text-on-surface-variant/65 focus:outline-none ${
              titleError ? 'border-error' : 'border-outline-variant focus:border-primary'
            }`}
          />
          {titleError && (
            <p className="mt-1 px-1 text-[12px] font-medium text-error">Please enter a title.</p>
          )}
        </div>

        {/* Categories (excluding Holiday id 4) */}
        <div>
          <p className="mb-1.5 text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
            Calendar
          </p>
          <div className="flex flex-wrap gap-1.5">
            {editableCategories.map((cat) => {
              const hex = argbToHex(cat.colorArgb);
              const selected = cat.id === categoryId;
              return (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => setCategoryId(cat.id)}
                  className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-[12.5px] font-semibold transition-colors"
                  style={
                    selected
                      ? { backgroundColor: hex, borderColor: hex, color: contrastingForeground(hex) }
                      : { borderColor: 'var(--c-outline-variant)' }
                  }
                >
                  {!selected && <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: hex }} />}
                  {cat.name}
                </button>
              );
            })}
          </div>
        </div>

        {/* All day & Dates/Times */}
        <div className="space-y-3 rounded-2xl border border-outline-variant/60 bg-surface/75 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[13.5px] font-semibold text-on-surface">All-day event</span>
            <ToggleSwitch checked={isAllDay} onChange={setIsAllDay} ariaLabel="All-day event" />
          </div>

          <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
            <label className="flex flex-col gap-1">
              <span className="text-[11px] font-bold uppercase text-on-surface-variant">Starts</span>
              <div className="flex gap-2">
                <input
                  type="date"
                  value={startDate}
                  onChange={(e) => {
                    if (!isValidIsoDate(e.target.value)) return;
                    setStartDate(e.target.value);
                    if (endDate < e.target.value) setEndDate(e.target.value);
                  }}
                  className="min-w-0 flex-1 rounded-xl border border-outline-variant bg-surface px-2.5 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
                />
                {!isAllDay && (
                  <input
                    type="time"
                    value={startTime}
                    onChange={(e) => setStartTime(e.target.value)}
                    className="w-28 rounded-xl border border-outline-variant bg-surface px-2 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
                  />
                )}
              </div>
            </label>

            <label className="flex flex-col gap-1">
              <span className="text-[11px] font-bold uppercase text-on-surface-variant">Ends</span>
              <div className="flex gap-2">
                <input
                  type="date"
                  value={endDate}
                  min={startDate}
                  onChange={(e) => isValidIsoDate(e.target.value) && setEndDate(e.target.value)}
                  className="min-w-0 flex-1 rounded-xl border border-outline-variant bg-surface px-2.5 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
                />
                {!isAllDay && (
                  <input
                    type="time"
                    value={endTime}
                    onChange={(e) => setEndTime(e.target.value)}
                    className="w-28 rounded-xl border border-outline-variant bg-surface px-2 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
                  />
                )}
              </div>
            </label>
          </div>
        </div>

        {/* Location & Notes */}
        <input
          type="text"
          value={location}
          onChange={(e) => setLocation(e.target.value)}
          placeholder="Add location"
          className="w-full rounded-xl border border-outline-variant bg-surface px-3.5 py-2.5 text-[13.5px] text-on-surface placeholder:text-on-surface-variant/65 focus:border-primary focus:outline-none"
        />
        <textarea
          rows={3}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          placeholder="Add notes or description"
          className="w-full resize-none rounded-xl border border-outline-variant bg-surface px-3.5 py-2.5 text-[13.5px] text-on-surface placeholder:text-on-surface-variant/65 focus:border-primary focus:outline-none"
        />

        {/* Recurrence */}
        <div className="space-y-3 rounded-2xl border border-outline-variant/60 bg-surface/75 p-3.5">
          <p className="text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
            Repeat
          </p>
          <div className="flex flex-wrap gap-1.5">
            {RECURRENCE_FREQUENCY_OPTIONS.map((opt) => (
              <button
                key={opt.value}
                type="button"
                onClick={() => {
                  setFrequency(opt.value);
                  if (daysOfWeek.length === 0) setDaysOfWeek([dayOfWeekIso(startDate)]);
                }}
                className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold ${
                  frequency === opt.value
                    ? 'bg-primary text-on-primary'
                    : 'bg-surface-container text-on-surface-variant'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          {frequency !== RecurrenceFrequency.NONE && (
            <div className="space-y-3 border-t border-outline-variant/50 pt-3">
              <div className="flex items-center justify-between gap-2">
                <span className="text-[13px] font-medium text-on-surface">Repeat every</span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setInterval((n) => Math.max(1, n - 1))}
                    className="flex h-7 w-7 items-center justify-center rounded-lg bg-surface-container font-bold"
                  >
                    −
                  </button>
                  <span className="w-6 text-center text-[13.5px] font-bold tabular-nums">{interval}</span>
                  <button
                    type="button"
                    onClick={() => setInterval((n) => Math.min(99, n + 1))}
                    className="flex h-7 w-7 items-center justify-center rounded-lg bg-surface-container font-bold"
                  >
                    +
                  </button>
                </div>
              </div>

              {(frequency === RecurrenceFrequency.WEEKLY ||
                frequency === RecurrenceFrequency.CUSTOM) && (
                <div className="flex justify-between gap-1">
                  {ALL_DOWS.map((dow) => {
                    const active = daysOfWeek.includes(dow);
                    return (
                      <button
                        key={dow}
                        type="button"
                        onClick={() => toggleDow(dow)}
                        className={`flex h-9 w-9 items-center justify-center rounded-full text-[12px] font-bold transition-colors ${
                          active
                            ? 'bg-primary text-on-primary'
                            : 'bg-surface-container text-on-surface-variant'
                        }`}
                      >
                        {WEEKDAY_NAMES_NARROW[dow - 1]}
                      </button>
                    );
                  })}
                </div>
              )}

              <div className="flex flex-wrap items-center gap-1.5">
                {RECURRENCE_END_OPTIONS.map((opt) => (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => setEndType(opt.value)}
                    className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold ${
                      endType === opt.value
                        ? 'bg-secondary-container text-on-secondary-container'
                        : 'bg-surface-container text-on-surface-variant'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>

              {endType === RecurrenceEndType.COUNT && (
                <label className="flex items-center gap-2 text-[13px]">
                  <span>Occurrences:</span>
                  <input
                    type="number"
                    min={1}
                    max={999}
                    value={count}
                    onChange={(e) => setCount(Math.max(1, parseInt(e.target.value || '1', 10)))}
                    className="w-20 rounded-xl border border-outline-variant bg-surface px-2.5 py-1.5 font-bold tabular-nums"
                  />
                </label>
              )}

              {endType === RecurrenceEndType.UNTIL_DATE && (
                <input
                  type="date"
                  value={untilDate}
                  min={startDate}
                  onChange={(e) => isValidIsoDate(e.target.value) && setUntilDate(e.target.value)}
                  className="rounded-xl border border-outline-variant bg-surface px-2.5 py-1.5 text-[13px]"
                />
              )}
            </div>
          )}
        </div>

        {/* Reminders */}
        <div className="space-y-2.5 rounded-2xl border border-outline-variant/60 bg-surface/75 p-3.5">
          <div className="flex items-center gap-1.5 text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
            <Bell className="h-3.5 w-3.5" />
            Reminders
          </div>
          <div className="flex flex-wrap gap-1.5">
            {REMINDER_PRESETS.map((mins) => {
              const active = reminders.includes(mins);
              return (
                <button
                  key={mins}
                  type="button"
                  onClick={() => toggleReminder(mins)}
                  className={`rounded-xl px-2.5 py-1 text-[11.5px] font-semibold ${
                    active
                      ? 'bg-primary text-on-primary'
                      : 'bg-surface-container text-on-surface-variant'
                  }`}
                >
                  {formatReminderOffset(mins)}
                </button>
              );
            })}
            {reminders
              .filter((m) => !REMINDER_PRESETS.includes(m))
              .map((m) => (
                <span
                  key={m}
                  className="inline-flex items-center gap-1 rounded-xl bg-primary px-2.5 py-1 text-[11.5px] font-semibold text-on-primary"
                >
                  {formatReminderOffset(m)}
                  <button type="button" onClick={() => toggleReminder(m)} aria-label="Remove reminder">
                    <X className="h-3 w-3" />
                  </button>
                </span>
              ))}
          </div>
          <div className="flex gap-2">
            <input
              type="number"
              min={0}
              max={10080}
              value={customReminder}
              onChange={(e) => setCustomReminder(e.target.value)}
              placeholder="Custom minutes before"
              className="flex-1 rounded-xl border border-outline-variant bg-surface px-3 py-1.5 text-[12.5px] text-on-surface focus:border-primary focus:outline-none"
            />
            <button
              type="button"
              onClick={addCustomReminder}
              className="inline-flex items-center gap-1 rounded-xl bg-surface-container px-3 py-1.5 text-[12px] font-semibold text-on-surface hover:bg-surface-high"
            >
              <Plus className="h-3.5 w-3.5" />
              Add
            </button>
          </div>
        </div>
      </form>
    </ModalSheet>
  );
};
