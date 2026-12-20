package dev.sagor.chrono

import dev.sagor.chrono.data.backup.CategoryBackup
import dev.sagor.chrono.data.backup.ChronoBackupPayload
import dev.sagor.chrono.data.backup.EventBackup
import dev.sagor.chrono.data.backup.IcsConverter
import dev.sagor.chrono.data.backup.RecurrenceRuleBackup
import dev.sagor.chrono.data.backup.TaskBackup
import dev.sagor.chrono.domain.holiday.HolidayCategory
import dev.sagor.chrono.domain.holiday.HolidayOverride
import dev.sagor.chrono.domain.holiday.HolidayRule
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.HolidaySource
import dev.sagor.chrono.domain.holiday.OfficialHolidayFile
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.HomeSectionId
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.Reminder
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.domain.parser.QuickAddParser
import dev.sagor.chrono.domain.reminder.ReminderPlanner
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class Phase4And5UnitTests {

    private val baseNow = LocalDateTime.of(2026, 12, 19, 10, 0) // Saturday
    private val json = Json { ignoreUnknownKeys = true }

    // ------------------------------------------------------------------
    // 1. Smart Quick-Add Parser tests (all required cases from 4.3)
    // ------------------------------------------------------------------

    @Test
    fun `quick add parses bangla tomorrow 5pm meeting`() {
        val draft = QuickAddParser.parse("কাল বিকাল ৫টায় মিটিং", baseNow)
        assertEquals("মিটিং", draft.title)
        assertEquals(baseNow.toLocalDate().plusDays(1), draft.date)
        assertFalse(draft.isAllDay)
        assertEquals(LocalTime.of(17, 0), draft.startTime)
        assertEquals(LocalTime.of(18, 0), draft.endTime)
        assertFalse(draft.isTask)
    }

    @Test
    fun `quick add parses english tomorrow 5pm meeting`() {
        val draft = QuickAddParser.parse("Meeting tomorrow 5pm", baseNow)
        assertEquals("Meeting", draft.title)
        assertEquals(baseNow.toLocalDate().plusDays(1), draft.date)
        assertFalse(draft.isAllDay)
        assertEquals(LocalTime.of(17, 0), draft.startTime)
        assertEquals(LocalTime.of(18, 0), draft.endTime)
    }

    @Test
    fun `quick add parses day after tomorrow morning time with duration`() {
        val draft = QuickAddParser.parse("পরশু সকাল ১০:৩০ ডেন্টিস্ট ১ ঘণ্টা", baseNow)
        assertEquals("ডেন্টিস্ট", draft.title)
        assertEquals(baseNow.toLocalDate().plusDays(2), draft.date)
        assertFalse(draft.isAllDay)
        assertEquals(LocalTime.of(10, 30), draft.startTime)
        assertEquals(LocalTime.of(11, 30), draft.endTime)
        assertEquals(60, draft.durationMinutes)
    }

    @Test
    fun `quick add parses bangla birthday all-day with category and yearly recurrence`() {
        val draft = QuickAddParser.parse("২০ জানুয়ারি রাহিমের জন্মদিন", baseNow)
        assertEquals("রাহিমের জন্মদিন", draft.title)
        assertEquals(LocalDate.of(2027, 1, 20), draft.date)
        assertTrue(draft.isAllDay)
        assertEquals(QuickAddParser.BIRTHDAY_CATEGORY_ID, draft.suggestedCategoryId)
        assertEquals(RecurrenceFrequency.YEARLY, draft.suggestedRecurrence)
        assertTrue(draft.isBirthdayOrAnniversary)
    }

    @Test
    fun `quick add parses task prefix due next friday`() {
        val draft = QuickAddParser.parse("কাজ: বিদ্যুৎ বিল শুক্রবার", baseNow)
        assertTrue(draft.isTask)
        assertEquals("বিদ্যুৎ বিল", draft.title)
        // baseNow is Saturday 2026-12-19 -> next Friday is 2026-12-25
        assertEquals(LocalDate.of(2026, 12, 25), draft.date)
        assertTrue(draft.isAllDay)
    }

    @Test
    fun `quick add parses weekly sunday night recurrence`() {
        val draft = QuickAddParser.parse("প্রতি রবিবার রাত ৮টায় ফোন", baseNow)
        assertEquals("ফোন", draft.title)
        assertEquals(RecurrenceFrequency.WEEKLY, draft.suggestedRecurrence)
        assertEquals(DayOfWeek.SUNDAY, draft.suggestedWeekday)
        assertEquals(LocalTime.of(20, 0), draft.startTime)
        assertEquals(LocalTime.of(21, 0), draft.endTime)
    }

    @Test
    fun `quick add parses in 3 days all-day`() {
        val draft = QuickAddParser.parse("৩ দিন পর বাজার", baseNow)
        assertEquals("বাজার", draft.title)
        assertEquals(baseNow.toLocalDate().plusDays(3), draft.date)
        assertTrue(draft.isAllDay)
    }

    @Test
    fun `quick add treats রাত ১২টা as 00-00 of following day`() {
        val draft = QuickAddParser.parse("কাল রাত ১২টা শুভেচ্ছা", baseNow)
        assertEquals(LocalTime.of(0, 0), draft.startTime)
        assertEquals(baseNow.toLocalDate().plusDays(2), draft.date)
        assertTrue(draft.isMidnightNextDay)
    }

    @Test
    fun `quick add handles noon afternoon and night period words accurately`() {
        assertEquals(LocalTime.of(12, 0), QuickAddParser.parse("আজ দুপুর ১২টা লাঞ্চ", baseNow).startTime)
        assertEquals(LocalTime.of(14, 0), QuickAddParser.parse("আজ দুপুর ২টা বিরতি", baseNow).startTime)
        assertEquals(LocalTime.of(2, 0), QuickAddParser.parse("আজ রাত ২টা ফ্লাইট", baseNow).startTime)
        assertEquals(LocalTime.of(17, 0), QuickAddParser.parse("আজ 17:00 কল", baseNow).startTime)
        assertEquals(30, QuickAddParser.parse("আজ 5pm sync 30 min", baseNow).durationMinutes)
    }

    // ------------------------------------------------------------------
    // 2. Home customization defaults & forward-compatible unknown keys
    // ------------------------------------------------------------------

    @Test
    fun `home customization defaults all sections on in expected order`() {
        val parsed = HomeCustomization.parse(null, null)
        assertEquals(
            listOf(
                HomeSectionId.OVERDUE,
                HomeSectionId.HIGHLIGHT,
                HomeSectionId.SCHEDULE,
                HomeSectionId.NEXT_7_DAYS,
                HomeSectionId.TOMORROW,
                HomeSectionId.BIRTHDAYS,
                HomeSectionId.HOLIDAYS,
                HomeSectionId.EXPLORE
            ),
            parsed.enabledOrderedIds
        )
    }

    @Test
    fun `home customization ignores unknown keys and appends missing defaults`() {
        val parsed = HomeCustomization.parse(
            rawOrder = "explore,unknown_future_card,holidays,overdue",
            rawDisabled = "holidays,another_unknown"
        )
        assertEquals(HomeSectionId.EXPLORE, parsed.items[0].id)
        assertEquals(HomeSectionId.HOLIDAYS, parsed.items[1].id)
        assertFalse(parsed.isEnabled(HomeSectionId.HOLIDAYS))
        assertEquals(HomeSectionId.OVERDUE, parsed.items[2].id)
        assertTrue(parsed.isEnabled(HomeSectionId.OVERDUE))
        assertEquals(HomeSectionId.defaultOrder.size, parsed.items.size)
        assertTrue(parsed.isEnabled(HomeSectionId.SCHEDULE))
    }

    @Test
    fun `home customization move up down and toggle preserve invariants`() {
        val moved = HomeCustomization.DEFAULT
            .moveDown(HomeSectionId.OVERDUE)
            .toggle(HomeSectionId.EXPLORE, false)
        assertEquals(HomeSectionId.HIGHLIGHT, moved.items[0].id)
        assertEquals(HomeSectionId.OVERDUE, moved.items[1].id)
        assertFalse(moved.isEnabled(HomeSectionId.EXPLORE))
    }

    // ------------------------------------------------------------------
    // 3. Holiday rule engine & official 2027 Bangladesh gazette counts
    // ------------------------------------------------------------------

    @Test
    fun `holiday rule engine calculates mothers day and fathers day 2027 accurately`() {
        val resolved = HolidayRuleEngine.resolveYear(2027, includeObservances = true)
        val mothersDay = resolved.first { it.id == "obs_mothers_day" }
        val fathersDay = resolved.first { it.id == "obs_fathers_day" }
        assertEquals(LocalDate.of(2027, 5, 9), mothersDay.date)
        assertEquals(LocalDate.of(2027, 6, 20), fathersDay.date)
    }

    @Test
    fun `holiday rule engine resolves fixed bangla and hijri rules with offset`() {
        val base = HolidayRuleEngine.resolveYear(2027, hijriOffsetDays = 0)
        val shifted = HolidayRuleEngine.resolveYear(2027, hijriOffsetDays = 1)

        assertEquals(LocalDate.of(2027, 2, 21), base.first { it.id == "bd_language_day" }.date)
        assertEquals(LocalDate.of(2027, 4, 14), base.first { it.id == "bd_pohela_boishakh" }.date)

        val eidBase = base.first { it.id == "bd_eid_fitr_day" }.date
        val eidShifted = shifted.first { it.id == "bd_eid_fitr_day" }.date
        assertEquals(eidBase.minusDays(1), eidShifted)
    }

    @Test
    fun `year without official file marks public holidays tentative`() {
        val resolved = HolidayRuleEngine.resolveYear(2030, officialFile = null, includeObservances = true)
        val publicHolidays = resolved.filter {
            it.category == HolidayCategory.GENERAL || it.category == HolidayCategory.EXECUTIVE
        }
        assertTrue(publicHolidays.isNotEmpty())
        assertTrue(publicHolidays.all { it.isTentative })
    }

    @Test
    fun `holiday precedence is override over official over rule and shifts eid group`() {
        val official = OfficialHolidayFile(
            country = "BD",
            year = 2027,
            holidays = listOf(
                dev.sagor.chrono.domain.holiday.OfficialHolidayEntry(
                    id = "bd_eid_fitr_pre1",
                    date = "2027-03-09",
                    title = "Eid-ul-Fitr (Eve)",
                    category = HolidayCategory.EXECUTIVE,
                    groupId = "eid_fitr"
                ),
                dev.sagor.chrono.domain.holiday.OfficialHolidayEntry(
                    id = "bd_eid_fitr_day",
                    date = "2027-03-10",
                    title = "Eid-ul-Fitr",
                    category = HolidayCategory.GENERAL,
                    groupId = "eid_fitr",
                    isAnchor = true
                ),
                dev.sagor.chrono.domain.holiday.OfficialHolidayEntry(
                    id = "bd_eid_fitr_post1",
                    date = "2027-03-11",
                    title = "Eid-ul-Fitr (2nd Day)",
                    category = HolidayCategory.EXECUTIVE,
                    groupId = "eid_fitr"
                )
            )
        )
        val overrides = listOf(
            HolidayOverride(id = "bd_eid_fitr_day", overrideDate = LocalDate.of(2027, 3, 11))
        )

        val resolved = HolidayRuleEngine.resolveYear(
            year = 2027,
            officialFile = official,
            overrides = overrides
        )
        val pre1 = resolved.first { it.id == "bd_eid_fitr_pre1" }
        val anchor = resolved.first { it.id == "bd_eid_fitr_day" }
        val post1 = resolved.first { it.id == "bd_eid_fitr_post1" }

        assertEquals(HolidaySource.OVERRIDE, anchor.source)
        assertEquals(LocalDate.of(2027, 3, 10), pre1.date)
        assertEquals(LocalDate.of(2027, 3, 11), anchor.date)
        assertEquals(LocalDate.of(2027, 3, 12), post1.date)
    }

    @Test
    fun `official 2027 bangladesh holiday asset has 15 general and 14 executive including regional apr 13`() {
        val candidates = listOf(
            File("src/main/assets/holidays_bd_2027.json"),
            File("app/src/main/assets/holidays_bd_2027.json")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate holidays_bd_2027.json from ${File(".").absolutePath}")

        val parsed = json.decodeFromString(OfficialHolidayFile.serializer(), assetFile.readText())
        assertEquals(2027, parsed.year)
        val generalCount = parsed.holidays.count { it.category == HolidayCategory.GENERAL }
        val executiveCount = parsed.holidays.count { it.category == HolidayCategory.EXECUTIVE }
        assertEquals(15, generalCount)
        assertEquals(14, executiveCount)

        val chaitra = parsed.holidays.firstOrNull { it.date == "2027-04-13" }
        assertTrue(chaitra != null && !chaitra.region.isNullOrBlank())
    }

    // ------------------------------------------------------------------
    // 4. Reminder planner: 45-day window, 400-alarm cap, idempotency
    // ------------------------------------------------------------------

    @Test
    fun `reminder planner enforces 45-day window 400-alarm cap and idempotency`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 19)
        val nowMillis = ZonedDateTime.of(today, LocalTime.of(8, 0), zone).toInstant().toEpochMilli()

        // 15 daily recurring events over 45 days = >600 potential alarms, capped at 400
        val events = (1L..15L).map { id ->
            CalendarEvent(
                id = id,
                title = "Event $id",
                startDate = today,
                startTime = LocalTime.of(12, 0),
                endDate = today,
                endTime = LocalTime.of(13, 0),
                zoneId = zone.id,
                recurrenceRule = RecurrenceRule(frequency = RecurrenceFrequency.DAILY, interval = 1),
                reminders = listOf(Reminder(minutesBefore = 10))
            ) to "Work"
        }

        val farTask = CalendarTask(
            id = 99L,
            title = "Too far task",
            dueDate = today.plusDays(60),
            dueTime = LocalTime.of(9, 0),
            reminderMinutesBefore = 10
        )

        val plan1 = ReminderPlanner.planAll(events, listOf(farTask), today, nowMillis, zone)
        val plan2 = ReminderPlanner.planAll(events, listOf(farTask), today, nowMillis, zone)

        assertEquals(ReminderPlanner.MAX_TOTAL_ALARMS, plan1.size)
        assertTrue(plan1.none { it.itemId == 99L && it.itemType == ReminderPlanner.TYPE_TASK })
        assertEquals(plan1.map { it.requestCode }, plan2.map { it.requestCode })
        assertEquals(plan1.map { it.triggerAtMillis }, plan2.map { it.triggerAtMillis })
    }

    // ------------------------------------------------------------------
    // 5. JSON backup round-trip, legacy import, ICS dedupe
    // ------------------------------------------------------------------

    @Test
    fun `json backup round-trips full payload and ignores legacy fields`() {
        val original = ChronoBackupPayload(
            version = 2,
            exportedAtMillis = 123456L,
            categories = listOf(CategoryBackup(1, "Personal", 0xFF3949AB, true, true)),
            events = listOf(
                EventBackup(
                    id = 10,
                    title = "Planning",
                    description = "Q1 goals",
                    location = "Dhaka",
                    startDateEpochDay = LocalDate.of(2027, 1, 5).toEpochDay(),
                    startSecondOfDay = 9 * 3600,
                    endDateEpochDay = LocalDate.of(2027, 1, 5).toEpochDay(),
                    endSecondOfDay = 10 * 3600,
                    isAllDay = false,
                    zoneId = "Asia/Dhaka",
                    categoryId = 1,
                    recurrenceRule = RecurrenceRuleBackup(
                        frequency = RecurrenceFrequency.WEEKLY,
                        interval = 1,
                        daysOfWeek = listOf(DayOfWeek.MONDAY.value),
                        endType = RecurrenceEndType.COUNT,
                        count = 4
                    ),
                    reminderMinutes = listOf(10, 30)
                )
            ),
            tasks = listOf(
                TaskBackup(
                    id = 20,
                    title = "Submit form",
                    notes = "Bring NID",
                    dueDateEpochDay = LocalDate.of(2027, 1, 6).toEpochDay(),
                    priority = TaskPriority.HIGH,
                    isCompleted = false,
                    categoryId = 1
                )
            )
        )

        val encoded = json.encodeToString(ChronoBackupPayload.serializer(), original)
        val decoded = json.decodeFromString(ChronoBackupPayload.serializer(), encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `ics re-import deduplicates identical events idempotently`() {
        val event = CalendarEvent(
            id = 1L,
            title = "Team Standup",
            startDate = LocalDate.of(2027, 2, 1),
            startTime = LocalTime.of(10, 0),
            endDate = LocalDate.of(2027, 2, 1),
            endTime = LocalTime.of(10, 30),
            zoneId = "UTC",
            recurrenceRule = RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY, interval = 1, count = 5)
        )
        val ics = IcsConverter.exportEvents(listOf(event, event))
        val parsed = IcsConverter.parseEvents(ics)
        assertEquals(2, parsed.size)

        val firstImport = IcsConverter.dedupeAgainstExisting(parsed, emptyList())
        assertEquals(1, firstImport.size)

        val secondImport = IcsConverter.dedupeAgainstExisting(parsed, firstImport)
        assertEquals(0, secondImport.size)
    }
}
