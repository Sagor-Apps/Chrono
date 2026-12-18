package dev.sagor.chrono.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.Reminder
import dev.sagor.chrono.domain.repository.CalendarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class EventEditorUiState(
    val eventId: Long? = null,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endDate: LocalDate = LocalDate.now(),
    val endTime: LocalTime = LocalTime.of(10, 0),
    val isAllDay: Boolean = false,
    val categoryId: Long = 1L,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.NONE,
    val interval: Int = 1,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endType: RecurrenceEndType = RecurrenceEndType.NEVER,
    val count: Int = 10,
    val untilDate: LocalDate? = null,
    val reminderMinutes: List<Int> = listOf(10),
    val is24Hour: Boolean = false,
    val isSaving: Boolean = false,
    val titleError: String? = null
)

@HiltViewModel
class EventEditorViewModel @Inject constructor(
    private val repository: CalendarRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val eventId: Long? = savedStateHandle.get<Long>("eventId")?.takeIf { it > 0L }
    private val initialDateEpochDay: Long? = savedStateHandle.get<Long>("initialDateEpochDay")
    private val initialHour: Int? = savedStateHandle.get<Int>("initialHour")?.takeIf { it >= 0 }
    private val initialMinute: Int? = savedStateHandle.get<Int>("initialMinute")?.takeIf { it >= 0 }

    val categories: StateFlow<List<CalendarCategory>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(EventEditorUiState(eventId = eventId))
    val uiState: StateFlow<EventEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = repository.preferences.first()
            if (eventId != null) {
                val existing = repository.getEventById(eventId)
                if (existing != null) {
                    _uiState.value = EventEditorUiState(
                        eventId = existing.id,
                        title = existing.title,
                        description = existing.description,
                        location = existing.location,
                        startDate = existing.startDate,
                        startTime = existing.startTime,
                        endDate = existing.endDate,
                        endTime = existing.endTime,
                        isAllDay = existing.isAllDay,
                        categoryId = existing.categoryId,
                        frequency = existing.recurrenceRule?.frequency ?: RecurrenceFrequency.NONE,
                        interval = existing.recurrenceRule?.interval ?: 1,
                        daysOfWeek = existing.recurrenceRule?.daysOfWeek ?: emptySet(),
                        endType = existing.recurrenceRule?.endType ?: RecurrenceEndType.NEVER,
                        count = existing.recurrenceRule?.count ?: 10,
                        untilDate = existing.recurrenceRule?.untilEpochDay?.let { LocalDate.ofEpochDay(it) },
                        reminderMinutes = existing.reminders.map { it.minutesBefore },
                        is24Hour = prefs.is24HourFormat
                    )
                    return@launch
                }
            }
            val startDate = initialDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
            val startTime = initialHour?.let {
                LocalTime.of(it.coerceIn(0, 23), (initialMinute ?: 0).coerceIn(0, 59))
            } ?: LocalTime.of(9, 0)
            val endTime = startTime.plusHours(1)
            val endDate = if (endTime.isBefore(startTime)) startDate.plusDays(1) else startDate
            _uiState.update {
                it.copy(
                    startDate = startDate,
                    endDate = endDate,
                    startTime = startTime,
                    endTime = endTime,
                    daysOfWeek = setOf(startDate.dayOfWeek),
                    reminderMinutes = if (prefs.defaultReminderMinutes >= 0) listOf(prefs.defaultReminderMinutes) else emptyList(),
                    is24Hour = prefs.is24HourFormat
                )
            }
        }
    }

    fun updateTitle(value: String) = _uiState.update { it.copy(title = value, titleError = null) }
    fun updateDescription(value: String) = _uiState.update { it.copy(description = value) }
    fun updateLocation(value: String) = _uiState.update { it.copy(location = value) }
    fun updateAllDay(isAllDay: Boolean) = _uiState.update { it.copy(isAllDay = isAllDay) }
    fun updateCategory(categoryId: Long) = _uiState.update { it.copy(categoryId = categoryId) }

    fun updateStartDate(date: LocalDate) {
        _uiState.update { state ->
            val newEnd = if (state.endDate.isBefore(date)) date else state.endDate
            state.copy(startDate = date, endDate = newEnd)
        }
    }

    fun updateEndDate(date: LocalDate) {
        _uiState.update { state ->
            val clamped = if (date.isBefore(state.startDate)) state.startDate else date
            state.copy(endDate = clamped)
        }
    }

    fun updateStartTime(time: LocalTime) {
        _uiState.update { state ->
            val adjustedEnd = if (state.startDate == state.endDate && !state.endTime.isAfter(time)) {
                time.plusHours(1)
            } else {
                state.endTime
            }
            state.copy(startTime = time, endTime = adjustedEnd)
        }
    }

    fun updateEndTime(time: LocalTime) {
        _uiState.update { state ->
            state.copy(endTime = time)
        }
    }

    fun updateFrequency(frequency: RecurrenceFrequency) {
        _uiState.update { state ->
            val days = if (state.daysOfWeek.isEmpty()) setOf(state.startDate.dayOfWeek) else state.daysOfWeek
            state.copy(frequency = frequency, daysOfWeek = days)
        }
    }

    fun updateInterval(interval: Int) {
        _uiState.update { it.copy(interval = interval.coerceIn(1, 365)) }
    }

    fun toggleDayOfWeek(day: DayOfWeek) {
        _uiState.update { state ->
            val updated = if (day in state.daysOfWeek) {
                (state.daysOfWeek - day).ifEmpty { setOf(day) }
            } else {
                state.daysOfWeek + day
            }
            state.copy(daysOfWeek = updated)
        }
    }

    fun updateEndType(endType: RecurrenceEndType) {
        _uiState.update { state ->
            state.copy(
                endType = endType,
                untilDate = state.untilDate ?: state.startDate.plusMonths(3)
            )
        }
    }

    fun updateCount(count: Int) = _uiState.update { it.copy(count = count.coerceIn(1, 999)) }
    fun updateUntilDate(date: LocalDate) = _uiState.update { it.copy(untilDate = date) }

    fun addReminder(minutesBefore: Int) {
        _uiState.update { state ->
            if (minutesBefore in state.reminderMinutes) state
            else state.copy(reminderMinutes = (state.reminderMinutes + minutesBefore).sorted())
        }
    }

    fun removeReminder(minutesBefore: Int) {
        _uiState.update { state ->
            state.copy(reminderMinutes = state.reminderMinutes - minutesBefore)
        }
    }

    fun saveEvent(onSaved: () -> Unit) {
        val s = _uiState.value
        if (s.title.isBlank()) {
            _uiState.update { it.copy(titleError = "Please enter an event title") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val rule = if (s.frequency == RecurrenceFrequency.NONE) null else {
                RecurrenceRule(
                    frequency = s.frequency,
                    interval = s.interval,
                    daysOfWeek = s.daysOfWeek,
                    endType = s.endType,
                    count = if (s.endType == RecurrenceEndType.COUNT) s.count else null,
                    untilEpochDay = if (s.endType == RecurrenceEndType.UNTIL_DATE) s.untilDate?.toEpochDay() else null
                )
            }
            val event = CalendarEvent(
                id = s.eventId ?: 0L,
                title = s.title.trim(),
                description = s.description.trim(),
                location = s.location.trim(),
                startDate = s.startDate,
                startTime = if (s.isAllDay) LocalTime.MIDNIGHT else s.startTime,
                endDate = s.endDate,
                endTime = if (s.isAllDay) LocalTime.of(23, 59) else s.endTime,
                isAllDay = s.isAllDay,
                zoneId = ZoneId.systemDefault().id,
                categoryId = s.categoryId,
                recurrenceRule = rule,
                reminders = s.reminderMinutes.map { Reminder(minutesBefore = it) }
            )
            repository.saveEvent(event)
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    fun deleteEvent(onDeleted: () -> Unit) {
        val id = _uiState.value.eventId ?: return
        viewModelScope.launch {
            repository.deleteEvent(id)
            onDeleted()
        }
    }
}
