package dev.sagor.chrono.domain.reminder

import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.recurrence.RecurrenceExpander
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class PlannedAlarm(
    val requestCode: Int,
    val triggerAtMillis: Long,
    val itemType: String,
    val itemId: Long,
    val title: String,
    val subtitle: String,
    val occurrenceEpochDay: Long
)

/**
 * Pure-Kotlin alarm window planner.
 * Enforces a 45-day rolling window and a 400-alarm ceiling so AlarmManager limits
 * are never breached on any Android version. Deterministic request codes make
 * reschedules completely idempotent.
 */
object ReminderPlanner {

    const val WINDOW_DAYS: Long = 45L
    const val MAX_TOTAL_ALARMS: Int = 400
    const val TYPE_EVENT = "event"
    const val TYPE_TASK = "task"

    fun buildRequestCode(type: String, id: Long, epochDay: Long, slot: Int): Int {
        var hash = type.hashCode()
        hash = 31 * hash + id.hashCode()
        hash = 31 * hash + epochDay.hashCode()
        hash = 31 * hash + slot
        return hash
    }

    fun planEventAlarms(
        event: CalendarEvent,
        categoryName: String,
        today: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<PlannedAlarm> {
        if (event.reminders.isEmpty()) return emptyList()
        val isRecurring = event.recurrenceRule != null &&
            event.recurrenceRule.frequency != RecurrenceFrequency.NONE
        val rangeEnd = today.plusDays(WINDOW_DAYS)
        val effectiveEnd = if (isRecurring) rangeEnd else minOf(rangeEnd, maxOf(event.startDate.plusDays(1), today.plusDays(WINDOW_DAYS)))

        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = categoryName,
            categoryColorArgb = 0xFF3949AB,
            rangeStart = today.minusDays(1),
            rangeEnd = effectiveEnd,
            displayZone = zoneId
        )

        val result = ArrayList<PlannedAlarm>()
        for (occ in occurrences) {
            val baseTriggerZdt = if (occ.isAllDay) {
                ZonedDateTime.of(occ.occurrenceDate, LocalTime.of(9, 0), zoneId)
            } else {
                occ.startDateTime
            }
            for ((idx, reminder) in event.reminders.withIndex()) {
                val triggerMillis = baseTriggerZdt
                    .minusMinutes(reminder.minutesBefore.toLong())
                    .toInstant()
                    .toEpochMilli()
                if (triggerMillis <= nowMillis) continue
                if (triggerMillis > Instant.ofEpochMilli(nowMillis).plusSeconds(WINDOW_DAYS * 86_400L).toEpochMilli() && isRecurring) {
                    continue
                }
                val requestCode = buildRequestCode(TYPE_EVENT, event.id, occ.occurrenceDate.toEpochDay(), idx)
                val subtitle = buildString {
                    if (occ.isAllDay) append("All day")
                    else append(occ.startDateTime.toLocalTime().toString().take(5))
                    if (event.location.isNotBlank()) append(" • ${event.location}")
                }
                result.add(
                    PlannedAlarm(
                        requestCode = requestCode,
                        triggerAtMillis = triggerMillis,
                        itemType = TYPE_EVENT,
                        itemId = event.id,
                        title = event.title,
                        subtitle = subtitle,
                        occurrenceEpochDay = occ.occurrenceDate.toEpochDay()
                    )
                )
            }
        }
        return result.sortedBy { it.triggerAtMillis }
    }

    fun planTaskAlarm(
        task: CalendarTask,
        today: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PlannedAlarm? {
        val minutesBefore = task.reminderMinutesBefore ?: return null
        if (task.isCompleted) return null
        if (task.dueDate.isAfter(today.plusDays(WINDOW_DAYS))) return null

        val anchorTime = task.dueTime ?: LocalTime.of(9, 0)
        val triggerMillis = ZonedDateTime.of(task.dueDate, anchorTime, zoneId)
            .minusMinutes(minutesBefore.toLong())
            .toInstant()
            .toEpochMilli()
        if (triggerMillis <= nowMillis) return null

        val requestCode = buildRequestCode(TYPE_TASK, task.id, task.dueDate.toEpochDay(), 0)
        return PlannedAlarm(
            requestCode = requestCode,
            triggerAtMillis = triggerMillis,
            itemType = TYPE_TASK,
            itemId = task.id,
            title = "Task: ${task.title}",
            subtitle = "Priority: ${task.priority.displayName}",
            occurrenceEpochDay = task.dueDate.toEpochDay()
        )
    }

    /**
     * Plans a deduplicated, chronologically prioritized list capped at [maxAlarms] (default 400).
     */
    fun planAll(
        events: List<Pair<CalendarEvent, String>>,
        tasks: List<CalendarTask>,
        today: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxAlarms: Int = MAX_TOTAL_ALARMS
    ): List<PlannedAlarm> {
        val all = ArrayList<PlannedAlarm>()
        for ((ev, catName) in events) {
            all.addAll(planEventAlarms(ev, catName, today, nowMillis, zoneId))
        }
        for (task in tasks) {
            planTaskAlarm(task, today, nowMillis, zoneId)?.let { all.add(it) }
        }
        return all
            .distinctBy { it.requestCode }
            .sortedBy { it.triggerAtMillis }
            .take(maxAlarms.coerceAtLeast(0))
    }
}
