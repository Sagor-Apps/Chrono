package dev.sagor.chrono.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.reminder.PlannedAlarm
import dev.sagor.chrono.domain.reminder.ReminderPlanner
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager
) {
    companion object {
        private const val TAG = "ReminderScheduler"
        const val PREFS_NAME = "chrono_alarm_registry"
        const val EXTRA_ITEM_TYPE = "extra_item_type"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_IS_ALL_DAY = "extra_is_all_day"
        const val EXTRA_START_HOUR = "extra_start_hour"
        const val EXTRA_START_MINUTE = "extra_start_minute"
        const val EXTRA_LOCATION = "extra_location"
        const val EXTRA_PRIORITY = "extra_priority"
        const val EXTRA_SLOT = "extra_slot"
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
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
    }

    /**
     * Cancels every alarm request code tracked in chrono_alarm_registry and clears the registry.
     */
    fun cancelAllRegistered() {
        val allCodes = synchronized(registryLock) {
            val codes = mutableSetOf<String>()
            prefs.all.values.forEach { value ->
                if (value is Set<*>) {
                    value.forEach { entry ->
                        if (entry is String) codes.add(entry)
                    }
                }
            }
            prefs.edit().clear().apply()
            codes
        }
        for (codeStr in allCodes) {
            codeStr.toIntOrNull()?.let { cancelAlarm(it) }
        }
    }

    fun scheduleEventReminders(event: CalendarEvent, categoryName: String) {
        cancelEventReminders(event.id)
        if (event.reminders.isEmpty()) return

        val planned = ReminderPlanner.planEventAlarms(
            event = event,
            categoryName = categoryName,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault()
        ).take(ReminderPlanner.MAX_TOTAL_ALARMS)

        val scheduledCodes = mutableSetOf<String>()
        for (alarm in planned) {
            if (scheduleAlarm(alarm)) {
                scheduledCodes.add(alarm.requestCode.toString())
            }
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
        val alarm = ReminderPlanner.planTaskAlarm(
            task = task,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault()
        ) ?: return

        if (scheduleAlarm(alarm)) {
            saveRegisteredCodes(taskRegistryKey(task.id), setOf(alarm.requestCode.toString()))
        }
    }

    fun rescheduleAllBounded(
        events: List<Pair<CalendarEvent, String>>,
        tasks: List<CalendarTask>
    ) {
        cancelAllRegistered()

        val planned = ReminderPlanner.planAll(
            events = events,
            tasks = tasks,
            today = LocalDate.now(),
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault(),
            maxAlarms = ReminderPlanner.MAX_TOTAL_ALARMS
        )

        val eventCodes = mutableMapOf<Long, MutableSet<String>>()
        val taskCodes = mutableMapOf<Long, MutableSet<String>>()
        for (alarm in planned) {
            if (scheduleAlarm(alarm)) {
                if (alarm.itemType == TYPE_EVENT) {
                    eventCodes.getOrPut(alarm.itemId) { mutableSetOf() }.add(alarm.requestCode.toString())
                } else {
                    taskCodes.getOrPut(alarm.itemId) { mutableSetOf() }.add(alarm.requestCode.toString())
                }
            }
        }
        synchronized(registryLock) {
            val editor = prefs.edit()
            eventCodes.forEach { (id, codes) -> editor.putStringSet(eventRegistryKey(id), codes.toSet()) }
            taskCodes.forEach { (id, codes) -> editor.putStringSet(taskRegistryKey(id), codes.toSet()) }
            editor.apply()
        }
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

    private fun scheduleAlarm(alarm: PlannedAlarm): Boolean {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ITEM_TYPE, alarm.itemType)
            putExtra(EXTRA_ITEM_ID, alarm.itemId)
            putExtra(EXTRA_TITLE, alarm.title)
            putExtra(EXTRA_IS_ALL_DAY, alarm.isAllDay)
            putExtra(EXTRA_START_HOUR, alarm.startHour)
            putExtra(EXTRA_START_MINUTE, alarm.startMinute)
            putExtra(EXTRA_LOCATION, alarm.location)
            putExtra(EXTRA_PRIORITY, alarm.priorityName)
            putExtra(EXTRA_SLOT, alarm.slot)
            putExtra(EXTRA_OCCURRENCE_EPOCH_DAY, alarm.occurrenceEpochDay)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarm.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    alarm.triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    alarm.triggerAtMillis,
                    pendingIntent
                )
            }
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing; falling back to inexact alarm", se)
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    alarm.triggerAtMillis,
                    pendingIntent
                )
                true
            } catch (fallbackSe: SecurityException) {
                Log.e(TAG, "Unable to schedule fallback alarm", fallbackSe)
                false
            }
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
        try {
            alarmManager.cancel(pendingIntent)
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException cancelling alarm $requestCode", se)
        } finally {
            pendingIntent.cancel()
        }
    }
}
