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
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val KEY_HIJRI_MONTH_OFFSET = intPreferencesKey("hijri_month_offset")
private val PARAM_HIJRI_DELTA = ActionParameters.Key<Int>("hijri_month_delta")

class HijriMonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HijriMonthWidget()
}

class HijriMonthChangeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[PARAM_HIJRI_DELTA] ?: 0
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (delta == 0) this[KEY_HIJRI_MONTH_OFFSET] = 0
                else this[KEY_HIJRI_MONTH_OFFSET] = (this[KEY_HIJRI_MONTH_OFFSET] ?: 0) + delta
            }
        }
        HijriMonthWidget().update(context, glanceId)
    }
}

/**
 * Full-month Arabic (Hijri) calendar widget rendered exclusively in English text & English numerals.
 */
class HijriMonthWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val initialOffset = initialPrefs[KEY_HIJRI_MONTH_OFFSET] ?: 0
        val initialSnapshot = WidgetDataProvider.loadHijriMonthSnapshot(context, appWidgetId, initialOffset)

        provideContent {
            val prefs = currentState<Preferences>()
            val offset = prefs[KEY_HIJRI_MONTH_OFFSET] ?: initialOffset
            var snapshot by remember { mutableStateOf(initialSnapshot) }
            var loadedOffset by remember { mutableIntStateOf(initialOffset) }

            LaunchedEffect(offset) {
                if (offset != loadedOffset) {
                    snapshot = withContext(Dispatchers.IO) {
                        WidgetDataProvider.loadHijriMonthSnapshot(context, appWidgetId, offset)
                    }
                    loadedOffset = offset
                }
            }

            HijriMonthContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun HijriMonthContent(snapshot: WidgetHijriMonthSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompact = size.height < 215.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()

        val today = LocalDate.now()
        val todayHijri = SecondaryCalendarConverter.toHijri(today, snapshot.hijriOffsetDays)
        val moon = SecondaryCalendarConverter.calculateMoonPhase(todayHijri.day)
        val bundle = snapshot.bundle
        val weekdays = CalendarMath.orderedDaysOfWeek(config.weekStartDay)
        val rows = bundle.gridDays.size / 7

        val openArabicTabIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "ARABIC")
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
                            .clickable(actionStartActivity(openArabicTabIntent))
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "ARABIC (HIJRI) • ${moon.name} (${moon.illuminationPercent}%)",
                            style = TextStyle(
                                color = ColorProvider(tokens.tertiaryAccent),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${bundle.scriptMonthName} • ${bundle.monthName}",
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
                                actionRunCallback<HijriMonthChangeAction>(
                                    actionParametersOf(PARAM_HIJRI_DELTA to -1)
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
                                actionRunCallback<HijriMonthChangeAction>(
                                    actionParametersOf(PARAM_HIJRI_DELTA to 1)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("›", style = TextStyle(color = ColorProvider(tokens.textPrimary), fontSize = if (isCompact) 20.sp else 22.sp, fontWeight = FontWeight.Bold))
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

                for (week in 0 until rows) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (col in 0 until 7) {
                            val cell = bundle.gridDays[week * 7 + col]
                            val isToday = cell.gregorianDate == today
                            val occs = snapshot.occurrencesByDate[cell.gregorianDate].orEmpty()
                            val dayTasks = snapshot.tasksByDate[cell.gregorianDate].orEmpty()
                            val hasItems = occs.isNotEmpty() || dayTasks.isNotEmpty()

                            val dayIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
                                putExtra(MainActivity.EXTRA_EPOCH_DAY, cell.gregorianDate.toEpochDay())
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
                                        .background(if (isToday) tokens.tertiaryAccent else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = TextStyle(
                                            color = ColorProvider(
                                                when {
                                                    isToday -> tokens.onTertiaryAccent
                                                    cell.inPrimaryMonth -> tokens.textPrimary
                                                    else -> tokens.textSubtle
                                                }
                                            ),
                                            fontSize = if (isCompact) 10.5.sp else 11.5.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                            textAlign = numTextAlign
                                        )
                                    )
                                }
                                if (!isCompact) {
                                    Text(
                                        text = "${cell.gregorianDate.dayOfMonth}",
                                        style = TextStyle(
                                            color = ColorProvider(
                                                when {
                                                    isToday -> tokens.tertiaryAccent
                                                    cell.inPrimaryMonth -> tokens.textMuted
                                                    else -> tokens.textSubtle
                                                }
                                            ),
                                            fontSize = 8.sp,
                                            textAlign = numTextAlign
                                        )
                                    )
                                }
                                if (hasItems && !isCompact) {
                                    Box(
                                        modifier = GlanceModifier
                                            .size(3.5.dp)
                                            .cornerRadius(2.dp)
                                            .background(tokens.tertiaryAccent)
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
