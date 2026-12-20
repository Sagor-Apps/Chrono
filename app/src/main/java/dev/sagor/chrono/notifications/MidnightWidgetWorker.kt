package dev.sagor.chrono.notifications

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.widget.WidgetUpdateCoordinator
import java.util.concurrent.TimeUnit

@HiltWorker
class MidnightWidgetWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: CalendarRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            runCatching {
                repository.rescheduleAllReminders()
            }.onFailure { err ->
                Log.w("MidnightWidgetWorker", "Failed to reschedule reminders in periodic worker", err)
            }
            WidgetUpdateCoordinator.refreshAllWidgets(applicationContext)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "chrono_periodic_widget_refresh"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<MidnightWidgetWorker>(
                6, TimeUnit.HOURS
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
