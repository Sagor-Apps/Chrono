package dev.sagor.chrono.ui.home.views

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.home.components.EmptyScheduleView
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val MONTH_PAGER_BASE_INDEX = 1200

@Composable
fun MonthView(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    weekStartDay: WeekStartDay,
    weekendDays: Set<DayOfWeek> = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int = 0,
    is24Hour: Boolean,
    isExpandedScreen: Boolean,
    onVisibleMonthChanged: (YearMonth) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onDateLongPressed: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onTaskToggle: (Long, Boolean) -> Unit,
    onRescheduleTaskTomorrow: (Long) -> Unit,
    onCreateEventForDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val anchorMonth = remember { YearMonth.now() }
    val targetPage = remember(visibleMonth) {
        val diff = ChronoUnit.MONTHS.between(anchorMonth, visibleMonth).toInt()
        (MONTH_PAGER_BASE_INDEX + diff).coerceIn(0, MONTH_PAGER_BASE_INDEX * 2)
    }
    val pagerState = rememberPagerState(
        initialPage = targetPage,
        pageCount = { MONTH_PAGER_BASE_INDEX * 2 + 1 }
    )

    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            if (kotlin.math.abs(pagerState.currentPage - targetPage) > 2) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                val ym = anchorMonth.plusMonths((page - MONTH_PAGER_BASE_INDEX).toLong())
                if (ym != visibleMonth) {
                    onVisibleMonthChanged(ym)
                }
            }
    }

    val occurrencesByDate = remember(occurrences) {
        occurrences.groupBy { it.occurrenceDate }
    }
    val tasksByDate = remember(tasks) {
        tasks.groupBy { it.dueDate }
    }

    val selectedOccurrences = occurrencesByDate[selectedDate].orEmpty()
    val selectedTasks = tasksByDate[selectedDate].orEmpty()

    if (isExpandedScreen) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .padding(bottom = 16.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    WeekdayHeaderRow(weekStartDay = weekStartDay, weekendDays = weekendDays)
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val pageMonth = anchorMonth.plusMonths((page - MONTH_PAGER_BASE_INDEX).toLong())
                        MonthGridPage(
                            yearMonth = pageMonth,
                            selectedDate = selectedDate,
                            occurrencesByDate = occurrencesByDate,
                            tasksByDate = tasksByDate,
                            weekStartDay = weekStartDay,
                            weekendDays = weekendDays,
                            secondaryCalendar = secondaryCalendar,
                            hijriOffsetDays = hijriOffsetDays,
                            onDateSelected = onDateSelected,
                            onDateLongPressed = onDateLongPressed
                        )
                    }
                }
            }

            SelectedDayAgendaPane(
                selectedDate = selectedDate,
                secondaryCalendar = secondaryCalendar,
                hijriOffsetDays = hijriOffsetDays,
                occurrences = selectedOccurrences,
                tasks = selectedTasks,
                is24Hour = is24Hour,
                onEventClick = onEventClick,
                onTaskClick = onTaskClick,
                onTaskToggle = onTaskToggle,
                onRescheduleTaskTomorrow = onRescheduleTaskTomorrow,
                onCreateEventForDate = { onCreateEventForDate(selectedDate) },
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                    WeekdayHeaderRow(weekStartDay = weekStartDay, weekendDays = weekendDays)
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (secondaryCalendar == SecondaryCalendarType.NONE) 292.dp else 334.dp)
                            .testTag("month_horizontal_pager")
                    ) { page ->
                        val pageMonth = anchorMonth.plusMonths((page - MONTH_PAGER_BASE_INDEX).toLong())
                        MonthGridPage(
                            yearMonth = pageMonth,
                            selectedDate = selectedDate,
                            occurrencesByDate = occurrencesByDate,
                            tasksByDate = tasksByDate,
                            weekStartDay = weekStartDay,
                            weekendDays = weekendDays,
                            secondaryCalendar = secondaryCalendar,
                            hijriOffsetDays = hijriOffsetDays,
                            onDateSelected = onDateSelected,
                            onDateLongPressed = onDateLongPressed
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SelectedDayAgendaPane(
                selectedDate = selectedDate,
                secondaryCalendar = secondaryCalendar,
                hijriOffsetDays = hijriOffsetDays,
                occurrences = selectedOccurrences,
                tasks = selectedTasks,
                is24Hour = is24Hour,
                onEventClick = onEventClick,
                onTaskClick = onTaskClick,
                onTaskToggle = onTaskToggle,
                onRescheduleTaskTomorrow = onRescheduleTaskTomorrow,
                onCreateEventForDate = { onCreateEventForDate(selectedDate) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun WeekdayHeaderRow(
    weekStartDay: WeekStartDay,
    weekendDays: Set<DayOfWeek>
) {
    val days = remember(weekStartDay) { CalendarMath.orderedDaysOfWeek(weekStartDay) }
    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEach { dow ->
            val isWeekend = dow in weekendDays
            Text(
                text = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isWeekend) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MonthGridPage(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    occurrencesByDate: Map<LocalDate, List<EventOccurrence>>,
    tasksByDate: Map<LocalDate, List<CalendarTask>>,
    weekStartDay: WeekStartDay,
    weekendDays: Set<DayOfWeek>,
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int,
    onDateSelected: (LocalDate) -> Unit,
    onDateLongPressed: (LocalDate) -> Unit
) {
    val cells = remember(yearMonth, weekStartDay) {
        CalendarMath.buildMonthGrid(yearMonth, weekStartDay)
    }
    val today = remember { LocalDate.now() }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        for (week in 0 until 6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (col in 0 until 7) {
                    val date = cells[week * 7 + col]
                    val inCurrentMonth = date.month == yearMonth.month
                    val isToday = date == today
                    val isSelected = date == selectedDate
                    val dayOccurrences = occurrencesByDate[date].orEmpty()
                    val dayTasks = tasksByDate[date].orEmpty()

                    MonthDayCell(
                        date = date,
                        inCurrentMonth = inCurrentMonth,
                        isToday = isToday,
                        isSelected = isSelected,
                        occurrences = dayOccurrences,
                        tasks = dayTasks,
                        isWeekend = date.dayOfWeek in weekendDays,
                        secondaryCalendar = secondaryCalendar,
                        hijriOffsetDays = hijriOffsetDays,
                        onClick = { onDateSelected(date) },
                        onLongClick = { onDateLongPressed(date) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthDayCell(
    date: LocalDate,
    inCurrentMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    isWeekend: Boolean,
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    val textColor = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        !inCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
        isWeekend -> secondary.copy(alpha = 0.9f)
        else -> MaterialTheme.colorScheme.onSurface
    }

    val secText = remember(date, secondaryCalendar, hijriOffsetDays) {
        if (secondaryCalendar == SecondaryCalendarType.NONE) ""
        else SecondaryCalendarConverter.formatShort(date, secondaryCalendar, hijriOffsetDays)
    }

    val circleSize = if (secondaryCalendar == SecondaryCalendarType.NONE) 32.dp else 28.dp

    Column(
        modifier = modifier
            .padding(1.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isWeekend && inCurrentMonth && !isToday && !isSelected) {
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f))
                } else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                contentDescription = "${date.dayOfMonth} ${date.month.name}, ${occurrences.size} events, ${tasks.size} tasks"
            }
            .testTag("month_day_${date}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Perfectly centered circular badge around the day number
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .then(
                    when {
                        isToday -> Modifier.background(primary)
                        isSelected -> Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f))
                            .border(1.5.dp, primary, CircleShape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = CalendarDayNumberStyle.copy(
                    fontSize = if (secondaryCalendar == SecondaryCalendarType.NONE) 13.5.sp else 12.5.sp,
                    lineHeight = if (secondaryCalendar == SecondaryCalendarType.NONE) 13.5.sp else 12.5.sp,
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = textColor,
                textAlign = TextAlign.Center
            )
        }

        if (secText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = secText,
                style = CalendarDayNumberStyle.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(5.dp)
        ) {
            occurrences.take(3).forEach { occ ->
                Box(
                    modifier = Modifier
                        .width(if (occurrences.size == 1 && tasks.isEmpty()) 11.dp else 4.5.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(occ.categoryColorArgb))
                )
            }
            if (tasks.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(MaterialTheme.colorScheme.tertiary)
                )
            }
        }
    }
}

@Composable
private fun SelectedDayAgendaPane(
    selectedDate: LocalDate,
    secondaryCalendar: SecondaryCalendarType,
    hijriOffsetDays: Int,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    is24Hour: Boolean,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onTaskToggle: (Long, Boolean) -> Unit,
    onRescheduleTaskTomorrow: (Long) -> Unit,
    onCreateEventForDate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()) }
    val secondaryFull = remember(selectedDate, secondaryCalendar, hijriOffsetDays) {
        SecondaryCalendarConverter.formatFull(selectedDate, secondaryCalendar, hijriOffsetDays)
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = selectedDate.format(headerFormatter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (secondaryFull.isNotEmpty()) {
                    Text(
                        text = secondaryFull,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val totalItems = occurrences.size + tasks.size
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
            ) {
                Text(
                    text = if (totalItems == 0) "Free day" else "$totalItems scheduled",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )

        if (occurrences.isEmpty() && tasks.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    EmptyScheduleView(
                        title = "Nothing scheduled",
                        subtitle = "Long-press any day or tap Add Event to plan your day.",
                        onCreateEvent = onCreateEventForDate
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = occurrences,
                    key = { "occ_${it.eventId}_${it.occurrenceDate}_${it.startDateTime}_${it.title}" }
                ) { occ ->
                    EventAgendaCard(
                        occurrence = occ,
                        is24Hour = is24Hour,
                        onClick = { onEventClick(occ) },
                        modifier = Modifier.animateItem()
                    )
                }
                items(
                    items = tasks,
                    key = { "task_${it.id}" }
                ) { task ->
                    TaskAgendaCard(
                        task = task,
                        is24Hour = is24Hour,
                        onToggleComplete = { checked -> onTaskToggle(task.id, checked) },
                        onClick = { onTaskClick(task) },
                        onRescheduleTomorrow = { onRescheduleTaskTomorrow(task.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
