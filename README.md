# Chrono — 100% Offline Material 3 Calendar & Planner

Chrono is an offline-first Android calendar, task planner, and home-screen widget suite built with Kotlin, Jetpack Compose (Material 3), Room, Hilt, WorkManager, DataStore, and Jetpack Glance.

## Key Features
- **100% Offline**: Zero `INTERNET` permission, zero analytics, zero cloud dependencies.
- **5 Calendar Views**: Month (60fps `HorizontalPager`), Week (7-day + 24h timeline), Day (24h timeline), Agenda (grouped list), and Year overview.
- **Events & Recurrence**: Full-screen editor + quick-add bottom sheet (long-press any day), daily/weekly/monthly/yearly/custom interval & weekday recurrence expanded at query time with `java.time` DST support, and multiple reminders per event.
- **Tasks**: Due date/time, priority badges, reminders, and inline strikethrough completion toggles.
- **Offline Reminders**: Scheduled via `AlarmManager` (`setExactAndAllowWhileIdle` with graceful fallback) and automatically rescheduled via `BootCompletedReceiver` after reboot or time/timezone changes.
- **Secondary Calendars & Bundled Holidays**: Deterministic offline Hijri (`java.time.chrono.HijrahDate`) and Bangla solar calendar toggles, plus bundled `assets/holidays_offline.json`.
- **Backup & Restore**: Atomic local JSON export/import via Android's Storage Access Framework (`CreateDocument` / `OpenDocument`).
- **Jetpack Glance Home-Screen Widgets**:
  - **Chrono Month (Compact)**: Resizable month grid with prev/next arrows, today highlight, event dots, and tap-to-open day.
  - **Chrono Month & Events**: Resizable Google Calendar-style month grid with color-coded event/task chips (`+N more` truncation), `+` quick-create button, and optional today agenda strip.
  - Both support a configuration screen for background opacity, Light/Dark/System theme, and week start day, and refresh automatically at midnight and on data changes.

## Building the APK
- **Requirements**: JDK 17+, Android SDK 36 (`minSdk = 26`, `targetSdk = 36`).
- **Debug APK**: `gradle :app:assembleDebug` (outputs to `app/build/outputs/apk/debug/`).
- **Unit & Robolectric Tests**: `gradle :app:testDebugUnitTest`.
