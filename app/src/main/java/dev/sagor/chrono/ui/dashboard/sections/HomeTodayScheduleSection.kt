package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import java.util.Locale

@Composable
fun HomeTodayScheduleSection(
    todayOccurrences: List<EventOccurrence>,
    todayTasks: List<CalendarTask>,
    doneCount: Int,
    totalCount: Int,
    is24Hour: Boolean,
    onOpenCalendar: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenTask: (Long) -> Unit,
    onToggleTask: (Long, Boolean) -> Unit,
    onRescheduleTaskTomorrow: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }

    val progress by animateFloatAsState(
        targetValue = if (totalCount > 0) (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "today_schedule_progress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_today_schedule_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.todays_schedule),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (totalCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.home_schedule_done_fmt,
                                LocalizedFormat.number(doneCount, locale),
                                LocalizedFormat.number(totalCount, locale)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Surface(
                onClick = onOpenCalendar,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.home_calendar_btn),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (todayOccurrences.isEmpty() && todayTasks.isEmpty()) {
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_schedule_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            todayOccurrences.forEach { occ ->
                EventAgendaCard(
                    occurrence = occ,
                    is24Hour = is24Hour,
                    onClick = { if (!occ.isHoliday && occ.eventId > 0L) onOpenEventDetail(occ) }
                )
            }
            todayTasks.forEach { task ->
                TaskAgendaCard(
                    task = task,
                    is24Hour = is24Hour,
                    onToggleComplete = { onToggleTask(task.id, it) },
                    onClick = { onOpenTask(task.id) },
                    onRescheduleTomorrow = { onRescheduleTaskTomorrow(task.id) }
                )
            }
        }
    }
}
