import React, { useEffect, useMemo, useState } from 'react';
import { Clock, Menu, Search, X } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { EmptyScheduleView, EventAgendaCard, TaskAgendaCard } from '../components/ItemCards';
import { addDays, daysBetween, formatDateLongWithWeekday } from '../domain/dateUtils';
import type { CalendarTask, EventOccurrence, IsoDate } from '../domain/models';
import { useChrono } from '../state/ChronoContext';

type SearchTab = 'all' | 'agenda' | 'events' | 'tasks';

interface SearchScreenProps {
  onOpenDrawer: () => void;
}

export const SearchScreen: React.FC<SearchScreenProps> = ({ onOpenDrawer }) => {
  const {
    today,
    preferences,
    isDark,
    getOccurrencesInRange,
    getTasksInRange,
    recentSearches,
    addRecentSearch,
    removeRecentSearch,
    clearRecentSearches,
    openEventDetail,
    openTaskEditor,
    toggleTaskCompletion,
  } = useChrono();

  const [query, setQuery] = useState('');
  const [debounced, setDebounced] = useState('');
  const [tab, setTab] = useState<SearchTab>('all');

  useEffect(() => {
    const id = window.setTimeout(() => setDebounced(query.trim()), 180);
    return () => window.clearTimeout(id);
  }, [query]);

  const allOccurrences = useMemo(
    () => getOccurrencesInRange(addDays(today, -365), addDays(today, 730)),
    [getOccurrencesInRange, today]
  );
  const allTasks = useMemo(
    () => getTasksInRange(addDays(today, -365), addDays(today, 730)),
    [getTasksInRange, today]
  );

  const q = debounced.toLowerCase();

  const matchedEvents = useMemo(() => {
    if (!q) return allOccurrences.filter((o) => o.occurrenceDate >= today).slice(0, 60);
    return allOccurrences.filter(
      (o) =>
        o.title.toLowerCase().includes(q) ||
        o.description.toLowerCase().includes(q) ||
        o.location.toLowerCase().includes(q) ||
        o.categoryName.toLowerCase().includes(q)
    );
  }, [allOccurrences, q, today]);

  const matchedTasks = useMemo(() => {
    if (!q) return allTasks.filter((t) => !t.isCompleted || t.dueDate >= today).slice(0, 60);
    return allTasks.filter(
      (t) => t.title.toLowerCase().includes(q) || t.notes.toLowerCase().includes(q)
    );
  }, [allTasks, q, today]);

  const upcomingCount = useMemo(
    () =>
      matchedEvents.filter((o) => o.occurrenceDate >= today).length +
      matchedTasks.filter((t) => t.dueDate >= today).length,
    [matchedEvents, matchedTasks, today]
  );

  const grouped = useMemo(() => {
    const map = new Map<IsoDate, { occs: EventOccurrence[]; tasks: CalendarTask[] }>();
    const includeEvents = tab !== 'tasks';
    const includeTasks = tab !== 'events';
    const futureOnly = tab === 'agenda';

    if (includeEvents) {
      for (const o of matchedEvents) {
        if (futureOnly && o.occurrenceDate < today) continue;
        const entry = map.get(o.occurrenceDate) ?? { occs: [], tasks: [] };
        entry.occs.push(o);
        map.set(o.occurrenceDate, entry);
      }
    }
    if (includeTasks) {
      for (const t of matchedTasks) {
        if (futureOnly && t.dueDate < today) continue;
        const entry = map.get(t.dueDate) ?? { occs: [], tasks: [] };
        entry.tasks.push(t);
        map.set(t.dueDate, entry);
      }
    }
    return Array.from(map.entries()).sort(([a], [b]) => (a < b ? -1 : 1));
  }, [matchedEvents, matchedTasks, tab, today]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (query.trim()) addRecentSearch(query.trim());
  };

  const tabs: { id: SearchTab; label: string; count: number }[] = [
    { id: 'all', label: 'All', count: matchedEvents.length + matchedTasks.length },
    { id: 'agenda', label: 'Agenda', count: upcomingCount },
    { id: 'events', label: 'Events', count: matchedEvents.length },
    { id: 'tasks', label: 'Tasks', count: matchedTasks.length },
  ];

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 items-center gap-2 px-4 pt-3 pb-2 sm:px-6">
        <button
          type="button"
          onClick={onOpenDrawer}
          aria-label="Open navigation menu"
          className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
        >
          <Menu className="h-5 w-5" />
        </button>
        <form onSubmit={handleSubmit} className="relative flex-1">
          <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-on-surface-variant" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search events, tasks, notes, locations, holidays..."
            className="w-full rounded-2xl border border-outline-variant bg-surface/90 py-2.5 pl-10 pr-10 text-[14px] text-on-surface placeholder:text-on-surface-variant/75 focus:border-primary focus:outline-none"
          />
          {query && (
            <button
              type="button"
              onClick={() => setQuery('')}
              aria-label="Clear search"
              className="absolute right-2.5 top-1/2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </form>
      </header>

      <div className="shrink-0 px-4 pb-2.5 sm:px-6">
        <div className="flex flex-wrap gap-1.5">
          {tabs.map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setTab(t.id)}
              className={`rounded-xl px-3 py-1.5 text-[12.5px] font-semibold transition-colors ${
                tab === t.id
                  ? 'bg-primary text-on-primary'
                  : 'bg-surface-container/80 text-on-surface-variant hover:bg-surface-high'
              }`}
            >
              {t.label} <span className="ml-0.5 opacity-80 tabular-nums">({t.count})</span>
            </button>
          ))}
        </div>
      </div>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto flex max-w-4xl flex-col gap-4">
          {!q && recentSearches.length > 0 && (
            <GlassCard className="rounded-[20px] p-3.5">
              <div className="mb-2 flex items-center justify-between">
                <span className="text-[11.5px] font-bold uppercase tracking-wider text-on-surface-variant">
                  Recent Searches
                </span>
                <button
                  type="button"
                  onClick={clearRecentSearches}
                  className="text-[11.5px] font-semibold text-primary hover:underline"
                >
                  Clear all
                </button>
              </div>
              <div className="flex flex-wrap gap-1.5">
                {recentSearches.map((term) => (
                  <span
                    key={term}
                    className="inline-flex items-center gap-1 rounded-xl bg-surface-container px-2.5 py-1 text-[12px] font-medium text-on-surface"
                  >
                    <button
                      type="button"
                      onClick={() => setQuery(term)}
                      className="inline-flex items-center gap-1 hover:text-primary"
                    >
                      <Clock className="h-3 w-3 text-on-surface-variant" />
                      {term}
                    </button>
                    <button
                      type="button"
                      onClick={() => removeRecentSearch(term)}
                      aria-label={`Remove ${term}`}
                      className="ml-0.5 text-on-surface-variant hover:text-error"
                    >
                      <X className="h-3 w-3" />
                    </button>
                  </span>
                ))}
              </div>
            </GlassCard>
          )}

          {grouped.length === 0 ? (
            <GlassCard className="p-6">
              <EmptyScheduleView
                title={q ? `No matches for "${debounced}"` : 'No upcoming items'}
                subtitle={q ? 'Try a different keyword or filter tab.' : 'Events and tasks you create will show up here.'}
              />
            </GlassCard>
          ) : (
            grouped.map(([iso, group]) => {
              const diff = daysBetween(today, iso);
              const badge =
                diff === 0
                  ? 'Today'
                  : diff === 1
                    ? 'Tomorrow'
                    : diff === -1
                      ? 'Yesterday'
                      : diff > 1
                        ? `In ${diff}d`
                        : `${Math.abs(diff)}d ago`;
              return (
                <div key={iso}>
                  <div className="mb-1.5 flex items-center justify-between px-1">
                    <h2 className={`text-[14px] font-bold ${diff === 0 ? 'text-primary' : 'text-on-surface'}`}>
                      {formatDateLongWithWeekday(iso)}
                    </h2>
                    <span className="rounded-lg bg-surface-container px-2 py-0.5 text-[10.5px] font-semibold text-on-surface-variant">
                      {badge}
                    </span>
                  </div>
                  <div className="space-y-2">
                    {group.occs.map((occ) => (
                      <EventAgendaCard
                        key={`${occ.isHoliday ? 'h' : 'e'}-${occ.eventId}-${occ.startDate}`}
                        occurrence={occ}
                        is24Hour={preferences.is24HourFormat}
                        isDark={isDark}
                        highlightQuery={debounced}
                        onClick={() => {
                          if (debounced) addRecentSearch(debounced);
                          openEventDetail(occ);
                        }}
                      />
                    ))}
                    {group.tasks.map((t) => (
                      <TaskAgendaCard
                        key={`t-${t.id}`}
                        task={t}
                        is24Hour={preferences.is24HourFormat}
                        isDark={isDark}
                        highlightQuery={debounced}
                        onToggle={() => toggleTaskCompletion(t.id)}
                        onClick={() => {
                          if (debounced) addRecentSearch(debounced);
                          openTaskEditor(t.id);
                        }}
                      />
                    ))}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};
