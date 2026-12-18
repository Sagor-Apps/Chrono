import React from 'react';
import { Calendar, CalendarPlus, Sparkles } from 'lucide-react';
import { formatDateLongWithWeekday } from '../../domain/dateUtils';
import { toBangla, toBanglaDigits, toHijri } from '../../domain/secondaryCalendar';
import { useChrono } from '../../state/ChronoContext';
import { ModalSheet } from '../ItemCards';

export const HolidayDetailModal: React.FC = () => {
  const {
    selectedHoliday,
    closeHolidayDetail,
    preferences,
    openEventEditor,
    jumpToCalendarDate,
  } = useChrono();

  if (!selectedHoliday) return null;

  const bangla = toBangla(selectedHoliday.startDate);
  const hijri = toHijri(selectedHoliday.startDate, preferences.hijriOffsetDays);

  return (
    <ModalSheet
      open
      onClose={closeHolidayDetail}
      title="Observance & Holiday"
      maxWidthClass="max-w-md"
      footer={
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => {
              const d = selectedHoliday.startDate;
              closeHolidayDetail();
              jumpToCalendarDate(d);
            }}
            className="inline-flex items-center justify-center gap-1.5 rounded-2xl bg-surface-container px-4 py-2.5 text-[13px] font-semibold text-on-surface hover:bg-surface-high"
          >
            <Calendar className="h-4 w-4" />
            View Date
          </button>
          <button
            type="button"
            onClick={() => {
              const d = selectedHoliday.startDate;
              closeHolidayDetail();
              openEventEditor(null, d, null);
            }}
            className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
          >
            <CalendarPlus className="h-4 w-4" />
            Add Event on This Date
          </button>
        </div>
      }
    >
      <div className="space-y-3">
        <div className="rounded-[20px] bg-secondary-container/80 p-4 text-on-secondary-container">
          <span className="inline-flex items-center gap-1 text-[11px] font-bold uppercase tracking-wider opacity-85">
            <Sparkles className="h-3.5 w-3.5" />
            Offline Holiday
          </span>
          <h3 className="mt-1.5 text-[20px] font-bold">{selectedHoliday.title}</h3>
          <p className="mt-1 text-[13px] opacity-85">{selectedHoliday.description}</p>
        </div>
        <div className="rounded-2xl border border-outline-variant/60 bg-surface p-3.5 text-[13.5px]">
          <p className="font-bold text-on-surface">
            {formatDateLongWithWeekday(selectedHoliday.startDate)}
          </p>
          <p className="mt-0.5 text-[12px] text-on-surface-variant">
            {toBanglaDigits(bangla.day)} {bangla.scriptMonthName} {toBanglaDigits(bangla.year)} •{' '}
            {hijri.day} {hijri.monthName} {hijri.year}
          </p>
        </div>
      </div>
    </ModalSheet>
  );
};
