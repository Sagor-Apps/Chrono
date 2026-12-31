# Chrono — 100% Offline Multi-Calendar & Planner

Chrono is an offline-first Android calendar, task planner, and home-screen widget suite built with Kotlin, Jetpack Compose (Material 3), Room, Hilt, WorkManager, DataStore, and Jetpack Glance.

## Key Features
- **100% Offline**: Zero `INTERNET` permission, zero analytics, zero cloud dependencies.
- **Customizable Today Hub (Home)**:
  - Localized Bangla greeting (`সুপ্রভাত` / `শুভ অপরাহ্ন` / `শুভ সন্ধ্যা` / `শুভ রাত্রি`) and **Smart Quick-Add** parser (Bangla + English natural language with live preview chips; opens confirmation sheet before saving).
  - Triple-calendar hero card (English / বাংলা / Hijri) with Bangla digits, week number, day-of-year, year progress bar, and moon phase.
  - Reorderable & toggleable cards (`HomeCustomizeScreen`): Overdue Tasks, Countdown & Highlight, Today's Schedule (with completion progress ring), Next 7 Days strip, Tomorrow preview, Birthdays & Anniversaries, Upcoming Holidays, and Explore tiles.
- **Navigation Drawer Calendars & Views**:
  - English Calendar (Month / Week / Day / Year), Full Month Grid, Agenda (full year), Bangla Calendar (Bangla Academy 2019), Arabic (Hijri) with moon-sighting offset, and World Calendars (6 systems).
  - Tools: Holidays & Moon, Date Calculator, Search & Agenda (debounced live search with highlights & recent history).
- **Offline Holiday Rule Engine**:
  - Supports fixed Gregorian dates, nth-weekday-of-month (Mother's Day, Father's Day), Bangla solar dates, Hijri dates with moon-sighting offset, user overrides, and Eid-group anchor shifting.
  - Bundled official 2027 Bangladesh holiday list (`app/src/main/assets/holidays_bd_2027.json` — 15 general + 14 executive including regional Apr 13 Chaitra Sankranti).
  - Precedence: `OVERRIDE > OFFICIAL > RULE`. Years without an official file automatically mark public holidays as tentative (`আনুমানিক`).
- **Events, Tasks & Bounded Reminders**:
  - Recurring events (daily, weekly, monthly, yearly, custom weekdays) with DST-safe expansion.
  - Bounded `AlarmManager` reminder planner (45-day rolling window, 400-alarm ceiling, deterministic idempotent request codes) rescheduled on reboot/time/timezone changes.
  - Local JSON backup/restore (forward-compatible) and RFC 5545 `.ics` export/import with deduplication, plus monthly/event PDF export.
- **10 Jetpack Glance Home-Screen Widgets** (configurable opacity, Light/Dark/System theme, week start day, and number alignment):
  1. Chrono Compact Month
  2. Chrono Full Month & Events
  3. Chrono Schedule & Agenda
  4. Chrono English Calendar
  5. Chrono বাংলা Calendar
  6. Chrono Arabic (Hijri) Calendar
  7. Chrono Today (En / Bn / Hijri)
  8. Chrono Cute Clock
  9. Chrono Event Countdown
  10. Chrono Today Date (2×2)

## Requirements
- **JDK**: 17+ locally (GitHub Actions CI uses Temurin JDK 21)
- **Android SDK**: `compileSdk 36`, `targetSdk 36`, `minSdk 26`

## Build & Test Commands
```bash
# Run unit tests
./gradlew testDebugUnitTest --no-daemon

# Build signed release APK (requires signing env vars below)
./gradlew assembleRelease --no-daemon --stacktrace
```

## Release Signing (CI / GitHub Actions)
Release signing in `app/build.gradle.kts` reads a **PKCS12** keystore from environment variables and fails cleanly if any variable is missing during release tasks:
- `KEYSTORE_PATH` — path to decoded `release.keystore`
- `KEYSTORE_PASSWORD` — keystore password
- `KEY_ALIAS` — signing key alias
- `KEY_PASSWORD` — key password

In GitHub Actions (`.github/workflows/build-release.yml`), `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` are read from org/repo secrets, unit tests run before `assembleRelease`, APK signatures are verified with `apksigner`, and the temporary keystore is removed in an `always()` cleanup step.
