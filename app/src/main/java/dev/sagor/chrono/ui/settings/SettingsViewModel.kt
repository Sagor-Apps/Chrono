package dev.sagor.chrono.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.ThemeMode
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: CalendarRepository,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val categories: StateFlow<List<CalendarCategory>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusMessages = MutableSharedFlow<String>()
    val statusMessages = _statusMessages.asSharedFlow()

    fun canScheduleExactAlarms(): Boolean = reminderScheduler.canScheduleExactAlarms()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updatePreferences { it.copy(themeMode = mode) } }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { repository.updatePreferences { it.copy(accentPreset = preset) } }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(useDynamicColor = enabled) } }
    }

    fun set24HourFormat(is24Hour: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(is24HourFormat = is24Hour) } }
    }

    fun setWeekStartDay(day: WeekStartDay) {
        viewModelScope.launch { repository.updatePreferences { it.copy(weekStartDay = day) } }
    }

    fun setSecondaryCalendar(type: SecondaryCalendarType) {
        viewModelScope.launch { repository.updatePreferences { it.copy(secondaryCalendar = type) } }
    }

    fun setHijriOffsetDays(offsetDays: Int) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(hijriOffsetDays = offsetDays.coerceIn(-2, 2)) }
        }
    }

    fun setShowOfflineHolidays(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(showOfflineHolidays = enabled) } }
    }

    fun setDefaultReminderMinutes(minutes: Int) {
        viewModelScope.launch { repository.updatePreferences { it.copy(defaultReminderMinutes = minutes) } }
    }

    fun setNotificationSoundUri(uri: Uri?) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(notificationSoundUri = uri?.toString()) }
        }
    }

    fun exportBackup(writeJson: suspend (String) -> Boolean) {
        viewModelScope.launch {
            val json = repository.exportToJson()
            val ok = writeJson(json)
            _statusMessages.emit(if (ok) "Backup exported successfully" else "Failed to export backup")
        }
    }

    fun importBackup(readJson: suspend () -> String?) {
        viewModelScope.launch {
            val content = readJson()
            if (content.isNullOrBlank()) {
                _statusMessages.emit("Could not read backup file")
                return@launch
            }
            val result = repository.importFromJson(content)
            result.onSuccess { count ->
                _statusMessages.emit("Imported $count items successfully")
            }.onFailure { err ->
                _statusMessages.emit("Import failed: ${err.localizedMessage ?: "Invalid JSON"}")
            }
        }
    }

    fun exportIcs(writeIcs: suspend (String) -> Boolean) {
        viewModelScope.launch {
            val ics = repository.exportToIcs()
            val ok = writeIcs(ics)
            _statusMessages.emit(if (ok) "Exported .ics calendar successfully" else "Failed to export .ics file")
        }
    }

    fun importIcs(readIcs: suspend () -> String?) {
        viewModelScope.launch {
            val content = readIcs()
            if (content.isNullOrBlank()) {
                _statusMessages.emit("Could not read .ics file")
                return@launch
            }
            val result = repository.importFromIcs(content)
            result.onSuccess { count ->
                _statusMessages.emit("Imported $count .ics events")
            }.onFailure { err ->
                _statusMessages.emit("ICS import failed: ${err.localizedMessage ?: "Invalid .ics"}")
            }
        }
    }

    fun exportMonthPdf(yearMonth: YearMonth, writePdf: suspend (ByteArray) -> Boolean) {
        viewModelScope.launch {
            val bytes = repository.exportMonthToPdf(yearMonth)
            val ok = writePdf(bytes)
            _statusMessages.emit(
                if (ok) "Exported monthly schedule PDF" else "Failed to export PDF"
            )
        }
    }

    fun toggleCategoryVisibility(id: Long, visible: Boolean) {
        viewModelScope.launch { repository.toggleCategoryVisibility(id, visible) }
    }

    fun saveCategory(category: CalendarCategory) {
        viewModelScope.launch { repository.saveCategory(category) }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch { repository.deleteCategory(id) }
    }
}
