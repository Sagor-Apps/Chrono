package dev.sagor.chrono.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.HomeSectionId
import dev.sagor.chrono.domain.parser.QuickAddDraft
import dev.sagor.chrono.ui.dashboard.sections.GreetingAndQuickAddSection
import dev.sagor.chrono.ui.dashboard.sections.HomeBirthdaysSection
import dev.sagor.chrono.ui.dashboard.sections.HomeExploreTilesSection
import dev.sagor.chrono.ui.dashboard.sections.HomeHighlightSection
import dev.sagor.chrono.ui.dashboard.sections.HomeNext7DaysSection
import dev.sagor.chrono.ui.dashboard.sections.HomeOverdueSection
import dev.sagor.chrono.ui.dashboard.sections.HomeQuickActionsRow
import dev.sagor.chrono.ui.dashboard.sections.HomeTodayScheduleSection
import dev.sagor.chrono.ui.dashboard.sections.HomeTomorrowSection
import dev.sagor.chrono.ui.dashboard.sections.HomeTopBar
import dev.sagor.chrono.ui.dashboard.sections.HomeTripleDateHeroCard
import dev.sagor.chrono.ui.dashboard.sections.HomeUpcomingHolidaysSection
import dev.sagor.chrono.ui.home.components.FreeSlotSheet
import dev.sagor.chrono.ui.home.components.QuickAddBottomSheet
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun HomeDashboardScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenCustomize: () -> Unit = {},
    onOpenCalendar: () -> Unit,
    onOpenCalendarDay: (LocalDate) -> Unit = { onOpenCalendar() },
    onOpenAgenda: () -> Unit = onOpenCalendar,
    onOpenFullMonth: () -> Unit,
    onOpenBangla: () -> Unit,
    onOpenHijri: () -> Unit,
    onOpenWorldCalendars: () -> Unit = {},
    onOpenHolidaysMoon: () -> Unit = {},
    onOpenDateCalculator: () -> Unit = {},
    viewModel: HomeDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentDateTime by remember { mutableStateOf(LocalDateTime.now()) }
    var quickAddQuery by remember { mutableStateOf("") }
    var pendingDraft by remember { mutableStateOf<QuickAddDraft?>(null) }
    var showFreeSlotSheet by remember { mutableStateOf(false) }

    // Refresh today on resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentDateTime = LocalDateTime.now()
        viewModel.refreshToday()
    }

    // Refresh at next midnight + periodic clock tick every 30s
    LaunchedEffect(state.today) {
        while (true) {
            val now = LocalDateTime.now()
            currentDateTime = now
            viewModel.refreshToday()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay().plusSeconds(1)
            val millisUntilMidnight = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(minOf(30_000L, millisUntilMidnight))
        }
    }

    val today = state.today
    val orderedSections = remember(state.homeCustomization) {
        state.homeCustomization.enabledOrderedIds
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            HomeTopBar(
                onOpenDrawer = onOpenDrawer,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
                onOpenCustomize = onOpenCustomize
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Fixed ②: Greeting + Smart Quick-Add bar
            item(key = "greeting_quick_add") {
                GreetingAndQuickAddSection(
                    currentDateTime = currentDateTime,
                    is24Hour = state.preferences.is24HourFormat,
                    query = quickAddQuery,
                    onQueryChange = { quickAddQuery = it },
                    onSubmitDraft = { draft -> pendingDraft = draft }
                )
            }

            // Fixed ③: Date card (English / বাংলা / Hijri)
            item(key = "triple_hero") {
                HomeTripleDateHeroCard(
                    today = today,
                    hijriOffsetDays = state.preferences.hijriOffsetDays,
                    onOpenCalendar = onOpenCalendar,
                    onOpenBangla = onOpenBangla,
                    onOpenHijri = onOpenHijri,
                    onOpenFullMonth = onOpenFullMonth
                )
            }

            // Fixed ④: Quick actions
            item(key = "quick_actions") {
                HomeQuickActionsRow(
                    onNewEvent = { onOpenEventEditor(null, today, null) },
                    onNewTask = { onOpenTaskEditor(null, today) },
                    onOpenFullMonth = onOpenFullMonth,
                    onOpenFreeTime = { showFreeSlotSheet = true }
                )
            }

            // Customizable cards ⑤–⑫ in user-defined order
            orderedSections.forEach { sectionId ->
                when (sectionId) {
                    HomeSectionId.OVERDUE -> {
                        if (state.overdueTasks.isNotEmpty()) {
                            item(key = "section_overdue") {
                                HomeOverdueSection(
                                    overdueTasks = state.overdueTasks,
                                    onToggleComplete = viewModel::toggleTaskCompletion,
                                    onRescheduleTomorrow = viewModel::rescheduleTaskTomorrow,
                                    onOpenTask = { id -> onOpenTaskEditor(id, null) },
                                    onSeeAll = onOpenAgenda
                                )
                            }
                        }
                    }

                    HomeSectionId.HIGHLIGHT -> {
                        val showHighlight = state.countdownOccurrence != null ||
                            state.todayOccurrences.isNotEmpty() ||
                            state.todayTasks.isNotEmpty()
                        if (showHighlight) {
                            item(key = "section_highlight") {
                                HomeHighlightSection(
                                    countdownOccurrence = state.countdownOccurrence,
                                    nextUpOccurrence = state.nextUpOccurrence,
                                    todayOccurrences = state.todayOccurrences,
                                    todayTasks = state.todayTasks,
                                    overdueCount = state.overdueTasks.size,
                                    currentTime = currentDateTime.toLocalTime(),
                                    is24Hour = state.preferences.is24HourFormat,
                                    onOpenEventDetail = onOpenEventDetail
                                )
                            }
                        }
                    }

                    HomeSectionId.SCHEDULE -> {
                        item(key = "section_schedule") {
                            HomeTodayScheduleSection(
                                todayOccurrences = state.todayOccurrences,
                                todayTasks = state.todayTasks,
                                doneCount = state.scheduleDoneCount,
                                totalCount = state.scheduleTotalCount,
                                is24Hour = state.preferences.is24HourFormat,
                                onOpenCalendar = onOpenCalendar,
                                onOpenEventDetail = onOpenEventDetail,
                                onOpenTask = { id -> onOpenTaskEditor(id, null) },
                                onToggleTask = viewModel::toggleTaskCompletion,
                                onRescheduleTaskTomorrow = viewModel::rescheduleTaskTomorrow
                            )
                        }
                    }

                    HomeSectionId.NEXT_7_DAYS -> {
                        item(key = "section_next7days") {
                            HomeNext7DaysSection(
                                days = state.next7Days,
                                onDayClick = onOpenCalendarDay
                            )
                        }
                    }

                    HomeSectionId.TOMORROW -> {
                        item(key = "section_tomorrow") {
                            HomeTomorrowSection(
                                tomorrowOccurrences = state.tomorrowOccurrences,
                                tomorrowTasks = state.tomorrowTasks,
                                is24Hour = state.preferences.is24HourFormat,
                                onOpenEventDetail = onOpenEventDetail,
                                onOpenTask = { id -> onOpenTaskEditor(id, null) },
                                onOpenTomorrowInCalendar = { onOpenCalendarDay(today.plusDays(1)) }
                            )
                        }
                    }

                    HomeSectionId.BIRTHDAYS -> {
                        if (state.birthdays.isNotEmpty()) {
                            item(key = "section_birthdays") {
                                HomeBirthdaysSection(
                                    birthdays = state.birthdays,
                                    onOpenEventDetail = onOpenEventDetail
                                )
                            }
                        }
                    }

                    HomeSectionId.HOLIDAYS -> {
                        if (state.upcomingHolidays.isNotEmpty()) {
                            item(key = "section_holidays") {
                                HomeUpcomingHolidaysSection(
                                    today = today,
                                    holidays = state.upcomingHolidays,
                                    onOpenHolidaysMoon = onOpenHolidaysMoon
                                )
                            }
                        }
                    }

                    HomeSectionId.EXPLORE -> {
                        item(key = "section_explore") {
                            HomeExploreTilesSection(
                                onOpenWorldCalendars = onOpenWorldCalendars,
                                onOpenHolidaysMoon = onOpenHolidaysMoon,
                                onOpenDateCalculator = onOpenDateCalculator
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDraft?.let { draft ->
        QuickAddBottomSheet(
            targetDate = draft.date,
            categories = state.categories,
            is24Hour = state.preferences.is24HourFormat,
            initialDraft = draft,
            onDismiss = { pendingDraft = null },
            onSaveEvent = { title, date, isAllDay, startTime, durationMinutes, categoryId ->
                viewModel.quickCreateEvent(title, date, isAllDay, startTime, durationMinutes, categoryId)
                quickAddQuery = ""
            },
            onSaveEventWithRecurrence = { title, date, isAllDay, startTime, durationMinutes, categoryId, rec, weekday ->
                viewModel.quickCreateEvent(title, date, isAllDay, startTime, durationMinutes, categoryId, rec, weekday)
                quickAddQuery = ""
            },
            onSaveTask = { title, date, priority, categoryId ->
                viewModel.quickCreateTask(title, date, priority, categoryId)
                quickAddQuery = ""
            },
            onOpenFullEventEditor = { d ->
                quickAddQuery = ""
                onOpenEventEditor(null, d, draft.startTime)
            },
            onOpenFullTaskEditor = { d ->
                quickAddQuery = ""
                onOpenTaskEditor(null, d)
            }
        )
    }

    if (showFreeSlotSheet) {
        FreeSlotSheet(
            selectedDate = today,
            occurrences = state.allRangeOccurrences,
            is24Hour = state.preferences.is24HourFormat,
            onDismiss = { showFreeSlotSheet = false },
            onBookSlot = { date, startTime ->
                onOpenEventEditor(null, date, startTime)
            }
        )
    }
}
