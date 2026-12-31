package dev.sagor.chrono.domain.recurrence

import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.min

/**
 * Expands [CalendarEvent]s (including recurring and multi-day events) across [rangeStart..rangeEnd]
 * at query time without pre-storing every instance in SQLite.
 * Handles time zones and Daylight Saving Time transitions properly via [ZonedDateTime].
 */
object RecurrenceExpander {

    private const val MAX_SAFETY_ITERATIONS = 5000

    fun expandEvents(
        events: List<CalendarEvent>,
        categoriesById: Map<Long, CalendarCategory>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        displayZone: ZoneId = ZoneId.systemDefault()
    ): List<EventOccurrence> {
        if (rangeEnd.isBefore(rangeStart)) return emptyList()
        val result = mutableListOf<EventOccurrence>()
        for (event in events) {
            val category = categoriesById[event.categoryId]
            if (category != null && !category.isVisible) continue
            val catName = category?.name ?: "Personal"
            val catColor = category?.colorArgb ?: 0xFF3949AB
            result += expandSingleEvent(
                event = event,
                categoryName = catName,
                categoryColorArgb = catColor,
                rangeStart = rangeStart,
                rangeEnd = rangeEnd,
                displayZone = displayZone
            )
        }
        return result.sortedWith(compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime }))
    }

    fun expandSingleEvent(
        event: CalendarEvent,
        categoryName: String,
        categoryColorArgb: Long,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        displayZone: ZoneId = ZoneId.systemDefault()
    ): List<EventOccurrence> {
        val eventZone = runCatching { ZoneId.of(event.zoneId) }.getOrDefault(displayZone)
        val rule = event.recurrenceRule

        val baseStartZdt = if (event.isAllDay) {
            ZonedDateTime.of(event.startDate, LocalTime.MIDNIGHT, eventZone)
        } else {
            ZonedDateTime.of(event.startDate, event.startTime, eventZone)
        }
        val baseEndZdt = if (event.isAllDay) {
            ZonedDateTime.of(event.endDate, LocalTime.of(23, 59, 59), eventZone)
        } else {
            ZonedDateTime.of(event.endDate, event.endTime, eventZone)
        }
        val eventDuration = Duration.between(baseStartZdt, baseEndZdt).let {
            if (it.isNegative) Duration.ofHours(1) else it
        }
        val spanDays = ChronoUnit.DAYS.between(event.startDate, event.endDate).coerceAtLeast(0L)

        // Non-recurring event
        if (rule == null || rule.frequency == RecurrenceFrequency.NONE) {
            if (event.endDate.isBefore(rangeStart) || event.startDate.isAfter(rangeEnd)) {
                return emptyList()
            }
            val startInDisplay = baseStartZdt.withZoneSameInstant(displayZone)
            val endInDisplay = baseEndZdt.withZoneSameInstant(displayZone)

            val visibleStart = if (event.startDate.isBefore(rangeStart)) rangeStart else event.startDate
            val visibleEnd = if (event.endDate.isAfter(rangeEnd)) rangeEnd else event.endDate

            val occurrences = mutableListOf<EventOccurrence>()
            var day = visibleStart
            while (!day.isAfter(visibleEnd)) {
                occurrences += EventOccurrence(
                    eventId = event.id,
                    title = event.title,
                    description = event.description,
                    location = event.location,
                    occurrenceDate = day,
                    startDateTime = startInDisplay,
                    endDateTime = endInDisplay,
                    isAllDay = event.isAllDay,
                    categoryId = event.categoryId,
                    categoryName = categoryName,
                    categoryColorArgb = categoryColorArgb,
                    isRecurring = false,
                    reminders = event.reminders
                )
                day = day.plusDays(1)
            }
            return occurrences
        }

        // Recurring event expansion
        if (event.startDate.isAfter(rangeEnd)) return emptyList()

        val interval = rule.interval.coerceAtLeast(1)
        val untilDate = if (rule.endType == RecurrenceEndType.UNTIL_DATE && rule.untilEpochDay != null) {
            LocalDate.ofEpochDay(rule.untilEpochDay)
        } else null
        val maxCount = if (rule.endType == RecurrenceEndType.COUNT && rule.count != null) {
            rule.count.coerceAtLeast(1)
        } else Int.MAX_VALUE

        val effectiveEnd = if (untilDate != null && untilDate.isBefore(rangeEnd)) untilDate else rangeEnd
        val occurrenceStartDates = mutableListOf<LocalDate>()

        when (rule.frequency) {
            RecurrenceFrequency.DAILY -> {
                var current = event.startDate
                var generatedCount = 0
                if (current.isBefore(rangeStart) && rule.endType != RecurrenceEndType.COUNT) {
                    val daysBetween = ChronoUnit.DAYS.between(current, rangeStart)
                    val steps = (daysBetween / interval).coerceAtLeast(0)
                    current = current.plusDays(steps * interval)
                    while (current.isBefore(rangeStart)) {
                        current = current.plusDays(interval.toLong())
                    }
                }
                var iter = 0
                while (!current.isAfter(effectiveEnd) && generatedCount < maxCount && iter < MAX_SAFETY_ITERATIONS) {
                    iter++
                    if (!rule.exceptionEpochDays.contains(current.toEpochDay())) {
                        generatedCount++
                        if (!current.isBefore(rangeStart)) {
                            occurrenceStartDates += current
                        }
                    }
                    current = current.plusDays(interval.toLong())
                }
            }

            RecurrenceFrequency.WEEKLY, RecurrenceFrequency.CUSTOM -> {
                val targetDays = if (rule.daysOfWeek.isEmpty()) setOf(event.startDate.dayOfWeek) else rule.daysOfWeek
                // Walk week by week from event.startDate's Monday-aligned week or day-by-day within matching weeks
                val startWeekMonday = event.startDate.with(java.time.DayOfWeek.MONDAY)
                var weekOffset = 0L
                var generatedCount = 0
                var iter = 0

                if (rule.endType != RecurrenceEndType.COUNT && startWeekMonday.plusDays(6).isBefore(rangeStart)) {
                    val weeksBetween = ChronoUnit.WEEKS.between(startWeekMonday, rangeStart)
                    val steps = (weeksBetween / interval).coerceAtLeast(0)
                    weekOffset = steps * interval.toLong()
                }

                loop@ while (iter < MAX_SAFETY_ITERATIONS) {
                    iter++
                    val weekStart = startWeekMonday.plusWeeks(weekOffset)
                    if (weekStart.isAfter(effectiveEnd)) break

                    for (d in 0..6) {
                        val candidate = weekStart.plusDays(d.toLong())
                        if (candidate.isBefore(event.startDate)) continue
                        if (candidate.isAfter(effectiveEnd)) break@loop
                        if (candidate.dayOfWeek in targetDays && !rule.exceptionEpochDays.contains(candidate.toEpochDay())) {
                            generatedCount++
                            if (generatedCount > maxCount) break@loop
                            if (!candidate.isBefore(rangeStart)) {
                                occurrenceStartDates += candidate
                            }
                        }
                    }
                    weekOffset += interval.toLong()
                }
            }

            RecurrenceFrequency.MONTHLY -> {
                val targetDom = event.startDate.dayOfMonth
                var monthOffset = 0L
                var generatedCount = 0

                if (rule.endType != RecurrenceEndType.COUNT && event.startDate.isBefore(rangeStart)) {
                    val monthsBetween = ChronoUnit.MONTHS.between(
                        event.startDate.withDayOfMonth(1),
                        rangeStart.withDayOfMonth(1)
                    )
                    val steps = ((monthsBetween / interval) - 1).coerceAtLeast(0)
                    monthOffset = steps * interval.toLong()
                }

                var iter = 0
                while (iter < MAX_SAFETY_ITERATIONS) {
                    iter++
                    val baseMonth = event.startDate.withDayOfMonth(1).plusMonths(monthOffset)
                    val clampedDom = min(targetDom, baseMonth.lengthOfMonth())
                    val candidate = baseMonth.withDayOfMonth(clampedDom)
                    if (candidate.isAfter(effectiveEnd)) break
                    if (!candidate.isBefore(event.startDate) && !rule.exceptionEpochDays.contains(candidate.toEpochDay())) {
                        generatedCount++
                        if (generatedCount > maxCount) break
                        if (!candidate.isBefore(rangeStart)) {
                            occurrenceStartDates += candidate
                        }
                    }
                    monthOffset += interval.toLong()
                }
            }

            RecurrenceFrequency.YEARLY -> {
                val targetMonth = event.startDate.month
                val targetDom = event.startDate.dayOfMonth
                var yearOffset = 0L
                var generatedCount = 0
                var iter = 0
                while (iter < MAX_SAFETY_ITERATIONS) {
                    iter++
                    val targetYear = event.startDate.year + (yearOffset * interval).toInt()
                    val monthStart = LocalDate.of(targetYear, targetMonth, 1)
                    val candidate = monthStart.withDayOfMonth(min(targetDom, monthStart.lengthOfMonth()))
                    if (candidate.isAfter(effectiveEnd)) break
                    if (!candidate.isBefore(event.startDate) && !rule.exceptionEpochDays.contains(candidate.toEpochDay())) {
                        generatedCount++
                        if (generatedCount > maxCount) break
                        if (!candidate.isBefore(rangeStart)) {
                            occurrenceStartDates += candidate
                        }
                    }
                    yearOffset++
                }
            }

            RecurrenceFrequency.NONE -> Unit
        }

        val occurrences = mutableListOf<EventOccurrence>()
        for (occStartDate in occurrenceStartDates) {
            val occStartZdt = if (event.isAllDay) {
                ZonedDateTime.of(occStartDate, LocalTime.MIDNIGHT, eventZone)
            } else {
                ZonedDateTime.of(occStartDate, event.startTime, eventZone)
            }
            val occEndZdt = if (event.isAllDay) {
                ZonedDateTime.of(occStartDate.plusDays(spanDays), LocalTime.of(23, 59, 59), eventZone)
            } else {
                occStartZdt.plus(eventDuration)
            }
            val startDisplay = occStartZdt.withZoneSameInstant(displayZone)
            val endDisplay = occEndZdt.withZoneSameInstant(displayZone)

            for (dayOffset in 0..spanDays) {
                val day = occStartDate.plusDays(dayOffset)
                if (!day.isBefore(rangeStart) && !day.isAfter(rangeEnd)) {
                    occurrences += EventOccurrence(
                        eventId = event.id,
                        title = event.title,
                        description = event.description,
                        location = event.location,
                        occurrenceDate = day,
                        startDateTime = startDisplay,
                        endDateTime = endDisplay,
                        isAllDay = event.isAllDay,
                        categoryId = event.categoryId,
                        categoryName = categoryName,
                        categoryColorArgb = categoryColorArgb,
                        isRecurring = true,
                        reminders = event.reminders
                    )
                }
            }
        }
        return occurrences
    }
}
