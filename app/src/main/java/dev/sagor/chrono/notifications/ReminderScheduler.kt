package dev.sagor.chrono.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.recurrence.RecurrenceExpander
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager
) {
    companion object {
        private const val TAG = "ReminderScheduler"
        private const val PREFS_NAME = "chrono_alarm_registry"
        const val EXTRA_ITEM_TYPE = "extra_item_type"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_OCCURRENCE_EPOCH_DAY = "extra_occurrence_epoch_day"
        const val TYPE_EVENT = "event"
        const val TYPE_TASK = "task"
    }

    private val registryLock = Any()
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleEventReminders(event: CalendarEvent, categoryName: String) {
        cancelEventReminders(event.id)
        if (event.reminders.isEmpty()) return

        val planned = dev.sagor.chrono.domain.reminder.ReminderPlanner.planEventAlarms(
            event = event,
            categoryName = categoryName,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault()
        ).take(dev.sagor.chrono.domain.reminder.ReminderPlanner.MAX_TOTAL_ALARMS)

        val scheduledCodes = mutableSetOf<String>()
        for (alarm in planned) {
            scheduleAlarm(
                requestCode = alarm.requestCode,
                triggerAtMillis = alarm.triggerAtMillis,
                itemType = alarm.itemType,
                itemId = alarm.itemId,
                title = alarm.title,
                subtitle = alarm.subtitle,
                occurrenceEpochDay = alarm.occurrenceEpochDay
            )
            scheduledCodes.add(alarm.requestCode.toString())
        }
        if (scheduledCodes.isNotEmpty()) {
            saveRegisteredCodes(eventRegistryKey(event.id), scheduledCodes)
        }
    }

    fun cancelEventReminders(eventId: Long) {
        val codes = popRegisteredCodes(eventRegistryKey(eventId))
        for (codeStr in codes) {
            codeStr.toIntOrNull()?.let { cancelAlarm(it) }
        }
    }

    fun scheduleTaskReminder(task: CalendarTask) {
        cancelTaskReminder(task.id)
        val alarm = dev.sagor.chrono.domain.reminder.ReminderPlanner.planTaskAlarm(
            task = task,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault()
        ) ?: return

        scheduleAlarm(
            requestCode = alarm.requestCode,
            triggerAtMillis = alarm.triggerAtMillis,
            itemType = alarm.itemType,
            itemId = alarm.itemId,
            title = alarm.title,
            subtitle = alarm.subtitle,
            occurrenceEpochDay = alarm.occurrenceEpochDay
        )
        saveRegisteredCodes(taskRegistryKey(task.id), setOf(alarm.requestCode.toString()))
    }

    fun rescheduleAllBounded(
        events: List<Pair<CalendarEvent, String>>,
        tasks: List<CalendarTask>
    ) {
        // Cancel existing registered alarms first for idempotency
        for ((ev, _) in events) cancelEventReminders(ev.id)
        for (task in tasks) cancelTaskReminder(task.id)

        val planned = dev.sagor.chrono.domain.reminder.ReminderPlanner.planAll(
            events = events,
            tasks = tasks,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault(),
            maxAlarms = dev.sagor.chrono.domain.reminder.ReminderPlanner.MAX_TOTAL_ALARMS
        )

        val eventCodes = mutableMapOf<Long, MutableSet<String>>()
        val taskCodes = mutableMapOf<Long, MutableSet<String>>()
        for (alarm in planned) {
            scheduleAlarm(
                requestCode = alarm.requestCode,
                triggerAtMillis = alarm.triggerAtMillis,
                itemType = alarm.itemType,
                itemId = alarm.itemId,
                title = alarm.title,
                subtitle = alarm.subtitle,
                occurrenceEpochDay = alarm.occurrenceEpochDay
            )
            if (alarm.itemType == TYPE_EVENT) {
                eventCodes.getOrPut(alarm.itemId) { mutableSetOf() }.add(alarm.requestCode.toString())
            } else {
                taskCodes.getOrPut(alarm.itemId) { mutableSetOf() }.add(alarm.requestCode.toString())
            }
        }
        eventCodes.forEach { (id, codes) -> saveRegisteredCodes(eventRegistryKey(id), codes) }
        taskCodes.forEach { (id, codes) -> saveRegisteredCodes(taskRegistryKey(id), codes) }
    }

    fun cancelTaskReminder(taskId: Long) {
        val codes = popRegisteredCodes(taskRegistryKey(taskId))
        for (codeStr in codes) {
            codeStr.toIntOrNull()?.let { cancelAlarm(it) }
        }
    }

    private fun eventRegistryKey(eventId: Long) = "event_$eventId"
    private fun taskRegistryKey(taskId: Long) = "task_$taskId"

    private fun saveRegisteredCodes(key: String, codes: Set<String>) {
        synchronized(registryLock) {
            prefs.edit().putStringSet(key, codes.toSet()).apply()
        }
    }

    private fun popRegisteredCodes(key: String): Set<String> {
        synchronized(registryLock) {
            val existing = prefs.getStringSet(key, null)?.toSet().orEmpty()
            if (existing.isNotEmpty() || prefs.contains(key)) {
                prefs.edit().remove(key).apply()
            }
            return existing
        }
    }

    private fun scheduleAlarm(
        requestCode: Int,
        triggerAtMillis: Long,
        itemType: String,
        itemId: Long,
        title: String,
        subtitle: String,
        occurrenceEpochDay: Long
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ITEM_TYPE, itemType)
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_OCCURRENCE_EPOCH_DAY, occurrenceEpochDay)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing; falling back to inexact alarm", se)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm(requestCode: Int) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun buildRequestCode(type: String, id: Long, epochDay: Long, slot: Int): Int {
        var hash = type.hashCode()
        hash = 31 * hash + id.hashCode()
        hash = 31 * hash + epochDay.hashCode()
        hash = 31 * hash + slot
        return hash
    }
}
