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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import java.time.format.DateTimeFormatter
import java.util.Locale

class ScheduleAgendaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleAgendaWidget()
}

class ScheduleAgendaWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val snapshot = WidgetDataProvider.loadAgendaSnapshot(context, appWidgetId)

        provideContent {
            ScheduleAgendaContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun ScheduleAgendaContent(snapshot: WidgetAgendaSnapshot) {
        val context = LocalContext.current
        val size = LocalSize.current
        val config = snapshot.config
        val isCompactWidth = size.width < 230.dp
        val tokens = resolveWidgetVisualTokens(context, config, snapshot.accentPreset)

        val today = snapshot.today
        val banglaToday = SecondaryCalendarConverter.toBangla(today)
        val hijriToday = SecondaryCalendarConverter.toHijri(today, snapshot.hijriOffsetDays)
        val headerFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
            putExtra(MainActivity.EXTRA_EPOCH_DAY, today.toEpochDay())
        }

        val newEventIntent = Intent(context, MainActivity::class.java).apply {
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
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openAppIntent))
                    ) {
                        Text(
                            text = today.format(headerFormatter),
                            style = TextStyle(
                                color = ColorProvider(tokens.textPrimary),
                                fontSize = if (isCompactWidth) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (config.showSecondaryDate) {
                            Text(
                                text = "${SecondaryCalendarConverter.toBanglaDigits(banglaToday.day)} ${banglaToday.scriptMonthName} • ${hijriToday.day} ${hijriToday.scriptMonthName}",
                                style = TextStyle(
                                    color = ColorProvider(tokens.accent),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = GlanceModifier
                            .size(30.dp)
                            .cornerRadius(11.dp)
                            .background(tokens.accent)
                            .clickable(actionStartActivity(newEventIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            style = TextStyle(
                                color = ColorProvider(tokens.onAccent),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                if (snapshot.dayGroups.size == 1 &&
                    snapshot.dayGroups.first().occurrences.isEmpty() &&
                    snapshot.dayGroups.first().tasks.isEmpty()
                ) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius(16.dp)
                            .background(tokens.surfaceTile)
                            .clickable(actionStartActivity(newEventIntent))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Clear schedule ahead",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textPrimary),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = "Tap + to add an event or task",
                                style = TextStyle(
                                    color = ColorProvider(tokens.textMuted),
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                } else {
                    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                        items(items = snapshot.dayGroups, itemId = { it.date.toEpochDay() }) { group ->
                            val dateLabel = when (group.date) {
                                today -> "Today"
                                today.plusDays(1) -> "Tomorrow"
                                else -> group.date.format(headerFormatter)
                            }
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = dateLabel,
                                    style = TextStyle(
                                        color = ColorProvider(if (group.date == today) tokens.accent else tokens.textMuted),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = GlanceModifier.padding(bottom = 3.dp)
                                )

                                if (group.occurrences.isEmpty() && group.tasks.isEmpty()) {
                                    Box(
                                        modifier = GlanceModifier
                                            .fillMaxWidth()
                                            .cornerRadius(12.dp)
                                            .background(tokens.surfaceTile)
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "No events or tasks today",
                                            style = TextStyle(color = ColorProvider(tokens.textMuted), fontSize = 11.sp)
                                        )
                                    }
                                } else {
                                    group.occurrences.take(5).forEach { occ ->
                                        val itemColor = Color(occ.categoryColorArgb)
                                        val clickIntent = if (occ.isHoliday) {
                                            Intent(context, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_DAY)
                                                putExtra(MainActivity.EXTRA_EPOCH_DAY, occ.occurrenceDate.toEpochDay())
                                            }
                                        } else {
                                            Intent(context, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_EVENT)
                                                putExtra(MainActivity.EXTRA_EVENT_ID, occ.eventId)
                                                putExtra(MainActivity.EXTRA_EPOCH_DAY, occ.occurrenceDate.toEpochDay())
                                            }
                                        }
                                        Row(
                                            modifier = GlanceModifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp)
                                                .cornerRadius(12.dp)
                                                .background(tokens.surfaceTile)
                                                .clickable(actionStartActivity(clickIntent))
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .width(3.5.dp)
                                                    .height(22.dp)
                                                    .cornerRadius(2.dp)
                                                    .background(itemColor)
                                            ) {}
                                            Spacer(modifier = GlanceModifier.width(8.dp))
                                            Column(modifier = GlanceModifier.defaultWeight()) {
                                                Text(
                                                    text = occ.title,
                                                    style = TextStyle(
                                                        color = ColorProvider(tokens.textPrimary),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    maxLines = 1
                                                )
                                                val timeLabel = if (occ.isAllDay) "All day"
                                                else CalendarMath.formatTime(occ.startDateTime.toLocalTime(), snapshot.is24Hour)
                                                Text(
                                                    text = if (occ.location.isNotBlank()) "$timeLabel • ${occ.location}" else timeLabel,
                                                    style = TextStyle(color = ColorProvider(tokens.textMuted), fontSize = 10.sp),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }

                                    group.tasks.take(4).forEach { task ->
                                        val taskIntent = Intent(context, MainActivity::class.java).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_TASK)
                                            putExtra(MainActivity.EXTRA_TASK_ID, task.id)
                                        }
                                        Row(
                                            modifier = GlanceModifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp)
                                                .cornerRadius(12.dp)
                                                .background(tokens.surfaceTile)
                                                .clickable(actionStartActivity(taskIntent))
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .size(8.dp)
                                                    .cornerRadius(4.dp)
                                                    .background(Color(task.categoryColorArgb))
                                            ) {}
                                            Spacer(modifier = GlanceModifier.width(8.dp))
                                            Text(
                                                text = task.title,
                                                style = TextStyle(
                                                    color = ColorProvider(if (task.isCompleted) tokens.textMuted else tokens.textPrimary),
                                                    fontSize = 12.sp,
                                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                maxLines = 1,
                                                modifier = GlanceModifier.defaultWeight()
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
}
