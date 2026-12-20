package dev.sagor.chrono.ui.home.views

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private val HOUR_HEIGHT_DP = 56.dp

@Composable
fun WeekView(
    selectedDate: LocalDate,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    weekStartDay: WeekStartDay,
    weekendDays: Set<DayOfWeek> = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
    is24Hour: Boolean,
    onDateSelected: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onCreateEventAtHour: (LocalDate, LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekDays = remember(selectedDate, weekStartDay) {
        CalendarMath.buildWeekDays(selectedDate, weekStartDay)
    }
    val today = remember { LocalDate.now() }
    val verticalScrollState = rememberScrollState()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        val targetPx = with(density) { (HOUR_HEIGHT_DP * 7).roundToPx() }
        verticalScrollState.scrollTo(targetPx)
    }

    val allDayByDate = remember(occurrences, weekDays) {
        weekDays.associateWith { d ->
            occurrences.filter { it.occurrenceDate == d && it.isAllDay }
        }
    }
    val timedByDate = remember(occurrences, weekDays) {
        weekDays.associateWith { d ->
            occurrences.filter { it.occurrenceDate == d && !it.isAllDay }
        }
    }
    val tasksByDate = remember(tasks, weekDays) {
        weekDays.associateWith { d -> tasks.filter { it.dueDate == d } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(46.dp))
                    weekDays.forEach { day ->
                        val isToday = day == today
                        val isSelected = day == selectedDate
                        val isWeekend = day.dayOfWeek in weekendDays
                        val primary = MaterialTheme.colorScheme.primary
                        val secondary = MaterialTheme.colorScheme.secondary
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (isWeekend && !isToday && !isSelected) {
                                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f))
                                    } else Modifier
                                )
                                .clickable { onDateSelected(day) }
                                .padding(vertical = 4.dp)
                                .testTag("week_header_day_${day}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isToday -> primary
                                    isWeekend -> secondary.copy(alpha = 0.9f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isToday -> Modifier.background(
                                                Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.85f)))
                                            )
                                            isSelected -> Modifier
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f))
                                                .border(1.5.dp, primary, CircleShape)
                                            else -> Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = CalendarDayNumberStyle.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        isToday -> MaterialTheme.colorScheme.onPrimary
                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                val hasAllDayOrTasks = weekDays.any {
                    allDayByDate[it].orEmpty().isNotEmpty() || tasksByDate[it].orEmpty().isNotEmpty()
                }
                if (hasAllDayOrTasks) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 46.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekDays.forEach { day ->
                            allDayByDate[day].orEmpty().forEach { occ ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(occ.categoryColorArgb).copy(alpha = 0.20f),
                                    modifier = Modifier.clickable { onEventClick(occ) }
                                ) {
                                    Text(
                                        text = "${day.dayOfMonth}: ${occ.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            tasksByDate[day].orEmpty().forEach { task ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.clickable { onTaskClick(task) }
                                ) {
                                    Text(
                                        text = "✓ ${task.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScrollState)
                .padding(horizontal = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.width(46.dp)) {
                        for (hour in 0..23) {
                            Box(
                                modifier = Modifier
                                    .height(HOUR_HEIGHT_DP)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Text(
                                    text = CalendarMath.formatTime(LocalTime.of(hour, 0), is24Hour)
                                        .replace(":00", ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(HOUR_HEIGHT_DP * 24)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (hour in 0..23) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(HOUR_HEIGHT_DP)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxSize()) {
                            weekDays.forEach { day ->
                                val isWeekend = day.dayOfWeek in weekendDays
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .then(
                                            if (isWeekend) {
                                                Modifier.background(
                                                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.35f)
                                                )
                                            } else Modifier
                                        )
                                        .border(
                                            width = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        for (hour in 0..23) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(HOUR_HEIGHT_DP)
                                                    .clickable {
                                                        onCreateEventAtHour(day, LocalTime.of(hour, 0))
                                                    }
                                            )
                                        }
                                    }

                                    val dayEvents = timedByDate[day].orEmpty()
                                dayEvents.forEach { occ ->
                                    val startTime = occ.startDateTime.toLocalTime()
                                    val durationMinutes = Duration.between(occ.startDateTime, occ.endDateTime)
                                        .toMinutes()
                                        .coerceIn(30L, 24 * 60L)
                                    val topOffsetDp = ((startTime.hour * 60 + startTime.minute) / 60f) * HOUR_HEIGHT_DP.value
                                    val heightDp = (durationMinutes / 60f) * HOUR_HEIGHT_DP.value
                                    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
                                    val accent = Color(occ.categoryColorArgb)
                                    val borderAccent = accent.readableOnSurface(isDark)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 1.5.dp)
                                            .offset(y = topOffsetDp.dp)
                                            .height(heightDp.dp.coerceAtLeast(24.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = if (isDark) 0.28f else 0.16f))
                                            .border(1.dp, borderAccent, RoundedCornerShape(8.dp))
                                            .clickable { onEventClick(occ) }
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = occ.title,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (day == today) {
                                    val now = LocalTime.now()
                                    val nowOffset = ((now.hour * 60 + now.minute) / 60f) * HOUR_HEIGHT_DP.value
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset(y = nowOffset.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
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
                        }
                    }
                }
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
