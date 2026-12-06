package dev.sagor.chrono.ui.home.views

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_HOUR_HEIGHT = 64.dp

@Composable
fun DayView(
    selectedDate: LocalDate,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int = 0,
    is24Hour: Boolean,
    onDateSelected: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onTaskToggle: (Long, Boolean) -> Unit,
    onCreateEventAtHour: (LocalDate, LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val headerFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        val targetPx = with(density) { (DAY_HOUR_HEIGHT * 7).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    val dayOccurrences = remember(occurrences, selectedDate) {
        occurrences.filter { it.occurrenceDate == selectedDate }
    }
    val allDayEvents = remember(dayOccurrences) { dayOccurrences.filter { it.isAllDay } }
    val timedEvents = remember(dayOccurrences) { dayOccurrences.filter { !it.isAllDay } }
    val dayTasks = remember(tasks, selectedDate) { tasks.filter { it.dueDate == selectedDate } }

    Column(modifier = modifier.fillMaxSize()) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onDateSelected(selectedDate.minusDays(1)) }) {
                    SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous day")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = selectedDate.format(headerFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selectedDate == today) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    val sec = SecondaryCalendarConverter.formatFull(selectedDate, secondaryCalendar, hijriOffsetDays)
                    if (sec.isNotEmpty()) {
                        Text(
                            text = sec,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { onDateSelected(selectedDate.plusDays(1)) }) {
                    SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next day")
                }
            }
        }

        if (allDayEvents.isNotEmpty() || dayTasks.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allDayEvents.forEach { occ ->
                    EventAgendaCard(
                        occurrence = occ,
                        is24Hour = is24Hour,
                        onClick = { onEventClick(occ) }
                    )
                }
                dayTasks.forEach { task ->
                    TaskAgendaCard(
                        task = task,
                        is24Hour = is24Hour,
                        onToggleComplete = { onTaskToggle(task.id, it) },
                        onClick = { onTaskClick(task) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.width(58.dp)) {
                    for (hour in 0..23) {
                        Box(
                            modifier = Modifier
                                .height(DAY_HOUR_HEIGHT)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Text(
                                text = CalendarMath.formatTime(LocalTime.of(hour, 0), is24Hour),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(DAY_HOUR_HEIGHT * 24)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        for (hour in 0..23) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(DAY_HOUR_HEIGHT)
                                    .clickable {
                                        onCreateEventAtHour(selectedDate, LocalTime.of(hour, 0))
                                    }
                            ) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    timedEvents.forEach { occ ->
                        val startTime = occ.startDateTime.toLocalTime()
                        val endTime = occ.endDateTime.toLocalTime()
                        val durationMinutes = Duration.between(occ.startDateTime, occ.endDateTime)
                            .toMinutes()
                            .coerceIn(30L, 24 * 60L)
                        val topDp = ((startTime.hour * 60 + startTime.minute) / 60f) * DAY_HOUR_HEIGHT.value
                        val heightDp = (durationMinutes / 60f) * DAY_HOUR_HEIGHT.value
                        val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
                        val accent = Color(occ.categoryColorArgb)
                        val borderAccent = accent.readableOnSurface(isDark)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .offset(y = topDp.dp)
                                .height(heightDp.dp.coerceAtLeast(36.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onEventClick(occ) },
                            shape = RoundedCornerShape(14.dp),
                            color = accent.copy(alpha = if (isDark) 0.26f else 0.16f),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, borderAccent)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = occ.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(CalendarMath.formatTime(startTime, is24Hour))
                                        append(" – ")
                                        append(CalendarMath.formatTime(endTime, is24Hour))
                                        if (occ.location.isNotBlank()) append(" • ${occ.location}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (selectedDate == today) {
                        val now = LocalTime.now()
                        val nowOffset = ((now.hour * 60 + now.minute) / 60f) * DAY_HOUR_HEIGHT.value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = nowOffset.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(112.dp))
            }
        }
    }
}
