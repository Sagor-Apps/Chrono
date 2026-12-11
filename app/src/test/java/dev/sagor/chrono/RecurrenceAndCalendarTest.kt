package dev.sagor.chrono

import dev.sagor.chrono.data.backup.IcsConverter
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.FreeSlotFinder
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.recurrence.RecurrenceExpander
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceAndCalendarTest {

    @Test
    fun `daily recurrence respects interval and count`() {
        val start = LocalDate.of(2026, 3, 1)
        val event = CalendarEvent(
            id = 1L,
            title = "Standup",
            startDate = start,
            startTime = LocalTime.of(9, 0),
            endDate = start,
            endTime = LocalTime.of(9, 30),
            zoneId = "UTC",
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.DAILY,
                interval = 2,
                endType = RecurrenceEndType.COUNT,
                count = 4
            )
        )
        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = "Work",
            categoryColorArgb = 0xFF00897B,
            rangeStart = LocalDate.of(2026, 3, 1),
            rangeEnd = LocalDate.of(2026, 3, 31),
            displayZone = ZoneId.of("UTC")
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 3),
                LocalDate.of(2026, 3, 5),
                LocalDate.of(2026, 3, 7)
            ),
            occurrences.map { it.occurrenceDate }
        )
    }

    @Test
    fun `custom biweekly recurrence expands matching weekdays`() {
        // Monday 2026-03-02
        val start = LocalDate.of(2026, 3, 2)
        val event = CalendarEvent(
            id = 2L,
            title = "Gym",
            startDate = start,
            startTime = LocalTime.of(18, 0),
            endDate = start,
            endTime = LocalTime.of(19, 0),
            zoneId = "UTC",
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.CUSTOM,
                interval = 2,
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
            )
        )
        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = "Personal",
            categoryColorArgb = 0xFF3949AB,
            rangeStart = LocalDate.of(2026, 3, 1),
            rangeEnd = LocalDate.of(2026, 3, 22),
            displayZone = ZoneId.of("UTC")
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 3, 2),  // Week 0 Mon
                LocalDate.of(2026, 3, 4),  // Week 0 Wed
                LocalDate.of(2026, 3, 16), // Week 2 Mon
                LocalDate.of(2026, 3, 18)  // Week 2 Wed
            ),
            occurrences.map { it.occurrenceDate }
        )
    }

    @Test
    fun `monthly recurrence clamps day 31 to month length`() {
        val start = LocalDate.of(2026, 1, 31)
        val event = CalendarEvent(
            id = 3L,
            title = "Month End Review",
            startDate = start,
            startTime = LocalTime.of(10, 0),
            endDate = start,
            endTime = LocalTime.of(11, 0),
            zoneId = "UTC",
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.MONTHLY,
                interval = 1
            )
        )
        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = "Work",
            categoryColorArgb = 0xFF00897B,
            rangeStart = LocalDate.of(2026, 1, 1),
            rangeEnd = LocalDate.of(2026, 4, 30),
            displayZone = ZoneId.of("UTC")
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30)
            ),
            occurrences.map { it.occurrenceDate }
        )
    }

    @Test
    fun `dst spring forward keeps local wall-clock time`() {
        val zone = ZoneId.of("America/New_York")
        // DST starts 2026-03-08 in America/New_York
        val start = LocalDate.of(2026, 3, 7)
        val event = CalendarEvent(
            id = 4L,
            title = "Morning Call",
            startDate = start,
            startTime = LocalTime.of(9, 0),
            endDate = start,
            endTime = LocalTime.of(9, 30),
            zoneId = zone.id,
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.DAILY,
                interval = 1,
                endType = RecurrenceEndType.COUNT,
                count = 3
            )
        )
        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = "Work",
            categoryColorArgb = 0xFF00897B,
            rangeStart = LocalDate.of(2026, 3, 7),
            rangeEnd = LocalDate.of(2026, 3, 9),
            displayZone = zone
        )
        assertEquals(3, occurrences.size)
        occurrences.forEach { occ ->
            assertEquals(LocalTime.of(9, 0), occ.startDateTime.toLocalTime())
        }
    }

    @Test
    fun `month grid builds 42 cells starting on configured week start day`() {
        val ym = YearMonth.of(2026, 11)
        val satGrid = CalendarMath.buildMonthGrid(ym, WeekStartDay.SATURDAY)
        val sunGrid = CalendarMath.buildMonthGrid(ym, WeekStartDay.SUNDAY)
        val monGrid = CalendarMath.buildMonthGrid(ym, WeekStartDay.MONDAY)

        assertEquals(42, satGrid.size)
        assertEquals(DayOfWeek.SATURDAY, satGrid.first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, sunGrid.first().dayOfWeek)
        assertEquals(DayOfWeek.MONDAY, monGrid.first().dayOfWeek)
    }

    @Test
    fun `offline secondary calendars convert deterministically`() {
        // Pohela Boishakh 2026-04-14 == 1 Boishakh 1433
        val boishakh = SecondaryCalendarConverter.toBangla(LocalDate.of(2026, 4, 14))
        assertEquals(1, boishakh.day)
        assertEquals("Boishakh", boishakh.monthName)
        assertEquals(1433, boishakh.year)

        val hijriText = SecondaryCalendarConverter.formatFull(
            LocalDate.of(2026, 11, 16),
            SecondaryCalendarType.HIJRI
        )
        assertTrue(hijriText.isNotBlank())
    }

    @Test
    fun `free slot finder merges overlaps and finds open windows`() {
        val date = LocalDate.of(2026, 11, 16)
        val zone = ZoneId.of("UTC")
        val occ1 = EventOccurrence(
            eventId = 1L,
            title = "Morning Sync",
            description = "",
            location = "",
            occurrenceDate = date,
            startDateTime = ZonedDateTime.of(date, LocalTime.of(9, 0), zone),
            endDateTime = ZonedDateTime.of(date, LocalTime.of(10, 30), zone),
            isAllDay = false,
            categoryId = 2L,
            categoryName = "Work",
            categoryColorArgb = 0xFF00897B,
            isRecurring = false
        )
        val occ2 = occ1.copy(
            eventId = 2L,
            title = "Design Review",
            startDateTime = ZonedDateTime.of(date, LocalTime.of(10, 0), zone),
            endDateTime = ZonedDateTime.of(date, LocalTime.of(11, 30), zone)
        )
        val occAllDay = occ1.copy(
            eventId = 3L,
            title = "All Day Conference",
            isAllDay = true
        )

        val slots = FreeSlotFinder.findFreeSlotsForDay(
            date = date,
            occurrences = listOf(occ1, occ2, occAllDay),
            minDurationMinutes = 60,
            dayStart = LocalTime.of(8, 0),
            dayEnd = LocalTime.of(14, 0)
        )

        assertEquals(2, slots.size)
        assertEquals(LocalTime.of(8, 0), slots[0].startTime)
        assertEquals(LocalTime.of(9, 0), slots[0].endTime)
        assertEquals(LocalTime.of(11, 30), slots[1].startTime)
        assertEquals(LocalTime.of(14, 0), slots[1].endTime)
    }

    @Test
    fun `ics converter round-trips timed and all-day recurring events`() {
        val start = LocalDate.of(2026, 5, 10)
        val timedEvent = CalendarEvent(
            id = 10L,
            title = "Architecture, Review; Phase 1",
            description = "Line 1\nLine 2",
            location = "Room 4B",
            startDate = start,
            startTime = LocalTime.of(14, 0),
            endDate = start,
            endTime = LocalTime.of(15, 30),
            isAllDay = false,
            zoneId = ZoneId.systemDefault().id,
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.WEEKLY,
                interval = 1,
                count = 5
            )
        )
        val allDayEvent = CalendarEvent(
            id = 11L,
            title = "Offsite Day",
            startDate = start.plusDays(1),
            startTime = LocalTime.MIDNIGHT,
            endDate = start.plusDays(1),
            endTime = LocalTime.of(23, 59),
            isAllDay = true
        )

        val ics = IcsConverter.exportEvents(listOf(timedEvent, allDayEvent))
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("RRULE:FREQ=WEEKLY;INTERVAL=1;COUNT=5"))

        val parsed = IcsConverter.parseEvents(ics)
        assertEquals(2, parsed.size)
        assertEquals("Architecture, Review; Phase 1", parsed[0].title)
        assertEquals("Line 1\nLine 2", parsed[0].description)
        assertEquals("Room 4B", parsed[0].location)
        assertEquals(RecurrenceFrequency.WEEKLY, parsed[0].recurrenceRule?.frequency)
        assertEquals(5, parsed[0].recurrenceRule?.count)

        assertEquals("Offsite Day", parsed[1].title)
        assertTrue(parsed[1].isAllDay)
        assertEquals(start.plusDays(1), parsed[1].startDate)
    }

    @Test
    fun `bangla and hijri month bundles generate valid grids and moon phases`() {
        val banglaBundle = SecondaryCalendarConverter.buildBanglaMonthBundle(
            banglaYear = 1433,
            monthNumber = 1,
            weekStartDayValue = DayOfWeek.SUNDAY.value
        )
        assertEquals("Boishakh", banglaBundle.monthName)
        assertEquals(31, banglaBundle.lengthOfMonth)
        assertEquals(LocalDate.of(2026, 4, 14), banglaBundle.startGregorianDate)
        assertTrue(banglaBundle.gridDays.size in listOf(35, 42))
        assertEquals(31, banglaBundle.gridDays.count { it.inPrimaryMonth })

        val hijriBundle = SecondaryCalendarConverter.buildHijriMonthBundle(
            hijriYear = 1447,
            monthNumber = 9,
            weekStartDayValue = DayOfWeek.SATURDAY.value
        )
        assertEquals("Ramadan", hijriBundle.monthName)
        assertTrue(hijriBundle.lengthOfMonth in 29..30)
        assertTrue(hijriBundle.gridDays.size in listOf(35, 42))
        assertEquals(hijriBundle.lengthOfMonth, hijriBundle.gridDays.count { it.inPrimaryMonth })

        assertEquals("১৪", SecondaryCalendarConverter.toBanglaDigits(14))
        assertEquals("শনি", SecondaryCalendarConverter.getBanglaWeekdayShort(DayOfWeek.SATURDAY))
        assertTrue(hijriBundle.monthName.all { it.code in 0..127 })

        val fullMoon = SecondaryCalendarConverter.calculateMoonPhase(14)
        assertEquals("Full Moon", fullMoon.name)
        assertTrue(fullMoon.isWhiteDay)
    }

    @Test
    fun `bangladesh bangla academy 2019 and hijri offset conversions are accurate`() {
        // 2026-11-18 == 3 Agrahayan 1433 (Bangla Academy 2019 revision)
        val nov18Bangla = SecondaryCalendarConverter.toBangla(LocalDate.of(2026, 11, 18))
        assertEquals(3, nov18Bangla.day)
        assertEquals("Agrahayan", nov18Bangla.monthName)
        assertEquals(1433, nov18Bangla.year)

        // Leap year 2024: Feb 29 == 16 Falgun 1430 (Falgun has 30 days in leap years)
        val leapFalgun = SecondaryCalendarConverter.toBangla(LocalDate.of(2024, 2, 29))
        assertEquals(16, leapFalgun.day)
        assertEquals("Falgun", leapFalgun.monthName)
        assertEquals(1430, leapFalgun.year)

        // Hijri conversion + Bangladesh moon-sighting offset (-1, 0, +1) + Bangla month name default
        val baseHijri = SecondaryCalendarConverter.toHijri(LocalDate.of(2026, 11, 18), offsetDays = 0)
        assertEquals(8, baseHijri.day)
        assertEquals("Jumada II", baseHijri.monthName)
        assertEquals("জমাদিউস সানি", baseHijri.scriptMonthName)
        assertEquals(1448, baseHijri.year)
        assertEquals("8 জমাদিউস সানি 1448", SecondaryCalendarConverter.formatFull(LocalDate.of(2026, 11, 18), SecondaryCalendarType.HIJRI))
        assertEquals("8 Jumada II 1448", SecondaryCalendarConverter.formatFull(LocalDate.of(2026, 11, 18), SecondaryCalendarType.HIJRI, asciiOnly = true))

        val minusOne = SecondaryCalendarConverter.toHijri(LocalDate.of(2026, 11, 18), offsetDays = -1)
        assertEquals(7, minusOne.day)

        val plusOne = SecondaryCalendarConverter.toHijri(LocalDate.of(2026, 11, 18), offsetDays = 1)
        assertEquals(9, plusOne.day)
    }

    @Test
    fun `backup payload ignores legacy notes field cleanly`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacyJson = """
            {
              "version": 2,
              "exportedAtMillis": 123456789,
              "categories": [{"id": 1, "name": "Personal", "colorArgb": 4281944747, "isVisible": true, "isDefault": true}],
              "events": [],
              "tasks": [],
              "notes": [{"id": 1, "title": "Legacy Note", "content": "Ignored", "colorArgb": 4281944747, "isPinned": false, "createdAtMillis": 100, "updatedAtMillis": 200}]
            }
        """.trimIndent()
        val decoded = json.decodeFromString(dev.sagor.chrono.data.backup.ChronoBackupPayload.serializer(), legacyJson)
        assertEquals(2, decoded.version)
        assertEquals(1, decoded.categories.size)
        assertEquals("Personal", decoded.categories.first().name)
    }

    @Test
    fun `widget config defaults number alignment to center and supports overrides`() {
        val defaultConfig = dev.sagor.chrono.domain.model.WidgetConfig(appWidgetId = 1)
        assertEquals(dev.sagor.chrono.domain.model.WidgetNumberAlignment.CENTER, defaultConfig.numberAlignment)

        val customLeft = defaultConfig.copy(numberAlignment = dev.sagor.chrono.domain.model.WidgetNumberAlignment.START)
        val customRight = defaultConfig.copy(numberAlignment = dev.sagor.chrono.domain.model.WidgetNumberAlignment.END)
        assertEquals("Left", customLeft.numberAlignment.displayName)
        assertEquals("Right", customRight.numberAlignment.displayName)
        assertEquals("Center", defaultConfig.numberAlignment.displayName)
    }

    @Test
    fun `world calendar converters calculate persian saka japanese and iso week accurately`() {
        val nowruz2026 = LocalDate.of(2026, 3, 21)
        val persian = dev.sagor.chrono.domain.calendar.WorldCalendarConverter.toPersian(nowruz2026)
        assertEquals(1405, persian.year)
        assertEquals(1, persian.month)
        assertEquals(1, persian.day)
        assertEquals("Farvardin", persian.monthName)
        assertEquals(
            nowruz2026,
            dev.sagor.chrono.domain.calendar.WorldCalendarConverter.persianToGregorian(
                persian.year,
                persian.month,
                persian.day
            )
        )

        val persianBundle = dev.sagor.chrono.domain.calendar.WorldCalendarConverter.buildPersianMonthBundle(
            pYear = 1405,
            pMonth = 1,
            weekStartDayValue = DayOfWeek.SATURDAY.value
        )
        assertEquals(31, persianBundle.cells.count { it.inMonth })

        val chaitraStart2026 = LocalDate.of(2026, 3, 22)
        val saka = dev.sagor.chrono.domain.calendar.WorldCalendarConverter.toSaka(chaitraStart2026)
        assertEquals(1948, saka.year)
        assertEquals(1, saka.month)
        assertEquals(1, saka.day)
        assertEquals("Chaitra", saka.monthName)

        val jp = dev.sagor.chrono.domain.calendar.WorldCalendarConverter.toJapaneseEra(nowruz2026)
        assertEquals("Reiwa", jp.eraLabel)
        assertEquals(8, jp.year)

        val iso = dev.sagor.chrono.domain.calendar.WorldCalendarConverter.toIsoWeekSummary(LocalDate.of(2026, 1, 1))
        assertEquals("W01-4 • 2026", iso)
    }

    @Test
    fun `calendar view types contain month week day and year without agenda tab`() {
        val views = dev.sagor.chrono.domain.model.CalendarViewType.entries.map { it.name }
        assertEquals(listOf("MONTH", "WEEK", "DAY", "YEAR"), views)
    }
}
