package dev.sagor.chrono.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.TaskPriority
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
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class TaskEditorUiState(
    val taskId: Long? = null,
    val title: String = "",
    val notes: String = "",
    val dueDate: LocalDate = LocalDate.now(),
    val hasDueTime: Boolean = false,
    val dueTime: LocalTime = LocalTime.of(9, 0),
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val categoryId: Long = 1L,
    val reminderMinutesBefore: Int? = null,
    val is24Hour: Boolean = false,
    val titleError: String? = null
)

@HiltViewModel
class TaskEditorViewModel @Inject constructor(
    private val repository: CalendarRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val taskId: Long? = savedStateHandle.get<Long>("taskId")?.takeIf { it > 0L }
    private val initialDateEpochDay: Long? = savedStateHandle.get<Long>("initialDateEpochDay")

    val categories: StateFlow<List<CalendarCategory>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(TaskEditorUiState(taskId = taskId))
    val uiState: StateFlow<TaskEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = repository.preferences.first()
            if (taskId != null) {
                val existing = repository.getTaskById(taskId)
                if (existing != null) {
                    _uiState.value = TaskEditorUiState(
                        taskId = existing.id,
                        title = existing.title,
                        notes = existing.notes,
                        dueDate = existing.dueDate,
                        hasDueTime = existing.dueTime != null,
                        dueTime = existing.dueTime ?: LocalTime.of(9, 0),
                        priority = existing.priority,
                        isCompleted = existing.isCompleted,
                        categoryId = existing.categoryId,
                        reminderMinutesBefore = existing.reminderMinutesBefore,
                        is24Hour = prefs.is24HourFormat
                    )
                    return@launch
                }
            }
            val due = initialDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
            _uiState.update {
                it.copy(
                    dueDate = due,
                    reminderMinutesBefore = if (prefs.defaultReminderMinutes >= 0) prefs.defaultReminderMinutes else null,
                    is24Hour = prefs.is24HourFormat
                )
            }
        }
    }

    fun updateTitle(value: String) = _uiState.update { it.copy(title = value, titleError = null) }
    fun updateNotes(value: String) = _uiState.update { it.copy(notes = value) }
    fun updateDueDate(date: LocalDate) = _uiState.update { it.copy(dueDate = date) }
    fun updateHasDueTime(hasTime: Boolean) = _uiState.update { it.copy(hasDueTime = hasTime) }
    fun updateDueTime(time: LocalTime) = _uiState.update { it.copy(dueTime = time) }
    fun updatePriority(priority: TaskPriority) = _uiState.update { it.copy(priority = priority) }
    fun updateCompleted(completed: Boolean) = _uiState.update { it.copy(isCompleted = completed) }
    fun updateCategory(categoryId: Long) = _uiState.update { it.copy(categoryId = categoryId) }
    fun updateReminder(minutes: Int?) = _uiState.update { it.copy(reminderMinutesBefore = minutes) }

    fun saveTask(onSaved: () -> Unit) {
        val s = _uiState.value
        if (s.title.isBlank()) {
            _uiState.update { it.copy(titleError = "Please enter a task title") }
            return
        }
        viewModelScope.launch {
            repository.saveTask(
                CalendarTask(
                    id = s.taskId ?: 0L,
                    title = s.title.trim(),
                    notes = s.notes.trim(),
                    dueDate = s.dueDate,
                    dueTime = if (s.hasDueTime) s.dueTime else null,
                    priority = s.priority,
                    isCompleted = s.isCompleted,
                    categoryId = s.categoryId,
                    reminderMinutesBefore = s.reminderMinutesBefore
                )
            )
            onSaved()
        }
    }

    fun deleteTask(onDeleted: () -> Unit) {
        val id = _uiState.value.taskId ?: return
        viewModelScope.launch {
            repository.deleteTask(id)
            onDeleted()
        }
    }
}
