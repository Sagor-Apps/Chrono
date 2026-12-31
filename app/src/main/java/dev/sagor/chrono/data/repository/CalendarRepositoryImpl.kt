package dev.sagor.chrono.data.repository

import androidx.room.withTransaction
import dev.sagor.chrono.data.assets.HolidayRepository
import dev.sagor.chrono.data.backup.CategoryBackup
import dev.sagor.chrono.data.backup.ChronoBackupPayload
import dev.sagor.chrono.data.backup.EventBackup
import dev.sagor.chrono.data.backup.HolidayOverrideBackup
import dev.sagor.chrono.data.backup.IcsConverter
import dev.sagor.chrono.data.backup.IcsImportResult
import dev.sagor.chrono.data.backup.PdfCalendarExporter
import dev.sagor.chrono.data.backup.RecurrenceRuleBackup
import dev.sagor.chrono.data.backup.TaskBackup
import dev.sagor.chrono.data.local.ChronoDatabase
import dev.sagor.chrono.data.local.dao.CategoryDao
import dev.sagor.chrono.data.local.dao.EventDao
import dev.sagor.chrono.data.local.dao.HolidayOverrideDao
import dev.sagor.chrono.data.local.dao.RecurrenceRuleDao
import dev.sagor.chrono.data.local.dao.ReminderDao
import dev.sagor.chrono.data.local.dao.TaskDao
import dev.sagor.chrono.data.local.entity.CalendarCategoryEntity
import dev.sagor.chrono.data.local.entity.EventEntity
import dev.sagor.chrono.data.local.entity.HolidayOverrideEntity
import dev.sagor.chrono.data.local.entity.RecurrenceRuleEntity
import dev.sagor.chrono.data.local.entity.ReminderEntity
import dev.sagor.chrono.data.local.entity.TaskEntity
import dev.sagor.chrono.data.local.toDomain
import dev.sagor.chrono.data.local.toEntity
import dev.sagor.chrono.data.preferences.SettingsDataStore
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.holiday.HolidayOverrideRecord
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.recurrence.RecurrenceExpander
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.domain.repository.SearchResults
import dev.sagor.chrono.notifications.ReminderScheduler
import dev.sagor.chrono.widget.WidgetUpdateCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepositoryImpl @Inject constructor(
    private val database: ChronoDatabase,
    private val categoryDao: CategoryDao,
    private val eventDao: EventDao,
    private val recurrenceRuleDao: RecurrenceRuleDao,
    private val reminderDao: ReminderDao,
    private val taskDao: TaskDao,
    private val holidayOverrideDao: HolidayOverrideDao,
    private val settingsDataStore: SettingsDataStore,
    private val holidayRepository: HolidayRepository,
    private val reminderScheduler: ReminderScheduler,
    private val widgetUpdateCoordinator: WidgetUpdateCoordinator,
    private val json: Json
) : CalendarRepository {

    override val categories: Flow<List<CalendarCategory>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override val preferences: Flow<UserPreferences> =
        settingsDataStore.preferencesFlow

    override val homeCustomization: Flow<HomeCustomization> =
        settingsDataStore.homeCustomizationFlow

    override val recentSearches: Flow<List<String>> =
        settingsDataStore.recentSearchesFlow

    override val holidayOverrides: Flow<List<HolidayOverrideRecord>> =
        holidayRepository.overridesFlow

    override val holidayLoadError: StateFlow<String?> =
        holidayRepository.loadError

    override suspend fun addRecentSearch(query: String) {
        settingsDataStore.addRecentSearch(query)
    }

    override suspend fun removeRecentSearch(query: String) {
        settingsDataStore.removeRecentSearch(query)
    }

    override suspend fun clearRecentSearches() {
        settingsDataStore.clearRecentSearches()
    }

    override fun observeOccurrencesInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<EventOccurrence>> {
        return combine(
            eventDao.observeEventsForRange(startDate.toEpochDay(), endDate.toEpochDay()),
            categories,
            preferences,
            holidayOverrides
        ) { eventsWithDetails, categoryList, prefs, overrides ->
            val catMap = categoryList.associateBy { it.id }
            val domainEvents = eventsWithDetails.map { it.toDomain() }
            val expanded = RecurrenceExpander.expandEvents(
                events = domainEvents,
                categoriesById = catMap,
                rangeStart = startDate,
                rangeEnd = endDate
            )
            val isBangla = LocalizedFormat.isBangla(prefs.appLanguage)
            val holidayCategory = catMap[4L]
            val holidayVisible = holidayCategory?.isVisible ?: true
            val holidays = if (holidayVisible && (prefs.showPublicHolidays || prefs.showNationalObservances || prefs.showInternationalDays)) {
                holidayRepository.getHolidaysInRange(
                    startDate = startDate,
                    endDate = endDate,
                    overrides = overrides,
                    hijriOffsetDays = prefs.hijriOffsetDays,
                    showPublicHolidays = prefs.showPublicHolidays,
                    showNationalObservances = prefs.showNationalObservances,
                    showInternationalDays = prefs.showInternationalDays,
                    isBangla = isBangla
                )
            } else {
                emptyList()
            }
            (expanded + holidays).sortedWith(
                compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime })
            )
        }.flowOn(Dispatchers.Default)
    }

    override fun observeTasksInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<CalendarTask>> {
        return combine(
            taskDao.observeTasksInRange(startDate.toEpochDay(), endDate.toEpochDay()),
            categories
        ) { tasks, categoryList ->
            val catMap = categoryList.associateBy { it.id }
            tasks.mapNotNull { entity ->
                val cat = catMap[entity.categoryId]
                if (cat != null && !cat.isVisible) return@mapNotNull null
                entity.toDomain(cat?.colorArgb ?: 0xFF3949AB)
            }
        }.flowOn(Dispatchers.Default)
    }

    override fun observeUpcomingTasks(fromDate: LocalDate): Flow<List<CalendarTask>> {
        return combine(
            taskDao.observeUpcomingTasks(fromDate.toEpochDay()),
            categories
        ) { tasks, categoryList ->
            val catMap = categoryList.associateBy { it.id }
            tasks.mapNotNull { entity ->
                val cat = catMap[entity.categoryId]
                if (cat != null && !cat.isVisible) return@mapNotNull null
                entity.toDomain(cat?.colorArgb ?: 0xFF3949AB)
            }
        }.flowOn(Dispatchers.Default)
    }

    override fun observeOverdueTasks(today: LocalDate): Flow<List<CalendarTask>> {
        return combine(
            taskDao.observeOverdueTasks(today.toEpochDay()),
            categories
        ) { tasks, categoryList ->
            val catMap = categoryList.associateBy { it.id }
            tasks.mapNotNull { entity ->
                val cat = catMap[entity.categoryId]
                if (cat != null && !cat.isVisible) return@mapNotNull null
                entity.toDomain(cat?.colorArgb ?: 0xFF3949AB)
            }
        }.flowOn(Dispatchers.Default)
    }

    override fun getUpcomingResolvedHolidays(
        fromDate: LocalDate,
        limit: Int,
        hijriOffsetDays: Int,
        includeObservances: Boolean
    ): List<ResolvedHoliday> {
        return holidayRepository.getUpcomingHolidays(
            fromDate = fromDate,
            limit = limit,
            hijriOffsetDays = hijriOffsetDays,
            includeObservances = includeObservances
        )
    }

    override fun resolveHolidaysForYear(
        year: Int,
        overrides: List<HolidayOverrideRecord>,
        hijriOffsetDays: Int,
        showPublicHolidays: Boolean,
        showNationalObservances: Boolean,
        showInternationalDays: Boolean
    ): HolidayRuleEngine.YearResolution {
        return holidayRepository.resolveYear(
            year = year,
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            showPublicHolidays = showPublicHolidays,
            showNationalObservances = showNationalObservances,
            showInternationalDays = showInternationalDays
        )
    }

    override suspend fun saveHolidayOverride(holidayKey: String, year: Int, newDate: LocalDate) {
        holidayRepository.saveOverride(holidayKey, year, newDate)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun resetHolidayOverride(holidayKey: String, year: Int) {
        holidayRepository.resetOverride(holidayKey, year)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override fun observeEventById(eventId: Long): Flow<CalendarEvent?> {
        return eventDao.observeEventById(eventId).map { it?.toDomain() }
    }

    override fun observeTaskById(taskId: Long): Flow<CalendarTask?> {
        return combine(
            taskDao.observeTaskById(taskId),
            categories
        ) { task, catList ->
            val catColor = catList.firstOrNull { it.id == task?.categoryId }?.colorArgb ?: 0xFF3949AB
            task?.toDomain(catColor)
        }
    }

    override fun search(query: String): Flow<SearchResults> {
        val trimmed = query.trim()
        val today = LocalDate.now()
        val agendaStart = today
        val agendaEnd = if (trimmed.isBlank()) today.plusDays(150) else today.plusDays(365)

        val upcomingOccsFlow = observeOccurrencesInRange(agendaStart, agendaEnd)
        val upcomingTasksFlow = observeTasksInRange(agendaStart, agendaEnd)

        if (trimmed.isBlank()) {
            return combine(
                upcomingOccsFlow,
                upcomingTasksFlow
            ) { agendaOccs, agendaTasks ->
                val limitedOccs = agendaOccs.take(60)
                val limitedTasks = agendaTasks.take(40)
                SearchResults(
                    occurrences = limitedOccs,
                    tasks = limitedTasks,
                    agendaOccurrences = limitedOccs,
                    agendaTasks = limitedTasks
                )
            }.flowOn(Dispatchers.Default)
        }

        return combine(
            eventDao.searchEvents(trimmed),
            taskDao.searchTasks(trimmed),
            categories,
            preferences,
            holidayOverrides
        ) { events, tasks, categoryList, prefs, overrides ->
            val catMap = categoryList.associateBy { it.id }
            val isBangla = LocalizedFormat.isBangla(prefs.appLanguage)
            val locale = if (isBangla) Locale("bn") else Locale.ENGLISH

            val dbMatchedOccurrences = events.map { details ->
                val domain = details.toDomain()
                val cat = catMap[domain.categoryId]
                val zone = runCatching { java.time.ZoneId.of(domain.zoneId) }
                    .getOrDefault(java.time.ZoneId.systemDefault())
                EventOccurrence(
                    eventId = domain.id,
                    title = domain.title,
                    description = domain.description,
                    location = domain.location,
                    occurrenceDate = domain.startDate,
                    startDateTime = java.time.ZonedDateTime.of(domain.startDate, domain.startTime, zone),
                    endDateTime = java.time.ZonedDateTime.of(domain.endDate, domain.endTime, zone),
                    isAllDay = domain.isAllDay,
                    categoryId = domain.categoryId,
                    categoryName = cat?.let { LocalizedFormat.displayCategoryName(it, locale) } ?: "Personal",
                    categoryColorArgb = cat?.colorArgb ?: 0xFF3949AB,
                    isRecurring = domain.recurrenceRule != null &&
                        domain.recurrenceRule.frequency != RecurrenceFrequency.NONE,
                    reminders = domain.reminders
                )
            }
            val holidayCategory = catMap[4L]
            val holidayVisible = holidayCategory?.isVisible ?: true
            val matchedHolidays = if (holidayVisible && (prefs.showPublicHolidays || prefs.showNationalObservances || prefs.showInternationalDays)) {
                holidayRepository.searchHolidays(
                    query = trimmed,
                    overrides = overrides,
                    hijriOffsetDays = prefs.hijriOffsetDays,
                    showPublicHolidays = prefs.showPublicHolidays,
                    showNationalObservances = prefs.showNationalObservances,
                    showInternationalDays = prefs.showInternationalDays,
                    isBangla = isBangla
                )
            } else {
                emptyList()
            }

            val allMatchedEvents = (dbMatchedOccurrences + matchedHolidays)
                .distinctBy { Triple(it.eventId, it.occurrenceDate, it.title) }
                .sortedWith(compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime }))

            val allMatchedTasks = tasks.map {
                val cat = catMap[it.categoryId]
                it.toDomain(cat?.colorArgb ?: 0xFF3949AB)
            }.sortedWith(compareBy({ it.dueDate }, { it.dueTime ?: java.time.LocalTime.MAX }, { it.id }))

            val upcomingAgendaEvents = allMatchedEvents.filter { !it.occurrenceDate.isBefore(today) }
            val upcomingAgendaTasks = allMatchedTasks.filter { !it.dueDate.isBefore(today) }

            SearchResults(
                occurrences = allMatchedEvents,
                tasks = allMatchedTasks,
                agendaOccurrences = upcomingAgendaEvents,
                agendaTasks = upcomingAgendaTasks
            )
        }.flowOn(Dispatchers.Default)
    }

    override suspend fun getEventById(eventId: Long): CalendarEvent? {
        return eventDao.getEventById(eventId)?.toDomain()
    }

    override suspend fun getTaskById(taskId: Long): CalendarTask? {
        val entity = taskDao.getTaskById(taskId) ?: return null
        val cats = categoryDao.getAllOnce()
        val color = cats.firstOrNull { it.id == entity.categoryId }?.colorArgb ?: 0xFF3949AB
        return entity.toDomain(color)
    }

    override suspend fun saveEvent(event: CalendarEvent): Long {
        val now = System.currentTimeMillis()
        val savedId = database.withTransaction {
            val entity = event.copy(updatedAtMillis = now).toEntity()
            val eventId = if (entity.id == 0L) {
                eventDao.insertEvent(entity)
            } else {
                eventDao.updateEvent(entity)
                entity.id
            }

            recurrenceRuleDao.deleteForEvent(eventId)
            val rule = event.recurrenceRule
            if (rule != null && rule.frequency != RecurrenceFrequency.NONE) {
                recurrenceRuleDao.insert(rule.copy(id = 0).toEntity(eventId))
            }

            reminderDao.deleteForEvent(eventId)
            if (event.reminders.isNotEmpty()) {
                reminderDao.insertAll(
                    event.reminders.map {
                        ReminderEntity(eventId = eventId, minutesBefore = it.minutesBefore)
                    }
                )
            }
            eventId
        }

        val savedEvent = getEventById(savedId)
        val catName = categoryDao.getAllOnce().firstOrNull { it.id == event.categoryId }?.name ?: "Personal"
        reminderScheduler.cancelEventReminders(savedId)
        if (savedEvent != null) {
            reminderScheduler.scheduleEventReminders(savedEvent, catName)
        }
        widgetUpdateCoordinator.notifyDataChanged()
        return savedId
    }

    override suspend fun deleteEvent(eventId: Long) {
        reminderScheduler.cancelEventReminders(eventId)
        eventDao.deleteEventById(eventId)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun skipRecurringOccurrence(eventId: Long, occurrenceDate: LocalDate) {
        val existing = getEventById(eventId) ?: return
        val rule = existing.recurrenceRule ?: return
        val updatedRule = rule.copy(
            exceptionEpochDays = rule.exceptionEpochDays + occurrenceDate.toEpochDay()
        )
        saveEvent(existing.copy(recurrenceRule = updatedRule))
    }

    override suspend fun duplicateEvent(eventId: Long): Long? {
        val existing = getEventById(eventId) ?: return null
        val cloned = existing.copy(
            id = 0L,
            title = "${existing.title} (Copy)",
            recurrenceRule = existing.recurrenceRule?.copy(id = 0L, eventId = 0L),
            reminders = existing.reminders.map { it.copy(id = 0L, eventId = null) }
        )
        return saveEvent(cloned)
    }

    override suspend fun saveTask(task: CalendarTask): Long {
        val now = System.currentTimeMillis()
        val id = taskDao.insertTask(task.copy(updatedAtMillis = now).toEntity())
        val savedTask = getTaskById(id)
        if (savedTask != null) {
            reminderScheduler.scheduleTaskReminder(savedTask)
        }
        widgetUpdateCoordinator.notifyDataChanged()
        return id
    }

    override suspend fun toggleTaskCompletion(taskId: Long, isCompleted: Boolean) {
        taskDao.updateCompletion(taskId, isCompleted)
        val task = getTaskById(taskId)
        if (isCompleted) {
            reminderScheduler.cancelTaskReminder(taskId)
        } else if (task != null) {
            reminderScheduler.scheduleTaskReminder(task)
        }
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun rescheduleTaskTomorrow(taskId: Long) {
        val task = getTaskById(taskId) ?: return
        val nextDay = maxOf(LocalDate.now().plusDays(1), task.dueDate.plusDays(1))
        saveTask(task.copy(dueDate = nextDay))
    }

    override suspend fun deleteTask(taskId: Long) {
        reminderScheduler.cancelTaskReminder(taskId)
        taskDao.deleteTaskById(taskId)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun saveCategory(category: CalendarCategory): Long {
        val id = categoryDao.insert(category.toEntity())
        widgetUpdateCoordinator.notifyDataChanged()
        return id
    }

    override suspend fun toggleCategoryVisibility(categoryId: Long, isVisible: Boolean) {
        categoryDao.updateVisibility(categoryId, isVisible)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun deleteCategory(categoryId: Long) {
        categoryDao.deleteCustom(categoryId)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        settingsDataStore.updatePreferences(transform)
        widgetUpdateCoordinator.notifyDataChanged()
    }

    override suspend fun updateHomeCustomization(transform: (HomeCustomization) -> HomeCustomization) {
        settingsDataStore.updateHomeCustomization(transform)
    }

    override suspend fun resetHomeCustomization() {
        settingsDataStore.resetHomeCustomization()
    }

    override suspend fun exportToJson(): String {
        val categories = categoryDao.getAllOnce().map {
            CategoryBackup(
                id = it.id,
                name = it.name,
                colorArgb = it.colorArgb,
                isVisible = it.isVisible,
                isDefault = it.isDefault
            )
        }
        val events = eventDao.getAllEventsOnce().map { details ->
            val e = details.event
            val r = details.recurrenceRule
            EventBackup(
                id = e.id,
                title = e.title,
                description = e.description,
                location = e.location,
                startDateEpochDay = e.startDateEpochDay,
                startSecondOfDay = e.startSecondOfDay,
                endDateEpochDay = e.endDateEpochDay,
                endSecondOfDay = e.endSecondOfDay,
                isAllDay = e.isAllDay,
                zoneId = e.zoneId,
                categoryId = e.categoryId,
                recurrenceRule = r?.let {
                    RecurrenceRuleBackup(
                        frequency = it.frequency,
                        interval = it.interval,
                        daysOfWeek = it.daysOfWeek.map { dow -> dow.value },
                        endType = it.endType,
                        count = it.count,
                        untilEpochDay = it.untilEpochDay,
                        exceptionEpochDays = it.exceptionEpochDays.toList()
                    )
                },
                reminderMinutes = details.reminders.map { it.minutesBefore }
            )
        }
        val tasks = taskDao.getAllTasksOnce().map { t ->
            TaskBackup(
                id = t.id,
                title = t.title,
                notes = t.notes,
                dueDateEpochDay = t.dueDateEpochDay,
                dueSecondOfDay = t.dueSecondOfDay,
                priority = t.priority,
                isCompleted = t.isCompleted,
                categoryId = t.categoryId,
                reminderMinutesBefore = t.reminderMinutesBefore
            )
        }
        val overrides = holidayOverrideDao.getAllOnce().map { o ->
            HolidayOverrideBackup(
                holidayKey = o.holidayKey,
                year = o.year,
                overrideEpochDay = o.overrideEpochDay,
                isHidden = o.isHidden
            )
        }
        val payload = ChronoBackupPayload(
            version = 1,
            categories = categories,
            events = events,
            tasks = tasks,
            holidayOverrides = overrides
        )
        return json.encodeToString(ChronoBackupPayload.serializer(), payload)
    }

    override suspend fun importFromJson(jsonString: String): Result<Int> = runCatching {
        val payload = json.decodeFromString(ChronoBackupPayload.serializer(), jsonString)
        // Cancel every previously registered alarm BEFORE clearing the DB so deleted items never fire
        reminderScheduler.cancelAllRegistered()

        var importedCount = 0
        database.withTransaction {
            taskDao.clearAll()
            eventDao.clearAll()
            categoryDao.clearAll()
            holidayOverrideDao.clearAll()

            val categoriesToInsert = if (payload.categories.isEmpty()) {
                listOf(
                    CalendarCategoryEntity(1, "Personal", 0xFF3949AB, true, true),
                    CalendarCategoryEntity(2, "Work", 0xFF00897B, true, true),
                    CalendarCategoryEntity(3, "Birthday", 0xFFE91E63, true, true),
                    CalendarCategoryEntity(4, "Holiday", 0xFFFF6B4A, true, true)
                )
            } else {
                payload.categories.map {
                    CalendarCategoryEntity(
                        id = it.id,
                        name = it.name,
                        colorArgb = it.colorArgb,
                        isVisible = it.isVisible,
                        isDefault = it.isDefault
                    )
                }
            }
            categoryDao.insertAll(categoriesToInsert)

            for (ev in payload.events) {
                val hasRec = ev.recurrenceRule != null &&
                    ev.recurrenceRule.frequency != RecurrenceFrequency.NONE
                val newEventId = eventDao.insertEvent(
                    EventEntity(
                        id = 0,
                        title = ev.title,
                        description = ev.description,
                        location = ev.location,
                        startDateEpochDay = ev.startDateEpochDay,
                        startSecondOfDay = ev.startSecondOfDay,
                        endDateEpochDay = ev.endDateEpochDay,
                        endSecondOfDay = ev.endSecondOfDay,
                        isAllDay = ev.isAllDay,
                        zoneId = ev.zoneId,
                        categoryId = ev.categoryId,
                        hasRecurrence = hasRec
                    )
                )
                ev.recurrenceRule?.let { rule ->
                    if (rule.frequency != RecurrenceFrequency.NONE) {
                        recurrenceRuleDao.insert(
                            RecurrenceRuleEntity(
                                eventId = newEventId,
                                frequency = rule.frequency,
                                interval = rule.interval,
                                daysOfWeek = rule.daysOfWeek.mapNotNull { runCatching { DayOfWeek.of(it) }.getOrNull() }.toSet(),
                                endType = rule.endType,
                                count = rule.count,
                                untilEpochDay = rule.untilEpochDay,
                                exceptionEpochDays = rule.exceptionEpochDays.toSet()
                            )
                        )
                    }
                }
                if (ev.reminderMinutes.isNotEmpty()) {
                    reminderDao.insertAll(
                        ev.reminderMinutes.map { mins ->
                            ReminderEntity(eventId = newEventId, minutesBefore = mins)
                        }
                    )
                }
                importedCount++
            }

            for (t in payload.tasks) {
                taskDao.insertTask(
                    TaskEntity(
                        id = 0,
                        title = t.title,
                        notes = t.notes,
                        dueDateEpochDay = t.dueDateEpochDay,
                        dueSecondOfDay = t.dueSecondOfDay,
                        priority = t.priority,
                        isCompleted = t.isCompleted,
                        categoryId = t.categoryId,
                        reminderMinutesBefore = t.reminderMinutesBefore
                    )
                )
                importedCount++
            }

            if (payload.holidayOverrides.isNotEmpty()) {
                holidayOverrideDao.insertAll(
                    payload.holidayOverrides.map { o ->
                        HolidayOverrideEntity(
                            holidayKey = o.holidayKey,
                            year = o.year,
                            overrideEpochDay = o.overrideEpochDay,
                            isHidden = o.isHidden
                        )
                    }
                )
            }
        }
        holidayRepository.invalidateCache()
        rescheduleAllReminders()
        widgetUpdateCoordinator.notifyDataChanged()
        importedCount
    }

    override suspend fun exportToIcs(eventId: Long?): String {
        val events = if (eventId != null) {
            listOfNotNull(getEventById(eventId))
        } else {
            eventDao.getAllEventsOnce().map { it.toDomain() }
        }
        return IcsConverter.exportEvents(events)
    }

    override suspend fun importFromIcs(icsContent: String): Result<IcsImportResult> = runCatching {
        val defaultReminder = preferences.first().defaultReminderMinutes
        val parsed = IcsConverter.parseEvents(icsContent, defaultReminder)
        if (parsed.isEmpty()) error("No valid VEVENT entries found in .ics file")

        val result = database.withTransaction {
            val existing = eventDao.getAllEventsOnce().map { it.toDomain() }
            val uniqueToInsert = IcsConverter.dedupeAgainstExisting(parsed, existing)
            val now = System.currentTimeMillis()
            for (ev in uniqueToInsert) {
                val hasRec = ev.recurrenceRule != null &&
                    ev.recurrenceRule.frequency != RecurrenceFrequency.NONE
                val newEventId = eventDao.insertEvent(
                    ev.copy(id = 0L, updatedAtMillis = now).toEntity().copy(hasRecurrence = hasRec)
                )
                val rule = ev.recurrenceRule
                if (rule != null && rule.frequency != RecurrenceFrequency.NONE) {
                    recurrenceRuleDao.insert(rule.copy(id = 0L).toEntity(newEventId))
                }
                if (ev.reminders.isNotEmpty()) {
                    reminderDao.insertAll(
                        ev.reminders.map { rem ->
                            ReminderEntity(eventId = newEventId, minutesBefore = rem.minutesBefore)
                        }
                    )
                }
            }
            IcsImportResult(
                imported = uniqueToInsert.size,
                skipped = (parsed.size - uniqueToInsert.size).coerceAtLeast(0)
            )
        }
        if (result.imported > 0) {
            rescheduleAllReminders()
            widgetUpdateCoordinator.notifyDataChanged()
        }
        result
    }

    override suspend fun exportMonthToPdf(yearMonth: YearMonth): ByteArray {
        val start = yearMonth.atDay(1)
        val end = yearMonth.atEndOfMonth()
        val prefs = preferences.first()
        val occurrences = observeOccurrencesInRange(start, end).first()
        val tasks = observeTasksInRange(start, end).first()
        return PdfCalendarExporter.exportMonthSchedulePdf(
            yearMonth = yearMonth,
            occurrences = occurrences,
            tasks = tasks,
            weekStartDay = prefs.weekStartDay,
            is24Hour = prefs.is24HourFormat,
            accentArgb = prefs.accentPreset.primaryArgb.toInt()
        )
    }

    override suspend fun exportSingleEventToPdf(eventId: Long, occurrenceDate: LocalDate): ByteArray? {
        val event = getEventById(eventId) ?: return null
        val prefs = preferences.first()
        val cat = categoryDao.getAllOnce().firstOrNull { it.id == event.categoryId }
        return PdfCalendarExporter.exportSingleEventPdf(
            event = event,
            categoryName = cat?.name ?: "Personal",
            occurrenceDate = occurrenceDate,
            is24Hour = prefs.is24HourFormat,
            accentArgb = (cat?.colorArgb ?: prefs.accentPreset.primaryArgb).toInt()
        )
    }

    override suspend fun rescheduleAllReminders() {
        val cats = categoryDao.getAllOnce().associateBy { it.id }
        val events = eventDao.getAllEventsOnce().map { details ->
            val domain = details.toDomain()
            val catName = cats[domain.categoryId]?.name ?: "Personal"
            domain to catName
        }
        val tasks = taskDao.getAllTasksOnce().map { t ->
            t.toDomain(cats[t.categoryId]?.colorArgb ?: 0xFF3949AB)
        }
        reminderScheduler.rescheduleAllBounded(events, tasks)
    }
}
