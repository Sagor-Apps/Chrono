# Chrono

Chrono is a 100% offline multi-calendar and task planner rewritten from the original Android (Kotlin + Jetpack Compose) project (`Sagor-Apps/Chrono`) into a React, TypeScript, Vite, and Tailwind CSS web application.

## Features

- **Today Hub**: Live greeting and clock, triple-calendar glass bento card (Gregorian with ISO week & year progress, Revised Bangla 2019, and Hijri lunar with White Day badge), quick actions, upcoming event countdown, daily overview, today's schedule, and upcoming offline observances.
- **English Calendar**: Month (with split-pane schedule and double-click Quick Add), Week (24-hour timeline with all-day strip), Day (24-hour timeline with tasks), and Year (12 mini-month grids) views, plus jump-to-date picker, category filtering, and free-time slot finder.
- **Full Month Grid**: Full-height monthly matrix with inline event and task chips, cultural overlay toggles (`Off`, `বাংলা`, `Hijri`, `Bn + Hijri`), and a day-detail modal.
- **Agenda**: Full-year agenda view with year switcher, summary banner, jump-to-current scroll, overdue task banner with one-click move to tomorrow, and date-grouped items.
- **বাংলা & Arabic (Hijri) Calendars**:
  - Official Bangladesh Bangla Academy 2019 revised solar calendar with Bangla/Latin digit toggle (`১২৩`/`123`) and seasons.
  - Umm al-Qura Hijri lunar calendar with moon-sighting offset (`-1d`, `Standard`, `+1d`), Bangla/English script toggle (`বাং`/`EN`, no Arabic script), and White Days (13–15) highlighting.
- **World Calendars**: Interactive Persian (Solar Hijri) month calendar and an instant 6-system offline date bridge (বাংলা, Arabic Hijri, Persian SH, Indian Saka, Japanese Imperial Era, and ISO 8601 week date).
- **Holidays & Moon**: Monthly lunar calendar with SVG moon phase indicator and illumination percentage, plus bundled offline public holidays (2025–2028).
- **Date Calculator**: Difference & age calculator (years/months/days, total days, weeks, weekdays) and add/subtract calculator with Bangla/Hijri output and direct event creation.
- **Events & Tasks**: Full create/edit/detail flows with categories, all-day and multi-day spans, recurrence rules (daily, weekly, monthly, yearly, custom weekdays, interval, count/until, skip single occurrence), multiple/custom reminders, duplicate, share/copy, quick-add presets, and task priorities.
- **Search**: Debounced offline search across events, recurring occurrences, tasks, notes, locations, and holidays with persisted recent searches, filter tabs, and match highlighting.
- **Appearance & Settings**: System, Light, Dark, and AMOLED Black themes, 5 accent palette presets, 12/24-hour clock, week start day, secondary calendar overlay, Hijri adjustment (`-2d` to `+2d`), custom calendar categories, and Widget Studio.
- **Offline Persistence & Backup**: All data is stored locally in `localStorage`. Supports exporting/importing Android-compatible v2 JSON backups, RFC 5545 `.ics` calendars, and printing monthly schedules or individual events to PDF.

## Scripts

```bash
npm install
npm run dev     # Starts Vite dev server on http://localhost:3000
npm run lint    # Runs TypeScript type-checking (tsc --noEmit)
npm run build   # Builds production bundle to dist/
npm run preview # Previews production build
```

## Web Adaptations & Limitations

- **Home-Screen Widgets**: All 10 widget types can be previewed and styled in **Widget Studio** (persisted in `localStorage`), but pinning live widgets directly to a device home screen is Android-only (`AppWidgetManager`).
- **Reminders & Ringtones**: Reminders check every 30 seconds while the browser tab is open using the Web Notification API (when granted) and in-app toasts. Background exact alarms (`AlarmManager`), boot receivers, and custom system ringtone pickers are Android-only.
- **PDF Export**: Monthly and single-event PDF exports use the browser's print dialog (`window.print()`) with a dedicated print stylesheet.
