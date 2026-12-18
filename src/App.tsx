import React, { useState } from 'react';
import { X } from 'lucide-react';
import { PrintSheet } from './components/PrintSheet';
import { SidebarShell } from './components/SidebarShell';
import { EventDetailModal } from './components/modals/EventDetailModal';
import { EventEditorModal } from './components/modals/EventEditorModal';
import { FreeSlotModal } from './components/modals/FreeSlotModal';
import { HolidayDetailModal } from './components/modals/HolidayDetailModal';
import { QuickAddModal } from './components/modals/QuickAddModal';
import { TaskEditorModal } from './components/modals/TaskEditorModal';
import { AgendaScreen } from './screens/AgendaScreen';
import { CategoriesScreen } from './screens/CategoriesScreen';
import { CulturalCalendarScreen } from './screens/CulturalCalendarScreen';
import { DashboardScreen } from './screens/DashboardScreen';
import { DateCalculatorScreen } from './screens/DateCalculatorScreen';
import { EnglishCalendarScreen } from './screens/EnglishCalendarScreen';
import { FullMonthScreen } from './screens/FullMonthScreen';
import { HolidaysMoonScreen } from './screens/HolidaysMoonScreen';
import { SearchScreen } from './screens/SearchScreen';
import { SettingsScreen } from './screens/SettingsScreen';
import { WidgetSettingsScreen } from './screens/WidgetSettingsScreen';
import { WorldCalendarsScreen } from './screens/WorldCalendarsScreen';
import { ChronoProvider, useChrono } from './state/ChronoContext';

const ToastStack: React.FC = () => {
  const { toasts, dismissToast } = useChrono();
  if (toasts.length === 0) return null;
  return (
    <div className="no-print pointer-events-none fixed bottom-5 left-1/2 z-[60] flex -translate-x-1/2 flex-col items-center gap-2 px-4">
      {toasts.map((t) => (
        <div
          key={t.id}
          className="pointer-events-auto flex items-center gap-2.5 rounded-2xl bg-on-surface px-4 py-2.5 text-[13px] font-semibold text-surface shadow-xl"
        >
          <span>{t.text}</span>
          <button
            type="button"
            onClick={() => dismissToast(t.id)}
            aria-label="Dismiss notification"
            className="opacity-75 hover:opacity-100"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>
      ))}
    </div>
  );
};

const ChronoShell: React.FC = () => {
  const { destination } = useChrono();
  const [mobileOpen, setMobileOpen] = useState(false);
  const openDrawer = () => setMobileOpen(true);

  const renderScreen = () => {
    switch (destination) {
      case 'dashboard':
        return <DashboardScreen onOpenDrawer={openDrawer} />;
      case 'english_calendar':
        return <EnglishCalendarScreen onOpenDrawer={openDrawer} />;
      case 'full_month':
        return <FullMonthScreen onOpenDrawer={openDrawer} />;
      case 'agenda':
        return <AgendaScreen onOpenDrawer={openDrawer} />;
      case 'bangla_calendar':
        return <CulturalCalendarScreen key="bangla" mode="bangla" onOpenDrawer={openDrawer} />;
      case 'hijri_calendar':
        return <CulturalCalendarScreen key="hijri" mode="hijri" onOpenDrawer={openDrawer} />;
      case 'world_calendars':
        return <WorldCalendarsScreen onOpenDrawer={openDrawer} />;
      case 'holidays_moon':
        return <HolidaysMoonScreen onOpenDrawer={openDrawer} />;
      case 'date_calculator':
        return <DateCalculatorScreen onOpenDrawer={openDrawer} />;
      case 'search':
        return <SearchScreen onOpenDrawer={openDrawer} />;
      case 'widget_settings':
        return <WidgetSettingsScreen onOpenDrawer={openDrawer} />;
      case 'categories':
        return <CategoriesScreen onOpenDrawer={openDrawer} />;
      case 'settings':
        return <SettingsScreen onOpenDrawer={openDrawer} />;
    }
  };

  return (
    <>
      <SidebarShell mobileOpen={mobileOpen} onCloseMobile={() => setMobileOpen(false)}>
        {renderScreen()}
      </SidebarShell>
      <EventDetailModal />
      <EventEditorModal />
      <TaskEditorModal />
      <FreeSlotModal />
      <QuickAddModal />
      <HolidayDetailModal />
      <ToastStack />
      <PrintSheet />
    </>
  );
};

export const App: React.FC = () => (
  <ChronoProvider>
    <ChronoShell />
  </ChronoProvider>
);

export default App;
