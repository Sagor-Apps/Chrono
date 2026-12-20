package dev.sagor.chrono.domain.repository

import dev.sagor.chrono.data.backup.IcsImportResult
import dev.sagor.chrono.domain.holiday.HolidayOverrideRecord
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.YearMonth

data class SearchResults(
    val occurrences: List<EventOccurrence> = emptyList(),
    val tasks: List<CalendarTask> = emptyList(),
    val agendaOccurrences: List<EventOccurrence> = emptyList(),
    val agendaTasks: List<CalendarTask> = emptyList()
)

interface CalendarRepository {
    val categories: Flow<List<CalendarCategory>>
    val preferences: Flow<UserPreferences>
    val homeCustomization: Flow<HomeCustomization>
    val recentSearches: Flow<List<String>>
    val holidayOverrides: Flow<List<HolidayOverrideRecord>>
    val holidayLoadError: StateFlow<String?>

    fun observeOccurrencesInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<EventOccurrence>>
    fun observeTasksInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<CalendarTask>>
    fun observeUpcomingTasks(fromDate: LocalDate): Flow<List<CalendarTask>>
    fun observeOverdueTasks(today: LocalDate): Flow<List<CalendarTask>>
    fun getUpcomingResolvedHolidays(
        fromDate: LocalDate,
        limit: Int = 3,
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = false
    ): List<ResolvedHoliday>
    fun resolveHolidaysForYear(
        year: Int,
        overrides: List<HolidayOverrideRecord>,
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true
    ): HolidayRuleEngine.YearResolution
    suspend fun saveHolidayOverride(holidayKey: String, year: Int, newDate: LocalDate)
    suspend fun resetHolidayOverride(holidayKey: String, year: Int)

    fun observeEventById(eventId: Long): Flow<CalendarEvent?>
    fun observeTaskById(taskId: Long): Flow<CalendarTask?>
    fun search(query: String): Flow<SearchResults>
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
    suspend fun clearRecentSearches()

    suspend fun getEventById(eventId: Long): CalendarEvent?
    suspend fun getTaskById(taskId: Long): CalendarTask?
    suspend fun saveEvent(event: CalendarEvent): Long
    suspend fun deleteEvent(eventId: Long)
    suspend fun skipRecurringOccurrence(eventId: Long, occurrenceDate: LocalDate)
    suspend fun duplicateEvent(eventId: Long): Long?
    suspend fun saveTask(task: CalendarTask): Long
    suspend fun toggleTaskCompletion(taskId: Long, isCompleted: Boolean)
    suspend fun rescheduleTaskTomorrow(taskId: Long)
    suspend fun deleteTask(taskId: Long)

    suspend fun saveCategory(category: CalendarCategory): Long
    suspend fun toggleCategoryVisibility(categoryId: Long, isVisible: Boolean)
    suspend fun deleteCategory(categoryId: Long)

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences)
    suspend fun updateHomeCustomization(transform: (HomeCustomization) -> HomeCustomization)
    suspend fun resetHomeCustomization()

    suspend fun exportToJson(): String
    suspend fun importFromJson(jsonString: String): Result<Int>
    suspend fun exportToIcs(eventId: Long? = null): String
    suspend fun importFromIcs(icsContent: String): Result<IcsImportResult>
    suspend fun exportMonthToPdf(yearMonth: YearMonth): ByteArray
    suspend fun exportSingleEventToPdf(eventId: Long, occurrenceDate: LocalDate): ByteArray?
    suspend fun rescheduleAllReminders()
}
