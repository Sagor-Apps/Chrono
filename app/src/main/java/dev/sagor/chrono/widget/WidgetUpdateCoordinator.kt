package dev.sagor.chrono.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdateCoordinator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun notifyDataChanged() {
        scope.launch {
            updateAllWidgets()
        }
    }

    suspend fun updateAllWidgets() {
        refreshAllWidgets(context)
    }

    companion object {
        suspend fun refreshAllWidgets(context: Context) {
            val widgets = listOf(
                SmallMonthWidget(),
                LargeMonthEventsWidget(),
                ScheduleAgendaWidget(),
                EnglishMonthWidget(),
                BanglaMonthWidget(),
                HijriMonthWidget(),
                TripleDateTodayWidget(),
                ClockWidget(),
                EventCountdownWidget(),
                EnglishToday2x2Widget()
            )
            coroutineScope {
                widgets.forEach { widget ->
                    launch {
                        runCatching {
                            widget.updateAll(context)
                        }.onFailure { e ->
                            Log.e("WidgetUpdateCoordinator", "Failed updating ${widget::class.simpleName}", e)
                        }
                    }
                }
            }
        }
    }
}
