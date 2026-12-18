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
import androidx.glance.layout.fillMaxHeight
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
import androidx.glance.text.TextDecoration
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

private val KEY_LARGE_MONTH_OFFSET = intPreferencesKey("large_month_offset")
private val PARAM_LARGE_DELTA = ActionParameters.Key<Int>("large_month_delta")

class LargeMonthEventsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeMonthEventsWidget()
}

class LargeMonthChangeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[PARAM_LARGE_DELTA] ?: 0
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (delta == 0) this[KEY_LARGE_MONTH_OFFSET] = 0
                else this[KEY_LARGE_MONTH_OFFSET] = (this[KEY_LARGE_MONTH_OFFSET] ?: 0) + delta
            }
        }
        LargeMonthEventsWidget().update(context, glanceId)
    }
}

/**
 * Full-month calendar widget with color-coded event & task chips inside each cell
 * (no agenda strip — all vertical space dedicated cleanly to the full month grid).
 */
class LargeMonthEventsWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val initialOffset = initialPrefs[KEY_LARGE_MONTH_OFFSET] ?: 0
        val initialSnapshot = WidgetDataProvider.loadMonthSnapshot(context, appWidgetId, initialOffset)

        provideContent {
            val prefs = currentState<Preferences>()
            val offset = prefs[KEY_LARGE_MONTH_OFFSET] ?: initialOffset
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

            LargeMonthContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun LargeMonthContent(snapshot: WidgetMonthSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val maxChipsPerDay = when {
            size.height >= 360.dp -> 4
            size.height >= 280.dp -> 3
            else -> 2
        }
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numBoxAlign = config.numberAlignment.toGlanceBoxAlignment()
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

        val newEventTodayIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_NEW_EVENT)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, today.toEpochDay())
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
                    .padding(10.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val openMonthIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
                        putExtra(MainActivity.EXTRA_CALENDAR_TAB, "FULL_MONTH")
                    }
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openMonthIntent))
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = snapshot.yearMonth.format(monthFormatter),
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (config.showSecondaryDate && secondaryToday.isNotEmpty()) {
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

                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .cornerRadius(19.dp)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<LargeMonthChangeAction>(
                                    actionParametersOf(PARAM_LARGE_DELTA to -1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "‹",
                            style = TextStyle(color = ColorProvider(tokens.textPrimary), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .cornerRadius(19.dp)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<LargeMonthChangeAction>(
                                    actionParametersOf(PARAM_LARGE_DELTA to 1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "›",
                            style = TextStyle(color = ColorProvider(tokens.textPrimary), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(34.dp)
                            .cornerRadius(11.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(newEventTodayIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(color = ColorProvider(tokens.onAccent), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    weekdays.forEach { dow ->
                        Text(
                            text = dow.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault()).take(3),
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

                Spacer(modifier = GlanceModifier.height(3.dp))

                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    for (week in 0 until 6) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                        ) {
                            for (col in 0 until 7) {
                                val date = grid[week * 7 + col]
                                val inMonth = date.month == snapshot.yearMonth.month
                                val isToday = date == today
                                val occs = snapshot.occurrencesByDate[date].orEmpty()
                                val dayTasks = snapshot.tasksByDate[date].orEmpty()
                                val totalCount = occs.size + dayTasks.size

                                val createDateIntent = Intent(context, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_NEW_EVENT)
                                    putExtra(MainActivity.EXTRA_EPOCH_DAY, date.toEpochDay())
                                }

                                Column(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxHeight()
                                        .padding(1.dp)
                                        .background(tokens.cellBorderColor.copy(alpha = 0.25f))
                                        .cornerRadius(6.dp)
                                        .clickable(actionStartActivity(createDateIntent))
                                        .padding(2.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Box(
                                        modifier = GlanceModifier.fillMaxWidth(),
                                        contentAlignment = numBoxAlign
                                    ) {
                                        Box(
                                            modifier = GlanceModifier
                                                .size(17.dp)
                                                .cornerRadius(8.5.dp)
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
                                                    fontSize = 9.5.sp,
                                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                                    textAlign = numTextAlign
                                                )
                                            )
                                        }
                                    }

                                    val shownCount = minOf(maxChipsPerDay, totalCount)
                                    val remaining = totalCount - shownCount

                                    occs.take(maxChipsPerDay).forEach { occ ->
                                        val detailIntent = if (occ.isHoliday) {
                                            Intent(context, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
                                                putExtra(MainActivity.EXTRA_EPOCH_DAY, date.toEpochDay())
                                            }
                                        } else {
                                            Intent(context, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_EVENT)
                                                putExtra(MainActivity.EXTRA_EVENT_ID, occ.eventId)
                                                putExtra(MainActivity.EXTRA_EPOCH_DAY, occ.occurrenceDate.toEpochDay())
                                            }
                                        }
                                        val (chipBg, chipFg) = resolveWidgetChipColors(occ.categoryColorArgb, tokens.useDark)
                                        Box(
                                            modifier = GlanceModifier
                                                .fillMaxWidth()
                                                .padding(top = 1.dp)
                                                .cornerRadius(4.dp)
                                                .background(chipBg)
                                                .clickable(actionStartActivity(detailIntent))
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = occ.title,
                                                style = TextStyle(
                                                    color = ColorProvider(chipFg),
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    val taskSlots = (maxChipsPerDay - occs.size).coerceAtLeast(0)
                                    dayTasks.take(taskSlots).forEach { task ->
                                        val taskIntent = Intent(context, MainActivity::class.java).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_TASK)
                                            putExtra(MainActivity.EXTRA_TASK_ID, task.id)
                                        }
                                        Box(
                                            modifier = GlanceModifier
                                                .fillMaxWidth()
                                                .padding(top = 1.dp)
                                                .cornerRadius(4.dp)
                                                .background(Color(task.categoryColorArgb).copy(alpha = 0.25f))
                                                .clickable(actionStartActivity(taskIntent))
                                                .padding(horizontal = 2.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = task.title,
                                                style = TextStyle(
                                                    color = ColorProvider(tokens.textPrimary),
                                                    fontSize = 8.sp,
                                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    if (remaining > 0) {
                                        Text(
                                            text = "+$remaining more",
                                            style = TextStyle(
                                                color = ColorProvider(tokens.textMuted),
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            maxLines = 1
                                        )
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
