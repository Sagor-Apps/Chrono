import React, { useState } from 'react';
import { Check, Menu, Palette, Plus, Trash2 } from 'lucide-react';
import { GlassCard } from '../components/GlassCard';
import { ModalSheet, ToggleSwitch } from '../components/ItemCards';
import { CATEGORY_COLOR_CHOICES } from '../domain/models';
import { argbToHex } from '../domain/theme';
import { useChrono } from '../state/ChronoContext';

interface CategoriesScreenProps {
  onOpenDrawer: () => void;
}

export const CategoriesScreen: React.FC<CategoriesScreenProps> = ({ onOpenDrawer }) => {
  const { categories, addCategory, toggleCategoryVisibility, deleteCategory } = useChrono();
  const [createOpen, setCreateOpen] = useState(false);
  const [name, setName] = useState('');
  const [colorArgb, setColorArgb] = useState<number>(CATEGORY_COLOR_CHOICES[0]);

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    addCategory(name, colorArgb);
    setName('');
    setColorArgb(CATEGORY_COLOR_CHOICES[0]);
    setCreateOpen(false);
  };

  return (
    <div className="flex h-full flex-col overflow-hidden">
      <header className="flex shrink-0 items-center justify-between gap-2 px-4 py-3 sm:px-6">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onOpenDrawer}
            aria-label="Open navigation menu"
            className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface hover:bg-surface-container lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary-container text-on-primary-container">
            <Palette className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-[20px] font-bold leading-tight text-on-surface">Categories</h1>
            <p className="text-[11.5px] text-on-surface-variant">Manage default & custom calendars</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-xl bg-primary px-3 py-2 text-[12.5px] font-semibold text-on-primary hover:opacity-95"
        >
          <Plus className="h-4 w-4" />
          New Calendar
        </button>
      </header>

      <div className="flex-1 overflow-y-auto px-4 pb-8 sm:px-6">
        <div className="mx-auto flex max-w-2xl flex-col gap-2.5">
          {categories.map((cat) => {
            const hex = argbToHex(cat.colorArgb);
            return (
              <GlassCard
                key={cat.id}
                className="flex items-center justify-between gap-3 rounded-[20px] px-4 py-3.5"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <span
                    className="h-5 w-5 shrink-0 rounded-full"
                    style={{ backgroundColor: hex }}
                  />
                  <div className="min-w-0">
                    <p className="truncate text-[15px] font-bold text-on-surface">{cat.name}</p>
                    <p className="text-[11.5px] text-on-surface-variant">
                      {cat.isDefault ? 'Default calendar' : 'Custom calendar'}
                    </p>
                  </div>
                </div>
                <div className="flex shrink-0 items-center gap-2.5">
                  {!cat.isDefault && (
                    <button
                      type="button"
                      onClick={() => deleteCategory(cat.id)}
                      aria-label={`Delete ${cat.name}`}
                      className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-error-container hover:text-on-error-container"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                  <ToggleSwitch
                    checked={cat.isVisible}
                    onChange={() => toggleCategoryVisibility(cat.id)}
                    ariaLabel={`Toggle visibility for ${cat.name}`}
                  />
                </div>
              </GlassCard>
            );
          })}
        </div>
      </div>

      <ModalSheet
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="New Calendar Category"
        maxWidthClass="max-w-md"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <label className="flex flex-col gap-1.5">
            <span className="text-[12px] font-bold uppercase tracking-wider text-on-surface-variant">
              Calendar Name
            </span>
            <input
              type="text"
              required
              autoFocus
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Fitness, Study, Family"
              className="rounded-xl border border-outline-variant bg-surface px-3 py-2.5 text-[14px] text-on-surface focus:border-primary focus:outline-none"
            />
          </label>

          <div>
            <p className="mb-2 text-[12px] font-bold uppercase tracking-wider text-on-surface-variant">
              Color
            </p>
            <div className="flex flex-wrap gap-2.5">
              {CATEGORY_COLOR_CHOICES.map((c) => {
                const hex = argbToHex(c);
                const selected = c === colorArgb;
                return (
                  <button
                    key={c}
                    type="button"
                    onClick={() => setColorArgb(c)}
                    className={`flex h-9 w-9 items-center justify-center rounded-full transition-transform ${
                      selected ? 'scale-110 ring-2 ring-primary ring-offset-2 ring-offset-surface-low' : ''
                    }`}
                    style={{ backgroundColor: hex }}
                  >
                    {selected && <Check className="h-4.5 w-4.5 text-white stroke-[3]" />}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="rounded-xl px-4 py-2 text-[13px] font-semibold text-on-surface-variant hover:bg-surface-container"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="rounded-xl bg-primary px-5 py-2 text-[13px] font-semibold text-on-primary hover:opacity-95"
            >
              Create
            </button>
          </div>
        </form>
      </ModalSheet>
    </div>
  );
};
