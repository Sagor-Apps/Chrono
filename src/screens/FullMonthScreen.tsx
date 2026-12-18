import React, { useMemo, useState } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Menu,
  Plus,
  Search,
} from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { EmptyScheduleView, EventAgendaCard, ModalSheet, TaskAgendaCard } from '../components/ItemCards';
import { buildCompactMonthGrid, orderedDaysOfWeek } from '../domain/calendarMath';
import {
  WEEKDAY_NAMES_SHORT,
  formatDateLongWithWeekday,
  formatMonthYear,
  parseIsoDate,
  shiftYearMonth,
} from '../domain/dateUtils';
import type { CalendarTask, EventOccurrence, IsoDate } from '../domain/models';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import { argbToHex, readableOnSurface, rgba } from '../domain/theme';
import { useChrono } from '../state/ChronoContext';

type CulturalOverlay = 'OFF' | 'BANGLA' | 'HIJRI' | 'BOTH';

interface FullMonthScreenProps {
  onOpenDrawer: () => void;
}

export const FullMonthScreen: React.FC<FullMonthScreenProps> = ({ onOpenDrawer }) => {
  const {
    today,
    preferences,
    isDark,
    getOccurrencesInRange,
    getTasksInRange,
    openEventDetail,
    openEventEditor,
    openTaskEditor,
    toggleTaskCompletion,
    setDestination,
  } = useChrono();

  const [ym, setYm] = useState(() => {
    const p = parseIsoDate(today);
    return { year: p.year, month: p.month };
  });
  const [overlay, setOverlay] = useState<CulturalOverlay>('BOTH');
  const [sheetDate, setSheetDate] = useState<IsoDate | null>(null);

  const weekdays = useMemo(() => orderedDaysOfWeek(preferences.weekStartDay), [preferences.weekStartDay]);
  const gridDays = useMemo(
    () => buildCompactMonthGrid(ym.year, ym.month, preferences.weekStartDay),
    [ym, preferences.weekStartDay]
  );

  const occurrences = useMemo(
    () => getOccurrencesInRange(gridDays[0], gridDays[gridDays.length - 1]),
    [getOccurrencesInRange, gridDays]
  );
  const tasks = useMemo(
    () => getTasksInRange(gridDays[0], gridDays[gridDays.length - 1]),
    [getTasksInRange, gridDays]
  );

  const itemsByDate = useMemo(() => {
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
    return map;
  }, [occurrences, tasks]);

  const monthPrefix = `${String(ym.year).padStart(4, '0')}-${String(ym.month).padStart(2, '0')}-`;
  const rowCount = gridDays.length / 7;

  const sheetData = sheetDate ? itemsByDate.get(sheetDate) ?? { occs: [], tasks: [] } : null;
  const sheetSubtitle = useMemo(() => {
    if (!sheetDate) return '';
    const b = toBangla(sheetDate);
    const h = toHijri(sheetDate, preferences.hijriOffsetDays);
    return `${toBanglaDigits(b.day)} ${b.scriptMonthName} ${toBanglaDigits(b.year)} • ${h.day} ${h.monthName} ${h.year}`;
  }, [sheetDate, preferences.hijriOffsetDays]);

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 flex-wrap items-center justify-between gap-2 px-4 pt-3 pb-2 sm:px-6">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <h1 className="text-[20px] font-bold text-on-surface sm:text-[22px]">
            {formatMonthYear(ym.year, ym.month)}
          </h1>
          <div className="ml-1 flex items-center">
            <button
              type="button"
              onClick={() => setYm((p) => shiftYearMonth(p.year, p.month, -1))}
              aria-label="Previous month"
              className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
            >
              <ChevronLeft className="h-4.5 w-4.5" />
            </button>
            <button
              type="button"
              onClick={() => {
                const p = parseIsoDate(today);
                setYm({ year: p.year, month: p.month });
              }}
              className="rounded-xl bg-surface-container px-2.5 py-1 text-[12px] font-semibold text-on-surface hover:bg-primary-container hover:text-on-primary-container"
            >
              Today
            </button>
            <button
              type="button"
              onClick={() => setYm((p) => shiftYearMonth(p.year, p.month, 1))}
              aria-label="Next month"
              className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
            >
              <ChevronRight className="h-4.5 w-4.5" />
            </button>
          </div>
        </div>

        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => openEventEditor(null, today, null)}
            className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3 py-1.5 text-[12.5px] font-semibold text-on-primary hover:opacity-95"
          >
            <Plus className="h-4 w-4" />
            Add
          </button>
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

      {/* Cultural overlay filter chips */}
      <div className="flex shrink-0 flex-wrap items-center gap-1.5 px-4 pb-2.5 sm:px-6">
        {(
          [
            { id: 'OFF', label: 'Off' },
            { id: 'BANGLA', label: 'বাংলা' },
            { id: 'HIJRI', label: 'Hijri' },
            { id: 'BOTH', label: 'Bn + Hijri' },
          ] as { id: CulturalOverlay; label: string }[]
        ).map((chip) => {
          const active = overlay === chip.id;
          return (
            <button
              key={chip.id}
              type="button"
              onClick={() => setOverlay(chip.id)}
              className={`rounded-xl px-3 py-1 text-[12px] font-semibold transition-colors ${
                active
                  ? 'bg-primary-container text-on-primary-container'
                  : 'bg-surface-container/75 text-on-surface-variant hover:bg-surface-high'
              }`}
            >
              {chip.label}
            </button>
          );
        })}
      </div>

      {/* Full-height Matrix */}
      <div className="min-h-0 flex-1 px-4 pb-4 sm:px-6">
        <GlassCard className="flex h-full flex-col overflow-hidden rounded-[22px]">
          <div className="grid shrink-0 grid-cols-7 border-b border-outline-variant/60 bg-surface-container/50 text-center">
            {weekdays.map((dow) => (
              <div
                key={dow}
                className="py-1.5 text-[11px] font-bold uppercase tracking-wide text-on-surface-variant"
              >
                {WEEKDAY_NAMES_SHORT[dow - 1]}
              </div>
            ))}
          </div>

          <div
            className="grid min-h-0 flex-1 grid-cols-7"
            style={{ gridTemplateRows: `repeat(${rowCount}, minmax(0, 1fr))` }}
          >
            {gridDays.map((iso, idx) => {
              const { day } = parseIsoDate(iso);
              const inMonth = iso.startsWith(monthPrefix);
              const isToday = iso === today;
              const entry = itemsByDate.get(iso);
              const allItems: { key: string; label: string; colorArgb: number; done?: boolean }[] = [];
              if (entry) {
                for (const o of entry.occs) {
                  allItems.push({
                    key: `${o.isHoliday ? 'h' : 'e'}-${o.eventId}`,
                    label: o.title,
                    colorArgb: o.categoryColorArgb,
                  });
                }
                for (const t of entry.tasks) {
                  allItems.push({
                    key: `t-${t.id}`,
                    label: `${t.isCompleted ? '✓ ' : '○ '}${t.title}`,
                    colorArgb: t.categoryColorArgb,
                    done: t.isCompleted,
                  });
                }
              }

              const b = overlay === 'BANGLA' || overlay === 'BOTH' ? toBangla(iso) : null;
              const h = overlay === 'HIJRI' || overlay === 'BOTH' ? toHijri(iso, preferences.hijriOffsetDays) : null;
              const subParts: string[] = [];
              if (b) subParts.push(b.day === 1 ? `${toBanglaDigits(b.day)} ${b.scriptMonthName}` : toBanglaDigits(b.day));
              if (h) subParts.push(h.day === 1 ? `${h.day} ${h.monthName.slice(0, 3)}` : String(h.day));

              const visibleMax = 3;
              const overflow = allItems.length - visibleMax;

              return (
                <button
                  key={iso}
                  type="button"
                  onClick={() => setSheetDate(iso)}
                  className={`flex min-h-0 flex-col overflow-hidden border-b border-r border-outline-variant/45 p-1 text-left transition-colors hover:bg-surface-container/60 sm:p-1.5 ${
                    (idx + 1) % 7 === 0 ? 'border-r-0' : ''
                  } ${idx >= gridDays.length - 7 ? 'border-b-0' : ''} ${
                    !inMonth ? 'bg-surface-container/25 opacity-55' : ''
                  }`}
                >
                  <div className="flex w-full items-center justify-between gap-1">
                    <span
                      className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full text-[12px] font-bold tabular-nums ${
                        isToday ? 'bg-primary text-on-primary' : 'text-on-surface'
                      }`}
                    >
                      {day}
                    </span>
                    {subParts.length > 0 && (
                      <span className="truncate text-[9.5px] font-medium text-on-surface-variant">
                        {subParts.join(' · ')}
                      </span>
                    )}
                  </div>

                  <div className="mt-1 flex min-h-0 flex-1 flex-col gap-0.5 overflow-hidden">
                    {allItems.slice(0, visibleMax).map((item) => {
                      const hex = argbToHex(item.colorArgb);
                      return (
                        <div
                          key={item.key}
                          className={`truncate rounded-md px-1.5 py-[1px] text-[10.5px] font-semibold leading-tight ${
                            item.done ? 'line-through opacity-65' : ''
                          }`}
                          style={{
                            backgroundColor: rgba(hex, isDark ? 0.28 : 0.16),
                            color: readableOnSurface(hex, isDark),
                          }}
                        >
                          {item.label}
                        </div>
                      );
                    })}
                    {overflow > 0 && (
                      <span className="px-1 text-[10px] font-bold text-on-surface-variant">
                        +{overflow} more
                      </span>
                    )}
                  </div>
                </button>
              );
            })}
          </div>
        </GlassCard>
      </div>

      {/* Day Detail Modal */}
      <ModalSheet
        open={sheetDate !== null}
        onClose={() => setSheetDate(null)}
        title={sheetDate ? formatDateLongWithWeekday(sheetDate) : ''}
        subtitle={sheetSubtitle}
        footer={
          sheetDate && (
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => {
                  const d = sheetDate;
                  setSheetDate(null);
                  openEventEditor(null, d, null);
                }}
                className="flex-1 rounded-2xl bg-primary py-2.5 text-[13px] font-semibold text-on-primary hover:opacity-95"
              >
                + Add Event
              </button>
              <button
                type="button"
                onClick={() => {
                  const d = sheetDate;
                  setSheetDate(null);
                  openTaskEditor(null, d);
                }}
                className="flex-1 rounded-2xl bg-secondary-container py-2.5 text-[13px] font-semibold text-on-secondary-container hover:opacity-95"
              >
                + Add Task
              </button>
            </div>
          )
        }
      >
        {sheetData && sheetData.occs.length === 0 && sheetData.tasks.length === 0 ? (
          <EmptyScheduleView compact title="Nothing scheduled on this day" />
        ) : (
          <div className="space-y-2">
            {sheetData?.occs.map((occ) => (
              <EventAgendaCard
                key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}`}
                occurrence={occ}
                is24Hour={preferences.is24HourFormat}
                isDark={isDark}
                onClick={() => {
                  setSheetDate(null);
                  openEventDetail(occ);
                }}
              />
            ))}
            {sheetData?.tasks.map((task) => (
              <TaskAgendaCard
                key={`t-${task.id}`}
                task={task}
                is24Hour={preferences.is24HourFormat}
                isDark={isDark}
                onToggle={() => toggleTaskCompletion(task.id)}
                onClick={() => {
                  setSheetDate(null);
                  openTaskEditor(task.id);
                }}
              />
            ))}
          </div>
        )}
      </ModalSheet>
    </div>
  );
};
