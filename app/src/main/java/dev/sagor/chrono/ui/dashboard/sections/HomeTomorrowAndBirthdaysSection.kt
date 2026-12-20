package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.dashboard.BirthdayEntry
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import java.util.Locale

private sealed interface TomorrowPreviewItem {
    data class Event(val occ: EventOccurrence) : TomorrowPreviewItem
    data class Task(val task: CalendarTask) : TomorrowPreviewItem
}

@Composable
fun HomeTomorrowSection(
    tomorrowOccurrences: List<EventOccurrence>,
    tomorrowTasks: List<CalendarTask>,
    is24Hour: Boolean,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenTomorrowInCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }

    val combined = buildList {
        tomorrowOccurrences.forEach { add(TomorrowPreviewItem.Event(it)) }
        tomorrowTasks.forEach { add(TomorrowPreviewItem.Task(it)) }
    }
    val visible = combined.take(4)
    val remaining = (combined.size - visible.size).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_tomorrow_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_tomorrow_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (remaining > 0) {
                Surface(
                    onClick = onOpenTomorrowInCalendar,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.home_tomorrow_more_fmt,
                            LocalizedFormat.number(remaining, locale)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        GlassCard(
            shape = RoundedCornerShape(20.dp),
            tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
            onClick = if (combined.isEmpty()) onOpenTomorrowInCalendar else null
        ) {
            if (combined.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_tomorrow_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visible.forEach { item ->
                        when (item) {
                            is TomorrowPreviewItem.Event -> {
                                val occ = item.occ
                                Surface(
                                    onClick = { if (!occ.isHoliday && occ.eventId > 0L) onOpenEventDetail(occ) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(occ.categoryColorArgb))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = occ.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (occ.isAllDay) stringResource(R.string.all_day)
                                            else LocalizedFormat.time(occ.startDateTime.toLocalTime(), is24Hour, locale),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            is TomorrowPreviewItem.Task -> {
                                val task = item.task
                                Surface(
                                    onClick = { onOpenTask(task.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(task.categoryColorArgb))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.home_task_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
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

@Composable
fun HomeBirthdaysSection(
    birthdays: List<BirthdayEntry>,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    if (birthdays.isEmpty()) return
    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_birthdays_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.home_birthdays_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        GlassCard(
            shape = RoundedCornerShape(20.dp),
            tintColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                birthdays.forEach { entry ->
                    val occ = entry.occurrence
                    val catColor = Color(occ.categoryColorArgb)
                    val readableColor = catColor.readableOnSurface(isDark)
                    val dayText = when (entry.daysUntil) {
                        0L -> stringResource(R.string.relative_today)
                        1L -> stringResource(R.string.relative_tomorrow)
                        else -> stringResource(
                            R.string.relative_in_days_fmt,
                            LocalizedFormat.number(entry.daysUntil, locale)
                        )
                    }

                    Surface(
                        onClick = { onOpenEventDetail(occ) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, catColor.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = if (isDark) 0.24f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🎂",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = occ.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.age != null) {
                                    Text(
                                        text = stringResource(
                                            R.string.home_age_years_fmt,
                                            LocalizedFormat.number(entry.age, locale)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = readableColor
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = catColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                            ) {
                                Text(
                                    text = dayText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = readableColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
