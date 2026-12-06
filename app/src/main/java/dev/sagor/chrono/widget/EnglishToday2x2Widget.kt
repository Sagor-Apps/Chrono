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
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import java.time.format.DateTimeFormatter
import java.util.Locale

class EnglishToday2x2WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EnglishToday2x2Widget()
}

/**
 * Clean 2x2 Home-screen widget that displays ONLY Today's English date
 * in a bold, large scale (Month, huge Day number, Weekday). No year clutter.
 */
class EnglishToday2x2Widget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val snapshot = WidgetDataProvider.loadEnglishTodaySnapshot(context, appWidgetId)

        provideContent {
            EnglishToday2x2Content(snapshot = snapshot)
        }
    }

    @Composable
    private fun EnglishToday2x2Content(snapshot: WidgetEnglishTodaySnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)
        val numHorizAlign = config.numberAlignment.toGlanceHorizontal()
        val numTextAlign = config.numberAlignment.toGlanceTextAlign()

        val isLargeScale = size.width >= 145.dp && size.height >= 145.dp
        val isCompactScale = size.width < 120.dp || size.height < 120.dp

        val today = snapshot.today
        val monthUpper = today.format(DateTimeFormatter.ofPattern("MMMM", Locale.getDefault())).uppercase(Locale.getDefault())
        val weekdayName = today.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))

        val openTodayIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, today.toEpochDay())
        }

        val dayFontSize = when {
            isCompactScale -> 44.sp
            isLargeScale -> 60.sp
            else -> 52.sp
        }
        val monthFontSize = when {
            isCompactScale -> 10.sp
            isLargeScale -> 13.sp
            else -> 11.5.sp
        }
        val weekdayFontSize = when {
            isCompactScale -> 11.sp
            isLargeScale -> 14.sp
            else -> 12.5.sp
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(26.dp)
                .background(tokens.borderRimColor)
                .padding(if (config.glassBorder) 1.5.dp else 0.dp)
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(25.dp)
                    .background(tokens.bgColor)
                    .clickable(actionStartActivity(openTodayIntent))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = numHorizAlign,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(tokens.accent)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = monthUpper,
                        style = TextStyle(
                            color = ColorProvider(tokens.onAccent),
                            fontSize = monthFontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = numTextAlign
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(if (isCompactScale) 2.dp else 4.dp))

                Text(
                    text = today.dayOfMonth.toString(),
                    style = TextStyle(
                        color = ColorProvider(tokens.textPrimary),
                        fontSize = dayFontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = numTextAlign
                    ),
                    modifier = GlanceModifier.fillMaxWidth(),
                    maxLines = 1
                )

                Text(
                    text = weekdayName,
                    style = TextStyle(
                        color = ColorProvider(tokens.textMuted),
                        fontSize = weekdayFontSize,
                        fontWeight = FontWeight.Medium,
                        textAlign = numTextAlign
                    ),
                    modifier = GlanceModifier.fillMaxWidth(),
                    maxLines = 1
                )
            }
        }
    }
}
