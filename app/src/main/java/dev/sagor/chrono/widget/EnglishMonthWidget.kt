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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.domain.calendar.CalendarMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val KEY_ENGLISH_MONTH_OFFSET = intPreferencesKey("english_month_offset")
private val PARAM_ENGLISH_DELTA = ActionParameters.Key<Int>("english_month_delta")

class EnglishMonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EnglishMonthWidget()
}

class EnglishMonthChangeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[PARAM_ENGLISH_DELTA] ?: 0
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (delta == 0) this[KEY_ENGLISH_MONTH_OFFSET] = 0
                else this[KEY_ENGLISH_MONTH_OFFSET] = (this[KEY_ENGLISH_MONTH_OFFSET] ?: 0) + delta
            }
        }
        EnglishMonthWidget().update(context, glanceId)
    }
}

class EnglishMonthWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val initialOffset = initialPrefs[KEY_ENGLISH_MONTH_OFFSET] ?: 0
        val initialSnapshot = WidgetDataProvider.loadMonthSnapshot(context, appWidgetId, initialOffset)

        provideContent {
            val prefs = currentState<Preferences>()
            val offset = prefs[KEY_ENGLISH_MONTH_OFFSET] ?: initialOffset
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

            EnglishMonthContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun EnglishMonthContent(snapshot: WidgetMonthSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompact = size.height < 210.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()

        val today = LocalDate.now()
        val grid = CalendarMath.buildMonthGrid(snapshot.yearMonth, config.weekStartDay)
        val weekdays = CalendarMath.orderedDaysOfWeek(config.weekStartDay)
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.getDefault())

        val openEnglishTabIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "ENGLISH")
        }

        val addTodayIntent = Intent(context, MainActivity::class.java).apply {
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
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openEnglishTabIntent))
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "ENGLISH CALENDAR",
                            style = TextStyle(
                                color = ColorProvider(tokens.accent),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = snapshot.yearMonth.format(monthFormatter),
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompact) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    val navBtnSize = if (isCompact) 36.dp else 40.dp
                    Box(
                        modifier = GlanceModifier
                            .size(navBtnSize)
                            .cornerRadius(navBtnSize / 2)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<EnglishMonthChangeAction>(
                                    actionParametersOf(PARAM_ENGLISH_DELTA to -1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("‹", style = TextStyle(color = ColorProvider(tokens.textPrimary), fontSize = if (isCompact) 20.sp else 22.sp, fontWeight = FontWeight.Bold))
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(navBtnSize)
                            .cornerRadius(navBtnSize / 2)
                            .background(tokens.surfaceTile)
                            .clickable(
                                actionRunCallback<EnglishMonthChangeAction>(
                                    actionParametersOf(PARAM_ENGLISH_DELTA to 1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("›", style = TextStyle(color = ColorProvider(tokens.textPrimary), fontSize = if (isCompact) 20.sp else 22.sp, fontWeight = FontWeight.Bold))
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    val addBtnSize = if (isCompact) 32.dp else 36.dp
                    Box(
                        modifier = GlanceModifier
                            .size(addBtnSize)
                            .cornerRadius(11.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(addTodayIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", style = TextStyle(color = ColorProvider(tokens.onAccent), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    }
                }

                Spacer(modifier = GlanceModifier.height(5.dp))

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
                            val itemCount = occs.size + dayTasks.size

                            val dayIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
                                putExtra(MainActivity.EXTRA_EPOCH_DAY, date.toEpochDay())
                            }

                            val circleSize = if (isCompact) 18.dp else 20.dp
                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .fillMaxHeight()
                                    .padding(1.dp)
                                    .cornerRadius(8.dp)
                                    .background(tokens.surfaceTile)
                                    .clickable(actionStartActivity(dayIntent))
                                    .padding(horizontal = 2.dp),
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
                                            fontSize = if (isCompact) 10.5.sp else 11.5.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                            textAlign = numTextAlign
                                        )
                                    )
                                }
                                if (itemCount > 0 && !isCompact) {
                                    Spacer(modifier = GlanceModifier.height(1.dp))
                                    val dotColor = occs.firstOrNull()?.let { Color(it.categoryColorArgb) }
                                        ?: Color(dayTasks.first().categoryColorArgb)
                                    Box(
                                        modifier = GlanceModifier
                                            .size(4.dp)
                                            .cornerRadius(2.dp)
                                            .background(dotColor)
                                    ) {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
