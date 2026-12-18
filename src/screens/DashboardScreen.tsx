import React, { useEffect, useMemo, useState } from 'react';
import {
  CalendarPlus,
  CheckSquare,
  ChevronRight,
  Clock,
  Globe,
  Hourglass,
  LayoutGrid,
  Menu,
  Moon,
  Search,
  Sparkles,
  Sun,
} from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { EmptyScheduleView, EventAgendaCard, TaskAgendaCard } from '../components/ItemCards';
import { getHolidaysInRange } from '../data/holidaysOffline';
import {
  MONTH_NAMES_FULL,
  addDays,
  dayOfYear,
  daysBetween,
  daysInYear,
  formatDateMedium,
  formatDateShort,
  formatTime,
  formatWeekdayFull,
  getIsoWeekInfo,
  pad2,
  parseIsoDate,
} from '../domain/dateUtils';
import {
  calculateMoonPhase,
  getBanglaSeason,
  toBangla,
  toBanglaDigits,
  toHijri,
} from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';

interface DashboardScreenProps {
  onOpenDrawer: () => void;
}

export const DashboardScreen: React.FC<DashboardScreenProps> = ({ onOpenDrawer }) => {
  const {
    today,
    preferences,
    isDark,
    setDestination,
    getOccurrencesInRange,
    getTasksInRange,
    openEventDetail,
    openHolidayDetail,
    openEventEditor,
    openTaskEditor,
    openFreeSlotModal,
    toggleTaskCompletion,
    jumpToCalendarDate,
  } = useChrono();

  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), 15_000);
    return () => window.clearInterval(id);
  }, []);

  const hour = now.getHours();
  const greeting = hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';
  const liveClock = formatTime(`${pad2(hour)}:${pad2(now.getMinutes())}`, preferences.is24HourFormat);

  const dateInfo = useMemo(() => {
    const { year, month, day } = parseIsoDate(today);
    const doy = dayOfYear(today);
    const total = daysInYear(year);
    const pct = Math.round((doy / total) * 100);
    const isoWeek = getIsoWeekInfo(today);
    const bangla = toBangla(today);
    const hijri = toHijri(today, preferences.hijriOffsetDays);
    const moon = calculateMoonPhase(hijri.day);
    return {
      year,
      monthName: MONTH_NAMES_FULL[month - 1],
      day,
      weekday: formatWeekdayFull(today),
      doy,
      total,
      pct,
      week: isoWeek.week,
      bangla,
      hijri,
      moon,
      season: getBanglaSeason(bangla.monthNumber),
    };
  }, [today, preferences.hijriOffsetDays]);

  const todayOccurrences = useMemo(() => getOccurrencesInRange(today, today), [getOccurrencesInRange, today]);
  const todayTasks = useMemo(() => getTasksInRange(today, today), [getTasksInRange, today]);

  const nextUpcoming = useMemo(() => {
    const nowMs = now.getTime();
    const future = getOccurrencesInRange(today, addDays(today, 180));
    return (
      future.find((o) => !o.isHoliday && o.endMillis > nowMs) ?? null
    );
  }, [getOccurrencesInRange, today, now]);

  const countdownLabel = useMemo(() => {
    if (!nextUpcoming) return '';
    const nowMs = now.getTime();
    if (nextUpcoming.isAllDay) {
      const diffDays = daysBetween(today, nextUpcoming.startDate);
      if (diffDays <= 0) return 'Today';
      if (diffDays === 1) return 'Tomorrow';
      return `In ${diffDays}d`;
    }
    if (nowMs >= nextUpcoming.startMillis && nowMs <= nextUpcoming.endMillis) return 'Now';
    const diffMin = Math.max(1, Math.round((nextUpcoming.startMillis - nowMs) / 60_000));
    if (diffMin < 60) return `In ${diffMin}m`;
    const diffHr = Math.floor(diffMin / 60);
    const remMin = diffMin % 60;
    if (diffHr < 24) return remMin > 0 ? `In ${diffHr}h ${remMin}m` : `In ${diffHr}h`;
    const diffDays = Math.floor(diffHr / 24);
    const remHr = diffHr % 24;
    return remHr > 0 ? `In ${diffDays}d ${remHr}h` : `In ${diffDays}d`;
  }, [nextUpcoming, now, today]);

  const upcomingHolidays = useMemo(() => {
    if (!preferences.showOfflineHolidays) return [];
    return getHolidaysInRange(today, addDays(today, 90)).slice(0, 6);
  }, [today, preferences.showOfflineHolidays]);

  const totalTodayItems = todayOccurrences.length + todayTasks.length;
  const completedTasks = todayTasks.filter((t) => t.isCompleted).length;
  const progressRatio = todayTasks.length > 0 ? completedTasks / todayTasks.length : 0;
  const ringCircumference = 2 * Math.PI * 22;
  const ringOffset = ringCircumference * (1 - progressRatio);

  return (
    <div className="flex h-full flex-col overflow-hidden">
      {/* Top Bar */}
      <header className="flex shrink-0 items-center justify-between gap-3 px-4 py-3 sm:px-6">
        <div className="flex min-w-0 items-center gap-2.5">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <div className="min-w-0">
            <h1 className="truncate text-[20px] font-bold leading-tight text-on-surface sm:text-[22px]">
              {greeting}
            </h1>
            <p className="truncate text-[12px] text-on-surface-variant">
              {formatDateMedium(today)} • Week {dateInfo.week}
            </p>
          </div>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <span className="rounded-xl bg-surface-container/85 px-3 py-1.5 text-[13px] font-bold text-on-surface tabular-nums">
            {liveClock}
          </span>
          <button
            type="button"
            onClick={() => setDestination('search')}
            aria-label="Search schedule"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
          >
            <Search className="h-5 w-5" />
          </button>
        </div>
      </header>

      {/* Scrollable Body */}
      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto flex max-w-5xl flex-col gap-4">
          {/* Triple-Calendar Glass Bento Hero */}
          <GlassCard className="overflow-hidden p-4 sm:p-5">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
              {/* English Primary Tile */}
              <button
                type="button"
                onClick={() => jumpToCalendarDate(today)}
                className="flex flex-col justify-between rounded-[20px] bg-primary-container/75 p-4 text-left transition-colors hover:bg-primary-container md:col-span-6"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="inline-block rounded-lg bg-primary/15 px-2 py-0.5 text-[11px] font-bold uppercase tracking-wider text-on-primary-container">
                      {dateInfo.weekday}
                    </span>
                    <div className="mt-2 flex items-baseline gap-2.5">
                      <span className="text-[48px] font-bold leading-none text-on-primary-container tabular-nums">
                        {dateInfo.day}
                      </span>
                      <div>
                        <p className="text-[18px] font-bold leading-tight text-on-primary-container">
                          {dateInfo.monthName}
                        </p>
                        <p className="text-[13px] font-semibold text-on-primary-container/75 tabular-nums">
                          {dateInfo.year} • ISO W{pad2(dateInfo.week)}
                        </p>
                      </div>
                    </div>
                  </div>
                  <ChevronRight className="h-5 w-5 shrink-0 text-on-primary-container/70" />
                </div>

                <div className="mt-4">
                  <div className="mb-1 flex items-center justify-between text-[11px] font-semibold text-on-primary-container/80 tabular-nums">
                    <span>
                      Day {dateInfo.doy} of {dateInfo.total}
                    </span>
                    <span>{dateInfo.pct}%</span>
                  </div>
                  <div className="h-2 w-full overflow-hidden rounded-full bg-primary/18">
                    <div
                      className="h-full rounded-full bg-primary transition-all"
                      style={{ width: `${dateInfo.pct}%` }}
                    />
                  </div>
                </div>
              </button>

              {/* Bangla & Hijri Tiles */}
              <div className="grid grid-cols-2 gap-3 md:col-span-6 md:grid-cols-1">
                <button
                  type="button"
                  onClick={() => setDestination('bangla_calendar')}
                  className="flex flex-col justify-between rounded-[20px] bg-secondary-container/70 p-3.5 text-left transition-colors hover:bg-secondary-container"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-on-secondary-container/80">
                      <Sun className="h-3.5 w-3.5 text-secondary" />
                      বাংলা
                    </span>
                    <ChevronRight className="h-4 w-4 text-on-secondary-container/60" />
                  </div>
                  <div className="mt-2">
                    <p className="text-[17px] font-bold leading-snug text-on-secondary-container sm:text-[19px]">
                      {toBanglaDigits(dateInfo.bangla.day)} {dateInfo.bangla.scriptMonthName}{' '}
                      {toBanglaDigits(dateInfo.bangla.year)}
                    </p>
                    <p className="mt-0.5 truncate text-[11.5px] font-medium text-on-secondary-container/80">
                      {dateInfo.bangla.day} {dateInfo.bangla.monthName} • {dateInfo.season}
                    </p>
                  </div>
                </button>

                <button
                  type="button"
                  onClick={() => setDestination('hijri_calendar')}
                  className="flex flex-col justify-between rounded-[20px] bg-tertiary-container/70 p-3.5 text-left transition-colors hover:bg-tertiary-container"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-on-tertiary-container/80">
                      <Moon className="h-3.5 w-3.5 text-tertiary" />
                      Hijri
                    </span>
                    {dateInfo.moon.isWhiteDay ? (
                      <span className="rounded-md bg-tertiary px-1.5 py-0.5 text-[10px] font-bold text-on-tertiary">
                        White Day
                      </span>
                    ) : (
                      <ChevronRight className="h-4 w-4 text-on-tertiary-container/60" />
                    )}
                  </div>
                  <div className="mt-2">
                    <p className="text-[17px] font-bold leading-snug text-on-tertiary-container sm:text-[19px]">
                      {dateInfo.hijri.day} {dateInfo.hijri.scriptMonthName} {dateInfo.hijri.year}
                    </p>
                    <p className="mt-0.5 truncate text-[11.5px] font-medium text-on-tertiary-container/80">
                      {dateInfo.hijri.day} {dateInfo.hijri.monthName} AH
                    </p>
                  </div>
                </button>
              </div>
            </div>

            {/* Bottom lunar + Full Month bar */}
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-2xl bg-surface-container/75 px-3.5 py-2">
              <div className="flex items-center gap-2 text-[12px] font-medium text-on-surface-variant">
                <Moon className="h-3.5 w-3.5 text-primary" />
                <span>
                  {dateInfo.moon.name} • {dateInfo.moon.illuminationPercent}% illuminated
                </span>
                {dateInfo.moon.isWhiteDay && (
                  <span className="rounded-md bg-primary/15 px-1.5 py-0.5 text-[10.5px] font-bold text-primary">
                    Ayyam al-Bid
                  </span>
                )}
              </div>
              <button
                type="button"
                onClick={() => setDestination('full_month')}
                className="inline-flex items-center gap-1 rounded-xl bg-surface px-2.5 py-1 text-[12px] font-semibold text-primary hover:bg-primary-container"
              >
                <LayoutGrid className="h-3.5 w-3.5" />
                Full Month
              </button>
            </div>
          </GlassCard>

          {/* 4 Quick Actions */}
          <div className="grid grid-cols-4 gap-2.5 sm:gap-3">
            {[
              {
                label: 'Event',
                icon: CalendarPlus,
                tone: 'bg-primary-container/80 text-on-primary-container',
                onClick: () => openEventEditor(null, today, null),
              },
              {
                label: 'Task',
                icon: CheckSquare,
                tone: 'bg-secondary-container/80 text-on-secondary-container',
                onClick: () => openTaskEditor(null, today),
              },
              {
                label: 'Full Month',
                icon: LayoutGrid,
                tone: 'bg-tertiary-container/80 text-on-tertiary-container',
                onClick: () => setDestination('full_month'),
              },
              {
                label: 'Free Time',
                icon: Clock,
                tone: 'bg-surface-high text-on-surface',
                onClick: () => openFreeSlotModal(today),
              },
            ].map((action) => {
              const Icon = action.icon;
              return (
                <GlassCard
                  key={action.label}
                  onClick={action.onClick}
                  className="flex flex-col items-center justify-center gap-1.5 rounded-[20px] px-2 py-3 text-center"
                >
                  <div className={`flex h-9 w-9 items-center justify-center rounded-xl ${action.tone}`}>
                    <Icon className="h-[18px] w-[18px]" />
                  </div>
                  <span className="truncate text-[12px] font-semibold text-on-surface">
                    {action.label}
                  </span>
                </GlassCard>
              );
            })}
          </div>

          {/* 2 Explore Shortcuts */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <GlassCard
              onClick={() => setDestination('world_calendars')}
              className="flex items-center justify-between gap-3 rounded-[20px] px-4 py-3"
            >
              <div className="flex min-w-0 items-center gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-primary-container text-on-primary-container">
                  <Globe className="h-5 w-5" />
                </div>
                <div className="min-w-0">
                  <p className="truncate text-[14px] font-bold text-on-surface">World Calendars</p>
                  <p className="truncate text-[12px] text-on-surface-variant">
                    6-system offline date bridge
                  </p>
                </div>
              </div>
              <ChevronRight className="h-4.5 w-4.5 shrink-0 text-on-surface-variant" />
            </GlassCard>

            <GlassCard
              onClick={() => setDestination('holidays_moon')}
              className="flex items-center justify-between gap-3 rounded-[20px] px-4 py-3"
            >
              <div className="flex min-w-0 items-center gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-secondary-container text-on-secondary-container">
                  <Sparkles className="h-5 w-5" />
                </div>
                <div className="min-w-0">
                  <p className="truncate text-[14px] font-bold text-on-surface">Holidays & Moon</p>
                  <p className="truncate text-[12px] text-on-surface-variant">
                    Lunar phases & offline observances
                  </p>
                </div>
              </div>
              <ChevronRight className="h-4.5 w-4.5 shrink-0 text-on-surface-variant" />
            </GlassCard>
          </div>

          {/* Upcoming Countdown & Today's Highlight */}
          {(nextUpcoming || totalTodayItems > 0) && (
            <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
              {nextUpcoming && (
                <GlassCard
                  tint="primary"
                  onClick={() => openEventDetail(nextUpcoming)}
                  className="flex items-center justify-between gap-3 rounded-[22px] p-4"
                >
                  <div className="min-w-0 flex-1">
                    <span className="inline-flex items-center gap-1 text-[11px] font-bold uppercase tracking-wider text-on-primary-container/80">
                      <Hourglass className="h-3.5 w-3.5" />
                      Up Next
                    </span>
                    <p className="mt-1 truncate text-[16px] font-bold text-on-primary-container">
                      {nextUpcoming.title}
                    </p>
                    <p className="mt-0.5 truncate text-[12px] font-medium text-on-primary-container/80">
                      {formatDateMedium(nextUpcoming.startDate)}
                      {nextUpcoming.isAllDay
                        ? ' • All day'
                        : ` • ${formatTime(nextUpcoming.startTime, preferences.is24HourFormat)}`}
                    </p>
                  </div>
                  <div className="shrink-0 rounded-2xl bg-primary px-3 py-2 text-center text-[13px] font-bold text-on-primary tabular-nums">
                    {countdownLabel}
                  </div>
                </GlassCard>
              )}

              {totalTodayItems > 0 && (
                <GlassCard className="flex items-center justify-between gap-4 rounded-[22px] p-4">
                  <div className="min-w-0">
                    <p className="text-[11px] font-bold uppercase tracking-wider text-primary">
                      Today&apos;s Overview
                    </p>
                    <p className="mt-1 text-[16px] font-bold text-on-surface">
                      {todayOccurrences.length} event{todayOccurrences.length === 1 ? '' : 's'} •{' '}
                      {todayTasks.length} task{todayTasks.length === 1 ? '' : 's'}
                    </p>
                    <p className="mt-0.5 text-[12px] text-on-surface-variant">
                      {todayTasks.length > 0
                        ? `${completedTasks} of ${todayTasks.length} tasks completed`
                        : 'No tasks due today'}
                    </p>
                  </div>
                  <div className="relative flex h-14 w-14 shrink-0 items-center justify-center">
                    <svg className="h-14 w-14 -rotate-90" viewBox="0 0 56 56">
                      <circle
                        cx="28"
                        cy="28"
                        r="22"
                        fill="none"
                        stroke="var(--c-surface-high)"
                        strokeWidth="6"
                      />
                      <circle
                        cx="28"
                        cy="28"
                        r="22"
                        fill="none"
                        stroke="var(--c-primary)"
                        strokeWidth="6"
                        strokeLinecap="round"
                        strokeDasharray={ringCircumference}
                        strokeDashoffset={ringOffset}
                      />
                    </svg>
                    <span className="absolute text-[11px] font-bold text-on-surface tabular-nums">
                      {todayTasks.length > 0 ? `${Math.round(progressRatio * 100)}%` : todayOccurrences.length}
                    </span>
                  </div>
                </GlassCard>
              )}
            </div>
          )}

          {/* Today's Schedule */}
          <GlassCard className="p-4 sm:p-5">
            <div className="mb-3 flex items-center justify-between gap-2">
              <h2 className="text-[16px] font-bold text-on-surface">Today&apos;s Schedule</h2>
              <button
                type="button"
                onClick={() => setDestination('agenda')}
                className="inline-flex items-center gap-1 text-[12.5px] font-semibold text-primary hover:underline"
              >
                Full Agenda
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>

            {totalTodayItems === 0 ? (
              <EmptyScheduleView
                compact
                title="Clear day ahead"
                subtitle="Tap Event or Task above to plan something for today."
              />
            ) : (
              <div className="flex flex-col gap-2">
                {todayOccurrences.map((occ) => (
                  <EventAgendaCard
                    key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}-${occ.startDate}`}
                    occurrence={occ}
                    is24Hour={preferences.is24HourFormat}
                    isDark={isDark}
                    onClick={() => openEventDetail(occ)}
                  />
                ))}
                {todayTasks.map((task) => (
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
            )}
          </GlassCard>

          {/* Upcoming Observances & Holidays */}
          {upcomingHolidays.length > 0 && (
            <section>
              <div className="mb-2 flex items-center justify-between px-1">
                <h2 className="text-[15px] font-bold text-on-surface">
                  Upcoming Observances & Holidays
                </h2>
                <button
                  type="button"
                  onClick={() => setDestination('holidays_moon')}
                  className="text-[12.5px] font-semibold text-primary hover:underline"
                >
                  See all
                </button>
              </div>
              <div className="flex gap-2.5 overflow-x-auto pb-1">
                {upcomingHolidays.map((h) => {
                  const diff = daysBetween(today, h.startDate);
                  const badge = diff === 0 ? 'Today' : diff === 1 ? 'Tomorrow' : `In ${diff}d`;
                  return (
                    <GlassCard
                      key={`${h.eventId}-${h.startDate}`}
                      onClick={() => openHolidayDetail(h)}
                      className="flex w-52 shrink-0 flex-col justify-between rounded-[20px] p-3.5"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-[12px] font-bold text-secondary">
                          {formatDateShort(h.startDate)}
                        </span>
                        <span className="rounded-lg bg-secondary-container px-2 py-0.5 text-[10.5px] font-bold text-on-secondary-container">
                          {badge}
                        </span>
                      </div>
                      <p className="mt-2 line-clamp-2 text-[13.5px] font-bold text-on-surface">
                        {h.title}
                      </p>
                      <p className="mt-0.5 truncate text-[11px] text-on-surface-variant">
                        {h.description}
                      </p>
                    </GlassCard>
                  );
                })}
              </div>
            </section>
          )}
        </div>
      </div>
    </div>
  );
};
