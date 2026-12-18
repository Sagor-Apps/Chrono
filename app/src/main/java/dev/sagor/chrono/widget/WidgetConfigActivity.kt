package dev.sagor.chrono.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import dagger.hilt.android.AndroidEntryPoint
import dev.sagor.chrono.data.preferences.WidgetPreferencesStore
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.model.WidgetConfig
import dev.sagor.chrono.domain.model.WidgetNumberAlignment
import dev.sagor.chrono.domain.model.WidgetThemeMode
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.theme.ChronoTheme
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    @Inject
    lateinit var widgetPreferencesStore: WidgetPreferencesStore

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initial = widgetPreferencesStore.getConfig(appWidgetId)
        val providerClassName = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(appWidgetId)
            ?.provider
            ?.className
        val isCountdownWidget = providerClassName?.contains("EventCountdownWidgetReceiver") == true
        val isEnglishTodayWidget = providerClassName?.contains("EnglishToday2x2WidgetReceiver") == true
        val isClockWidget = providerClassName?.contains("ClockWidgetReceiver") == true
        val isTripleTodayWidget = providerClassName?.contains("TripleDateTodayWidgetReceiver") == true
        val supportsWeekStart = !isCountdownWidget && !isEnglishTodayWidget && !isClockWidget && !isTripleTodayWidget
        val supportsSecondaryHeader = !isCountdownWidget && !isEnglishTodayWidget && !isTripleTodayWidget

        setContent {
            val scope = rememberCoroutineScope()
            var opacity by remember { mutableFloatStateOf(initial.opacity) }
            var themeMode by remember { mutableStateOf(initial.themeMode) }
            var weekStartDay by remember { mutableStateOf(initial.weekStartDay) }
            var glassBorder by remember { mutableStateOf(initial.glassBorder) }
            var showSecondaryDate by remember { mutableStateOf(initial.showSecondaryDate) }
            var numberAlignment by remember { mutableStateOf(initial.numberAlignment) }
            var targetEventId by remember { mutableStateOf(initial.targetEventId) }
            var upcomingEvents by remember { mutableStateOf<List<EventOccurrence>>(emptyList()) }

            LaunchedEffect(isCountdownWidget) {
                if (isCountdownWidget) {
                    upcomingEvents = WidgetDataProvider.loadUpcomingEventsForConfig(this@WidgetConfigActivity)
                }
            }

            ChronoTheme {
                GlassBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                                title = {
                                    Text(
                                        text = "Configure Widget",
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            )
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Background Opacity: ${(opacity * 100).roundToInt()}%")
                                    Slider(
                                        value = opacity,
                                        onValueChange = { opacity = it },
                                        valueRange = 0.25f..1.0f
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Widget Theme")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        WidgetThemeMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = themeMode == mode,
                                                onClick = { themeMode = mode },
                                                label = { Text(mode.displayName) }
                                            )
                                        }
                                    }
                                }
                            }

                            if (isCountdownWidget) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Countdown Event")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(
                                                selected = targetEventId == null,
                                                onClick = { targetEventId = null },
                                                label = { Text("Next Upcoming (Auto)") }
                                            )
                                            upcomingEvents.forEach { occ ->
                                                FilterChip(
                                                    selected = targetEventId == occ.eventId,
                                                    onClick = { targetEventId = occ.eventId },
                                                    label = { Text(occ.title) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (supportsWeekStart) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Week Starts On")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            WeekStartDay.entries.forEach { day ->
                                                FilterChip(
                                                    selected = weekStartDay == day,
                                                    onClick = { weekStartDay = day },
                                                    label = { Text(day.displayName) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Number Alignment")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        WidgetNumberAlignment.entries.forEach { alignment ->
                                            FilterChip(
                                                selected = numberAlignment == alignment,
                                                onClick = { numberAlignment = alignment },
                                                label = { Text(alignment.displayName) }
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Glass border rim")
                                        Switch(checked = glassBorder, onCheckedChange = { glassBorder = it })
                                    }
                                    if (supportsSecondaryHeader) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Bangla & Hijri date header")
                                            Switch(checked = showSecondaryDate, onCheckedChange = { showSecondaryDate = it })
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    val config = WidgetConfig(
                                        appWidgetId = appWidgetId,
                                        opacity = opacity,
                                        themeMode = themeMode,
                                        weekStartDay = weekStartDay,
                                        showAgendaStrip = false,
                                        glassBorder = glassBorder,
                                        showSecondaryDate = showSecondaryDate,
                                        targetEventId = targetEventId,
                                        numberAlignment = numberAlignment
                                    )
                                    widgetPreferencesStore.saveConfig(config)
                                    scope.launch {
                                        val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                                        runCatching { SmallMonthWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { LargeMonthEventsWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { ScheduleAgendaWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { EnglishMonthWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { BanglaMonthWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { HijriMonthWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { TripleDateTodayWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { ClockWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { EventCountdownWidget().update(this@WidgetConfigActivity, glanceId) }
                                        runCatching { EnglishToday2x2Widget().update(this@WidgetConfigActivity, glanceId) }

                                        val resultValue = Intent().apply {
                                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                        }
                                        setResult(RESULT_OK, resultValue)
                                        finish()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text("Apply Widget Settings")
                            }
                        }
                    }
                }
            }
        }
    }
}
