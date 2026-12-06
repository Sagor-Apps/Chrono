package dev.sagor.chrono.ui.fullmonth

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.home.components.EmptyScheduleView
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

private const val FULL_MONTH_PAGER_BASE = 1200

enum class FullMonthCulturalOverlay(val label: String) {
    NONE("Off"),
    BANGLA("বাংলা"),
    HIJRI("Hijri"),
    BOTH("Bn + Hijri")
}

data class FullMonthUiState(
    val visibleMonth: YearMonth = YearMonth.now(),
    val occurrencesByDate: Map<LocalDate, List<EventOccurrence>> = emptyMap(),
    val tasksByDate: Map<LocalDate, List<CalendarTask>> = emptyMap(),
    val monthEventCount: Int = 0,
    val monthTaskCount: Int = 0,
    val preferences: UserPreferences = UserPreferences()
)

@HiltViewModel
class FullMonthViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _visibleMonth = MutableStateFlow(YearMonth.now())

    // Load a 3-month window so HorizontalPager neighbor pages already render smoothly mid-swipe
    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = _visibleMonth.flatMapLatest { ym ->
        val start = ym.minusMonths(1).atDay(1).minusDays(7)
        val end = ym.plusMonths(1).atEndOfMonth().plusDays(7)
        repository.observeOccurrencesInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tasksFlow = _visibleMonth.flatMapLatest { ym ->
        val start = ym.minusMonths(1).atDay(1).minusDays(7)
        val end = ym.plusMonths(1).atEndOfMonth().plusDays(7)
        repository.observeTasksInRange(start, end)
    }

    val uiState: StateFlow<FullMonthUiState> = combine(
        _visibleMonth,
        occurrencesFlow,
        tasksFlow,
        repository.preferences
    ) { ym, occs, tasks, prefs ->
        val mStart = ym.atDay(1)
        val mEnd = ym.atEndOfMonth()
        val occCount = occs.count { !it.occurrenceDate.isBefore(mStart) && !it.occurrenceDate.isAfter(mEnd) }
        val taskCount = tasks.count { !it.dueDate.isBefore(mStart) && !it.dueDate.isAfter(mEnd) }
        FullMonthUiState(
            visibleMonth = ym,
            occurrencesByDate = occs.groupBy { it.occurrenceDate },
            tasksByDate = tasks.groupBy { it.dueDate },
            monthEventCount = occCount,
            monthTaskCount = taskCount,
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FullMonthUiState())

    fun setVisibleMonth(yearMonth: YearMonth) {
        if (_visibleMonth.value != yearMonth) {
            _visibleMonth.value = yearMonth
        }
    }

    fun stepMonth(delta: Int) {
        _visibleMonth.value = _visibleMonth.value.plusMonths(delta.toLong())
    }

    fun jumpToToday() {
        _visibleMonth.value = YearMonth.now()
    }

    fun toggleTaskCompletion(taskId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(taskId, isCompleted)
        }
    }

    fun rescheduleTaskTomorrow(taskId: Long) {
        viewModelScope.launch {
            repository.rescheduleTaskTomorrow(taskId)
        }
    }
}

private data class FullMonthCellItem(
    val title: String,
    val color: Color,
    val isTask: Boolean,
    val isCompleted: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullMonthScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: FullMonthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var culturalOverlay by rememberSaveable { mutableStateOf(FullMonthCulturalOverlay.NONE) }
    val today = remember { LocalDate.now() }
    var selectedDate by rememberSaveable { mutableStateOf(today) }
    var sheetDate by remember { mutableStateOf<LocalDate?>(null) }

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM", Locale.getDefault()) }
    val dayHeaderFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()) }
    val weekStart = state.preferences.weekStartDay
    val weekdays = remember(weekStart) { CalendarMath.orderedDaysOfWeek(weekStart) }
    val hijriOffset = state.preferences.hijriOffsetDays
    val haptics = LocalHapticFeedback.current

    val anchorMonth = remember { YearMonth.now() }
    val targetPage = remember(state.visibleMonth) {
        val diff = ChronoUnit.MONTHS.between(anchorMonth, state.visibleMonth).toInt()
        (FULL_MONTH_PAGER_BASE + diff).coerceIn(0, FULL_MONTH_PAGER_BASE * 2)
    }
    val pagerState = rememberPagerState(
        initialPage = targetPage,
        pageCount = { FULL_MONTH_PAGER_BASE * 2 + 1 }
    )

    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            if (abs(pagerState.currentPage - targetPage) > 2) {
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
                val ym = anchorMonth.plusMonths((page - FULL_MONTH_PAGER_BASE).toLong())
                if (ym != state.visibleMonth) {
                    viewModel.setVisibleMonth(ym)
                }
            }
    }

    val monthSubtitle = remember(
        state.visibleMonth,
        state.monthEventCount,
        state.monthTaskCount,
        culturalOverlay,
        hijriOffset
    ) {
        when (culturalOverlay) {
            FullMonthCulturalOverlay.BANGLA -> {
                val startBn = SecondaryCalendarConverter.toBangla(state.visibleMonth.atDay(1))
                val endBn = SecondaryCalendarConverter.toBangla(state.visibleMonth.atEndOfMonth())
                if (startBn.monthName == endBn.monthName) {
                    "${startBn.scriptMonthName} ${SecondaryCalendarConverter.toBanglaDigits(startBn.year)}"
                } else {
                    "${startBn.scriptMonthName} – ${endBn.scriptMonthName} ${SecondaryCalendarConverter.toBanglaDigits(endBn.year)}"
                }
            }
            FullMonthCulturalOverlay.HIJRI -> {
                val startHj = SecondaryCalendarConverter.toHijri(state.visibleMonth.atDay(1), hijriOffset)
                val endHj = SecondaryCalendarConverter.toHijri(state.visibleMonth.atEndOfMonth(), hijriOffset)
                if (startHj.monthName == endHj.monthName) {
                    "${startHj.scriptMonthName} ${startHj.year} AH"
                } else {
                    "${startHj.scriptMonthName} – ${endHj.scriptMonthName} ${endHj.year} AH"
                }
            }
            FullMonthCulturalOverlay.BOTH -> {
                val startBn = SecondaryCalendarConverter.toBangla(state.visibleMonth.atDay(1))
                val endHj = SecondaryCalendarConverter.toHijri(state.visibleMonth.atEndOfMonth(), hijriOffset)
                "${startBn.scriptMonthName} • ${endHj.scriptMonthName} ${endHj.year} AH"
            }
            FullMonthCulturalOverlay.NONE -> {
                val evText = if (state.monthEventCount == 1) "1 event" else "${state.monthEventCount} events"
                val tkText = if (state.monthTaskCount == 1) "1 task" else "${state.monthTaskCount} tasks"
                if (state.monthEventCount == 0 && state.monthTaskCount == 0) {
                    "${state.visibleMonth.year} • Clear month"
                } else {
                    "${state.visibleMonth.year} • $evText, $tkText"
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("drawer_menu_button")
                    ) {
                        SaxIcon(
                            resId = ChronoIcons.Menu,
                            contentDescription = "Open navigation drawer",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = state.visibleMonth.format(monthFormatter),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = monthSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.stepMonth(-1) }, modifier = Modifier.testTag("full_month_prev")) {
                        SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                    }
                    Surface(
                        onClick = {
                            selectedDate = today
                            viewModel.jumpToToday()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("full_month_today")
                    ) {
                        Text(
                            text = today.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.stepMonth(1) }, modifier = Modifier.testTag("full_month_next")) {
                        SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onOpenSearch) {
                        SaxIcon(ChronoIcons.Search, contentDescription = "Search", modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(start = 2.dp, end = 2.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Sub-dates overlay switcher + Quick Add pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FullMonthCulturalOverlay.entries.forEach { mode ->
                        val selected = culturalOverlay == mode
                        FilterChip(
                            selected = selected,
                            onClick = { culturalOverlay = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("full_month_overlay_${mode.name.lowercase()}")
                        )
                    }
                }

                val quickAddDate = if (YearMonth.from(selectedDate) == state.visibleMonth) {
                    selectedDate
                } else {
                    state.visibleMonth.atDay(1)
                }
                Surface(
                    onClick = { onOpenEventEditor(null, quickAddDate, null) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("full_month_add_event")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SaxIcon(ChronoIcons.Add, contentDescription = "Add event", modifier = Modifier.size(14.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Full-screen swipeable calendar matrix card
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("full_month_grid_card"),
                shape = RoundedCornerShape(16.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                alpha = 0.90f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 3.dp, vertical = 5.dp)
                ) {
                    // Weekday row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    ) {
                        weekdays.forEach { dow ->
                            val isWeekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
                            Text(
                                text = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isWeekend) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) { page ->
                        val pageMonth = anchorMonth.plusMonths((page - FULL_MONTH_PAGER_BASE).toLong())
                        val pageGrid = remember(pageMonth, weekStart) {
                            val all42 = CalendarMath.buildMonthGrid(pageMonth, weekStart)
                            val hasMonthDayInRow6 = (35 until 42).any { all42[it].month == pageMonth.month }
                            if (hasMonthDayInRow6) all42 else all42.take(35)
                        }
                        val pageWeekRows = remember(pageGrid) { pageGrid.chunked(7) }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val rowCount = pageWeekRows.size.coerceAtLeast(5)
                            val approxRowHeight = (maxHeight - (3.dp * (rowCount - 1))) / rowCount
                            val maxChips = when {
                                approxRowHeight >= 112.dp -> 4
                                approxRowHeight >= 86.dp -> 3
                                approxRowHeight >= 66.dp -> 2
                                else -> 1
                            }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                pageWeekRows.forEach { week ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        week.forEach { date ->
                                            val inMonth = date.month == pageMonth.month
                                            val isToday = date == today
                                            val isSelected = date == selectedDate
                                            val dayOccs = state.occurrencesByDate[date].orEmpty()
                                            val dayTasks = state.tasksByDate[date].orEmpty()

                                            FullMonthDayCell(
                                                date = date,
                                                inMonth = inMonth,
                                                isToday = isToday,
                                                isSelected = isSelected,
                                                occurrences = dayOccs,
                                                tasks = dayTasks,
                                                maxChips = maxChips,
                                                overlay = culturalOverlay,
                                                hijriOffsetDays = hijriOffset,
                                                onClick = {
                                                    selectedDate = date
                                                    sheetDate = date
                                                },
                                                onLongClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    selectedDate = date
                                                    onOpenEventEditor(null, date, null)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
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

    sheetDate?.let { selectedDay ->
        val dayOccs = state.occurrencesByDate[selectedDay].orEmpty()
        val dayTasks = state.tasksByDate[selectedDay].orEmpty()
        val bangla = remember(selectedDay) { SecondaryCalendarConverter.toBangla(selectedDay) }
        val hijri = remember(selectedDay, hijriOffset) { SecondaryCalendarConverter.toHijri(selectedDay, hijriOffset) }
        val moon = remember(hijri.day) { SecondaryCalendarConverter.calculateMoonPhase(hijri.day) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { sheetDate = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedDay.format(dayHeaderFormatter),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${SecondaryCalendarConverter.toBanglaDigits(bangla.day)} ${bangla.scriptMonthName} • ${hijri.day} ${hijri.scriptMonthName} ${hijri.year} AH",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${moon.illuminationPercent}% Moon",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            sheetDate = null
                            onOpenEventEditor(null, selectedDay, null)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SaxIcon(ChronoIcons.CalendarAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Event")
                    }
                    OutlinedButton(
                        onClick = {
                            sheetDate = null
                            onOpenTaskEditor(null, selectedDay)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SaxIcon(ChronoIcons.TaskSquare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Task")
                    }
                }

                if (dayOccs.isEmpty() && dayTasks.isEmpty()) {
                    EmptyScheduleView(
                        title = "Free day",
                        subtitle = "Long-press any date in the grid to add an event fast."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(dayOccs, key = { "fm_occ_${it.eventId}_${it.startDateTime}_${it.title}" }) { occ ->
                            EventAgendaCard(
                                occurrence = occ,
                                is24Hour = state.preferences.is24HourFormat,
                                onClick = {
                                    sheetDate = null
                                    if (!occ.isHoliday && occ.eventId > 0L) onOpenEventDetail(occ)
                                }
                            )
                        }
                        items(dayTasks, key = { "fm_task_${it.id}" }) { task ->
                            TaskAgendaCard(
                                task = task,
                                is24Hour = state.preferences.is24HourFormat,
                                onToggleComplete = { viewModel.toggleTaskCompletion(task.id, it) },
                                onClick = {
                                    sheetDate = null
                                    onOpenTaskEditor(task.id, null)
                                },
                                onRescheduleTomorrow = { viewModel.rescheduleTaskTomorrow(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullMonthDayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    occurrences: List<EventOccurrence>,
    tasks: List<CalendarTask>,
    maxChips: Int,
    overlay: FullMonthCulturalOverlay,
    hijriOffsetDays: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    val cellBg = when {
        isToday -> primary.copy(alpha = 0.12f)
        isSelected && inMonth -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
        inMonth && isWeekend -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
        inMonth -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.60f)
        else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.18f)
    }

    val borderModifier = when {
        isToday -> Modifier.border(1.4.dp, primary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
        isSelected -> Modifier.border(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
        else -> Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
    }

    val subDateLabel = remember(date, overlay, hijriOffsetDays) {
        when (overlay) {
            FullMonthCulturalOverlay.NONE -> ""
            FullMonthCulturalOverlay.BANGLA ->
                SecondaryCalendarConverter.toBanglaDigits(SecondaryCalendarConverter.toBangla(date).day)
            FullMonthCulturalOverlay.HIJRI ->
                SecondaryCalendarConverter.toHijri(date, hijriOffsetDays).day.toString()
            FullMonthCulturalOverlay.BOTH -> {
                val bn = SecondaryCalendarConverter.toBanglaDigits(SecondaryCalendarConverter.toBangla(date).day)
                val hj = SecondaryCalendarConverter.toHijri(date, hijriOffsetDays).day
                "$bn/$hj"
            }
        }
    }

    val itemSummary = remember(date, occurrences, tasks) {
        val count = occurrences.size + tasks.size
        if (count == 0) "$date" else "$date, $count items"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cellBg)
            .then(borderModifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = itemSummary }
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .testTag("full_month_cell_$date"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Day number + optional Bangla/Arabic sub-date
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isToday) primary else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = CalendarDayNumberStyle.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 10.5.sp,
                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = when {
                        isToday -> MaterialTheme.colorScheme.onPrimary
                        inMonth && isWeekend -> MaterialTheme.colorScheme.secondary
                        inMonth -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                    }
                )
            }
            if (subDateLabel.isNotEmpty()) {
                Text(
                    text = subDateLabel,
                    style = CalendarDayNumberStyle.copy(fontSize = 8.sp, lineHeight = 8.sp),
                    color = if (inMonth) primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    maxLines = 1
                )
            }
        }

        // Event & Task chips with crisp category-tinted background + left accent bar
        val combinedItems = remember(occurrences, tasks) {
            occurrences.map { FullMonthCellItem(it.title, Color(it.categoryColorArgb), isTask = false, isCompleted = false) } +
                tasks.map { FullMonthCellItem(it.title, Color(it.categoryColorArgb), isTask = true, isCompleted = it.isCompleted) }
        }
        val visibleItems = combinedItems.take(maxChips)
        val overflowCount = (combinedItems.size - maxChips).coerceAtLeast(0)

        visibleItems.forEach { item ->
            val chipTint = item.color.copy(
                alpha = when {
                    !inMonth -> 0.10f
                    item.isCompleted -> 0.10f
                    else -> 0.18f
                }
            )
            val barColor = item.color.copy(
                alpha = if (!inMonth || item.isCompleted) 0.42f else 0.95f
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(chipTint)
                    .padding(end = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(11.dp)
                        .background(barColor)
                )
                Spacer(modifier = Modifier.width(2.5.dp))
                Text(
                    text = if (item.isTask) {
                        if (item.isCompleted) "✓ ${item.title}" else "• ${item.title}"
                    } else {
                        item.title
                    },
                    fontSize = 8.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        !inMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                        item.isCompleted -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }
        }

        if (overflowCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(primary.copy(alpha = 0.12f))
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = "+$overflowCount more",
                    fontSize = 7.5.sp,
                    lineHeight = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    maxLines = 1
                )
            }
        }
    }
}
