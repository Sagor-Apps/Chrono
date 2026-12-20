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

/**
 * Structured alarm payload passed through PendingIntent extras so notification text
 * can be localized dynamically at fire time inside ReminderReceiver.
 */
data class PlannedAlarm(
    val requestCode: Int,
    val triggerAtMillis: Long,
    val itemType: String,
    val itemId: Long,
    val title: String,
    val isAllDay: Boolean,
    val startHour: Int,
    val startMinute: Int,
    val location: String,
    val priorityName: String,
    val occurrenceEpochDay: Long,
    val slot: Int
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
        var hash = 17
        hash = 31 * hash + type.hashCode()
        hash = 31 * hash + (id xor (id ushr 32)).toInt()
        hash = 31 * hash + (epochDay xor (epochDay ushr 32)).toInt()
        hash = 31 * hash + slot
        return hash
    }

    /**
     * Stable notification ID derived from (type, id, epochDay, slot) so distinct
     * occurrences or reminder slots never overwrite each other.
     */
    fun buildNotificationId(type: String, id: Long, epochDay: Long, slot: Int): Int {
        return buildRequestCode(type, id, epochDay, slot) and 0x7FFFFFFF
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
        val effectiveEnd = if (isRecurring) rangeEnd else minOf(
            rangeEnd,
            maxOf(event.startDate.plusDays(1), today.plusDays(WINDOW_DAYS))
        )

        val occurrences = RecurrenceExpander.expandSingleEvent(
            event = event,
            categoryName = categoryName,
            categoryColorArgb = 0xFF3949AB,
            rangeStart = today.minusDays(1),
            rangeEnd = effectiveEnd,
            displayZone = zoneId
        )

        val maxTriggerMillis = Instant.ofEpochMilli(nowMillis)
            .plusSeconds(WINDOW_DAYS * 86_400L)
            .toEpochMilli()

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
                if (triggerMillis > maxTriggerMillis) continue
                val startTime = occ.startDateTime.toLocalTime()
                val requestCode = buildRequestCode(TYPE_EVENT, event.id, occ.occurrenceDate.toEpochDay(), idx)
                result.add(
                    PlannedAlarm(
                        requestCode = requestCode,
                        triggerAtMillis = triggerMillis,
                        itemType = TYPE_EVENT,
                        itemId = event.id,
                        title = event.title,
                        isAllDay = occ.isAllDay,
                        startHour = startTime.hour,
                        startMinute = startTime.minute,
                        location = event.location,
                        priorityName = "",
                        occurrenceEpochDay = occ.occurrenceDate.toEpochDay(),
                        slot = idx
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
            title = task.title,
            isAllDay = task.dueTime == null,
            startHour = anchorTime.hour,
            startMinute = anchorTime.minute,
            location = "",
            priorityName = task.priority.name,
            occurrenceEpochDay = task.dueDate.toEpochDay(),
            slot = 0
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
