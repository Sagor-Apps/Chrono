package dev.sagor.chrono.ui.home.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.ui.home.components.EmptyScheduleView
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TreeMap

@Composable
fun AgendaView(
    selectedDate: LocalDate,
    visibleYear: Int,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    overdueTasks: List<CalendarTask>,
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int = 0,
    is24Hour: Boolean,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onTaskToggle: (Long, Boolean) -> Unit,
    onRescheduleTaskTomorrow: (Long) -> Unit,
    onCreateEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val groupedDates = remember(occurrences, tasks, visibleYear) {
        val map = TreeMap<LocalDate, Pair<MutableList<EventOccurrence>, MutableList<CalendarTask>>>()
        occurrences.filter { it.occurrenceDate.year == visibleYear }.forEach { occ ->
            val entry = map.getOrPut(occ.occurrenceDate) { mutableListOf<EventOccurrence>() to mutableListOf() }
            entry.first.add(occ)
        }
        tasks.filter { it.dueDate.year == visibleYear }.forEach { task ->
            val entry = map.getOrPut(task.dueDate) { mutableListOf<EventOccurrence>() to mutableListOf() }
            entry.second.add(task)
        }
        map
    }

    val totalEventsInYear = remember(groupedDates) { groupedDates.values.sumOf { it.first.size } }
    val totalTasksInYear = remember(groupedDates) { groupedDates.values.sumOf { it.second.size } }

    // Calculate approximate list index of the first date >= selectedDate (or today) for quick jump
    val targetAnchorIndex = remember(groupedDates, overdueTasks.size, selectedDate) {
        var idx = 1 // summary header
        if (overdueTasks.isNotEmpty()) idx += 1 + overdueTasks.size
        val anchorDate = if (selectedDate.year == visibleYear) selectedDate else today
        for ((date, pair) in groupedDates) {
            if (!date.isBefore(anchorDate)) break
            idx += 1 + pair.first.size + pair.second.size
        }
        idx.coerceAtLeast(0)
    }

    LaunchedEffect(visibleYear) {
        if (groupedDates.isNotEmpty() && targetAnchorIndex > 1) {
            listState.scrollToItem(targetAnchorIndex)
        }
    }

    if (groupedDates.isEmpty() && overdueTasks.isEmpty()) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("agenda_empty_view"),
            contentPadding = PaddingValues(top = 24.dp, bottom = 28.dp)
        ) {
            item {
                EmptyScheduleView(
                    title = "No $visibleYear agenda yet",
                    subtitle = "All events and tasks across $visibleYear will appear grouped by date here.",
                    onCreateEvent = onCreateEvent
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .testTag("agenda_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "year_agenda_summary") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$visibleYear Full-Year Agenda",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$totalEventsInYear events • $totalTasksInYear tasks across ${groupedDates.size} days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        if (groupedDates.isNotEmpty()) {
                            Surface(
                                onClick = {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(targetAnchorIndex)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (overdueTasks.isNotEmpty()) {
                item(key = "overdue_header") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Overdue Tasks",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "${overdueTasks.size} pending",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                items(overdueTasks, key = { "overdue_${it.id}" }) { task ->
                    TaskAgendaCard(
                        task = task,
                        is24Hour = is24Hour,
                        onToggleComplete = { onTaskToggle(task.id, it) },
                        onClick = { onTaskClick(task) },
                        onRescheduleTomorrow = { onRescheduleTaskTomorrow(task.id) }
                    )
                }
            }

            groupedDates.forEach { (date, pair) ->
                val (dayEvents, dayTasks) = pair
                item(key = "header_${date}") {
                    val dayDelta = java.time.temporal.ChronoUnit.DAYS.between(today, date)
                    val relativeHint = when {
                        dayDelta == 0L -> "Today"
                        dayDelta == 1L -> "Tomorrow"
                        dayDelta == -1L -> "Yesterday"
                        dayDelta > 1L -> "In $dayDelta days"
                        else -> "${-dayDelta} days ago"
                    }
                    val dateTitle = date.format(dateFormatter)
                    val sec = SecondaryCalendarConverter.formatFull(date, secondaryCalendar, hijriOffsetDays)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dateTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (date == today) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onBackground
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (dayDelta) {
                                        0L -> MaterialTheme.colorScheme.primaryContainer
                                        1L -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Text(
                                        text = relativeHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when (dayDelta) {
                                            0L -> MaterialTheme.colorScheme.onPrimaryContainer
                                            1L -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (sec.isNotEmpty()) {
                                Text(
                                    text = sec,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "${dayEvents.size + dayTasks.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                items(
                    items = dayEvents,
                    key = { "agenda_occ_${it.eventId}_${it.occurrenceDate}_${it.startDateTime}_${it.title}" }
                ) { occ ->
                    EventAgendaCard(
                        occurrence = occ,
                        is24Hour = is24Hour,
                        onClick = { onEventClick(occ) }
                    )
                }
                items(
                    items = dayTasks,
                    key = { "agenda_task_${it.id}" }
                ) { task ->
                    TaskAgendaCard(
                        task = task,
                        is24Hour = is24Hour,
                        onToggleComplete = { onTaskToggle(task.id, it) },
                        onClick = { onTaskClick(task) },
                        onRescheduleTomorrow = { onRescheduleTaskTomorrow(task.id) }
                    )
                }
            }
        }
    }
}
