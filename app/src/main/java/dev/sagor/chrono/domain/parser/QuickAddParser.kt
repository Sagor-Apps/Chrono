package dev.sagor.chrono.domain.parser

import dev.sagor.chrono.domain.model.RecurrenceFrequency
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

data class QuickAddDraft(
    val rawInput: String,
    val title: String,
    val date: LocalDate,
    val isAllDay: Boolean,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val durationMinutes: Int = 60,
    val isTask: Boolean = false,
    val suggestedCategoryId: Long? = null,
    val suggestedRecurrence: RecurrenceFrequency = RecurrenceFrequency.NONE,
    val suggestedWeekday: DayOfWeek? = null,
    val isMidnightNextDay: Boolean = false,
    val isBirthdayOrAnniversary: Boolean = false
)

/**
 * Pure-Kotlin offline Smart Quick-Add parser supporting Bangla + English.
 * Never saves silently; output is previewed and handed to QuickAddBottomSheet.
 */
object QuickAddParser {

    const val BIRTHDAY_CATEGORY_ID = 3L
    private const val DEFAULT_DURATION_MINUTES = 60

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val banglaMonths = mapOf(
        "জানুয়ারি" to Month.JANUARY,
        "জানুয়ারি" to Month.JANUARY,
        "জানু" to Month.JANUARY,
        "ফেব্রুয়ারি" to Month.FEBRUARY,
        "ফেব্রুয়ারি" to Month.FEBRUARY,
        "ফেব্রু" to Month.FEBRUARY,
        "মার্চ" to Month.MARCH,
        "এপ্রিল" to Month.APRIL,
        "মে" to Month.MAY,
        "জুন" to Month.JUNE,
        "জুলাই" to Month.JULY,
        "আগস্ট" to Month.AUGUST,
        "সেপ্টেম্বর" to Month.SEPTEMBER,
        "অক্টোবর" to Month.OCTOBER,
        "নভেম্বর" to Month.NOVEMBER,
        "ডিসেম্বর" to Month.DECEMBER
    )

    private val englishMonths = mapOf(
        "january" to Month.JANUARY, "jan" to Month.JANUARY,
        "february" to Month.FEBRUARY, "feb" to Month.FEBRUARY,
        "march" to Month.MARCH, "mar" to Month.MARCH,
        "april" to Month.APRIL, "apr" to Month.APRIL,
        "may" to Month.MAY,
        "june" to Month.JUNE, "jun" to Month.JUNE,
        "july" to Month.JULY, "jul" to Month.JULY,
        "august" to Month.AUGUST, "aug" to Month.AUGUST,
        "september" to Month.SEPTEMBER, "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER,
        "october" to Month.OCTOBER, "oct" to Month.OCTOBER,
        "november" to Month.NOVEMBER, "nov" to Month.NOVEMBER,
        "december" to Month.DECEMBER, "dec" to Month.DECEMBER
    )

    private val weekdayAliases = listOf(
        "শনিবার" to DayOfWeek.SATURDAY,
        "রবিবার" to DayOfWeek.SUNDAY,
        "রবি" to DayOfWeek.SUNDAY,
        "সোমবার" to DayOfWeek.MONDAY,
        "মঙ্গলবার" to DayOfWeek.TUESDAY,
        "বুধবার" to DayOfWeek.WEDNESDAY,
        "বৃহস্পতিবার" to DayOfWeek.THURSDAY,
        "শুক্রবার" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
        "sun" to DayOfWeek.SUNDAY,
        "monday" to DayOfWeek.MONDAY,
        "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "tue" to DayOfWeek.TUESDAY,
        "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "thu" to DayOfWeek.THURSDAY,
        "thur" to DayOfWeek.THURSDAY,
        "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "fri" to DayOfWeek.FRIDAY
    )

    private val birthdayKeywords = listOf(
        "জন্মদিন", "বার্ষিকী", "বিবাহবার্ষিকী", "birthday", "anniversary", "bday"
    )

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            sb.append(if (idx >= 0) ('0' + idx) else ch)
        }
        return sb.toString()
    }

    private fun normalizeScript(input: String): String {
        return normalizeDigits(input)
            .replace("\u09AF\u09BC", "\u09DF") // য + ় -> য়
            .replace("য়", "য়")
            .replace("\u09DF", "\u09AF\u09BC")
            .replace("ড়", "ড়")
            .replace("ঢ়", "ঢ়")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parse(rawInput: String, now: LocalDateTime = LocalDateTime.now()): QuickAddDraft {
        val original = rawInput.trim()
        if (original.isEmpty()) {
            return QuickAddDraft(
                rawInput = "",
                title = "",
                date = now.toLocalDate(),
                isAllDay = true
            )
        }

        var working = normalizeScript(original)
        val today = now.toLocalDate()

        // 1. Task prefix detection
        var isTask = false
        val taskPrefixRegex = Regex("^(?:টাস্ক|কাজ|task)\\s*[:：\\-]\\s*", RegexOption.IGNORE_CASE)
        val taskMatch = taskPrefixRegex.find(working)
        if (taskMatch != null) {
            isTask = true
            working = working.removeRange(taskMatch.range).trim()
        }

        // 2. Birthday / anniversary detection
        val isBirthday = birthdayKeywords.any { working.contains(it, ignoreCase = true) }
        var suggestedCategoryId: Long? = if (isBirthday) BIRTHDAY_CATEGORY_ID else null
        var suggestedRecurrence = if (isBirthday) RecurrenceFrequency.YEARLY else RecurrenceFrequency.NONE
        var suggestedWeekday: DayOfWeek? = null

        // 3. Recurrence extraction
        var recurrenceFound = false
        // Bangla "প্রতি <weekday>"
        for ((label, dow) in weekdayAliases.filter { it.first.any { ch -> ch.code in 0x0980..0x09FF } }) {
            val regex = Regex("(?:^|\\s)প্রতি\\s+${Regex.escape(label)}(?=\\s|$|[,.;:])")
            val match = regex.find(working)
            if (match != null) {
                suggestedRecurrence = RecurrenceFrequency.WEEKLY
                suggestedWeekday = dow
                working = working.removeRange(match.range).trim()
                recurrenceFound = true
                break
            }
        }
        // English "every <weekday>"
        if (!recurrenceFound) {
            for ((label, dow) in weekdayAliases.filter { it.first.all { ch -> ch.code < 128 } }) {
                val regex = Regex("(?:^|\\s)every\\s+${Regex.escape(label)}(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
                val match = regex.find(working)
                if (match != null) {
                    suggestedRecurrence = RecurrenceFrequency.WEEKLY
                    suggestedWeekday = dow
                    working = working.removeRange(match.range).trim()
                    recurrenceFound = true
                    break
                }
            }
        }
        if (!recurrenceFound) {
            val recurrencePatterns = listOf(
                Regex("(?:^|\\s)প্রতিদিন(?=\\s|$|[,.;:])") to RecurrenceFrequency.DAILY,
                Regex("(?:^|\\s)প্রতি\\s+দিন(?=\\s|$|[,.;:])") to RecurrenceFrequency.DAILY,
                Regex("(?:^|\\s)every\\s+day(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.DAILY,
                Regex("(?:^|\\s)daily(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.DAILY,
                Regex("(?:^|\\s)প্রতি\\s+সপ্তাহে(?=\\s|$|[,.;:])") to RecurrenceFrequency.WEEKLY,
                Regex("(?:^|\\s)every\\s+week(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.WEEKLY,
                Regex("(?:^|\\s)weekly(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.WEEKLY,
                Regex("(?:^|\\s)প্রতি\\s+মাসে(?=\\s|$|[,.;:])") to RecurrenceFrequency.MONTHLY,
                Regex("(?:^|\\s)every\\s+month(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.MONTHLY,
                Regex("(?:^|\\s)monthly(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.MONTHLY,
                Regex("(?:^|\\s)প্রতি\\s+বছর(?:ে)?(?=\\s|$|[,.;:])") to RecurrenceFrequency.YEARLY,
                Regex("(?:^|\\s)every\\s+year(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.YEARLY,
                Regex("(?:^|\\s)yearly(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to RecurrenceFrequency.YEARLY
            )
            for ((regex, freq) in recurrencePatterns) {
                val match = regex.find(working)
                if (match != null) {
                    suggestedRecurrence = freq
                    working = working.removeRange(match.range).trim()
                    break
                }
            }
        }

        // 4. Duration extraction (before time so "1 hour" / "১ ঘণ্টা" isn't confused with hour numbers)
        var durationMinutes = DEFAULT_DURATION_MINUTES
        var explicitDuration = false

        val bnHourMinRegex = Regex("(?:^|\\s)(\\d+)\\s*(?:ঘণ্টা|ঘন্টা|hr|hrs|hour|hours)(?:\\s+(\\d+)\\s*(?:মিনিট|min|mins|minute|minutes))?(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
        bnHourMinRegex.find(working)?.let { m ->
            val hrs = m.groupValues[1].toIntOrNull() ?: 0
            val mins = m.groupValues[2].toIntOrNull() ?: 0
            if (hrs in 0..24) {
                durationMinutes = (hrs * 60 + mins).coerceAtLeast(15)
                explicitDuration = true
                working = working.removeRange(m.range).trim()
            }
        }
        if (!explicitDuration) {
            val minRegex = Regex("(?:^|\\s)(\\d+)\\s*(?:মিনিট|min|mins|minute|minutes)(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
            minRegex.find(working)?.let { m ->
                val mins = m.groupValues[1].toIntOrNull() ?: DEFAULT_DURATION_MINUTES
                durationMinutes = mins.coerceIn(5, 24 * 60)
                explicitDuration = true
                working = working.removeRange(m.range).trim()
            }
        }

        // 5. Date extraction
        var date: LocalDate = if (suggestedWeekday != null) {
            today.with(TemporalAdjusters.nextOrSame(suggestedWeekday))
        } else {
            today
        }
        var dateFound = false

        // "৩ দিন পর" / "in 3 days"
        val bnInDaysRegex = Regex("(?:^|\\s)(\\d+)\\s*দিন\\s*পর(?:ে)?(?=\\s|$|[,.;:])")
        val enInDaysRegex = Regex("(?:^|\\s)in\\s+(\\d+)\\s*days?(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
        bnInDaysRegex.find(working)?.let { m ->
            val days = m.groupValues[1].toLongOrNull() ?: 0L
            date = today.plusDays(days)
            dateFound = true
            working = working.removeRange(m.range).trim()
        }
        if (!dateFound) {
            enInDaysRegex.find(working)?.let { m ->
                val days = m.groupValues[1].toLongOrNull() ?: 0L
                date = today.plusDays(days)
                dateFound = true
                working = working.removeRange(m.range).trim()
            }
        }

        // Relative day words
        if (!dateFound) {
            val relativeDays = listOf(
                Regex("(?:^|\\s)পরশু(?=\\s|$|[,.;:])") to 2L,
                Regex("(?:^|\\s)আগামীকাল(?=\\s|$|[,.;:])") to 1L,
                Regex("(?:^|\\s)কাল(?:কে)?(?=\\s|$|[,.;:])") to 1L,
                Regex("(?:^|\\s)আজ(?:কে)?(?=\\s|$|[,.;:])") to 0L,
                Regex("(?:^|\\s)day\\s+after\\s+tomorrow(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to 2L,
                Regex("(?:^|\\s)tomorrow(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to 1L,
                Regex("(?:^|\\s)today(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE) to 0L
            )
            for ((regex, offset) in relativeDays) {
                val match = regex.find(working)
                if (match != null) {
                    date = today.plusDays(offset)
                    dateFound = true
                    working = working.removeRange(match.range).trim()
                    break
                }
            }
        }

        // Explicit month + day ("২০ জানুয়ারি" / "20 Jan" / "Jan 20")
        if (!dateFound) {
            val allMonths = banglaMonths + englishMonths
            val monthNamesPattern = allMonths.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
            val dayFirstRegex = Regex("(?:^|\\s)(\\d{1,2})(?:শে|ই|ঠা|রা|st|nd|rd|th)?\\s+($monthNamesPattern)(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
            val monthFirstRegex = Regex("(?:^|\\s)($monthNamesPattern)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)

            val m1 = dayFirstRegex.find(working)
            val m2 = if (m1 == null) monthFirstRegex.find(working) else null
            if (m1 != null) {
                val day = m1.groupValues[1].toIntOrNull()
                val monthKey = m1.groupValues[2].lowercase()
                val month = allMonths[monthKey] ?: allMonths[m1.groupValues[2]]
                if (day != null && month != null && day in 1..month.maxLength()) {
                    date = resolveMonthDay(today, month, day)
                    dateFound = true
                    working = working.removeRange(m1.range).trim()
                }
            } else if (m2 != null) {
                val monthKey = m2.groupValues[1].lowercase()
                val month = allMonths[monthKey] ?: allMonths[m2.groupValues[1]]
                val day = m2.groupValues[2].toIntOrNull()
                if (day != null && month != null && day in 1..month.maxLength()) {
                    date = resolveMonthDay(today, month, day)
                    dateFound = true
                    working = working.removeRange(m2.range).trim()
                }
            }
        }

        // Weekdays ("আগামী রবিবার", "next Monday", "শুক্রবার")
        if (!dateFound) {
            for ((label, dow) in weekdayAliases) {
                val isBangla = label.any { it.code in 0x0980..0x09FF }
                val pattern = if (isBangla) {
                    "(?:^|\\s)(?:(আগামী)\\s+)?${Regex.escape(label)}(?:ে|এ)?(?=\\s|$|[,.;:])"
                } else {
                    "(?:^|\\s)(?:(next|on)\\s+)?${Regex.escape(label)}(?=\\s|$|[,.;:])"
                }
                val match = Regex(pattern, RegexOption.IGNORE_CASE).find(working)
                if (match != null) {
                    val hasNextWord = match.groupValues[1].isNotBlank() &&
                        !match.groupValues[1].equals("on", ignoreCase = true)
                    date = if (hasNextWord || date == today) {
                        val candidate = today.with(TemporalAdjusters.next(dow))
                        candidate
                    } else {
                        today.with(TemporalAdjusters.nextOrSame(dow))
                    }
                    dateFound = true
                    working = working.removeRange(match.range).trim()
                    break
                }
            }
        }

        // 6. Time extraction
        var startTime: LocalTime? = null
        var isMidnightNextDay = false

        // Bangla period + time: ভোর/সকাল/দুপুর/বিকাল/বিকেল/সন্ধ্যা/সন্ধা/রাত H(:MM)? (টা|টায়|টার|টায়)?
        val bnPeriodTimeRegex = Regex(
            "(?:^|\\s)(ভোর|সকাল|দুপুর|বিকাল|বিকেল|সন্ধ্যা|সন্ধা|রাত)\\s*(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:টায়|টায়|টার|টাত|টা)?(?=\\s|$|[,.;:])"
        )
        bnPeriodTimeRegex.find(working)?.let { m ->
            val period = m.groupValues[1]
            val rawHour = m.groupValues[2].toIntOrNull()
            val minute = m.groupValues[3].toIntOrNull() ?: 0
            if (rawHour != null && rawHour in 0..23 && minute in 0..59) {
                val resolved = resolveBanglaPeriodHour(period, rawHour)
                startTime = LocalTime.of(resolved.first, minute)
                if (resolved.second) {
                    isMidnightNextDay = true
                    date = date.plusDays(1)
                }
                working = working.removeRange(m.range).trim()
            }
        }

        // English am/pm: "5pm", "5:30 pm", "at 10am"
        if (startTime == null) {
            val enAmPmRegex = Regex(
                "(?:^|\\s)(?:at\\s+)?(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm)(?=\\s|$|[,.;:])",
                RegexOption.IGNORE_CASE
            )
            enAmPmRegex.find(working)?.let { m ->
                val rawHour = m.groupValues[1].toIntOrNull()
                val minute = m.groupValues[2].toIntOrNull() ?: 0
                val ampm = m.groupValues[3].lowercase()
                if (rawHour != null && rawHour in 1..12 && minute in 0..59) {
                    val hour24 = when {
                        ampm == "am" && rawHour == 12 -> 0
                        ampm == "pm" && rawHour == 12 -> 12
                        ampm == "pm" -> rawHour + 12
                        else -> rawHour
                    }
                    startTime = LocalTime.of(hour24, minute)
                    working = working.removeRange(m.range).trim()
                }
            }
        }

        // 24-hour HH:mm: "17:00", "at 09:30"
        if (startTime == null) {
            val time24Regex = Regex("(?:^|\\s)(?:at\\s+)?([01]?\\d|2[0-3]):([0-5]\\d)(?=\\s|$|[,.;:])", RegexOption.IGNORE_CASE)
            time24Regex.find(working)?.let { m ->
                val hour = m.groupValues[1].toIntOrNull()
                val minute = m.groupValues[2].toIntOrNull()
                if (hour != null && minute != null) {
                    startTime = LocalTime.of(hour, minute)
                    working = working.removeRange(m.range).trim()
                }
            }
        }

        // Clean leftover punctuation and extra whitespace for the title
        val cleanTitle = working
            .replace(Regex("^[,.;:\\-–—\\s]+|[,.;:\\-–—\\s]+$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { original }

        val isAllDay = startTime == null
        val endTime = startTime?.plusMinutes(durationMinutes.toLong())

        return QuickAddDraft(
            rawInput = original,
            title = cleanTitle,
            date = date,
            isAllDay = isAllDay,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = if (isAllDay) 60 else durationMinutes,
            isTask = isTask,
            suggestedCategoryId = suggestedCategoryId,
            suggestedRecurrence = suggestedRecurrence,
            suggestedWeekday = suggestedWeekday,
            isMidnightNextDay = isMidnightNextDay,
            isBirthdayOrAnniversary = isBirthday
        )
    }

    /**
     * Resolves Bangla period word + 12-hour clock hour into (hour24, nextDayMidnightFlag).
     */
    private fun resolveBanglaPeriodHour(period: String, rawHour: Int): Pair<Int, Boolean> {
        val h = if (rawHour > 12) return (rawHour % 24) to false else rawHour
        return when (period) {
            "ভোর", "সকাল" -> (if (h == 12) 0 else h) to false
            "দুপুর" -> when (h) {
                12 -> 12 to false
                in 1..3 -> (h + 12) to false
                else -> (if (h < 12) h + 12 else 12) to false
            }
            "বিকাল", "বিকেল", "সন্ধ্যা", "সন্ধা" -> (if (h == 12) 12 else h + 12) to false
            "রাত" -> when (h) {
                12 -> 0 to true // রাত ১২টা = 00:00 of following day
                in 6..11 -> (h + 12) to false
                else -> h to false // রাত ১–৫ = AM
            }
            else -> h to false
        }
    }

    private fun resolveMonthDay(today: LocalDate, month: Month, day: Int): LocalDate {
        val safeDay = day.coerceAtMost(month.length(today.isLeapYear))
        val candidate = LocalDate.of(today.year, month, safeDay)
        return if (candidate.isBefore(today)) {
            val nextYear = today.year + 1
            val nextSafeDay = day.coerceAtMost(month.length(java.time.Year.isLeap(nextYear.toLong())))
            LocalDate.of(nextYear, month, nextSafeDay)
        } else {
            candidate
        }
    }
}
