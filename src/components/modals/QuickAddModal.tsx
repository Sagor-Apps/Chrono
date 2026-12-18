import React, { useEffect, useState } from 'react';
import { addDays, addMinutesToTime, formatDateLongWithWeekday } from '../../domain/dateUtils';
import {
  TASK_PRIORITY_OPTIONS,
  TaskPriority,
  type IsoTime,
} from '../../domain/models';
import { argbToHex, contrastingForeground } from '../../domain/theme';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet, ToggleSwitch } from '../ItemCards';

const PRESETS = [
  { label: 'Deep Focus 1h', title: 'Deep Focus', duration: 60, allDay: false, catId: 2 },
  { label: 'Coffee Chat 30m', title: 'Coffee Chat', duration: 30, allDay: false, catId: 1 },
  { label: 'Workout 45m', title: 'Workout', duration: 45, allDay: false, catId: 1 },
  { label: 'Birthday', title: 'Birthday', duration: 60, allDay: true, catId: 3 },
];

const QUICK_TIMES: IsoTime[] = ['09:00', '11:00', '14:00', '16:00', '18:30'];
const QUICK_DURATIONS = [30, 45, 60, 90, 120];

export const QuickAddModal: React.FC = () => {
  const {
    quickAddDate,
    closeQuickAddModal,
    categories,
    preferences,
    saveEvent,
    saveTask,
    openEventEditor,
    openTaskEditor,
  } = useChrono();

  const editableCategories = categories.filter((c) => c.id !== 4);
  const [kind, setKind] = useState<'event' | 'task'>('event');
  const [title, setTitle] = useState('');
  const [isAllDay, setIsAllDay] = useState(false);
  const [startTime, setStartTime] = useState<IsoTime>('09:00');
  const [duration, setDuration] = useState(60);
  const [priority, setPriority] = useState<TaskPriority>(TaskPriority.MEDIUM);
  const [categoryId, setCategoryId] = useState(1);

  useEffect(() => {
    if (!quickAddDate) return;
    setKind('event');
    setTitle('');
    setIsAllDay(false);
    setStartTime('09:00');
    setDuration(60);
    setPriority(TaskPriority.MEDIUM);
    setCategoryId(editableCategories[0]?.id ?? 1);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [quickAddDate]);

  if (!quickAddDate) return null;

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    if (kind === 'event') {
      const plus = addMinutesToTime(startTime, duration);
      saveEvent({
        title: title.trim(),
        description: '',
        location: '',
        startDate: quickAddDate,
        startTime: isAllDay ? '00:00' : startTime,
        endDate: isAllDay ? quickAddDate : addDays(quickAddDate, plus.dayOverflow),
        endTime: isAllDay ? '23:59' : plus.time,
        isAllDay,
        zoneId: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
        categoryId,
        recurrenceRule: null,
        reminderMinutes: preferences.defaultReminderMinutes >= 0 ? [preferences.defaultReminderMinutes] : [],
      });
    } else {
      saveTask({
        title: title.trim(),
        notes: '',
        dueDate: quickAddDate,
        dueTime: null,
        priority,
        isCompleted: false,
        categoryId,
        reminderMinutesBefore: null,
      });
    }
    closeQuickAddModal();
  };

  return (
    <ModalSheet
      open
      onClose={closeQuickAddModal}
      title="Quick Add"
      subtitle={formatDateLongWithWeekday(quickAddDate)}
      footer={
        <div className="flex items-center justify-between gap-2">
          <button
            type="button"
            onClick={() => {
              const d = quickAddDate;
              closeQuickAddModal();
              if (kind === 'event') openEventEditor(null, d, startTime);
              else openTaskEditor(null, d);
            }}
            className="text-[13px] font-semibold text-primary hover:underline"
          >
            More options
          </button>
          <button
            type="submit"
            form="chrono-quick-add"
            className="rounded-2xl bg-primary px-6 py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
          >
            Save
          </button>
        </div>
      }
    >
      <form id="chrono-quick-add" onSubmit={handleSave} className="space-y-4">
        <div className="inline-grid w-full grid-cols-2 rounded-2xl bg-surface-container p-1">
          <button
            type="button"
            onClick={() => setKind('event')}
            className={`rounded-xl py-1.5 text-[13px] font-semibold ${
              kind === 'event' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            Event
          </button>
          <button
            type="button"
            onClick={() => setKind('task')}
            className={`rounded-xl py-1.5 text-[13px] font-semibold ${
              kind === 'task' ? 'bg-primary text-on-primary' : 'text-on-surface-variant'
            }`}
          >
            Task
          </button>
        </div>

        {kind === 'event' && (
          <div className="flex flex-wrap gap-1.5">
            {PRESETS.map((p) => (
              <button
                key={p.label}
                type="button"
                onClick={() => {
                  setTitle(p.title);
                  setDuration(p.duration);
                  setIsAllDay(p.allDay);
                  if (editableCategories.some((c) => c.id === p.catId)) setCategoryId(p.catId);
                }}
                className="rounded-xl bg-secondary-container/70 px-2.5 py-1 text-[11.5px] font-semibold text-on-secondary-container hover:bg-secondary-container"
              >
                {p.label}
              </button>
            ))}
          </div>
        )}

        <input
          type="text"
          autoFocus
          required
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder={kind === 'event' ? 'Event title' : 'Task title'}
          className="w-full rounded-2xl border border-outline-variant bg-surface px-4 py-3 text-[15px] font-semibold text-on-surface focus:border-primary focus:outline-none"
        />

        {kind === 'event' ? (
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-[13px] font-semibold text-on-surface">All day</span>
              <ToggleSwitch checked={isAllDay} onChange={setIsAllDay} />
            </div>
            {!isAllDay && (
              <>
                <div className="flex flex-wrap gap-1.5">
                  {QUICK_TIMES.map((t) => (
                    <button
                      key={t}
                      type="button"
                      onClick={() => setStartTime(t)}
                      className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold tabular-nums ${
                        startTime === t
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {t}
                    </button>
                  ))}
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {QUICK_DURATIONS.map((m) => (
                    <button
                      key={m}
                      type="button"
                      onClick={() => setDuration(m)}
                      className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold tabular-nums ${
                        duration === m
                          ? 'bg-primary-container text-on-primary-container'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      {m >= 60 ? `${m / 60}h` : `${m}m`}
                    </button>
                  ))}
                </div>
              </>
            )}
          </div>
        ) : (
          <div className="flex gap-2">
            {TASK_PRIORITY_OPTIONS.map((opt) => (
              <button
                key={opt.value}
                type="button"
                onClick={() => setPriority(opt.value)}
                className={`flex-1 rounded-xl py-2 text-[12.5px] font-semibold ${
                  priority === opt.value
                    ? 'bg-primary text-on-primary'
                    : 'bg-surface-container text-on-surface-variant'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
        )}

        <div className="flex flex-wrap gap-1.5">
          {editableCategories.map((cat) => {
            const hex = argbToHex(cat.colorArgb);
            const selected = cat.id === categoryId;
            return (
              <button
                key={cat.id}
                type="button"
                onClick={() => setCategoryId(cat.id)}
                className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-[12px] font-semibold"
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
      </form>
    </ModalSheet>
  );
};
