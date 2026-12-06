package dev.sagor.chrono.domain.calendar

import dev.sagor.chrono.domain.model.EventOccurrence
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

data class FreeTimeSlot(
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime
) {
    val durationMinutes: Long
        get() = Duration.between(startTime, endTime).toMinutes()
}

/**
 * Pure offline algorithm that finds available free time slots on a given day
 * within [dayStart..dayEnd] by subtracting busy timed [EventOccurrence] intervals.
 */
object FreeSlotFinder {

    fun findFreeSlotsForDay(
        date: LocalDate,
        occurrences: List<EventOccurrence>,
        minDurationMinutes: Int = 60,
        dayStart: LocalTime = LocalTime.of(8, 0),
        dayEnd: LocalTime = LocalTime.of(21, 0)
    ): List<FreeTimeSlot> {
        val timedIntervals = occurrences
            .filter { it.occurrenceDate == date && !it.isAllDay }
            .map { occ ->
                val s = occ.startDateTime.toLocalTime().coerceIn(dayStart, dayEnd)
                val e = occ.endDateTime.toLocalTime().coerceIn(dayStart, dayEnd)
                s to e
            }
            .filter { (s, e) -> e.isAfter(s) }
            .sortedBy { it.first }

        // Merge overlapping busy intervals
        val mergedBusy = mutableListOf<Pair<LocalTime, LocalTime>>()
        for (interval in timedIntervals) {
            if (mergedBusy.isEmpty()) {
                mergedBusy += interval
            } else {
                val last = mergedBusy.last()
                if (!interval.first.isAfter(last.second)) {
                    val maxEnd = if (interval.second.isAfter(last.second)) interval.second else last.second
                    mergedBusy[mergedBusy.lastIndex] = last.first to maxEnd
                } else {
                    mergedBusy += interval
                }
            }
        }

        val freeSlots = mutableListOf<FreeTimeSlot>()
        var cursor = dayStart
        for ((busyStart, busyEnd) in mergedBusy) {
            if (busyStart.isAfter(cursor)) {
                val gap = Duration.between(cursor, busyStart).toMinutes()
                if (gap >= minDurationMinutes) {
                    freeSlots += FreeTimeSlot(date, cursor, busyStart)
                }
            }
            if (busyEnd.isAfter(cursor)) {
                cursor = busyEnd
            }
        }
        if (dayEnd.isAfter(cursor)) {
            val gap = Duration.between(cursor, dayEnd).toMinutes()
            if (gap >= minDurationMinutes) {
                freeSlots += FreeTimeSlot(date, cursor, dayEnd)
            }
        }
        return freeSlots
    }
}
