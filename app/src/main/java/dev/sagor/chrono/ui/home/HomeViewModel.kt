package dev.sagor.chrono.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.CalendarViewType
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.Reminder
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

data class HomeUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val viewType: CalendarViewType = CalendarViewType.MONTH,
    val occurrences: List<EventOccurrence> = emptyList(),
    val tasks: List<CalendarTask> = emptyList(),
    val overdueTasks: List<CalendarTask> = emptyList(),
    val nextUpOccurrence: EventOccurrence? = null,
    val todayEventCount: Int = 0,
    val todayCompletedTasks: Int = 0,
    val todayTotalTasks: Int = 0,
    val categories: List<CalendarCategory> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val isLoading: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CalendarRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val initialEpochDay: Long? = savedStateHandle.get<Long>("initialEpochDay")
    private val initialDate = initialEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()

    private val _selectedDate = MutableStateFlow(initialDate)
    private val _visibleMonth = MutableStateFlow(YearMonth.from(initialDate))
    private val _viewType = MutableStateFlow(CalendarViewType.MONTH)
    private val _statusMessages = MutableSharedFlow<String>()
    val statusMessages = _statusMessages.asSharedFlow()

    private val _todayFlow = MutableStateFlow(LocalDate.now())

    private val queryRangeFlow = combine(_visibleMonth, _selectedDate, _viewType, _todayFlow) { month, selected, view, today ->
        val (baseStart, baseEnd) = when (view) {
            CalendarViewType.MONTH -> {
                month.minusMonths(1).atDay(1).minusDays(7) to month.plusMonths(1).atEndOfMonth().plusDays(7)
            }
            CalendarViewType.WEEK, CalendarViewType.DAY -> {
                selected.minusDays(14) to selected.plusDays(14)
            }
            CalendarViewType.AGENDA, CalendarViewType.YEAR -> {
                LocalDate.of(month.year, 1, 1) to LocalDate.of(month.year, 12, 31)
            }
        }
        // Always include today so Today Insight banner stays accurate regardless of viewed month
        minOf(baseStart, today) to maxOf(baseEnd, today.plusDays(1))
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = queryRangeFlow.flatMapLatest { (start, end) ->
        repository.observeOccurrencesInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tasksFlow = queryRangeFlow.flatMapLatest { (start, end) ->
        repository.observeTasksInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val upcomingTasksFlow = _todayFlow.flatMapLatest { today ->
        repository.observeUpcomingTasks(today)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _selectedDate,
        _visibleMonth,
        _viewType,
        occurrencesFlow,
        tasksFlow,
        upcomingTasksFlow,
        repository.categories,
        repository.preferences
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val selected = values[0] as LocalDate
        val month = values[1] as YearMonth
        val view = values[2] as CalendarViewType
        val occurrences = values[3] as List<EventOccurrence>
        val rangeTasks = values[4] as List<CalendarTask>
        val allActiveTasks = values[5] as List<CalendarTask>
        val categories = values[6] as List<CalendarCategory>
        val prefs = values[7] as UserPreferences

        val today = LocalDate.now()
        val nowZdt = ZonedDateTime.now()
        val overdue = allActiveTasks.filter { !it.isCompleted && it.dueDate.isBefore(today) }
        val todayOccurrences = occurrences.filter { it.occurrenceDate == today }
        val nextUp = todayOccurrences
            .filter { !it.isAllDay && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }
            ?: todayOccurrences.firstOrNull()

        val todayTasks = rangeTasks.filter { it.dueDate == today }

        HomeUiState(
            selectedDate = selected,
            visibleMonth = month,
            viewType = view,
            occurrences = occurrences,
            tasks = rangeTasks,
            overdueTasks = overdue,
            nextUpOccurrence = nextUp,
            todayEventCount = todayOccurrences.size,
            todayCompletedTasks = todayTasks.count { it.isCompleted },
            todayTotalTasks = todayTasks.size,
            categories = categories,
            preferences = prefs,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeUiState(
                selectedDate = initialDate,
                visibleMonth = YearMonth.from(initialDate),
                isLoading = true
            )
        )

    fun refreshToday() {
        val now = LocalDate.now()
        if (_todayFlow.value != now) {
            _todayFlow.value = now
        }
    }

    fun selectDate(date: LocalDate) {
        refreshToday()
        _selectedDate.value = date
        val ym = YearMonth.from(date)
        if (_visibleMonth.value != ym) {
            _visibleMonth.value = ym
        }
    }

    fun setVisibleMonth(yearMonth: YearMonth) {
        _visibleMonth.value = yearMonth
    }

    fun setViewType(viewType: CalendarViewType) {
        refreshToday()
        _viewType.value = viewType
    }

    fun openMonthFromYear(yearMonth: YearMonth) {
        _visibleMonth.value = yearMonth
        _selectedDate.value = yearMonth.atDay(1)
        _viewType.value = CalendarViewType.MONTH
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        _todayFlow.value = today
        _selectedDate.value = today
        _visibleMonth.value = YearMonth.from(today)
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

    fun toggleCategoryVisibility(categoryId: Long, isVisible: Boolean) {
        viewModelScope.launch {
            repository.toggleCategoryVisibility(categoryId, isVisible)
        }
    }

    fun quickCreateEvent(
        title: String,
        date: LocalDate,
        isAllDay: Boolean,
        startTime: LocalTime,
        durationMinutes: Int,
        categoryId: Long
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val defaultReminder = uiState.value.preferences.defaultReminderMinutes
            val endTime = startTime.plusMinutes(durationMinutes.toLong())
            val event = CalendarEvent(
                title = title.trim(),
                startDate = date,
                startTime = if (isAllDay) LocalTime.MIDNIGHT else startTime,
                endDate = if (!isAllDay && endTime.isBefore(startTime)) date.plusDays(1) else date,
                endTime = if (isAllDay) LocalTime.of(23, 59) else endTime,
                isAllDay = isAllDay,
                zoneId = ZoneId.systemDefault().id,
                categoryId = categoryId,
                reminders = if (defaultReminder >= 0) listOf(Reminder(minutesBefore = defaultReminder)) else emptyList()
            )
            repository.saveEvent(event)
        }
    }

    fun quickCreateTask(
        title: String,
        date: LocalDate,
        priority: TaskPriority,
        categoryId: Long
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val defaultReminder = uiState.value.preferences.defaultReminderMinutes
            val task = CalendarTask(
                title = title.trim(),
                dueDate = date,
                priority = priority,
                categoryId = categoryId,
                reminderMinutesBefore = if (defaultReminder >= 0) defaultReminder else null
            )
            repository.saveTask(task)
        }
    }

    fun exportMonthPdf(yearMonth: YearMonth, writePdf: suspend (ByteArray) -> Boolean) {
        viewModelScope.launch {
            val bytes = repository.exportMonthToPdf(yearMonth)
            val ok = writePdf(bytes)
            _statusMessages.emit(
                if (ok) "Exported ${yearMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }} schedule PDF"
                else "Failed to export PDF"
            )
        }
    }
}
