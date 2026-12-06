package dev.sagor.chrono.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val KEY_MONTH_OFFSET = intPreferencesKey("small_month_offset")
private val PARAM_DELTA = ActionParameters.Key<Int>("month_delta")

class SmallMonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallMonthWidget()
}

class SmallMonthChangeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[PARAM_DELTA] ?: 0
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (delta == 0) this[KEY_MONTH_OFFSET] = 0
                else this[KEY_MONTH_OFFSET] = (this[KEY_MONTH_OFFSET] ?: 0) + delta
            }
        }
        SmallMonthWidget().update(context, glanceId)
    }
}

class SmallMonthWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val initialOffset = initialPrefs[KEY_MONTH_OFFSET] ?: 0
        val initialSnapshot = WidgetDataProvider.loadMonthSnapshot(context, appWidgetId, initialOffset)

        provideContent {
            val prefs = currentState<Preferences>()
            val offset = prefs[KEY_MONTH_OFFSET] ?: initialOffset
            var snapshot by remember { mutableStateOf(initialSnapshot) }
            var loadedOffset by remember { mutableIntStateOf(initialOffset) }

            LaunchedEffect(offset) {
                if (offset != loadedOffset) {
                    snapshot = withContext(Dispatchers.IO) {
                        WidgetDataProvider.loadMonthSnapshot(context, appWidgetId, offset)
                    }
                    loadedOffset = offset
                }
            }

            SmallMonthContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun SmallMonthContent(snapshot: WidgetMonthSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompactHeight = size.height < 200.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()

        val today = LocalDate.now()
        val grid = CalendarMath.buildMonthGrid(snapshot.yearMonth, config.weekStartDay)
        val weekdays = CalendarMath.orderedDaysOfWeek(config.weekStartDay)
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.getDefault())
        val secondaryToday = if (config.showSecondaryDate) {
            val b = SecondaryCalendarConverter.toBangla(today)
            val h = SecondaryCalendarConverter.toHijri(today, snapshot.hijriOffsetDays)
            "${SecondaryCalendarConverter.toBanglaDigits(b.day)} ${b.scriptMonthName} • ${h.day} ${h.scriptMonthName}"
        } else ""

        val headerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, snapshot.yearMonth.atDay(1).toEpochDay())
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(24.dp)
                .background(tokens.borderRimColor)
                .padding(if (config.glassBorder) 1.5.dp else 0.dp)
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(23.dp)
                    .background(tokens.bgColor)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(headerIntent))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = snapshot.yearMonth.format(monthFormatter),
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactHeight) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (config.showSecondaryDate && !isCompactHeight && secondaryToday.isNotEmpty()) {
                            Text(
                                text = secondaryToday,
                                style = TextStyle(
                                    color = ColorProvider(tokens.accent),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    val navBtnSize = if (isCompactHeight) 36.dp else 40.dp
                    Box(
                        modifier = GlanceModifier
                            .size(navBtnSize)
                            .cornerRadius(navBtnSize / 2)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<SmallMonthChangeAction>(
                                    actionParametersOf(PARAM_DELTA to -1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "‹",
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactHeight) 20.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(navBtnSize)
                            .cornerRadius(navBtnSize / 2)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<SmallMonthChangeAction>(
                                    actionParametersOf(PARAM_DELTA to 1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "›",
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactHeight) 20.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    weekdays.forEach { dow ->
                        Text(
                            text = dow.getDisplayName(JavaTextStyle.NARROW, Locale.getDefault()),
                            style = TextStyle(
                                color = ColorProvider(tokens.textMuted),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(2.dp))

                val circleSize = if (isCompactHeight) 18.dp else 21.dp
                for (week in 0 until 6) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (col in 0 until 7) {
                            val date = grid[week * 7 + col]
                            val inMonth = date.month == snapshot.yearMonth.month
                            val isToday = date == today
                            val occs = snapshot.occurrencesByDate[date].orEmpty()
                            val dayTasks = snapshot.tasksByDate[date].orEmpty()
                            val hasItems = occs.isNotEmpty() || dayTasks.isNotEmpty()

                            val dayIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
                                putExtra(MainActivity.EXTRA_EPOCH_DAY, date.toEpochDay())
                            }

                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .padding(horizontal = 2.dp)
                                    .clickable(actionStartActivity(dayIntent)),
                                horizontalAlignment = numHorizAlign,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(circleSize)
                                        .cornerRadius(circleSize / 2)
                                        .background(if (isToday) tokens.accent else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = TextStyle(
                                            color = ColorProvider(
                                                when {
                                                    isToday -> tokens.onAccent
                                                    inMonth -> tokens.textPrimary
                                                    else -> tokens.textSubtle
                                                }
                                            ),
                                            fontSize = if (isCompactHeight) 11.sp else 12.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = numTextAlign
                                        )
                                    )
                                }

                                if (!isCompactHeight) {
                                    Spacer(modifier = GlanceModifier.height(1.dp))
                                    if (hasItems) {
                                        val dotColor = occs.firstOrNull()?.let { Color(it.categoryColorArgb) }
                                            ?: Color(dayTasks.first().categoryColorArgb)
                                        Box(
                                            modifier = GlanceModifier
                                                .size(4.dp)
                                                .cornerRadius(2.dp)
                                                .background(dotColor)
                                        ) {}
                                    } else {
                                        Spacer(modifier = GlanceModifier.height(4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
