package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale

@Composable
fun HomeHighlightSection(
    countdownOccurrence: EventOccurrence?,
    nextUpOccurrence: EventOccurrence?,
    todayOccurrences: List<EventOccurrence>,
    todayTasks: List<CalendarTask>,
    overdueCount: Int,
    currentTime: LocalTime,
    is24Hour: Boolean,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasTodayActivity = todayOccurrences.isNotEmpty() || todayTasks.isNotEmpty()
    if (countdownOccurrence == null && !hasTodayActivity) return

    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        countdownOccurrence?.let { occ ->
            val nowZdt = ZonedDateTime.now()
            val countdownBadge = rememberCountdownBadge(nowZdt, occ, locale)
            val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
            val catColor = Color(occ.categoryColorArgb)
            val readableCatColor = catColor.readableOnSurface(isDark)

            GlassCard(
                shape = RoundedCornerShape(22.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                alpha = 0.92f,
                onClick = { onOpenEventDetail(occ) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dash_countdown_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(catColor.copy(alpha = if (isDark) 0.24f else 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SaxIcon(
                            resId = ChronoIcons.Countdown,
                            contentDescription = stringResource(R.string.home_countdown_label),
                            tint = readableCatColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_countdown_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = readableCatColor
                        )
                        Text(
                            text = occ.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(LocalizedFormat.dateMedium(occ.occurrenceDate, locale))
                                if (!occ.isAllDay) {
                                    append(" • ")
                                    append(LocalizedFormat.time(occ.startDateTime.toLocalTime(), is24Hour, locale))
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = countdownBadge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (hasTodayActivity) {
            val completedTasks = todayTasks.count { it.isCompleted }
            val totalTasks = todayTasks.size
            val taskProgress by animateFloatAsState(
                targetValue = if (totalTasks > 0) completedTasks.toFloat() / totalTasks.toFloat() else 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "dashboard_task_progress"
            )

            GlassCard(
                shape = RoundedCornerShape(24.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_overview_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (nextUpOccurrence != null) {
                                stringResource(R.string.home_today_highlight)
                            } else {
                                stringResource(R.string.home_today_summary)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = nextUpOccurrence?.title
                                ?: stringResource(
                                    R.string.home_events_tasks_summary_fmt,
                                    LocalizedFormat.number(todayOccurrences.size, locale),
                                    LocalizedFormat.number(totalTasks, locale)
                                ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = nextUpOccurrence?.let { occ ->
                                if (occ.isAllDay) stringResource(R.string.all_day)
                                else "${LocalizedFormat.time(occ.startDateTime.toLocalTime(), is24Hour, locale)} – " +
                                    LocalizedFormat.time(occ.endDateTime.toLocalTime(), is24Hour, locale)
                            } ?: if (overdueCount > 0) {
                                stringResource(
                                    R.string.home_overdue_pending_fmt,
                                    LocalizedFormat.number(overdueCount, locale)
                                )
                            } else {
                                stringResource(
                                    R.string.home_tasks_done_fmt,
                                    LocalizedFormat.number(completedTasks, locale),
                                    LocalizedFormat.number(totalTasks, locale)
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (totalTasks > 0) taskProgress else 1f },
                            modifier = Modifier.size(54.dp),
                            strokeWidth = 5.dp,
                            color = if (totalTasks > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        )
                        Text(
                            text = if (totalTasks > 0) {
                                "${LocalizedFormat.number(completedTasks, locale)}/${LocalizedFormat.number(totalTasks, locale)}"
                            } else {
                                stringResource(
                                    R.string.home_event_count_chip_fmt,
                                    LocalizedFormat.number(todayOccurrences.size, locale)
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCountdownBadge(now: ZonedDateTime, occ: EventOccurrence, locale: Locale): String {
    if (!occ.startDateTime.isAfter(now)) return stringResource(R.string.home_countdown_now)
    val dur = Duration.between(now, occ.startDateTime)
    val totalHours = dur.toHours()
    val days = dur.toDays()
    val remHours = totalHours % 24
    val remMinutes = dur.toMinutes() % 60
    return when {
        days > 0L -> if (remHours > 0L) {
            stringResource(
                R.string.home_countdown_days_hours_fmt,
                LocalizedFormat.number(days, locale),
                LocalizedFormat.number(remHours, locale)
            )
        } else {
            stringResource(R.string.home_countdown_days_fmt, LocalizedFormat.number(days, locale))
        }
        totalHours > 0L -> if (remMinutes > 0L) {
            stringResource(
                R.string.home_countdown_hours_mins_fmt,
                LocalizedFormat.number(totalHours, locale),
                LocalizedFormat.number(remMinutes, locale)
            )
        } else {
            stringResource(R.string.home_countdown_hours_fmt, LocalizedFormat.number(totalHours, locale))
        }
        else -> stringResource(
            R.string.home_countdown_mins_fmt,
            LocalizedFormat.number(remMinutes.coerceAtLeast(1L), locale)
        )
    }
}
