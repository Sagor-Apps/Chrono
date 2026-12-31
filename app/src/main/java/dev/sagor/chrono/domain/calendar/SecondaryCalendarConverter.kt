package dev.sagor.chrono.domain.calendar

import dev.sagor.chrono.domain.model.SecondaryCalendarType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/**
 * 100% offline deterministic converter and full-month generator for secondary calendar systems:
 * - Revised Bangla Solar Calendar (Bangla Academy 2019 Bangladesh standard: Pohela Boishakh = Apr 14,
 *   months 1..6 = 31d, months 7..10 = 30d, Falgun = 29d or 30d in Gregorian leap year, Choitro = 30d).
 *   Example check: 18 Nov 2026 -> 3 Agrahayan 1433 (Hemanta).
 * - Hijri / Arabic Lunar in English letters & numbers (Umm al-Qura base + optional Bangladesh
 *   moon-sighting day offset -2..+2). Example check: 18 Nov 2026 -> 8 Jumada II 1448 AH (offset 0).
 * Contains zero Arabic script or Eastern Arabic numerals.
 */
object SecondaryCalendarConverter {

    private val hijriMonths = arrayOf(
        "Muharram", "Safar", "Rabi I", "Rabi II",
        "Jumada I", "Jumada II", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah"
    )

    private val hijriMonthsBangla = arrayOf(
        "মহররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি",
        "জমাদিউল আউয়াল", "জমাদিউস সানি", "রজব", "শাবান",
        "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ"
    )

    private val banglaMonths = arrayOf(
        "Boishakh", "Joishtho", "Asharh", "Shrabon",
        "Bhadro", "Ashwin", "Kartik", "Agrahayan",
        "Poush", "Magh", "Falgun", "Choitro"
    )

    private val banglaMonthsScript = arrayOf(
        "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ",
        "ভাদ্র", "আশ্বিন", "কার্তিক", "অগ্রহায়ণ",
        "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
    )

    private val banglaSeasons = arrayOf(
        "গ্রীষ্ম (Summer)", "গ্রীষ্ম (Summer)",
        "বর্ষা (Monsoon)", "বর্ষা (Monsoon)",
        "শরৎ (Autumn)", "শরৎ (Autumn)",
        "হেমন্ত (Late Autumn)", "হেমন্ত (Late Autumn)",
        "শীত (Winter)", "শীত (Winter)",
        "বসন্ত (Spring)", "বসন্ত (Spring)"
    )

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    // Fast in-memory caches keyed by epochDay to eliminate repeated calendar math during scrolling/recomposition
    private val banglaCache = ConcurrentHashMap<Long, SecondaryDate>(512)
    private val hijriCache = ConcurrentHashMap<Long, SecondaryDate>(512)

    data class SecondaryDate(
        val day: Int,
        val monthName: String,
        val year: Int,
        val monthNumber: Int = 1,
        val scriptMonthName: String = monthName
    )

    data class MoonPhaseInfo(
        val name: String,
        val illuminationPercent: Int,
        val hijriDay: Int,
        val isWhiteDay: Boolean
    )

    data class CulturalMonthDay(
        val gregorianDate: LocalDate,
        val dayOfMonth: Int,
        val banglaDate: SecondaryDate,
        val hijriDate: SecondaryDate,
        val inPrimaryMonth: Boolean
    )

    data class BanglaMonthBundle(
        val banglaYear: Int,
        val monthNumber: Int, // 1..12
        val monthName: String,
        val scriptMonthName: String,
        val seasonName: String,
        val lengthOfMonth: Int,
        val startGregorianDate: LocalDate,
        val endGregorianDate: LocalDate,
        val gridDays: List<CulturalMonthDay>
    )

    data class HijriMonthBundle(
        val hijriYear: Int,
        val monthNumber: Int, // 1..12
        val monthName: String,
        val lengthOfMonth: Int,
        val startGregorianDate: LocalDate,
        val endGregorianDate: LocalDate,
        val gridDays: List<CulturalMonthDay>,
        val scriptMonthName: String = monthName
    )

    fun convert(
        date: LocalDate,
        type: SecondaryCalendarType,
        hijriOffsetDays: Int = 0
    ): SecondaryDate? {
        return when (type) {
            SecondaryCalendarType.NONE -> null
            SecondaryCalendarType.HIJRI -> toHijri(date, hijriOffsetDays)
            SecondaryCalendarType.BANGLA -> toBangla(date)
        }
    }

    fun formatShort(
        date: LocalDate,
        type: SecondaryCalendarType,
        hijriOffsetDays: Int = 0
    ): String {
        val sec = convert(date, type, hijriOffsetDays) ?: return ""
        return when {
            sec.day != 1 -> "${sec.day}"
            type == SecondaryCalendarType.HIJRI -> "${sec.day} ${sec.scriptMonthName}"
            else -> "${sec.day} ${sec.monthName.take(3)}"
        }
    }

    fun formatFull(
        date: LocalDate,
        type: SecondaryCalendarType,
        hijriOffsetDays: Int = 0,
        asciiOnly: Boolean = false
    ): String {
        val sec = convert(date, type, hijriOffsetDays) ?: return ""
        val displayMonth = if (!asciiOnly && type == SecondaryCalendarType.HIJRI) {
            sec.scriptMonthName
        } else {
            sec.monthName
        }
        return "${sec.day} $displayMonth ${sec.year}"
    }

    fun toBanglaDigits(number: Int): String =
        number.toString().map { ch ->
            if (ch in '0'..'9') banglaDigits[ch - '0'] else ch
        }.joinToString("")

    fun getBanglaWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.SATURDAY -> "শনিবার"
        DayOfWeek.SUNDAY -> "রবিবার"
        DayOfWeek.MONDAY -> "সোমবার"
        DayOfWeek.TUESDAY -> "মঙ্গলবার"
        DayOfWeek.WEDNESDAY -> "বুধবার"
        DayOfWeek.THURSDAY -> "বৃহস্পতিবার"
        DayOfWeek.FRIDAY -> "শুক্রবার"
    }

    fun getBanglaWeekdayShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.SATURDAY -> "শনি"
        DayOfWeek.SUNDAY -> "রবি"
        DayOfWeek.MONDAY -> "সোম"
        DayOfWeek.TUESDAY -> "মঙ্গল"
        DayOfWeek.WEDNESDAY -> "বুধ"
        DayOfWeek.THURSDAY -> "বৃহ"
        DayOfWeek.FRIDAY -> "শুক্র"
    }

    fun getBanglaSeason(monthNumber: Int): String =
        banglaSeasons.getOrElse(monthNumber - 1) { banglaSeasons[0] }

    fun calculateMoonPhase(hijriDay: Int): MoonPhaseInfo {
        val normalized = hijriDay.coerceIn(1, 30)
        val illumination = when {
            normalized <= 15 -> ((normalized - 1) * 100 / 14).coerceIn(0, 100)
            else -> ((30 - normalized) * 100 / 15).coerceIn(0, 100)
        }
        val name = when (normalized) {
            1, 29, 30 -> "New Crescent"
            in 2..6 -> "Waxing Crescent"
            7, 8 -> "First Quarter"
            in 9..13 -> "Waxing Gibbous"
            14, 15, 16 -> "Full Moon"
            in 17..21 -> "Waning Gibbous"
            22, 23 -> "Last Quarter"
            else -> "Waning Crescent"
        }
        return MoonPhaseInfo(
            name = name,
            illuminationPercent = illumination,
            hijriDay = normalized,
            isWhiteDay = normalized in 13..15
        )
    }

    fun toHijri(date: LocalDate, offsetDays: Int = 0): SecondaryDate {
        val adjustedDate = if (offsetDays == 0) date else date.plusDays(offsetDays.toLong())
        val key = adjustedDate.toEpochDay()
        hijriCache[key]?.let { return it }

        val hijri = HijrahDate.from(adjustedDate)
        val day = hijri.get(ChronoField.DAY_OF_MONTH)
        val month = hijri.get(ChronoField.MONTH_OF_YEAR)
        val year = hijri.get(ChronoField.YEAR_OF_ERA)
        val name = hijriMonths.getOrElse(month - 1) { "" }
        val banglaName = hijriMonthsBangla.getOrElse(month - 1) { name }
        val result = SecondaryDate(
            day = day,
            monthName = name,
            year = year,
            monthNumber = month,
            scriptMonthName = banglaName
        )
        if (hijriCache.size < 2048) hijriCache[key] = result
        return result
    }

    /**
     * Revised Bangla Solar Calendar (Bangla Academy 2019 revision, official Bangladesh standard):
     * - Pohela Boishakh = April 14
     * - Months 1..6 (Boishakh..Ashwin): 31 days each
     * - Months 7..10 (Kartik..Magh): 30 days each
     * - Month 11 (Falgun): 29 days (30 in Gregorian leap years)
     * - Month 12 (Choitro): 30 days
     */
    fun toBangla(date: LocalDate): SecondaryDate {
        val key = date.toEpochDay()
        banglaCache[key]?.let { return it }

        val currentPohelaBoishakh = LocalDate.of(date.year, 4, 14)
        val boishakhStart: LocalDate
        val banglaYear: Int

        if (!date.isBefore(currentPohelaBoishakh)) {
            boishakhStart = currentPohelaBoishakh
            banglaYear = date.year - 593
        } else {
            boishakhStart = LocalDate.of(date.year - 1, 4, 14)
            banglaYear = date.year - 594
        }

        val falgunGregorianYear = boishakhStart.year + 1
        val isLeapYear = Year.isLeap(falgunGregorianYear.toLong())
        val monthLengths = intArrayOf(
            31, 31, 31, 31, 31, 31,
            30, 30, 30, 30,
            if (isLeapYear) 30 else 29,
            30
        )

        var remainingDays = ChronoUnit.DAYS.between(boishakhStart, date).toInt()
        var monthIndex = 0
        while (monthIndex < monthLengths.size - 1 && remainingDays >= monthLengths[monthIndex]) {
            remainingDays -= monthLengths[monthIndex]
            monthIndex++
        }

        val result = SecondaryDate(
            day = remainingDays + 1,
            monthName = banglaMonths[monthIndex],
            year = banglaYear,
            monthNumber = monthIndex + 1,
            scriptMonthName = banglaMonthsScript[monthIndex]
        )
        if (banglaCache.size < 2048) banglaCache[key] = result
        return result
    }

    fun getBanglaMonthStartGregorian(banglaYear: Int, monthNumber: Int): LocalDate {
        val startGregorianYear = banglaYear + 593
        val pohelaBoishakh = LocalDate.of(startGregorianYear, 4, 14)
        val falgunGregorianYear = startGregorianYear + 1
        val isLeap = Year.isLeap(falgunGregorianYear.toLong())
        val monthLengths = intArrayOf(
            31, 31, 31, 31, 31, 31,
            30, 30, 30, 30,
            if (isLeap) 30 else 29,
            30
        )
        var daysOffset = 0L
        for (i in 0 until (monthNumber - 1).coerceIn(0, 11)) {
            daysOffset += monthLengths[i]
        }
        return pohelaBoishakh.plusDays(daysOffset)
    }

    fun getBanglaMonthLength(banglaYear: Int, monthNumber: Int): Int {
        val startGregorianYear = banglaYear + 593
        val isLeap = Year.isLeap((startGregorianYear + 1).toLong())
        return when (monthNumber) {
            in 1..6 -> 31
            11 -> if (isLeap) 30 else 29
            else -> 30
        }
    }

    fun buildBanglaMonthBundle(
        banglaYear: Int,
        monthNumber: Int,
        weekStartDayValue: Int, // DayOfWeek.value (1=Mon..7=Sun)
        hijriOffsetDays: Int = 0
    ): BanglaMonthBundle {
        val m = monthNumber.coerceIn(1, 12)
        val firstGreg = getBanglaMonthStartGregorian(banglaYear, m)
        val length = getBanglaMonthLength(banglaYear, m)
        val lastGreg = firstGreg.plusDays((length - 1).toLong())

        val leadingOffset = (firstGreg.dayOfWeek.value - weekStartDayValue + 7) % 7
        val gridStart = firstGreg.minusDays(leadingOffset.toLong())
        val totalCells = if (leadingOffset + length > 35) 42 else 35

        val gridDays = (0 until totalCells).map { idx ->
            val gDate = gridStart.plusDays(idx.toLong())
            val bDate = toBangla(gDate)
            val hDate = toHijri(gDate, hijriOffsetDays)
            CulturalMonthDay(
                gregorianDate = gDate,
                dayOfMonth = bDate.day,
                banglaDate = bDate,
                hijriDate = hDate,
                inPrimaryMonth = bDate.year == banglaYear && bDate.monthNumber == m
            )
        }

        return BanglaMonthBundle(
            banglaYear = banglaYear,
            monthNumber = m,
            monthName = banglaMonths[m - 1],
            scriptMonthName = banglaMonthsScript[m - 1],
            seasonName = getBanglaSeason(m),
            lengthOfMonth = length,
            startGregorianDate = firstGreg,
            endGregorianDate = lastGreg,
            gridDays = gridDays
        )
    }

    fun buildHijriMonthBundle(
        hijriYear: Int,
        monthNumber: Int,
        weekStartDayValue: Int,
        hijriOffsetDays: Int = 0
    ): HijriMonthBundle {
        val m = monthNumber.coerceIn(1, 12)
        val firstHijri = HijrahChronology.INSTANCE.date(hijriYear, m, 1)
        val length = firstHijri.lengthOfMonth()
        val firstGreg = LocalDate.from(firstHijri).minusDays(hijriOffsetDays.toLong())
        val lastGreg = firstGreg.plusDays((length - 1).toLong())

        val leadingOffset = (firstGreg.dayOfWeek.value - weekStartDayValue + 7) % 7
        val gridStart = firstGreg.minusDays(leadingOffset.toLong())
        val totalCells = if (leadingOffset + length > 35) 42 else 35

        val gridDays = (0 until totalCells).map { idx ->
            val gDate = gridStart.plusDays(idx.toLong())
            val hDate = toHijri(gDate, hijriOffsetDays)
            val bDate = toBangla(gDate)
            CulturalMonthDay(
                gregorianDate = gDate,
                dayOfMonth = hDate.day,
                banglaDate = bDate,
                hijriDate = hDate,
                inPrimaryMonth = hDate.year == hijriYear && hDate.monthNumber == m
            )
        }

        return HijriMonthBundle(
            hijriYear = hijriYear,
            monthNumber = m,
            monthName = hijriMonths[m - 1],
            lengthOfMonth = length,
            startGregorianDate = firstGreg,
            endGregorianDate = lastGreg,
            gridDays = gridDays,
            scriptMonthName = hijriMonthsBangla[m - 1]
        )
    }
}
