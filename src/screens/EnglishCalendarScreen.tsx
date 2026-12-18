import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Clock,
  Menu,
  Search,
} from 'lucide-react';
import { ExpandableFab } from '../components/ExpandableFab';
import { CategoryFilterMenu } from '../components/ItemCards';
import { DayView } from '../components/calendar/DayView';
import { MonthView } from '../components/calendar/MonthView';
import { WeekView } from '../components/calendar/WeekView';
import { YearView } from '../components/calendar/YearView';
import { buildMonthGrid, buildWeekDays } from '../domain/calendarMath';
import {
  MONTH_NAMES_FULL,
  addDays,
  isValidIsoDate,
  makeIsoDate,
  parseIsoDate,
  shiftYearMonth,
} from '../domain/dateUtils';
import {
  CALENDAR_VIEW_OPTIONS,
  CalendarViewType,
  type IsoDate,
} from '../domain/models';
import { useChrono } from '../state/ChronoContext';

interface EnglishCalendarScreenProps {
  onOpenDrawer: () => void;
}

export const EnglishCalendarScreen: React.FC<EnglishCalendarScreenProps> = ({ onOpenDrawer }) => {
  const {
    today,
    preferences,
    isDark,
    categories,
    toggleCategoryVisibility,
    getOccurrencesInRange,
    getTasksInRange,
    setDestination,
    openEventDetail,
    openEventEditor,
    openTaskEditor,
    openFreeSlotModal,
    openQuickAddModal,
    toggleTaskCompletion,
    jumpToDateRequest,
    clearJumpRequest,
  } = useChrono();

  const [viewType, setViewType] = useState<CalendarViewType>(CalendarViewType.MONTH);
  const [selectedDate, setSelectedDate] = useState<IsoDate>(today);
  const [visibleYM, setVisibleYM] = useState(() => {
    const p = parseIsoDate(today);
    return { year: p.year, month: p.month };
  });
  const dateInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!jumpToDateRequest) return;
    const p = parseIsoDate(jumpToDateRequest.date);
    setSelectedDate(jumpToDateRequest.date);
    setVisibleYM({ year: p.year, month: p.month });
    setViewType(CalendarViewType.MONTH);
    clearJumpRequest();
  }, [jumpToDateRequest, clearJumpRequest]);

  const { rangeStart, rangeEnd } = useMemo(() => {
    if (viewType === CalendarViewType.MONTH) {
      const grid = buildMonthGrid(visibleYM.year, visibleYM.month, preferences.weekStartDay);
      return { rangeStart: grid[0], rangeEnd: grid[grid.length - 1] };
    }
    if (viewType === CalendarViewType.WEEK) {
      const days = buildWeekDays(selectedDate, preferences.weekStartDay);
      return { rangeStart: days[0], rangeEnd: days[6] };
    }
    if (viewType === CalendarViewType.DAY) {
      return { rangeStart: selectedDate, rangeEnd: selectedDate };
    }
    return {
      rangeStart: makeIsoDate(visibleYM.year, 1, 1),
      rangeEnd: makeIsoDate(visibleYM.year, 12, 31),
    };
  }, [viewType, visibleYM, selectedDate, preferences.weekStartDay]);

  const occurrences = useMemo(
    () => getOccurrencesInRange(rangeStart, rangeEnd),
    [getOccurrencesInRange, rangeStart, rangeEnd]
  );
  const tasks = useMemo(
    () => getTasksInRange(rangeStart, rangeEnd),
    [getTasksInRange, rangeStart, rangeEnd]
  );

  const handleStep = (dir: -1 | 1) => {
    if (viewType === CalendarViewType.MONTH) {
      const next = shiftYearMonth(visibleYM.year, visibleYM.month, dir);
      setVisibleYM(next);
      setSelectedDate(makeIsoDate(next.year, next.month, 1));
    } else if (viewType === CalendarViewType.WEEK) {
      const next = addDays(selectedDate, dir * 7);
      setSelectedDate(next);
      const p = parseIsoDate(next);
      setVisibleYM({ year: p.year, month: p.month });
    } else if (viewType === CalendarViewType.DAY) {
      const next = addDays(selectedDate, dir);
      setSelectedDate(next);
      const p = parseIsoDate(next);
      setVisibleYM({ year: p.year, month: p.month });
    } else {
      setVisibleYM((prev) => ({ year: prev.year + dir, month: prev.month }));
    }
  };

  const handleGoToday = () => {
    const p = parseIsoDate(today);
    setSelectedDate(today);
    setVisibleYM({ year: p.year, month: p.month });
  };

  const handleJumpPicker = (value: string) => {
    if (!isValidIsoDate(value)) return;
    const p = parseIsoDate(value);
    setSelectedDate(value);
    setVisibleYM({ year: p.year, month: p.month });
    if (viewType === CalendarViewType.YEAR) setViewType(CalendarViewType.MONTH);
  };

  const titleLabel =
    viewType === CalendarViewType.YEAR
      ? `Yearly • ${visibleYM.year}`
      : `${MONTH_NAMES_FULL[visibleYM.month - 1]}`;
  const subtitleYear =
    viewType === CalendarViewType.YEAR ? '' : String(visibleYM.year);

  const todayDayNum = parseIsoDate(today).day;

  return (
    <div className="relative flex h-full flex-col overflow-hidden">
      {/* Header */}
      <header className="flex shrink-0 flex-wrap items-center justify-between gap-2 px-4 pt-3 pb-2 sm:px-6">
        <div className="flex min-w-0 items-center gap-1.5">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>

          <div className="relative">
            <button
              type="button"
              onClick={() => {
                if (dateInputRef.current?.showPicker) {
                  dateInputRef.current.showPicker();
                } else {
                  dateInputRef.current?.focus();
                  dateInputRef.current?.click();
                }
              }}
              className="flex items-center gap-1.5 rounded-2xl px-2.5 py-1.5 text-left transition-colors hover:bg-surface-container/80"
            >
              <span className="text-[20px] font-bold leading-none text-on-surface sm:text-[22px]">
                {titleLabel}
              </span>
              {subtitleYear && (
                <span className="text-[15px] font-semibold text-on-surface-variant tabular-nums">
                  {subtitleYear}
                </span>
              )}
              <ChevronDown className="h-4 w-4 text-on-surface-variant" />
            </button>
            <input
              ref={dateInputRef}
              type="date"
              aria-label="Jump to date"
              value={selectedDate}
              onChange={(e) => handleJumpPicker(e.target.value)}
              className="sr-only"
            />
          </div>

          <div className="ml-1 flex items-center">
            <button
              type="button"
              onClick={() => handleStep(-1)}
              aria-label="Previous"
              className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
            >
              <ChevronLeft className="h-4.5 w-4.5" />
            </button>
            <button
              type="button"
              onClick={() => handleStep(1)}
              aria-label="Next"
              className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
            >
              <ChevronRight className="h-4.5 w-4.5" />
            </button>
          </div>
        </div>

        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={handleGoToday}
            title="Jump to today"
            className="flex h-8 min-w-[32px] items-center justify-center rounded-xl border-2 border-primary/70 bg-primary-container/50 px-2 text-[12px] font-bold text-primary tabular-nums hover:bg-primary hover:text-on-primary"
          >
            {todayDayNum}
          </button>
          <button
            type="button"
            onClick={() => openFreeSlotModal(selectedDate)}
            title="Find free time slots"
            aria-label="Find free time"
            className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
          >
            <Clock className="h-[18px] w-[18px]" />
          </button>
          <CategoryFilterMenu categories={categories} onToggle={toggleCategoryVisibility} />
          <button
            type="button"
            onClick={() => setDestination('search')}
            aria-label="Search"
            className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
          >
            <Search className="h-[18px] w-[18px]" />
          </button>
        </div>
      </header>

      {/* 4-tab Segmented Switcher */}
      <div className="shrink-0 px-4 pb-3 sm:px-6">
        <div className="inline-grid w-full max-w-md grid-cols-4 rounded-2xl bg-surface-container/85 p-1">
          {CALENDAR_VIEW_OPTIONS.map((opt) => {
            const active = viewType === opt.value;
            return (
              <button
                key={opt.value}
                type="button"
                onClick={() => setViewType(opt.value)}
                className={`rounded-xl py-1.5 text-[12.5px] font-semibold transition-all ${
                  active
                    ? 'bg-primary text-on-primary shadow-xs'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                {opt.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Active View */}
      <div className="min-h-0 flex-1 overflow-hidden">
        {viewType === CalendarViewType.MONTH && (
          <MonthView
            year={visibleYM.year}
            month={visibleYM.month}
            selectedDate={selectedDate}
            today={today}
            preferences={preferences}
            isDark={isDark}
            occurrences={occurrences}
            tasks={tasks}
            onSelectDate={(iso) => {
              setSelectedDate(iso);
              const p = parseIsoDate(iso);
              if (p.year !== visibleYM.year || p.month !== visibleYM.month) {
                setVisibleYM({ year: p.year, month: p.month });
              }
            }}
            onQuickAdd={openQuickAddModal}
            onOpenEvent={openEventDetail}
            onOpenTask={(id) => openTaskEditor(id)}
            onToggleTask={toggleTaskCompletion}
          />
        )}

        {viewType === CalendarViewType.WEEK && (
          <WeekView
            selectedDate={selectedDate}
            today={today}
            preferences={preferences}
            isDark={isDark}
            occurrences={occurrences}
            onSelectDate={(iso) => {
              setSelectedDate(iso);
              const p = parseIsoDate(iso);
              setVisibleYM({ year: p.year, month: p.month });
            }}
            onOpenEvent={openEventDetail}
            onCreateAt={(date, time) => openEventEditor(null, date, time)}
          />
        )}

        {viewType === CalendarViewType.DAY && (
          <DayView
            selectedDate={selectedDate}
            today={today}
            preferences={preferences}
            isDark={isDark}
            occurrences={occurrences}
            tasks={tasks}
            onOpenEvent={openEventDetail}
            onOpenTask={(id) => openTaskEditor(id)}
            onToggleTask={toggleTaskCompletion}
            onCreateAt={(date, time) => openEventEditor(null, date, time)}
          />
        )}

        {viewType === CalendarViewType.YEAR && (
          <YearView
            year={visibleYM.year}
            today={today}
            weekStartDay={preferences.weekStartDay}
            occurrences={occurrences}
            onSelectMonth={(m) => {
              setVisibleYM({ year: visibleYM.year, month: m });
              setSelectedDate(makeIsoDate(visibleYM.year, m, 1));
              setViewType(CalendarViewType.MONTH);
            }}
          />
        )}
      </div>

      <ExpandableFab
        onNewEvent={() => openEventEditor(null, selectedDate, null)}
        onNewTask={() => openTaskEditor(null, selectedDate)}
      />
    </div>
  );
};
