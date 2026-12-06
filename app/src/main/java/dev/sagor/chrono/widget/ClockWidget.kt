package dev.sagor.chrono.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import java.time.format.DateTimeFormatter
import java.util.Locale

class ClockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClockWidget()
}

/**
 * Cute live Clock widget combining Android TextClock with today's English,
 * বাংলা, and Hijri dates plus next upcoming event preview.
 */
class ClockWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val snapshot = WidgetDataProvider.loadClockSnapshot(context, appWidgetId)

        provideContent {
            CuteClockContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun CuteClockContent(snapshot: WidgetClockSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompact = size.width < 230.dp || size.height < 130.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)

        val today = snapshot.today
        val weekdayEn = today.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        val dateEn = today.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))

        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openBanglaIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "BANGLA")
        }
        val openArabicIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "ARABIC")
        }
        val addEventIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_NEW_EVENT)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, today.toEpochDay())
        }

        val clockRemoteViews = RemoteViews(context.packageName, R.layout.widget_cute_clock).apply {
            setTextColor(R.id.widget_clock_time, tokens.textPrimary.toArgb())
            setTextColor(R.id.widget_clock_ampm, tokens.accent.toArgb())
            if (snapshot.is24Hour) {
                setCharSequence(R.id.widget_clock_time, "setFormat12Hour", "HH:mm")
                setCharSequence(R.id.widget_clock_ampm, "setFormat12Hour", "")
            } else {
                setCharSequence(R.id.widget_clock_time, "setFormat12Hour", "h:mm")
                setCharSequence(R.id.widget_clock_ampm, "setFormat12Hour", "a")
            }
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
                    .clickable(actionStartActivity(openHomeIntent))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Top cute pill header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(10.dp)
                            .background(tokens.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$weekdayEn • $dateEn",
                            style = TextStyle(
                                color = ColorProvider(tokens.accent),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    if (!isCompact) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(10.dp)
                                .background(tokens.surfaceTile)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Moon ${snapshot.moonPhase.illuminationPercent}%",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                    }

                    Box(
                        modifier = GlanceModifier
                            .size(24.dp)
                            .cornerRadius(9.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(addEventIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(tokens.onAccent),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Center Hero Live TextClock + Next Event pill
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AndroidRemoteViews(remoteViews = clockRemoteViews)

                    Spacer(modifier = GlanceModifier.width(10.dp))

                    if (!snapshot.nextEventTitle.isNullOrBlank()) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(14.dp)
                                .background(tokens.surfaceTile)
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = snapshot.nextEventTimeLabel ?: "NEXT",
                                style = TextStyle(
                                    color = ColorProvider(tokens.accent),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = snapshot.nextEventTitle,
                                style = TextStyle(
                                    color = ColorProvider(tokens.textPrimary),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    } else {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(14.dp)
                                .background(tokens.surfaceTile)
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "CHRONO",
                                style = TextStyle(
                                    color = ColorProvider(tokens.accent),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "All clear today",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Bottom Cultural Date Pills (Bangla & Hijri in Bangla/English only)
                if (config.showSecondaryDate) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(12.dp)
                                .background(tokens.secondaryAccent.copy(alpha = 0.12f))
                                .clickable(actionStartActivity(openBanglaIntent))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${SecondaryCalendarConverter.toBanglaDigits(snapshot.bangla.day)} ${snapshot.bangla.scriptMonthName}",
                                style = TextStyle(
                                    color = ColorProvider(tokens.secondaryAccent),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = GlanceModifier.width(6.dp))

                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(12.dp)
                                .background(tokens.tertiaryAccent.copy(alpha = 0.12f))
                                .clickable(actionStartActivity(openArabicIntent))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${snapshot.hijri.day} ${snapshot.hijri.scriptMonthName}",
                                style = TextStyle(
                                    color = ColorProvider(tokens.tertiaryAccent),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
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
