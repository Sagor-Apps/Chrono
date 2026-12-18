package dev.sagor.chrono.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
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
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import java.time.format.DateTimeFormatter
import java.util.Locale

class TripleDateTodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TripleDateTodayWidget()
}

/**
 * Polished Chrono Today widget displaying Today's English, বাংলা (Bangla), and
 * Arabic (Hijri) dates in three luminous color-accented bento tiles.
 * Uses only Bangla and English text/numerals (zero Arabic script).
 */
class TripleDateTodayWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val snapshot = WidgetDataProvider.loadTripleTodaySnapshot(context, appWidgetId)

        provideContent {
            TripleDateTodayContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun TripleDateTodayContent(snapshot: WidgetTripleTodaySnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompactWidth = size.width < 250.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()

        val today = snapshot.today
        val weekdayEn = today.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
        val monthEn = today.format(DateTimeFormatter.ofPattern("MMMM", Locale.getDefault()))

        val openFullMonthIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "FULL_MONTH")
        }
        val openEnglishIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_CALENDAR_TAB)
            putExtra(MainActivity.EXTRA_CALENDAR_TAB, "ENGLISH")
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
                    .padding(12.dp)
            ) {
                // Header strip
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openFullMonthIntent))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = GlanceModifier
                                    .cornerRadius(7.dp)
                                    .background(tokens.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CHRONO TODAY",
                                    style = TextStyle(
                                        color = ColorProvider(tokens.accent),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = weekdayEn,
                                style = TextStyle(
                                    color = ColorProvider(tokens.textPrimary),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        val statusText = buildString {
                            append("${snapshot.todayEventCount} ev")
                            if (snapshot.todayPendingTaskCount > 0) {
                                append(" • ${snapshot.todayPendingTaskCount} tasks")
                            }
                            append(" • Moon ${snapshot.moonPhase.illuminationPercent}%")
                            if (!snapshot.nextEventTitle.isNullOrBlank() && !isCompactWidth) {
                                append(" • ${snapshot.nextEventTitle}")
                            }
                        }
                        Text(
                            text = statusText,
                            style = TextStyle(
                                color = ColorProvider(tokens.textMuted),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = GlanceModifier
                            .size(28.dp)
                            .cornerRadius(10.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(addEventIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(tokens.onAccent),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Three Bento Calendar Tiles
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tile 1: English
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .cornerRadius(16.dp)
                            .background(tokens.surfaceTile)
                            .clickable(actionStartActivity(openEnglishIntent))
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        horizontalAlignment = numHorizAlign,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .cornerRadius(2.dp)
                                .background(tokens.accent)
                        ) {}
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        Text(
                            text = "ENGLISH",
                            style = TextStyle(
                                color = ColorProvider(tokens.accent),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${today.dayOfMonth}",
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactWidth) 20.sp else 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = monthEn,
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${weekdayEn.take(3)} • ${today.year}",
                            style = TextStyle(
                                color = ColorProvider(tokens.textMuted),
                                fontSize = 8.sp,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    // Tile 2: বাংলা
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .cornerRadius(16.dp)
                            .background(tokens.surfaceTile)
                            .clickable(actionStartActivity(openBanglaIntent))
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        horizontalAlignment = numHorizAlign,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .cornerRadius(2.dp)
                                .background(tokens.secondaryAccent)
                        ) {}
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        Text(
                            text = "বাংলা",
                            style = TextStyle(
                                color = ColorProvider(tokens.secondaryAccent),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = SecondaryCalendarConverter.toBanglaDigits(snapshot.bangla.day),
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactWidth) 20.sp else 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = snapshot.bangla.scriptMonthName,
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${SecondaryCalendarConverter.toBanglaDigits(snapshot.bangla.year)} • ${snapshot.banglaWeekday.take(4)}",
                            style = TextStyle(
                                color = ColorProvider(tokens.textMuted),
                                fontSize = 8.sp,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    // Tile 3: Arabic (Hijri) in English text & numbers only
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .cornerRadius(16.dp)
                            .background(tokens.surfaceTile)
                            .clickable(actionStartActivity(openArabicIntent))
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        horizontalAlignment = numHorizAlign,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .cornerRadius(2.dp)
                                .background(tokens.tertiaryAccent)
                        ) {}
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        Text(
                            text = "HIJRI",
                            style = TextStyle(
                                color = ColorProvider(tokens.tertiaryAccent),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${snapshot.hijri.day}",
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactWidth) 20.sp else 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = snapshot.hijri.scriptMonthName,
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${snapshot.hijri.year} AH • ${snapshot.moonPhase.illuminationPercent}%",
                            style = TextStyle(
                                color = ColorProvider(tokens.textMuted),
                                fontSize = 8.sp,
                                textAlign = numTextAlign
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
