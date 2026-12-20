package dev.sagor.chrono.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.Reminder
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class DayStripSummary(
    val date: LocalDate,
    val dotColorsArgb: List<Long> = emptyList(),
    val isOffDayHoliday: Boolean = false,
    val isToday: Boolean = false
)

data class BirthdayEntry(
    val occurrence: EventOccurrence,
    val daysUntil: Long,
    val age: Int?
)

data class HomeDashboardUiState(
    val today: LocalDate = LocalDate.now(),
    val todayOccurrences: List<EventOccurrence> = emptyList(),
    val tomorrowOccurrences: List<EventOccurrence> = emptyList(),
    val todayTasks: List<CalendarTask> = emptyList(),
    val tomorrowTasks: List<CalendarTask> = emptyList(),
    val overdueTasks: List<CalendarTask> = emptyList(),
    val next7Days: List<DayStripSummary> = emptyList(),
    val birthdays: List<BirthdayEntry> = emptyList(),
    val upcomingHolidays: List<ResolvedHoliday> = emptyList(),
    val allRangeOccurrences: List<EventOccurrence> = emptyList(),
    val nextUpOccurrence: EventOccurrence? = null,
    val countdownOccurrence: EventOccurrence? = null,
    val scheduleDoneCount: Int = 0,
    val scheduleTotalCount: Int = 0,
    val categories: List<CalendarCategory> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val homeCustomization: HomeCustomization = HomeCustomization.DEFAULT
)

@HiltViewModel
class HomeDashboardViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _todayFlow = MutableStateFlow(LocalDate.now())
    private val _timeTick = MutableStateFlow(System.currentTimeMillis())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = _todayFlow.flatMapLatest { d ->
        repository.observeOccurrencesInRange(d, d.plusDays(90))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tasksFlow = _todayFlow.flatMapLatest { d ->
        repository.observeTasksInRange(d, d.plusDays(7))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val overdueTasksFlow = _todayFlow.flatMapLatest { d ->
        repository.observeOverdueTasks(d)
    }

    private data class BaseData(
        val today: LocalDate,
        val occs: List<EventOccurrence>,
        val tasks: List<CalendarTask>,
        val overdue: List<CalendarTask>,
        val prefs: UserPreferences
    )

    private val baseDataFlow = combine(
        _todayFlow,
        occurrencesFlow,
        tasksFlow,
        overdueTasksFlow,
        repository.preferences
    ) { today, occs, tasks, overdue, prefs ->
        BaseData(today, occs, tasks, overdue, prefs)
    }

    val uiState: StateFlow<HomeDashboardUiState> = combine(
        baseDataFlow,
        repository.categories,
        repository.homeCustomization,
        _timeTick
    ) { base, categories, customization, _ ->
        val today = base.today
        val tomorrow = today.plusDays(1)
        val occs = base.occs
        val nowZdt = ZonedDateTime.now()

        val todayOccs = occs.filter { it.occurrenceDate == today }
        val tomorrowOccs = occs.filter { it.occurrenceDate == tomorrow }
        val todayTasks = base.tasks.filter { it.dueDate == today }
        val tomorrowTasks = base.tasks.filter { it.dueDate == tomorrow }

        val todayTimedOccs = todayOccs.filter { !it.isAllDay && !it.isHoliday }
        val endedTimedOccs = todayTimedOccs.count { !it.endDateTime.isAfter(nowZdt) }
        val completedTodayTasks = todayTasks.count { it.isCompleted }
        val scheduleTotal = todayTasks.size + todayTimedOccs.size
        val scheduleDone = completedTodayTasks + endedTimedOccs

        val nextUp = todayOccs
            .filter { !it.isAllDay && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }
            ?: todayOccs.firstOrNull()

        val countdownOcc = occs
            .filter { !it.isHoliday && it.eventId > 0L && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }

        val resolvedUpcomingHolidays = repository.getUpcomingResolvedHolidays(
            fromDate = today,
            limit = 3,
            hijriOffsetDays = base.prefs.hijriOffsetDays,
            includeObservances = base.prefs.showOfflineHolidays
        )

        val weekOffDayDates = repository.getUpcomingResolvedHolidays(
            fromDate = today,
            limit = 14,
            hijriOffsetDays = base.prefs.hijriOffsetDays,
            includeObservances = false
        ).filter { it.isOffDay && !it.date.isAfter(today.plusDays(6)) }
            .mapTo(mutableSetOf()) { it.date }

        val next7 = (0L..6L).map { offset ->
            val date = today.plusDays(offset)
            val dayOccs = occs.filter { it.occurrenceDate == date }
            val dotColors = dayOccs
                .filter { !it.isHoliday }
                .map { it.categoryColorArgb }
                .distinct()
                .take(3)
            val hasHoliday = date in weekOffDayDates || dayOccs.any { it.isHoliday }
            DayStripSummary(
                date = date,
                dotColorsArgb = dotColors,
                isOffDayHoliday = hasHoliday,
                isToday = offset == 0L
            )
        }

        // Birthdays & anniversaries within the next 30 days
        val birthdayCutoff = today.plusDays(30)
        val birthdayKeywords = listOf("জন্মদিন", "বার্ষিকী", "বিবাহবার্ষিকী", "birthday", "anniversary")
        val birthdayCandidates = occs
            .filter {
                !it.isHoliday &&
                    it.eventId > 0L &&
                    !it.occurrenceDate.isBefore(today) &&
                    !it.occurrenceDate.isAfter(birthdayCutoff) &&
                    (it.categoryId == 3L || (it.isRecurring && birthdayKeywords.any { kw -> it.title.contains(kw, ignoreCase = true) }))
            }
            .distinctBy { it.eventId to it.occurrenceDate }
            .sortedBy { it.occurrenceDate }

        val birthdays = birthdayCandidates.map { occ ->
            val originalEvent = repository.getEventById(occ.eventId)
            val computedAge = originalEvent?.let { ev ->
                val diff = occ.occurrenceDate.year - ev.startDate.year
                if (diff in 1..120) diff else null
            }
            BirthdayEntry(
                occurrence = occ,
                daysUntil = ChronoUnit.DAYS.between(today, occ.occurrenceDate),
                age = computedAge
            )
        }

        HomeDashboardUiState(
            today = today,
            todayOccurrences = todayOccs,
            tomorrowOccurrences = tomorrowOccs,
            todayTasks = todayTasks,
            tomorrowTasks = tomorrowTasks,
            overdueTasks = base.overdue,
            next7Days = next7,
            birthdays = birthdays,
            upcomingHolidays = resolvedUpcomingHolidays,
            allRangeOccurrences = occs,
            nextUpOccurrence = nextUp,
            countdownOccurrence = countdownOcc,
            scheduleDoneCount = scheduleDone,
            scheduleTotalCount = scheduleTotal,
            categories = categories,
            preferences = base.prefs,
            homeCustomization = customization
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeDashboardUiState()
        )

    fun refreshToday() {
        val now = LocalDate.now()
        if (_todayFlow.value != now) {
            _todayFlow.value = now
        }
        _timeTick.value = System.currentTimeMillis()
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

    fun quickCreateEvent(
        title: String,
        date: LocalDate,
        isAllDay: Boolean,
        startTime: LocalTime,
        durationMinutes: Int,
        categoryId: Long,
        recurrenceFrequency: RecurrenceFrequency = RecurrenceFrequency.NONE,
        recurrenceWeekday: DayOfWeek? = null
    ) {
        viewModelScope.launch {
            val defaultRem = uiState.value.preferences.defaultReminderMinutes
            val endTime = startTime.plusMinutes(durationMinutes.toLong())
            val endDate = if (!isAllDay && endTime.isBefore(startTime)) date.plusDays(1) else date
            val rule = if (recurrenceFrequency != RecurrenceFrequency.NONE) {
                RecurrenceRule(
                    frequency = recurrenceFrequency,
                    interval = 1,
                    daysOfWeek = if (recurrenceWeekday != null) setOf(recurrenceWeekday) else emptySet(),
                    endType = RecurrenceEndType.NEVER
                )
            } else {
                null
            }
            repository.saveEvent(
                CalendarEvent(
                    title = title.trim(),
                    startDate = date,
                    startTime = if (isAllDay) LocalTime.MIDNIGHT else startTime,
                    endDate = if (isAllDay) date else endDate,
                    endTime = if (isAllDay) LocalTime.of(23, 59) else endTime,
                    isAllDay = isAllDay,
                    categoryId = categoryId,
                    recurrenceRule = rule,
                    reminders = if (defaultRem >= 0) listOf(Reminder(minutesBefore = defaultRem)) else emptyList()
                )
            )
        }
    }

    fun quickCreateTask(
        title: String,
        date: LocalDate,
        priority: TaskPriority,
        categoryId: Long
    ) {
        viewModelScope.launch {
            val defaultRem = uiState.value.preferences.defaultReminderMinutes
            repository.saveTask(
                CalendarTask(
                    title = title.trim(),
                    dueDate = date,
                    priority = priority,
                    categoryId = categoryId,
                    reminderMinutesBefore = if (defaultRem >= 0) defaultRem else null
                )
            )
        }
    }
}
