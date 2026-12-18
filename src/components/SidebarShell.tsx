import React, { useMemo } from 'react';
import {
  Calculator,
  Calendar,
  CalendarDays,
  FileText,
  Globe,
  Home,
  LayoutGrid,
  Moon,
  Palette,
  Search,
  Settings,
  Sparkles,
  Sun,
  X,
} from 'lucide-react';
import { formatDateMedium } from '../domain/dateUtils';
import { APP_VERSION, type AppDestination } from '../domain/models';
import { toBangla, toBanglaDigits, toHijri } from '../domain/secondaryCalendar';
import { useChrono } from '../state/ChronoContext';

interface NavItem {
  dest: AppDestination;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
  badge?: string;
}

const CALENDAR_ITEMS: NavItem[] = [
  { dest: 'english_calendar', label: 'English Calendar', icon: Calendar },
  { dest: 'full_month', label: 'Full Month Grid', icon: LayoutGrid },
  { dest: 'agenda', label: 'Agenda', icon: FileText },
  { dest: 'bangla_calendar', label: 'বাংলা Calendar', icon: Sun },
  { dest: 'hijri_calendar', label: 'Arabic (Hijri)', icon: Moon },
  { dest: 'world_calendars', label: 'World Calendars', icon: Globe, badge: '6 Systems' },
];

const TOOL_ITEMS: NavItem[] = [
  { dest: 'holidays_moon', label: 'Holidays & Moon', icon: Sparkles },
  { dest: 'date_calculator', label: 'Date Calculator', icon: Calculator },
  { dest: 'search', label: 'Search Schedule', icon: Search },
  { dest: 'widget_settings', label: 'Home Widgets', icon: CalendarDays },
  { dest: 'categories', label: 'Categories', icon: Palette },
];

interface SidebarShellProps {
  mobileOpen: boolean;
  onCloseMobile: () => void;
  children: React.ReactNode;
}

export const SidebarShell: React.FC<SidebarShellProps> = ({
  mobileOpen,
  onCloseMobile,
  children,
}) => {
  const { destination, setDestination, today, preferences } = useChrono();

  const tripleLine = useMemo(() => {
    const en = formatDateMedium(today);
    const bn = toBangla(today);
    const hi = toHijri(today, preferences.hijriOffsetDays);
    return `${en} • ${toBanglaDigits(bn.day)} ${bn.scriptMonthName} • ${hi.day} ${hi.scriptMonthName}`;
  }, [today, preferences.hijriOffsetDays]);

  const navigate = (dest: AppDestination) => {
    setDestination(dest);
    onCloseMobile();
  };

  const renderEntry = (item: NavItem) => {
    const Icon = item.icon;
    const selected = destination === item.dest;
    return (
      <button
        key={item.dest}
        type="button"
        onClick={() => navigate(item.dest)}
        className={`flex h-11 w-full items-center gap-3 rounded-2xl px-3.5 text-left text-[13.5px] transition-colors ${
          selected
            ? 'bg-primary-container font-bold text-on-primary-container'
            : 'font-medium text-on-surface hover:bg-surface-container/80'
        }`}
      >
        <Icon
          className={`h-[18px] w-[18px] shrink-0 ${
            selected ? 'text-on-primary-container' : 'text-on-surface-variant'
          }`}
        />
        <span className="min-w-0 flex-1 truncate">{item.label}</span>
        {item.badge && (
          <span
            className={`shrink-0 rounded-lg px-2 py-0.5 text-[10.5px] font-bold ${
              selected
                ? 'bg-primary text-on-primary'
                : 'bg-secondary-container text-on-secondary-container'
            }`}
          >
            {item.badge}
          </span>
        )}
      </button>
    );
  };

  const drawerContent = (
    <div className="flex h-full flex-col overflow-y-auto px-3 py-3">
      {/* Branded Chrono Header */}
      <div className="mb-2.5 rounded-[22px] bg-primary-container/65 p-3.5">
        <div className="flex items-center gap-3">
          <img
            src="/assets/chrono-logo.webp"
            alt="Chrono logo"
            className="h-11 w-11 shrink-0 rounded-[13px] object-cover"
          />
          <div className="min-w-0 flex-1">
            <div className="flex items-center gap-1.5">
              <span className="text-[19px] font-bold leading-tight text-on-primary-container">
                Chrono
              </span>
              <span className="rounded-lg bg-primary/16 px-1.5 py-0.5 text-[10px] font-bold text-on-primary-container">
                v{APP_VERSION}
              </span>
            </div>
            <p className="truncate text-[11px] text-on-primary-container/80">
              Offline Multi-Calendar & Planner
            </p>
          </div>
          <button
            type="button"
            onClick={onCloseMobile}
            aria-label="Close menu"
            className="flex h-8 w-8 items-center justify-center rounded-full text-on-primary-container/80 hover:bg-primary/10 lg:hidden"
          >
            <X className="h-4.5 w-4.5" />
          </button>
        </div>
        <div className="mt-2.5 truncate rounded-xl bg-surface/72 px-2.5 py-1.5 text-[11px] font-semibold text-on-surface">
          {tripleLine}
        </div>
      </div>

      <nav className="flex flex-col gap-0.5">
        {renderEntry({ dest: 'dashboard', label: 'Today Hub', icon: Home })}

        <p className="mt-2.5 px-3.5 pb-1 text-[10.5px] font-bold uppercase tracking-wider text-primary">
          Calendars
        </p>
        {CALENDAR_ITEMS.map(renderEntry)}

        <hr className="my-2 border-outline-variant/55 mx-2" />

        <p className="px-3.5 pb-1 text-[10.5px] font-bold uppercase tracking-wider text-primary">
          Features & Tools
        </p>
        {TOOL_ITEMS.map(renderEntry)}

        <hr className="my-2 border-outline-variant/55 mx-2" />

        <p className="px-3.5 pb-1 text-[10.5px] font-bold uppercase tracking-wider text-primary">
          Preferences
        </p>
        {renderEntry({ dest: 'settings', label: 'Settings', icon: Settings })}
      </nav>
    </div>
  );

  return (
    <div className="no-print chrono-backdrop flex h-full w-full overflow-hidden">
      {/* Desktop persistent sidebar */}
      <aside className="hidden h-full w-[280px] shrink-0 border-r border-outline-variant/55 bg-surface-low/90 backdrop-blur-md lg:block">
        {drawerContent}
      </aside>

      {/* Mobile slide-over drawer */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 flex bg-black/40 backdrop-blur-[2px] lg:hidden"
          onClick={onCloseMobile}
        >
          <aside
            onClick={(e) => e.stopPropagation()}
            className="h-full w-[296px] max-w-[84vw] rounded-r-[28px] bg-surface-low shadow-2xl"
          >
            {drawerContent}
          </aside>
        </div>
      )}

      {/* Main screen area */}
      <main className="relative flex min-w-0 flex-1 flex-col overflow-hidden">
        {children}
      </main>
    </div>
  );
};
