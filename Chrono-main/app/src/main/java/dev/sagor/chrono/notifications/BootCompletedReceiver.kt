package dev.sagor.chrono.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.widget.WidgetUpdateCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun calendarRepository(): CalendarRepository
        fun widgetUpdateCoordinator(): WidgetUpdateCoordinator
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d("BootCompletedReceiver", "Received action: $action")
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    BootReceiverEntryPoint::class.java
                )
                entryPoint.calendarRepository().rescheduleAllReminders()
                entryPoint.widgetUpdateCoordinator().updateAllWidgets()
                MidnightAlarmReceiver.scheduleNextMidnight(appContext)
                MidnightWidgetWorker.schedulePeriodic(appContext)
            } catch (t: Throwable) {
                Log.e("BootCompletedReceiver", "Error handling $action", t)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
