package dev.sagor.chrono.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.widget.WidgetUpdateCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class MidnightAlarmReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface MidnightReceiverEntryPoint {
        fun calendarRepository(): CalendarRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    MidnightReceiverEntryPoint::class.java
                )
                runCatching {
                    entryPoint.calendarRepository().rescheduleAllReminders()
                }.onFailure { err ->
                    Log.w(TAG, "Failed to reschedule reminders at midnight", err)
                }
                WidgetUpdateCoordinator.refreshAllWidgets(appContext)
                scheduleNextMidnight(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "MidnightAlarmReceiver"
        private const val REQUEST_CODE = 9901

        fun scheduleNextMidnight(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val nextMidnightMillis = LocalDate.now()
                .plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .plusSeconds(2)
                .toInstant()
                .toEpochMilli()

            val intent = Intent(context, MidnightAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Use setAndAllowWhileIdle for midnight widget refresh (no exact-alarm permission required)
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC,
                    nextMidnightMillis,
                    pendingIntent
                )
            } catch (se: SecurityException) {
                Log.w(TAG, "SecurityException scheduling midnight alarm", se)
            }
        }
    }
}
