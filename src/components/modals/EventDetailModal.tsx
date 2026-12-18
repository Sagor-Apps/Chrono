import React, { useMemo, useState } from 'react';
import {
  Bell,
  Calendar,
  Clock,
  Copy,
  Download,
  FileText,
  MapPin,
  Pencil,
  Repeat,
  Share2,
  Trash2,
} from 'lucide-react';
import { formatRecurrenceSummary, formatReminderOffset } from '../../domain/calendarMath';
import {
  daysBetween,
  formatDateFull,
  formatDateLongWithWeekday,
  formatTimeRange,
  fromEpochDay,
} from '../../domain/dateUtils';
import { toBangla, toBanglaDigits, toHijri } from '../../domain/secondaryCalendar';
import { argbToHex, contrastingForeground, lerpHex, rgba } from '../../domain/theme';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet } from '../ItemCards';

export const EventDetailModal: React.FC = () => {
  const {
    selectedOccurrence: occ,
    closeEventDetail,
    getEventById,
    preferences,
    today,
    openEventEditor,
    deleteEvent,
    skipRecurringOccurrence,
    duplicateEvent,
    exportSingleEventIcs,
    printEvent,
    showToast,
  } = useChrono();

  const [confirmDelete, setConfirmDelete] = useState(false);

  const rawEvent = occ ? getEventById(occ.eventId) : undefined;

  const statusBadge = useMemo(() => {
    if (!occ) return '';
    const now = Date.now();
    if (occ.isAllDay) {
      const diff = daysBetween(today, occ.startDate);
      if (diff === 0) return 'Today • All day';
      if (diff === 1) return 'Tomorrow • All day';
      if (diff > 1) return `In ${diff} days`;
      return `${Math.abs(diff)}d ago`;
    }
    if (now >= occ.startMillis && now <= occ.endMillis) return 'Happening now';
    if (now > occ.endMillis) return 'Ended';
    const diffMin = Math.max(1, Math.round((occ.startMillis - now) / 60_000));
    if (diffMin < 60) return `In ${diffMin}m`;
    const hr = Math.floor(diffMin / 60);
    const min = diffMin % 60;
    if (hr < 24) return min > 0 ? `In ${hr}h ${min}m` : `In ${hr}h`;
    const d = Math.floor(hr / 24);
    return `In ${d} day${d === 1 ? '' : 's'}`;
  }, [occ, today]);

  if (!occ) return null;

  const baseHex = argbToHex(occ.categoryColorArgb);
  const darkHex = lerpHex(baseHex, '#000000', 0.25);
  const heroFg = contrastingForeground(baseHex);
  const bangla = toBangla(occ.startDate);
  const hijri = toHijri(occ.startDate, preferences.hijriOffsetDays);
  const timeRange = formatTimeRange(occ.startTime, occ.endTime, occ.isAllDay, preferences.is24HourFormat);

  const handleClose = () => {
    setConfirmDelete(false);
    closeEventDetail();
  };

  const handleShare = async () => {
    const text = [
      occ.title,
      `${formatDateLongWithWeekday(occ.startDate)} • ${timeRange}`,
      occ.location ? `Location: ${occ.location}` : '',
      occ.description ? occ.description : '',
    ]
      .filter(Boolean)
      .join('\n');
    try {
      if (navigator.share) {
        await navigator.share({ title: occ.title, text });
        return;
      }
      await navigator.clipboard.writeText(text);
      showToast('Event details copied to clipboard');
    } catch {
      showToast('Could not share event details');
    }
  };

  const recurrenceText =
    rawEvent?.recurrenceRule && rawEvent.recurrenceRule.frequency !== 'NONE'
      ? formatRecurrenceSummary(
          rawEvent.recurrenceRule.frequency,
          rawEvent.recurrenceRule.interval,
          rawEvent.recurrenceRule.daysOfWeek,
          rawEvent.recurrenceRule.endType,
          rawEvent.recurrenceRule.count,
          rawEvent.recurrenceRule.untilEpochDay !== null
            ? formatDateFull(fromEpochDay(rawEvent.recurrenceRule.untilEpochDay))
            : null
        )
      : null;

  return (
    <ModalSheet
      open
      onClose={handleClose}
      title="Event Details"
      footer={
        confirmDelete ? (
          <div className="space-y-2">
            <p className="text-[12.5px] font-semibold text-on-surface">
              {occ.isRecurring ? 'Delete recurring event?' : 'Delete this event permanently?'}
            </p>
            <div className="flex flex-wrap gap-2">
              {occ.isRecurring && (
                <button
                  type="button"
                  onClick={() => {
                    skipRecurringOccurrence(occ.eventId, occ.startDate);
                    setConfirmDelete(false);
                  }}
                  className="flex-1 rounded-xl bg-secondary-container px-3 py-2 text-[12.5px] font-semibold text-on-secondary-container"
                >
                  Skip this occurrence only
                </button>
              )}
              <button
                type="button"
                onClick={() => {
                  deleteEvent(occ.eventId);
                  setConfirmDelete(false);
                }}
                className="flex-1 rounded-xl bg-error px-3 py-2 text-[12.5px] font-semibold text-on-error"
              >
                {occ.isRecurring ? 'Delete entire series' : 'Delete Event'}
              </button>
              <button
                type="button"
                onClick={() => setConfirmDelete(false)}
                className="rounded-xl bg-surface-container px-3 py-2 text-[12.5px] font-semibold text-on-surface"
              >
                Cancel
              </button>
            </div>
          </div>
        ) : (
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setConfirmDelete(true)}
              className="inline-flex items-center justify-center gap-1.5 rounded-2xl bg-error-container/80 px-4 py-2.5 text-[13px] font-semibold text-on-error-container hover:bg-error-container"
            >
              <Trash2 className="h-4 w-4" />
              Delete
            </button>
            <button
              type="button"
              onClick={() => {
                const id = occ.eventId;
                handleClose();
                openEventEditor(id);
              }}
              className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
            >
              <Pencil className="h-4 w-4" />
              Edit Event
            </button>
          </div>
        )
      }
    >
      <div className="space-y-4">
        {/* Hero Card */}
        <div
          className="rounded-[22px] p-5"
          style={{
            backgroundImage: `linear-gradient(135deg, ${baseHex}, ${darkHex})`,
            color: heroFg,
          }}
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span
              className="rounded-lg px-2.5 py-0.5 text-[11px] font-bold"
              style={{ backgroundColor: rgba(heroFg, 0.2) }}
            >
              {occ.categoryName}
            </span>
            <span
              className="rounded-lg px-2.5 py-0.5 text-[11px] font-bold"
              style={{ backgroundColor: rgba(heroFg, 0.22) }}
            >
              {statusBadge}
            </span>
          </div>
          <h3 className="mt-3 text-[22px] font-bold leading-snug">{occ.title}</h3>
          <p className="mt-1 text-[13px] opacity-90">{timeRange}</p>
        </div>

        {/* Action Strip */}
        <div className="grid grid-cols-4 gap-2">
          <button
            type="button"
            onClick={() => duplicateEvent(occ.eventId)}
            className="flex flex-col items-center gap-1 rounded-2xl bg-surface-container/80 py-2.5 text-[11.5px] font-semibold text-on-surface hover:bg-surface-high"
          >
            <Copy className="h-4 w-4 text-primary" />
            Duplicate
          </button>
          <button
            type="button"
            onClick={handleShare}
            className="flex flex-col items-center gap-1 rounded-2xl bg-surface-container/80 py-2.5 text-[11.5px] font-semibold text-on-surface hover:bg-surface-high"
          >
            <Share2 className="h-4 w-4 text-primary" />
            Share
          </button>
          <button
            type="button"
            onClick={() => rawEvent && exportSingleEventIcs(rawEvent)}
            className="flex flex-col items-center gap-1 rounded-2xl bg-surface-container/80 py-2.5 text-[11.5px] font-semibold text-on-surface hover:bg-surface-high"
          >
            <Download className="h-4 w-4 text-primary" />
            .ics
          </button>
          <button
            type="button"
            onClick={() => printEvent(occ)}
            className="flex flex-col items-center gap-1 rounded-2xl bg-surface-container/80 py-2.5 text-[11.5px] font-semibold text-on-surface hover:bg-surface-high"
          >
            <FileText className="h-4 w-4 text-primary" />
            PDF
          </button>
        </div>

        {/* Detail Rows */}
        <div className="space-y-3 rounded-[20px] border border-outline-variant/60 bg-surface/80 p-4 text-[13.5px]">
          <div className="flex items-start gap-3">
            <Calendar className="mt-0.5 h-4.5 w-4.5 shrink-0 text-primary" />
            <div>
              <p className="font-semibold text-on-surface">
                {formatDateLongWithWeekday(occ.startDate)}
                {occ.endDate !== occ.startDate ? ` – ${formatDateFull(occ.endDate)}` : ''}
              </p>
              <p className="text-[12px] text-on-surface-variant">
                {toBanglaDigits(bangla.day)} {bangla.scriptMonthName} {toBanglaDigits(bangla.year)} •{' '}
                {hijri.day} {hijri.monthName} {hijri.year}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <Clock className="h-4.5 w-4.5 shrink-0 text-primary" />
            <span className="font-medium text-on-surface">{timeRange}</span>
          </div>

          {occ.location && (
            <div className="flex items-start gap-3">
              <MapPin className="mt-0.5 h-4.5 w-4.5 shrink-0 text-primary" />
              <span className="text-on-surface">{occ.location}</span>
            </div>
          )}

          {recurrenceText && (
            <div className="flex items-center gap-3">
              <Repeat className="h-4.5 w-4.5 shrink-0 text-primary" />
              <span className="text-on-surface">{recurrenceText}</span>
            </div>
          )}

          {occ.reminderMinutes.length > 0 && (
            <div className="flex items-start gap-3">
              <Bell className="mt-0.5 h-4.5 w-4.5 shrink-0 text-primary" />
              <span className="text-on-surface">
                {occ.reminderMinutes.map(formatReminderOffset).join(', ')}
              </span>
            </div>
          )}

          {occ.description && (
            <div className="border-t border-outline-variant/50 pt-3">
              <p className="mb-1 text-[11px] font-bold uppercase tracking-wider text-on-surface-variant">
                Notes
              </p>
              <p className="whitespace-pre-wrap text-[13px] leading-relaxed text-on-surface">
                {occ.description}
              </p>
            </div>
          )}
        </div>
      </div>
    </ModalSheet>
  );
};
