import React, { useEffect, useRef, useState } from 'react';
import {
  Check,
  Clock,
  Filter,
  MapPin,
  Repeat,
  RotateCw,
  Sparkles,
  X,
} from 'lucide-react';
import { formatTime, formatTimeRange } from '../domain/dateUtils';
import {
  TaskPriority,
  type CalendarCategory,
  type CalendarTask,
  type EventOccurrence,
} from '../domain/models';
import { argbToHex, readableOnSurface, rgba } from '../domain/theme';

export const HighlightedText: React.FC<{ text: string; query?: string; className?: string }> = ({
  text,
  query = '',
  className = '',
}) => {
  const trimmed = query.trim();
  if (!trimmed) return <span className={className}>{text}</span>;
  const escaped = trimmed.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const parts = text.split(new RegExp(`(${escaped})`, 'gi'));
  return (
    <span className={className}>
      {parts.map((part, i) =>
        part.toLowerCase() === trimmed.toLowerCase() ? (
          <mark
            key={i}
            className="rounded bg-primary/20 px-0.5 text-on-surface font-semibold"
          >
            {part}
          </mark>
        ) : (
          <React.Fragment key={i}>{part}</React.Fragment>
        )
      )}
    </span>
  );
};

interface EventAgendaCardProps {
  occurrence: EventOccurrence;
  is24Hour: boolean;
  isDark: boolean;
  onClick: () => void;
  highlightQuery?: string;
  compact?: boolean;
}

export const EventAgendaCard: React.FC<EventAgendaCardProps> = ({
  occurrence,
  is24Hour,
  isDark,
  onClick,
  highlightQuery,
  compact = false,
}) => {
  const accentHex = argbToHex(occurrence.categoryColorArgb);
  const labelHex = readableOnSurface(occurrence.categoryColorArgb, isDark);
  const timeLabel = formatTimeRange(occurrence.startTime, occurrence.endTime, occurrence.isAllDay, is24Hour);

  return (
    <button
      type="button"
      onClick={onClick}
      className={`group flex w-full items-stretch gap-3 rounded-[18px] border text-left transition-all duration-150 focus:outline-none focus-visible:ring-2 focus-visible:ring-primary/50 ${
        compact ? 'px-3 py-2' : 'px-3.5 py-2.5'
      } ${
        occurrence.isHoliday
          ? 'border-secondary/25 bg-secondary-container/45 hover:bg-secondary-container/65'
          : 'border-outline-variant/65 bg-surface/85 hover:bg-surface hover:border-outline'
      }`}
    >
      <div
        className="my-0.5 w-1 shrink-0 rounded-full"
        style={{ backgroundColor: accentHex }}
      />
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-1.5">
          {occurrence.isHoliday && (
            <Sparkles className="h-3.5 w-3.5 shrink-0 text-secondary" />
          )}
          <span className="truncate text-[14px] font-semibold text-on-surface">
            <HighlightedText text={occurrence.title} query={highlightQuery} />
          </span>
          {occurrence.isRecurring && (
            <Repeat className="h-3 w-3 shrink-0 text-on-surface-variant" />
          )}
        </div>
        <div className="mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-0.5 text-[12px] text-on-surface-variant">
          <span className="inline-flex items-center gap-1 tabular-nums">
            <Clock className="h-3 w-3 shrink-0" />
            {timeLabel}
          </span>
          {occurrence.location && (
            <span className="inline-flex min-w-0 items-center gap-1 truncate">
              <MapPin className="h-3 w-3 shrink-0" />
              <span className="truncate">
                <HighlightedText text={occurrence.location} query={highlightQuery} />
              </span>
            </span>
          )}
        </div>
      </div>
      <div className="flex shrink-0 flex-col items-end justify-center">
        <span
          className="rounded-lg px-2 py-0.5 text-[11px] font-semibold"
          style={{
            backgroundColor: rgba(accentHex, isDark ? 0.22 : 0.12),
            color: labelHex,
          }}
        >
          {occurrence.categoryName}
        </span>
      </div>
    </button>
  );
};

interface TaskAgendaCardProps {
  task: CalendarTask;
  is24Hour: boolean;
  isDark: boolean;
  onToggle: () => void;
  onClick: () => void;
  onMoveTomorrow?: () => void;
  highlightQuery?: string;
}

export const TaskAgendaCard: React.FC<TaskAgendaCardProps> = ({
  task,
  is24Hour,
  isDark,
  onToggle,
  onClick,
  onMoveTomorrow,
  highlightQuery,
}) => {
  const accentHex = argbToHex(task.categoryColorArgb);
  const priorityStyle =
    task.priority === TaskPriority.HIGH
      ? { label: 'High', bg: isDark ? 'rgba(255,107,107,0.22)' : 'rgba(211,47,47,0.12)', fg: isDark ? '#FF9A9A' : '#B71C1C' }
      : task.priority === TaskPriority.LOW
        ? { label: 'Low', bg: isDark ? 'rgba(77,182,172,0.2)' : 'rgba(0,137,123,0.12)', fg: isDark ? '#80CBC4' : '#00695C' }
        : { label: 'Med', bg: rgba(accentHex, isDark ? 0.2 : 0.12), fg: readableOnSurface(task.categoryColorArgb, isDark) };

  return (
    <div
      className={`flex w-full items-center gap-3 rounded-[18px] border border-outline-variant/65 bg-surface/82 px-3.5 py-2.5 transition-colors hover:bg-surface ${
        task.isCompleted ? 'opacity-65' : ''
      }`}
    >
      <button
        type="button"
        onClick={(e) => {
          e.stopPropagation();
          onToggle();
        }}
        aria-label={task.isCompleted ? 'Mark task incomplete' : 'Mark task complete'}
        className="flex h-5 w-5 shrink-0 items-center justify-center rounded-full border-2 transition-colors"
        style={{
          borderColor: task.isCompleted ? accentHex : rgba(accentHex, 0.7),
          backgroundColor: task.isCompleted ? accentHex : 'transparent',
        }}
      >
        {task.isCompleted && <Check className="h-3 w-3 text-white stroke-[3]" />}
      </button>

      <button
        type="button"
        onClick={onClick}
        className="min-w-0 flex-1 text-left focus:outline-none"
      >
        <div
          className={`truncate text-[14px] font-semibold ${
            task.isCompleted ? 'line-through text-on-surface-variant' : 'text-on-surface'
          }`}
        >
          <HighlightedText text={task.title} query={highlightQuery} />
        </div>
        {(task.dueTime || task.notes) && (
          <div className="mt-0.5 flex items-center gap-2 text-[12px] text-on-surface-variant">
            {task.dueTime && (
              <span className="inline-flex items-center gap-1 tabular-nums">
                <Clock className="h-3 w-3 shrink-0" />
                {formatTime(task.dueTime, is24Hour)}
              </span>
            )}
            {task.notes && (
              <span className="truncate">
                <HighlightedText text={task.notes} query={highlightQuery} />
              </span>
            )}
          </div>
        )}
      </button>

      <div className="flex shrink-0 items-center gap-1.5">
        {onMoveTomorrow && !task.isCompleted && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onMoveTomorrow();
            }}
            title="Move to tomorrow"
            className="inline-flex items-center gap-1 rounded-lg bg-surface-container px-2 py-1 text-[11px] font-semibold text-on-surface-variant hover:bg-primary-container hover:text-on-primary-container"
          >
            <RotateCw className="h-3 w-3" />
            Tomorrow
          </button>
        )}
        <span
          className="rounded-lg px-2 py-0.5 text-[11px] font-semibold"
          style={{ backgroundColor: priorityStyle.bg, color: priorityStyle.fg }}
        >
          {priorityStyle.label}
        </span>
      </div>
    </div>
  );
};

export const EmptyScheduleView: React.FC<{
  title?: string;
  subtitle?: string;
  compact?: boolean;
}> = ({
  title = 'Nothing scheduled',
  subtitle = 'Enjoy the open space, or add an event or task.',
  compact = false,
}) => (
  <div className={`flex flex-col items-center justify-center text-center ${compact ? 'py-6' : 'py-10'}`}>
    <img
      src="/assets/empty-schedule.webp"
      alt=""
      className={`object-contain opacity-90 ${compact ? 'h-24 w-24' : 'h-32 w-32'}`}
    />
    <p className="mt-2 text-[15px] font-semibold text-on-surface">{title}</p>
    <p className="mt-0.5 max-w-xs text-[12.5px] text-on-surface-variant">{subtitle}</p>
  </div>
);

interface ModalSheetProps {
  open: boolean;
  onClose: () => void;
  title?: string;
  subtitle?: string;
  maxWidthClass?: string;
  headerRight?: React.ReactNode;
  children: React.ReactNode;
  footer?: React.ReactNode;
}

export const ModalSheet: React.FC<ModalSheetProps> = ({
  open,
  onClose,
  title,
  subtitle,
  maxWidthClass = 'max-w-lg',
  headerRight,
  children,
  footer,
}) => {
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="no-print fixed inset-0 z-50 flex items-end justify-center bg-black/45 p-0 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        onClick={(e) => e.stopPropagation()}
        className={`flex max-h-[92vh] w-full ${maxWidthClass} flex-col overflow-hidden rounded-t-[28px] border border-outline-variant/70 bg-surface-low text-on-surface shadow-2xl sm:rounded-[28px]`}
      >
        {(title || headerRight) && (
          <div className="flex items-center justify-between gap-3 border-b border-outline-variant/55 px-5 py-4">
            <div className="min-w-0">
              {title && <h2 className="truncate text-[18px] font-bold text-on-surface">{title}</h2>}
              {subtitle && <p className="truncate text-[12px] text-on-surface-variant">{subtitle}</p>}
            </div>
            <div className="flex shrink-0 items-center gap-1">
              {headerRight}
              <button
                type="button"
                onClick={onClose}
                aria-label="Close"
                className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>
        )}
        <div className="flex-1 overflow-y-auto px-5 py-4">{children}</div>
        {footer && (
          <div className="border-t border-outline-variant/55 bg-surface-low/95 px-5 py-3.5">
            {footer}
          </div>
        )}
      </div>
    </div>
  );
};

export const CategoryFilterMenu: React.FC<{
  categories: CalendarCategory[];
  onToggle: (id: number) => void;
}> = ({ categories, onToggle }) => {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [open]);

  const hiddenCount = categories.filter((c) => !c.isVisible).length;

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-label="Filter calendars"
        className={`relative flex h-9 w-9 items-center justify-center rounded-full transition-colors ${
          hiddenCount > 0
            ? 'bg-primary-container text-on-primary-container'
            : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
        }`}
      >
        <Filter className="h-[18px] w-[18px]" />
        {hiddenCount > 0 && (
          <span className="absolute right-1.5 top-1.5 h-2 w-2 rounded-full bg-primary" />
        )}
      </button>
      {open && (
        <div className="absolute right-0 top-11 z-40 w-56 rounded-[18px] border border-outline-variant bg-surface p-2 shadow-xl">
          <p className="px-2.5 py-1 text-[11px] font-bold uppercase tracking-wider text-on-surface-variant">
            Visible Calendars
          </p>
          {categories.map((cat) => {
            const hex = argbToHex(cat.colorArgb);
            return (
              <button
                key={cat.id}
                type="button"
                onClick={() => onToggle(cat.id)}
                className="flex w-full items-center gap-2.5 rounded-xl px-2.5 py-2 text-left text-[13px] font-medium text-on-surface hover:bg-surface-container"
              >
                <span
                  className="flex h-4 w-4 shrink-0 items-center justify-center rounded border-2"
                  style={{
                    borderColor: hex,
                    backgroundColor: cat.isVisible ? hex : 'transparent',
                  }}
                >
                  {cat.isVisible && <Check className="h-2.5 w-2.5 text-white stroke-[3]" />}
                </span>
                <span className="truncate">{cat.name}</span>
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
};

export const ToggleSwitch: React.FC<{
  checked: boolean;
  onChange: (next: boolean) => void;
  ariaLabel?: string;
}> = ({ checked, onChange, ariaLabel }) => (
  <button
    type="button"
    role="switch"
    aria-checked={checked}
    aria-label={ariaLabel}
    onClick={() => onChange(!checked)}
    className={`relative inline-flex h-6 w-11 shrink-0 cursor-pointer items-center rounded-full border-2 border-transparent transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-primary/50 ${
      checked ? 'bg-primary' : 'bg-outline'
    }`}
  >
    <span
      className={`pointer-events-none inline-block h-4.5 w-4.5 transform rounded-full bg-white shadow transition-transform ${
        checked ? 'translate-x-5' : 'translate-x-0.5'
      }`}
    />
  </button>
);
