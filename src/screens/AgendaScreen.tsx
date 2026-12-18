import React, { useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Menu,
  Navigation,
  Search,
} from 'lucide-react';
import { ExpandableFab } from '../components/ExpandableFab';
import { GlassCard } from '../components/GlassCard';
import {
  CategoryFilterMenu,
  EmptyScheduleView,
  EventAgendaCard,
  TaskAgendaCard,
} from '../components/ItemCards';
import {
  addDays,
  daysBetween,
  formatDateLongWithWeekday,
  makeIsoDate,
  parseIsoDate,
} from '../domain/dateUtils';
import {
  SecondaryCalendarType,
  type CalendarTask,
  type EventOccurrence,
  type IsoDate,
} from '../domain/models';
import { formatSecondaryFull } from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';

interface AgendaScreenProps {
  onOpenDrawer: () => void;
}

export const AgendaScreen: React.FC<AgendaScreenProps> = ({ onOpenDrawer }) => {
  const {
    today,
    preferences,
    isDark,
    categories,
    toggleCategoryVisibility,
    getOccurrencesInRange,
    getTasksInRange,
    openEventDetail,
    openEventEditor,
    openTaskEditor,
    toggleTaskCompletion,
    rescheduleTaskTomorrow,
    setDestination,
  } = useChrono();

  const currentYear = parseIsoDate(today).year;
  const [year, setYear] = useState(currentYear);
  const sectionRefs = useRef<Map<IsoDate, HTMLDivElement>>(new Map());

  const yearStart = makeIsoDate(year, 1, 1);
  const yearEnd = makeIsoDate(year, 12, 31);

  const occurrences = useMemo(
    () => getOccurrencesInRange(yearStart, yearEnd),
    [getOccurrencesInRange, yearStart, yearEnd]
  );
  const tasks = useMemo(
    () => getTasksInRange(yearStart, yearEnd),
    [getTasksInRange, yearStart, yearEnd]
  );

  const overdueTasks = useMemo(() => {
    if (year !== currentYear) return [];
    const past = getTasksInRange(addDays(today, -365), addDays(today, -1));
    return past.filter((t) => !t.isCompleted);
  }, [year, currentYear, getTasksInRange, today]);

  const groupedDates = useMemo(() => {
    const map = new Map<IsoDate, { occs: EventOccurrence[]; tasks: CalendarTask[] }>();
    for (const o of occurrences) {
      const entry = map.get(o.occurrenceDate) ?? { occs: [], tasks: [] };
      entry.occs.push(o);
      map.set(o.occurrenceDate, entry);
    }
    for (const t of tasks) {
      const entry = map.get(t.dueDate) ?? { occs: [], tasks: [] };
      entry.tasks.push(t);
      map.set(t.dueDate, entry);
    }
    return Array.from(map.entries()).sort(([a], [b]) => (a < b ? -1 : 1));
  }, [occurrences, tasks]);

  const scrollToCurrent = () => {
    if (year !== currentYear) {
      setYear(currentYear);
      return;
    }
    const target = groupedDates.find(([d]) => d >= today)?.[0];
    if (target) {
      sectionRefs.current.get(target)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  };

  return (
    <div className="relative flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 items-center justify-between gap-2 px-4 py-3 sm:px-6">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <h1 className="text-[20px] font-bold text-on-surface sm:text-[22px]">Agenda</h1>
          <div className="ml-2 flex items-center rounded-2xl bg-surface-container/85 px-1 py-0.5">
            <button
              type="button"
              onClick={() => setYear((y) => y - 1)}
              aria-label="Previous year"
              className="flex h-7 w-7 items-center justify-center rounded-xl hover:bg-surface"
            >
              <ChevronLeft className="h-4 w-4" />
            </button>
            <span className="px-2 text-[13.5px] font-bold text-on-surface tabular-nums">{year}</span>
            <button
              type="button"
              onClick={() => setYear((y) => y + 1)}
              aria-label="Next year"
              className="flex h-7 w-7 items-center justify-center rounded-xl hover:bg-surface"
            >
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>
          {year !== currentYear && (
            <button
              type="button"
              onClick={() => setYear(currentYear)}
              className="rounded-xl bg-primary-container px-2.5 py-1 text-[12px] font-semibold text-on-primary-container"
            >
              Today
            </button>
          )}
        </div>

        <div className="flex items-center gap-1">
          <CategoryFilterMenu categories={categories} onToggle={toggleCategoryVisibility} />
          <button
            type="button"
            onClick={() => setDestination('search')}
            aria-label="Search"
            className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
          >
            <Search className="h-[18px] w-[18px]" />
          </button>
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-24 sm:px-6">
        <div className="mx-auto flex max-w-4xl flex-col gap-4">
          {/* Summary Banner */}
          <GlassCard tint="primary" className="flex flex-wrap items-center justify-between gap-3 rounded-[22px] p-4">
            <div>
              <p className="text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                {year} Schedule Overview
              </p>
              <p className="mt-0.5 text-[16px] font-bold text-on-primary-container tabular-nums">
                {occurrences.length} event{occurrences.length === 1 ? '' : 's'} • {tasks.length} task
                {tasks.length === 1 ? '' : 's'} across {groupedDates.length} active days
              </p>
            </div>
            <button
              type="button"
              onClick={scrollToCurrent}
              className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3 py-2 text-[12.5px] font-semibold text-on-primary hover:opacity-95"
            >
              <Navigation className="h-3.5 w-3.5" />
              Current
            </button>
          </GlassCard>

          {/* Overdue Tasks */}
          {overdueTasks.length > 0 && (
            <GlassCard tint="error" className="rounded-[22px] p-4">
              <div className="mb-2.5 flex items-center gap-2 text-on-error-container">
                <AlertCircle className="h-4.5 w-4.5" />
                <h2 className="text-[14.5px] font-bold">
                  Overdue Tasks ({overdueTasks.length})
                </h2>
              </div>
              <div className="space-y-2">
                {overdueTasks.map((t) => (
                  <TaskAgendaCard
                    key={`od-${t.id}`}
                    task={t}
                    is24Hour={preferences.is24HourFormat}
                    isDark={isDark}
                    onToggle={() => toggleTaskCompletion(t.id)}
                    onClick={() => openTaskEditor(t.id)}
                    onMoveTomorrow={() => rescheduleTaskTomorrow(t.id)}
                  />
                ))}
              </div>
            </GlassCard>
          )}

          {/* Grouped Days */}
          {groupedDates.length === 0 ? (
            <GlassCard className="p-6">
              <EmptyScheduleView
                title={`No items in ${year}`}
                subtitle="Use the + button to schedule an event or task."
              />
            </GlassCard>
          ) : (
            groupedDates.map(([iso, group]) => {
              const diff = daysBetween(today, iso);
              const relBadge =
                diff === 0 ? 'Today' : diff === 1 ? 'Tomorrow' : diff === -1 ? 'Yesterday' : null;
              const sec =
                preferences.secondaryCalendar !== SecondaryCalendarType.NONE
                  ? formatSecondaryFull(iso, preferences.secondaryCalendar, preferences.hijriOffsetDays)
                  : '';

              return (
                <div
                  key={iso}
                  ref={(el) => {
                    if (el) sectionRefs.current.set(iso, el);
                    else sectionRefs.current.delete(iso);
                  }}
                  className="scroll-mt-4"
                >
                  <div className="mb-1.5 flex items-baseline justify-between gap-2 px-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <h3
                        className={`text-[14.5px] font-bold ${
                          diff === 0 ? 'text-primary' : 'text-on-surface'
                        }`}
                      >
                        {formatDateLongWithWeekday(iso)}
                      </h3>
                      {relBadge && (
                        <span
                          className={`rounded-lg px-2 py-0.5 text-[10.5px] font-bold ${
                            diff === 0
                              ? 'bg-primary text-on-primary'
                              : 'bg-surface-high text-on-surface-variant'
                          }`}
                        >
                          {relBadge}
                        </span>
                      )}
                    </div>
                    {sec && (
                      <span className="truncate text-[11.5px] font-medium text-on-surface-variant">
                        {sec}
                      </span>
                    )}
                  </div>
                  <div className="space-y-2">
                    {group.occs.map((occ) => (
                      <EventAgendaCard
                        key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}-${occ.startDate}`}
                        occurrence={occ}
                        is24Hour={preferences.is24HourFormat}
                        isDark={isDark}
                        onClick={() => openEventDetail(occ)}
                      />
                    ))}
                    {group.tasks.map((task) => (
                      <TaskAgendaCard
                        key={`t-${task.id}`}
                        task={task}
                        is24Hour={preferences.is24HourFormat}
                        isDark={isDark}
                        onToggle={() => toggleTaskCompletion(task.id)}
                        onClick={() => openTaskEditor(task.id)}
                      />
                    ))}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>

      <ExpandableFab
        onNewEvent={() => openEventEditor(null, today, null)}
        onNewTask={() => openTaskEditor(null, today)}
      />
    </div>
  );
};
