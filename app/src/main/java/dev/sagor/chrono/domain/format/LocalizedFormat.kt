package dev.sagor.chrono.domain.format

import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.AppLanguage
import dev.sagor.chrono.domain.model.CalendarCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Single localization formatting helper for digits, dates, times, month names, weekday names,
 * and default category display names. Reuses [SecondaryCalendarConverter.toBanglaDigits]
 * whenever the active locale is Bangla.
 */
object LocalizedFormat {

    private val banglaMonthsGregorian = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val banglaMonthsGregorianShort = arrayOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
    )

    private val defaultCategoryBnMap = mapOf(
        "Personal" to "ব্যক্তিগত",
        "Work" to "কাজ",
        "Birthday" to "জন্মদিন",
        "Holiday" to "ছুটি"
    )

    fun isBangla(locale: Locale = Locale.getDefault()): Boolean =
        locale.language.equals("bn", ignoreCase = true)

    fun isBangla(appLanguage: AppLanguage, systemLocale: Locale = Locale.getDefault()): Boolean =
        when (appLanguage) {
            AppLanguage.BANGLA -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> isBangla(systemLocale)
        }

    fun number(value: Int, locale: Locale = Locale.getDefault()): String =
        if (isBangla(locale)) SecondaryCalendarConverter.toBanglaDigits(value) else value.toString()

    fun number(value: Long, locale: Locale = Locale.getDefault()): String {
        val raw = value.toString()
        return if (isBangla(locale)) digits(raw, locale) else raw
    }

    fun digits(text: String, locale: Locale = Locale.getDefault()): String {
        if (!isBangla(locale)) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '0'..'9') {
                sb.append(SecondaryCalendarConverter.toBanglaDigits(ch - '0'))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun monthName(month: Month, locale: Locale = Locale.getDefault(), short: Boolean = false): String {
        return if (isBangla(locale)) {
            if (short) banglaMonthsGregorianShort[month.value - 1]
            else banglaMonthsGregorian[month.value - 1]
        } else {
            month.getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, Locale.ENGLISH)
        }
    }

    fun monthName(monthNumber: Int, locale: Locale = Locale.getDefault(), short: Boolean = false): String {
        val m = Month.of(monthNumber.coerceIn(1, 12))
        return monthName(m, locale, short)
    }

    fun yearMonth(ym: YearMonth, locale: Locale = Locale.getDefault()): String =
        "${monthName(ym.month, locale)} ${number(ym.year, locale)}"

    fun weekdayName(dow: DayOfWeek, locale: Locale = Locale.getDefault(), short: Boolean = false): String {
        return if (isBangla(locale)) {
            if (short) SecondaryCalendarConverter.getBanglaWeekdayShort(dow)
            else SecondaryCalendarConverter.getBanglaWeekday(dow)
        } else {
            dow.getDisplayName(if (short) TextStyle.SHORT else TextStyle.FULL, Locale.ENGLISH)
        }
    }

    fun dateShort(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        "${number(date.dayOfMonth, locale)} ${monthName(date.month, locale, short = true)}"

    fun dateMedium(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        if (isBangla(locale)) {
            "${weekdayName(date.dayOfWeek, locale, short = true)}, ${number(date.dayOfMonth, locale)} ${monthName(date.month, locale, short = true)}"
        } else {
            "${weekdayName(date.dayOfWeek, locale, short = true)}, ${monthName(date.month, locale, short = true)} ${date.dayOfMonth}"
        }

    fun dateFull(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        if (isBangla(locale)) {
            "${weekdayName(date.dayOfWeek, locale, short = false)}, ${number(date.dayOfMonth, locale)} ${monthName(date.month, locale, short = false)} ${number(date.year, locale)}"
        } else {
            "${weekdayName(date.dayOfWeek, locale, short = false)}, ${monthName(date.month, locale, short = false)} ${date.dayOfMonth}, ${date.year}"
        }

    fun time(time: LocalTime, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        if (is24Hour) {
            val h = time.hour.toString().padStart(2, '0')
            val m = time.minute.toString().padStart(2, '0')
            return digits("$h:$m", locale)
        }
        val hour12 = when {
            time.hour == 0 -> 12
            time.hour > 12 -> time.hour - 12
            else -> time.hour
        }
        val min = time.minute.toString().padStart(2, '0')
        val period = if (isBangla(locale)) {
            when (time.hour) {
                in 4..5 -> "ভোর"
                in 6..11 -> "সকাল"
                in 12..14 -> "দুপুর"
                in 15..17 -> "বিকাল"
                in 18..19 -> "সন্ধ্যা"
                else -> "রাত"
            }
        } else {
            if (time.hour < 12) "AM" else "PM"
        }
        return if (isBangla(locale)) {
            "$period ${digits("$hour12:$min", locale)}"
        } else {
            "$hour12:$min $period"
        }
    }

    /**
     * Localizes built-in default category names strictly for display, leaving stored DB strings intact.
     */
    fun displayCategoryName(
        name: String,
        isDefault: Boolean,
        locale: Locale = Locale.getDefault()
    ): String {
        if (!isDefault || !isBangla(locale)) return name
        return defaultCategoryBnMap[name] ?: name
    }

    fun displayCategoryName(
        category: CalendarCategory,
        locale: Locale = Locale.getDefault()
    ): String = displayCategoryName(category.name, category.isDefault, locale)
}
