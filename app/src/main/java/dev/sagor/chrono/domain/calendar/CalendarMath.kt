package dev.sagor.chrono.domain.calendar

import dev.sagor.chrono.domain.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object CalendarMath {

    private val timeFormatter12 = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val timeFormatter24 = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    /**
     * Returns the 7 days of the week in display order starting from [weekStartDay].
     */
    fun orderedDaysOfWeek(weekStartDay: WeekStartDay): List<DayOfWeek> {
        val start = weekStartDay.toJavaDayOfWeek()
        return (0 until 7).map { offset ->
            start.plus(offset.toLong())
        }
    }

    /**
     * Builds a fixed 42-cell (6 weeks x 7 days) month grid for smooth, consistent height paging.
     */
    fun buildMonthGrid(yearMonth: YearMonth, weekStartDay: WeekStartDay): List<LocalDate> {
        val firstOfMonth = yearMonth.atDay(1)
        val firstDayOfWeekValue = weekStartDay.toJavaDayOfWeek().value
        val diff = (firstOfMonth.dayOfWeek.value - firstDayOfWeekValue + 7) % 7
        val gridStart = firstOfMonth.minusDays(diff.toLong())
        return (0 until 42).map { offset ->
            gridStart.plusDays(offset.toLong())
        }
    }

    /**
     * Returns the 7 days of the week containing [anchorDate], ordered by [weekStartDay].
     */
    fun buildWeekDays(anchorDate: LocalDate, weekStartDay: WeekStartDay): List<LocalDate> {
        val startDayValue = weekStartDay.toJavaDayOfWeek().value
        val diff = (anchorDate.dayOfWeek.value - startDayValue + 7) % 7
        val weekStart = anchorDate.minusDays(diff.toLong())
        return (0 until 7).map { offset ->
            weekStart.plusDays(offset.toLong())
        }
    }

    fun formatTime(time: LocalTime, is24Hour: Boolean): String {
        return if (is24Hour) time.format(timeFormatter24) else time.format(timeFormatter12)
    }

    fun formatReminderOffset(minutesBefore: Int): String {
        return when {
            minutesBefore <= 0 -> "At time of event"
            minutesBefore < 60 -> "$minutesBefore min before"
            minutesBefore == 60 -> "1 hour before"
            minutesBefore < 1440 && minutesBefore % 60 == 0 -> "${minutesBefore / 60} hours before"
            minutesBefore == 1440 -> "1 day before"
            minutesBefore % 1440 == 0 -> "${minutesBefore / 1440} days before"
            else -> "$minutesBefore min before"
        }
    }
}
