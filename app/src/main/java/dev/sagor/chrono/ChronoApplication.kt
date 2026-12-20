package dev.sagor.chrono

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.notifications.MidnightAlarmReceiver
import dev.sagor.chrono.notifications.MidnightWidgetWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ChronoApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var repository: CalendarRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        createDefaultNotificationChannel()
        appScope.launch {
            MidnightAlarmReceiver.scheduleNextMidnight(this@ChronoApplication)
            MidnightWidgetWorker.schedulePeriodic(this@ChronoApplication)
            runCatching {
                repository.rescheduleAllReminders()
            }.onFailure { err ->
                Log.w("ChronoApplication", "Failed to reschedule reminders on app start", err)
            }
        }
    }

    private fun createDefaultNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "chrono_reminders_default"
        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_reminders_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
