import React, { useState } from 'react';
import { CalendarPlus, CheckSquare, Plus, X } from 'lucide-react';

interface ExpandableFabProps {
  onNewEvent: () => void;
  onNewTask: () => void;
}

export const ExpandableFab: React.FC<ExpandableFabProps> = ({ onNewEvent, onNewTask }) => {
  const [open, setOpen] = useState(false);

  return (
    <div className="no-print fixed bottom-5 right-5 z-30 flex flex-col items-end gap-2.5">
      {open && (
        <>
          <button
            type="button"
            onClick={() => {
              setOpen(false);
              onNewTask();
            }}
            className="flex items-center gap-2 rounded-2xl bg-secondary-container px-4 py-2.5 text-[13.5px] font-semibold text-on-secondary-container shadow-lg transition-transform hover:scale-[1.02]"
          >
            <CheckSquare className="h-4.5 w-4.5" />
            New Task
          </button>
          <button
            type="button"
            onClick={() => {
              setOpen(false);
              onNewEvent();
            }}
            className="flex items-center gap-2 rounded-2xl bg-primary-container px-4 py-2.5 text-[13.5px] font-semibold text-on-primary-container shadow-lg transition-transform hover:scale-[1.02]"
          >
            <CalendarPlus className="h-4.5 w-4.5" />
            New Event
          </button>
        </>
      )}
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-label={open ? 'Close quick create menu' : 'Create event or task'}
        className="flex h-14 w-14 items-center justify-center rounded-2xl bg-primary text-on-primary shadow-xl transition-transform hover:scale-105 active:scale-95"
      >
        {open ? <X className="h-6 w-6" /> : <Plus className="h-6 w-6" />}
      </button>
    </div>
  );
};
