import React, { useEffect, useState } from 'react';
import { Trash2 } from 'lucide-react';
import { isValidIsoDate } from '../../domain/dateUtils';
import {
  TASK_PRIORITY_OPTIONS,
  TaskPriority,
  type IsoDate,
  type IsoTime,
} from '../../domain/models';
import { argbToHex, contrastingForeground } from '../../domain/theme';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet, ToggleSwitch } from '../ItemCards';

const TASK_REMINDERS: { value: number | null; label: string }[] = [
  { value: null, label: 'None' },
  { value: 0, label: 'At time' },
  { value: 10, label: '10 min' },
  { value: 30, label: '30 min' },
  { value: 60, label: '1 hour' },
];

export const TaskEditorModal: React.FC = () => {
  const { taskEditor, closeTaskEditor, getTaskById, categories, today, saveTask, deleteTask } =
    useChrono();

  const existing = taskEditor?.taskId != null ? getTaskById(taskEditor.taskId) : undefined;
  const editableCategories = categories.filter((c) => c.id !== 4);

  const [title, setTitle] = useState('');
  const [titleError, setTitleError] = useState(false);
  const [isCompleted, setIsCompleted] = useState(false);
  const [dueDate, setDueDate] = useState<IsoDate>(today);
  const [hasDueTime, setHasDueTime] = useState(false);
  const [dueTime, setDueTime] = useState<IsoTime>('10:00');
  const [priority, setPriority] = useState<TaskPriority>(TaskPriority.MEDIUM);
  const [categoryId, setCategoryId] = useState(1);
  const [reminder, setReminder] = useState<number | null>(null);
  const [notes, setNotes] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);

  useEffect(() => {
    if (!taskEditor) return;
    setTitleError(false);
    setConfirmDelete(false);
    if (existing) {
      setTitle(existing.title);
      setIsCompleted(existing.isCompleted);
      setDueDate(existing.dueDate);
      setHasDueTime(Boolean(existing.dueTime));
      setDueTime(existing.dueTime ?? '10:00');
      setPriority(existing.priority);
      setCategoryId(existing.categoryId === 4 ? 1 : existing.categoryId);
      setReminder(existing.reminderMinutesBefore);
      setNotes(existing.notes);
    } else {
      setTitle('');
      setIsCompleted(false);
      setDueDate(taskEditor.initialDate ?? today);
      setHasDueTime(false);
      setDueTime('10:00');
      setPriority(TaskPriority.MEDIUM);
      setCategoryId(editableCategories[0]?.id ?? 1);
      setReminder(null);
      setNotes('');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [taskEditor]);

  if (!taskEditor) return null;

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setTitleError(true);
      return;
    }
    saveTask(
      {
        title: title.trim(),
        notes: notes.trim(),
        dueDate,
        dueTime: hasDueTime ? dueTime : null,
        priority,
        isCompleted,
        categoryId,
        reminderMinutesBefore: hasDueTime ? reminder : null,
      },
      taskEditor.taskId
    );
    closeTaskEditor();
  };

  return (
    <ModalSheet
      open
      onClose={closeTaskEditor}
      title={existing ? 'Edit Task' : 'New Task'}
      footer={
        <div className="flex items-center justify-between gap-2">
          <div>
            {existing &&
              (confirmDelete ? (
                <button
                  type="button"
                  onClick={() => {
                    deleteTask(existing.id);
                    closeTaskEditor();
                  }}
                  className="rounded-2xl bg-error px-3.5 py-2 text-[12.5px] font-semibold text-on-error"
                >
                  Confirm Delete
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => setConfirmDelete(true)}
                  className="inline-flex items-center gap-1.5 rounded-2xl bg-error-container/80 px-3.5 py-2 text-[12.5px] font-semibold text-on-error-container"
                >
                  <Trash2 className="h-4 w-4" />
                  Delete
                </button>
              ))}
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={closeTaskEditor}
              className="rounded-2xl px-4 py-2 text-[13px] font-semibold text-on-surface-variant hover:bg-surface-container"
            >
              Cancel
            </button>
            <button
              type="submit"
              form="chrono-task-form"
              className="rounded-2xl bg-primary px-5 py-2 text-[13px] font-semibold text-on-primary hover:opacity-95"
            >
              {existing ? 'Save Changes' : 'Add Task'}
            </button>
          </div>
        </div>
      }
    >
      <form id="chrono-task-form" onSubmit={handleSave} className="space-y-4">
        <div>
          <input
            type="text"
            autoFocus
            value={title}
            onChange={(e) => {
              setTitle(e.target.value);
              if (titleError) setTitleError(false);
            }}
            placeholder="What needs to get done?"
            className={`w-full rounded-2xl border bg-surface px-4 py-3 text-[15px] font-semibold text-on-surface placeholder:text-on-surface-variant/65 focus:outline-none ${
              titleError ? 'border-error' : 'border-outline-variant focus:border-primary'
            }`}
          />
          {titleError && <p className="mt-1 px-1 text-[12px] text-error">Please enter a task title.</p>}
        </div>

        {existing && (
          <div className="flex items-center justify-between rounded-2xl border border-outline-variant/60 bg-surface/75 px-3.5 py-2.5">
            <span className="text-[13.5px] font-semibold text-on-surface">Mark as completed</span>
            <ToggleSwitch checked={isCompleted} onChange={setIsCompleted} />
          </div>
        )}

        <div className="space-y-3 rounded-2xl border border-outline-variant/60 bg-surface/75 p-3.5">
          <label className="flex flex-col gap-1">
            <span className="text-[11px] font-bold uppercase text-on-surface-variant">Due Date</span>
            <input
              type="date"
              value={dueDate}
              onChange={(e) => isValidIsoDate(e.target.value) && setDueDate(e.target.value)}
              className="rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
            />
          </label>
          <div className="flex items-center justify-between">
            <span className="text-[13px] font-semibold text-on-surface">Set specific due time</span>
            <ToggleSwitch checked={hasDueTime} onChange={setHasDueTime} />
          </div>
          {hasDueTime && (
            <input
              type="time"
              value={dueTime}
              onChange={(e) => setDueTime(e.target.value)}
              className="w-full rounded-xl border border-outline-variant bg-surface px-3 py-2 text-[13px] font-medium text-on-surface focus:border-primary focus:outline-none"
            />
          )}
        </div>

        <div>
          <p className="mb-1.5 text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
            Priority
          </p>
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
        </div>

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
        </div>

        {hasDueTime && (
          <div>
            <p className="mb-1.5 text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
              Reminder
            </p>
            <div className="flex flex-wrap gap-1.5">
              {TASK_REMINDERS.map((opt) => (
                <button
                  key={String(opt.value)}
                  type="button"
                  onClick={() => setReminder(opt.value)}
                  className={`rounded-xl px-2.5 py-1 text-[12px] font-semibold ${
                    reminder === opt.value
                      ? 'bg-primary text-on-primary'
                      : 'bg-surface-container text-on-surface-variant'
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>
        )}

        <textarea
          rows={3}
          value={notes}
          onChange={(e) => setNotes(e.target.value)}
          placeholder="Notes"
          className="w-full resize-none rounded-xl border border-outline-variant bg-surface px-3.5 py-2.5 text-[13.5px] text-on-surface placeholder:text-on-surface-variant/65 focus:border-primary focus:outline-none"
        />
      </form>
    </ModalSheet>
  );
};
