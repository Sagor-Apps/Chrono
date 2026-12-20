package dev.sagor.chrono.ui.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.AppLanguage
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.ThemeMode
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.notifications.ReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.YearMonth
import javax.inject.Inject

data class SettingsStatusMessage(
    @StringRes val resId: Int,
    val args: List<Any> = emptyList()
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: CalendarRepository,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val categories: StateFlow<List<CalendarCategory>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusMessages = MutableSharedFlow<SettingsStatusMessage>()
    val statusMessages = _statusMessages.asSharedFlow()

    fun canScheduleExactAlarms(): Boolean = reminderScheduler.canScheduleExactAlarms()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updatePreferences { it.copy(themeMode = mode) } }
    }

    fun setAppLanguage(language: AppLanguage, onPersisted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(appLanguage = language) }
            onPersisted()
        }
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

    fun toggleWeekendDay(day: DayOfWeek) {
        viewModelScope.launch {
            repository.updatePreferences { prefs ->
                val updated = if (day in prefs.weekendDays) {
                    prefs.weekendDays - day
                } else {
                    prefs.weekendDays + day
                }
                prefs.copy(weekendDays = updated)
            }
        }
    }

    fun setSecondaryCalendar(type: SecondaryCalendarType) {
        viewModelScope.launch { repository.updatePreferences { it.copy(secondaryCalendar = type) } }
    }

    fun setHijriOffsetDays(offsetDays: Int) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(hijriOffsetDays = offsetDays.coerceIn(-2, 2)) }
        }
    }

    fun setShowPublicHolidays(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences {
                it.copy(
                    showPublicHolidays = enabled,
                    showOfflineHolidays = enabled || it.showNationalObservances || it.showInternationalDays
                )
            }
        }
    }

    fun setShowNationalObservances(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences {
                it.copy(
                    showNationalObservances = enabled,
                    showOfflineHolidays = it.showPublicHolidays || enabled || it.showInternationalDays
                )
            }
        }
    }

    fun setShowInternationalDays(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences {
                it.copy(
                    showInternationalDays = enabled,
                    showOfflineHolidays = it.showPublicHolidays || it.showNationalObservances || enabled
                )
            }
        }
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
            _statusMessages.emit(
                SettingsStatusMessage(if (ok) R.string.backup_exported else R.string.backup_export_failed)
            )
        }
    }

    fun importBackup(readJson: suspend () -> String?) {
        viewModelScope.launch {
            val content = readJson()
            if (content.isNullOrBlank()) {
                _statusMessages.emit(SettingsStatusMessage(R.string.backup_read_failed))
                return@launch
            }
            val result = repository.importFromJson(content)
            result.onSuccess { count ->
                _statusMessages.emit(SettingsStatusMessage(R.string.backup_imported_fmt, listOf(count)))
            }.onFailure { err ->
                _statusMessages.emit(
                    SettingsStatusMessage(
                        R.string.backup_import_failed_fmt,
                        listOf(err.localizedMessage ?: "Invalid JSON")
                    )
                )
            }
        }
    }

    fun exportIcs(writeIcs: suspend (String) -> Boolean) {
        viewModelScope.launch {
            val ics = repository.exportToIcs()
            val ok = writeIcs(ics)
            _statusMessages.emit(
                SettingsStatusMessage(if (ok) R.string.ics_exported else R.string.ics_export_failed)
            )
        }
    }

    fun importIcs(readIcs: suspend () -> String?) {
        viewModelScope.launch {
            val content = readIcs()
            if (content.isNullOrBlank()) {
                _statusMessages.emit(SettingsStatusMessage(R.string.ics_read_failed))
                return@launch
            }
            val result = repository.importFromIcs(content)
            result.onSuccess { stats ->
                _statusMessages.emit(
                    SettingsStatusMessage(
                        R.string.ics_imported_result_fmt,
                        listOf(stats.imported, stats.skipped)
                    )
                )
            }.onFailure { err ->
                _statusMessages.emit(
                    SettingsStatusMessage(
                        R.string.ics_import_failed_fmt,
                        listOf(err.localizedMessage ?: "Invalid .ics")
                    )
                )
            }
        }
    }

    fun exportMonthPdf(yearMonth: YearMonth, writePdf: suspend (ByteArray) -> Boolean) {
        viewModelScope.launch {
            val bytes = repository.exportMonthToPdf(yearMonth)
            val ok = writePdf(bytes)
            _statusMessages.emit(
                SettingsStatusMessage(if (ok) R.string.pdf_exported else R.string.pdf_export_failed)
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
