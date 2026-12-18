package dev.sagor.chrono.domain.calendar

import java.time.LocalDate
import java.time.chrono.JapaneseDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * 100% offline deterministic converter for additional world calendar systems:
 * - Persian (Solar Hijri / Jalali) using exact epoch-based leap cycle
 * - Indian National (Saka Samvat) solar calendar
 * - Japanese Imperial Era via java.time.chrono.JapaneseDate
 * - ISO-8601 Week Date
 * Strictly uses English and Bangla letters/numerals (zero Arabic script).
 */
object WorldCalendarConverter {

    private val persianMonths = arrayOf(
        "Farvardin", "Ordibehesht", "Khordad",
        "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar",
        "Dey", "Bahman", "Esfand"
    )

    private val persianMonthsBangla = arrayOf(
        "ফারভারদিন", "অর্দিবেহেশত", "খোরদাদ",
        "তির", "মোরদাদ", "শাহরিভার",
        "মেহর", "আবান", "আজার",
        "দেই", "বাহমান", "এসফান্দ"
    )

    private val sakaMonths = arrayOf(
        "Chaitra", "Vaishakha", "Jyaishtha",
        "Ashadha", "Shravana", "Bhadra",
        "Ashwin", "Kartika", "Agrahayana",
        "Pausha", "Magha", "Phalguna"
    )

    private val sakaMonthsBangla = arrayOf(
        "চৈত্র", "বৈশাখ", "জ্যৈষ্ঠ",
        "আষাঢ়", "শ্রাবণ", "ভাদ্র",
        "আশ্বিন", "কার্তিক", "অগ্রহায়ণ",
        "পৌষ", "মাঘ", "ফাল্গুন"
    )

    data class WorldCalendarDate(
        val year: Int,
        val month: Int,
        val day: Int,
        val monthName: String,
        val banglaMonthName: String,
        val eraLabel: String,
        val extraInfo: String = ""
    )

    data class WorldMonthCell(
        val gregorianDate: LocalDate,
        val dayNumber: Int,
        val inMonth: Boolean
    )

    data class WorldMonthBundle(
        val year: Int,
        val month: Int,
        val monthName: String,
        val banglaMonthName: String,
        val eraLabel: String,
        val cells: List<WorldMonthCell>
    )

    fun isPersianLeapYear(pYear: Int): Boolean {
        // 33-year Birashk cycle (valid cleanly across 1200..1600 SH / 1821..2221 CE)
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
            1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var bl = breaks[0]
        var jump = 0
        var leapJ = -14
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - bl
            if (pYear < jm) break
            leapJ += (jump / 33) * 8 + (jump % 33) / 4
            bl = jm
        }
        var n = pYear - bl
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return leap == 0
    }

    private val PERSIAN_EPOCH_1378_DAY = LocalDate.of(1999, 3, 21).toEpochDay()

    private fun persianNewYearEpochDay(pYear: Int): Long {
        var epochDay = PERSIAN_EPOCH_1378_DAY
        if (pYear >= 1378) {
            for (y in 1378 until pYear) {
                epochDay += 365L + if (isPersianLeapYear(y)) 1L else 0L
            }
        } else {
            for (y in 1377 downTo pYear) {
                epochDay -= 365L + if (isPersianLeapYear(y)) 1L else 0L
            }
        }
        return epochDay
    }

    fun toPersian(date: LocalDate): WorldCalendarDate {
        val targetDay = date.toEpochDay()
        var pYear = date.year - 621
        var yearStart = persianNewYearEpochDay(pYear)
        while (targetDay < yearStart) {
            pYear -= 1
            yearStart = persianNewYearEpochDay(pYear)
        }
        while (true) {
            val nextYearStart = yearStart + 365L + if (isPersianLeapYear(pYear)) 1L else 0L
            if (targetDay < nextYearStart) break
            pYear += 1
            yearStart = nextYearStart
        }

        val yday = (targetDay - yearStart).toInt() + 1
        val pMonth = if (yday <= 186) {
            ((yday - 1) / 31) + 1
        } else {
            ((yday - 187) / 30) + 7
        }
        val monthOffset = if (pMonth <= 6) (pMonth - 1) * 31 else 186 + (pMonth - 7) * 30
        val pDay = yday - monthOffset
        val isLeap = isPersianLeapYear(pYear)

        return WorldCalendarDate(
            year = pYear,
            month = pMonth,
            day = pDay,
            monthName = persianMonths.getOrElse(pMonth - 1) { "" },
            banglaMonthName = persianMonthsBangla.getOrElse(pMonth - 1) { "" },
            eraLabel = "Solar Hijri (SH)",
            extraInfo = if (isLeap) "Leap Year" else "Solar Year"
        )
    }

    fun persianToGregorian(pYear: Int, pMonth: Int, pDay: Int): LocalDate {
        val m = pMonth.coerceIn(1, 12)
        val maxD = getPersianMonthLength(pYear, m)
        val d = pDay.coerceIn(1, maxD)
        val yearStart = persianNewYearEpochDay(pYear)
        val monthOffset = if (m <= 6) (m - 1) * 31 else 186 + (m - 7) * 30
        return LocalDate.ofEpochDay(yearStart + monthOffset + (d - 1))
    }

    fun getPersianMonthLength(pYear: Int, pMonth: Int): Int = when {
        pMonth in 1..6 -> 31
        pMonth in 7..11 -> 30
        isPersianLeapYear(pYear) -> 30
        else -> 29
    }

    fun buildPersianMonthBundle(
        pYear: Int,
        pMonth: Int,
        weekStartDayValue: Int
    ): WorldMonthBundle {
        val m = pMonth.coerceIn(1, 12)
        val firstGreg = persianToGregorian(pYear, m, 1)
        val length = getPersianMonthLength(pYear, m)
        val leadingOffset = (firstGreg.dayOfWeek.value - weekStartDayValue + 7) % 7
        val gridStart = firstGreg.minusDays(leadingOffset.toLong())
        val totalCells = if (leadingOffset + length > 35) 42 else 35
        val cells = (0 until totalCells).map { idx ->
            val gDate = gridStart.plusDays(idx.toLong())
            val pDate = toPersian(gDate)
            WorldMonthCell(
                gregorianDate = gDate,
                dayNumber = pDate.day,
                inMonth = pDate.year == pYear && pDate.month == m
            )
        }
        return WorldMonthBundle(
            year = pYear,
            month = m,
            monthName = persianMonths[m - 1],
            banglaMonthName = persianMonthsBangla[m - 1],
            eraLabel = "Solar Hijri",
            cells = cells
        )
    }

    /**
     * Indian National Calendar (Saka Samvat):
     * 1 Chaitra starts March 22 (March 21 in Gregorian leap year).
     */
    fun toSaka(date: LocalDate): WorldCalendarDate {
        val gYear = date.year
        val isGLeap = date.isLeapYear
        val chaitraStart = LocalDate.of(gYear, 3, if (isGLeap) 21 else 22)
        val sakaYear: Int
        val startRef: LocalDate
        val chaitraLen: Int

        if (!date.isBefore(chaitraStart)) {
            sakaYear = gYear - 78
            startRef = chaitraStart
            chaitraLen = if (isGLeap) 31 else 30
        } else {
            val prevYear = gYear - 1
            val prevLeap = java.time.Year.isLeap(prevYear.toLong())
            sakaYear = prevYear - 78
            startRef = LocalDate.of(prevYear, 3, if (prevLeap) 21 else 22)
            chaitraLen = if (prevLeap) 31 else 30
        }

        val monthLengths = intArrayOf(chaitraLen, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 30)
        var rem = ChronoUnit.DAYS.between(startRef, date).toInt()
        var mIdx = 0
        while (mIdx < 11 && rem >= monthLengths[mIdx]) {
            rem -= monthLengths[mIdx]
            mIdx++
        }

        return WorldCalendarDate(
            year = sakaYear,
            month = mIdx + 1,
            day = rem + 1,
            monthName = sakaMonths[mIdx],
            banglaMonthName = sakaMonthsBangla[mIdx],
            eraLabel = "Saka Samvat"
        )
    }

    fun toJapaneseEra(date: LocalDate): WorldCalendarDate {
        val jp = JapaneseDate.from(date)
        val yearOfEra = jp.get(ChronoField.YEAR_OF_ERA)
        val era = jp.era
        val eraName = when (era.toString()) {
            "Reiwa" -> "Reiwa"
            "Heisei" -> "Heisei"
            "Showa" -> "Showa"
            "Taisho" -> "Taisho"
            "Meiji" -> "Meiji"
            else -> era.toString()
        }
        val monthName = date.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
        return WorldCalendarDate(
            year = yearOfEra,
            month = date.monthValue,
            day = date.dayOfMonth,
            monthName = monthName,
            banglaMonthName = monthName,
            eraLabel = eraName,
            extraInfo = "$eraName $yearOfEra"
        )
    }

    fun toIsoWeekSummary(date: LocalDate): String {
        val wf = WeekFields.ISO
        val week = date.get(wf.weekOfWeekBasedYear())
        val weekYear = date.get(wf.weekBasedYear())
        return "W${week.toString().padStart(2, '0')}-${date.dayOfWeek.value} • $weekYear"
    }
}
