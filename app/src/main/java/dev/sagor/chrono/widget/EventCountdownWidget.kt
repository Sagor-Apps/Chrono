package dev.sagor.chrono.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import java.time.LocalDate

class EventCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EventCountdownWidget()
}

/**
 * Home-screen Event Countdown widget showing days/hours remaining until the user's
 * selected or nearest upcoming event.
 */
class EventCountdownWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val snapshot = WidgetDataProvider.loadCountdownSnapshot(context, appWidgetId)

        provideContent {
            EventCountdownContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun EventCountdownContent(snapshot: WidgetCountdownSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompact = size.width < 225.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()
        val today = LocalDate.now()

        val occ = snapshot.event
        val rawCategoryColor = occ?.let { Color(it.categoryColorArgb) } ?: tokens.accent
        val categoryAccent = occ?.let { resolveWidgetCategoryTextColor(it.categoryColorArgb, tokens.useDark) } ?: tokens.accent

        val addEventIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_NEW_EVENT)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, today.toEpochDay())
        }

        val openEventIntent = if (occ != null) {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_EVENT)
                putExtra(MainActivity.EXTRA_EVENT_ID, occ.eventId)
                putExtra(MainActivity.EXTRA_EPOCH_DAY, occ.occurrenceDate.toEpochDay())
            }
        } else {
            addEventIntent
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
                    .clickable(actionStartActivity(openEventIntent))
                    .padding(12.dp)
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(8.dp)
                            .cornerRadius(4.dp)
                            .background(categoryAccent)
                    ) {}
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "EVENT COUNTDOWN",
                        style = TextStyle(
                            color = ColorProvider(categoryAccent),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .cornerRadius(9.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(addEventIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(tokens.onAccent),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                if (occ == null) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(16.dp)
                            .background(tokens.surfaceTile)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No upcoming events",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textPrimary),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = "Tap + to add an event to count down",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left hero countdown badge
                        val bigNumber: String
                        val unitLabel: String
                        val subCounter: String
                        when {
                            snapshot.isHappeningNow -> {
                                bigNumber = "NOW"
                                unitLabel = "LIVE"
                                subCounter = "In progress"
                            }
                            snapshot.daysRemaining > 0L -> {
                                bigNumber = "${snapshot.daysRemaining}"
                                unitLabel = if (snapshot.daysRemaining == 1L) "DAY" else "DAYS"
                                subCounter = "${snapshot.hoursRemaining}h left"
                            }
                            snapshot.hoursRemaining > 0L -> {
                                bigNumber = "${snapshot.hoursRemaining}"
                                unitLabel = if (snapshot.hoursRemaining == 1L) "HOUR" else "HOURS"
                                subCounter = "${snapshot.minutesRemaining}m left"
                            }
                            else -> {
                                bigNumber = "${snapshot.minutesRemaining.coerceAtLeast(1L)}"
                                unitLabel = "MIN"
                                subCounter = "Starting soon"
                            }
                        }

                        Column(
                            modifier = GlanceModifier
                                .width(if (isCompact) 76.dp else 90.dp)
                                .fillMaxHeight()
                                .cornerRadius(18.dp)
                                .background(rawCategoryColor.copy(alpha = if (tokens.useDark) 0.24f else 0.14f))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = numHorizAlign,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bigNumber,
                                style = TextStyle(
                                    color = ColorProvider(categoryAccent),
                                    fontSize = if (bigNumber.length >= 3) 20.sp else 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = numTextAlign
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = unitLabel,
                                style = TextStyle(
                                    color = ColorProvider(categoryAccent),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = numTextAlign
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = subCounter,
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = numTextAlign
                                ),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = GlanceModifier.width(10.dp))

                        // Right event metadata
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .cornerRadius(18.dp)
                                .background(tokens.surfaceTile)
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = occ.title,
                                style = TextStyle(
                                    color = ColorProvider(tokens.textPrimary),
                                    fontSize = if (isCompact) 13.sp else 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 2
                            )
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            Text(
                                text = "${snapshot.dateLabel} • ${snapshot.timeLabel}",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                            if (!occ.location.isNullOrBlank()) {
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = occ.location,
                                    style = TextStyle(
                                        color = ColorProvider(categoryAccent),
                                        fontSize = 9.sp,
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
