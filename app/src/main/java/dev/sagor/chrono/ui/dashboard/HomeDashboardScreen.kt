package dev.sagor.chrono.ui.dashboard

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.FreeSlotSheet
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.Year
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject

data class HomeDashboardUiState(
    val today: LocalDate = LocalDate.now(),
    val todayOccurrences: List<EventOccurrence> = emptyList(),
    val upcomingHolidays: List<EventOccurrence> = emptyList(),
    val todayTasks: List<CalendarTask> = emptyList(),
    val overdueTasks: List<CalendarTask> = emptyList(),
    val allRangeOccurrences: List<EventOccurrence> = emptyList(),
    val nextUpOccurrence: EventOccurrence? = null,
    val countdownOccurrence: EventOccurrence? = null,
    val preferences: UserPreferences = UserPreferences()
)

@HiltViewModel
class HomeDashboardViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _todayFlow = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = _todayFlow.flatMapLatest { d ->
        repository.observeOccurrencesInRange(d, d.plusDays(90))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tasksFlow = _todayFlow.flatMapLatest { d ->
        repository.observeTasksInRange(d, d.plusDays(7))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val upcomingTasksFlow = _todayFlow.flatMapLatest { d ->
        repository.observeUpcomingTasks(d)
    }

    val uiState: StateFlow<HomeDashboardUiState> = combine(
        _todayFlow,
        occurrencesFlow,
        tasksFlow,
        upcomingTasksFlow,
        repository.preferences
    ) { today, occs, tasks, upcomingTasks, prefs ->
        val nowZdt = ZonedDateTime.now()
        val todayOccs = occs.filter { it.occurrenceDate == today }
        val nextUp = todayOccs
            .filter { !it.isAllDay && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }
            ?: todayOccs.firstOrNull()
        val countdownOcc = occs
            .filter { !it.isHoliday && it.eventId > 0L && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }
        val holidays = occs
            .filter { it.isHoliday }
            .distinctBy { it.occurrenceDate to it.title }
            .take(6)
        val todayTaskList = tasks.filter { it.dueDate == today }
        val overdue = upcomingTasks.filter { !it.isCompleted && it.dueDate.isBefore(today) }

        HomeDashboardUiState(
            today = today,
            todayOccurrences = todayOccs,
            upcomingHolidays = holidays,
            todayTasks = todayTaskList,
            overdueTasks = overdue,
            allRangeOccurrences = occs,
            nextUpOccurrence = nextUp,
            countdownOccurrence = countdownOcc,
            preferences = prefs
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenFullMonth: () -> Unit,
    onOpenBangla: () -> Unit,
    onOpenHijri: () -> Unit,
    onOpenWorldCalendars: () -> Unit = {},
    onOpenHolidaysMoon: () -> Unit = {},
    viewModel: HomeDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var showFreeSlotSheet by remember { mutableStateOf(false) }

    val weekdayFormatter = remember { DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()) }
    val fullDateFormatter = remember { DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()) }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            viewModel.refreshToday()
            delay(30_000L)
        }
    }

    val today = state.today
    val hijriOffset = state.preferences.hijriOffsetDays
    val bangla = remember(today) { SecondaryCalendarConverter.toBangla(today) }
    val hijri = remember(today, hijriOffset) { SecondaryCalendarConverter.toHijri(today, hijriOffset) }
    val moon = remember(hijri) { SecondaryCalendarConverter.calculateMoonPhase(hijri.day) }
    val banglaSeason = remember(bangla) { SecondaryCalendarConverter.getBanglaSeason(bangla.monthNumber) }
    val banglaWeekday = remember(today) { SecondaryCalendarConverter.getBanglaWeekday(today.dayOfWeek) }

    val dayOfYear = today.dayOfYear
    val daysInYear = if (Year.isLeap(today.year.toLong())) 366 else 365
    val yearProgress by animateFloatAsState(
        targetValue = dayOfYear.toFloat() / daysInYear.toFloat(),
        animationSpec = tween(700),
        label = "year_progress"
    )
    val weekNumber = remember(today) { today.get(WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear()) }

    val greeting = remember(currentTime.hour) {
        when (currentTime.hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..20 -> "Good Evening"
            else -> "Peaceful Night"
        }
    }

    val completedTasks = state.todayTasks.count { it.isCompleted }
    val totalTasks = state.todayTasks.size
    val taskProgress by animateFloatAsState(
        targetValue = if (totalTasks > 0) completedTasks.toFloat() / totalTasks.toFloat() else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dashboard_task_progress"
    )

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
                            text = greeting,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Chrono Today",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 2.dp)
                    ) {
                        Text(
                            text = CalendarMath.formatTime(currentTime, state.preferences.is24HourFormat),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("dashboard_search_button")
                    ) {
                        SaxIcon(
                            ChronoIcons.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Triple-Calendar Glass Bento Hero (English + বাংলা + Arabic/Hijri)
            item(key = "triple_hero") {
                val primary = MaterialTheme.colorScheme.primary
                val secondary = MaterialTheme.colorScheme.secondary
                val tertiary = MaterialTheme.colorScheme.tertiary

                GlassCard(
                    shape = RoundedCornerShape(28.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    alpha = 0.92f,
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("triple_calendar_hero_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // English / Gregorian primary card header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "ENGLISH",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = today.format(weekdayFormatter),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = today.format(fullDateFormatter),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Wk $weekNumber",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Year progress bar
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Day $dayOfYear of $daysInYear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(yearProgress * 100).toInt()}% of ${today.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { yearProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = primary,
                                trackColor = primary.copy(alpha = 0.20f)
                            )
                        }

                        // Bangla & Arabic (Hijri) high-contrast Bento tiles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = onOpenBangla,
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                border = BorderStroke(1.dp, secondary.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hero_bangla_tile")
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        SaxIcon(
                                            resId = ChronoIcons.Sun,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "বাংলা • BANGLA",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text(
                                        text = "${SecondaryCalendarConverter.toBanglaDigits(bangla.day)} ${bangla.scriptMonthName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bangla.day} ${bangla.monthName} ${bangla.year}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$banglaWeekday • ${banglaSeason.substringBefore(" (")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                onClick = onOpenHijri,
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                border = BorderStroke(1.dp, tertiary.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hero_hijri_tile")
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        SaxIcon(
                                            resId = ChronoIcons.Moon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "ARABIC • HIJRI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    Text(
                                        text = "${hijri.day} ${hijri.scriptMonthName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${hijri.monthName} • ${hijri.year} AH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${moon.name} (${moon.illuminationPercent}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Sync & Full Month shortcut row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (moon.isWhiteDay) {
                                    "White Day (Ayyam al-Bid) • ${moon.illuminationPercent}% Moon"
                                } else {
                                    "Lunar ${moon.name} • ${moon.illuminationPercent}% lit"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onOpenFullMonth,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("hero_full_month_chip")
                            ) {
                                Text(
                                    text = "Full Month →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick Actions Glass Strip (Event, Task, Month+, Free Time)
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionGlassTile(
                        label = "Event",
                        iconRes = ChronoIcons.CalendarAdd,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_new_event_btn"),
                        onClick = { onOpenEventEditor(null, today, null) }
                    )
                    QuickActionGlassTile(
                        label = "Task",
                        iconRes = ChronoIcons.TaskSquare,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_new_task_btn"),
                        onClick = { onOpenTaskEditor(null, today) }
                    )
                    QuickActionGlassTile(
                        label = "Full Month",
                        iconRes = ChronoIcons.Grid,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_full_month_btn"),
                        onClick = onOpenFullMonth
                    )
                    QuickActionGlassTile(
                        label = "Free Time",
                        iconRes = ChronoIcons.MagicStar,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_free_time_btn"),
                        onClick = { showFreeSlotSheet = true }
                    )
                }
            }

            // 2b. World Calendars & Moon Explorer Shortcuts
            item(key = "explore_shortcuts") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenWorldCalendars,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_world_calendars_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.Global,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "World Calendars",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenHolidaysMoon,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_holidays_moon_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.Moon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Holidays & Moon",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Upcoming Event Countdown Card
            state.countdownOccurrence?.let { countdownOcc ->
                item(key = "upcoming_countdown") {
                    val nowZdt = ZonedDateTime.now()
                    val countdownBadge = remember(countdownOcc, currentTime) {
                        formatCountdownBadge(nowZdt, countdownOcc)
                    }
                    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
                    val catColor = Color(countdownOcc.categoryColorArgb)
                    val readableCatColor = catColor.readableOnSurface(isDark)
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        alpha = 0.90f,
                        onClick = { onOpenEventDetail(countdownOcc) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dash_countdown_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(catColor.copy(alpha = if (isDark) 0.24f else 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                SaxIcon(
                                    resId = ChronoIcons.Countdown,
                                    contentDescription = "Upcoming countdown",
                                    tint = readableCatColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "EVENT COUNTDOWN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = readableCatColor
                                )
                                Text(
                                    text = countdownOcc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(countdownOcc.occurrenceDate.format(shortDateFormatter))
                                        if (!countdownOcc.isAllDay) {
                                            append(" • ")
                                            append(CalendarMath.formatTime(countdownOcc.startDateTime.toLocalTime(), state.preferences.is24HourFormat))
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = countdownBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Today's Overview / Highlight (only shown when at least one event or task exists today)
            val hasTodayActivity = state.todayOccurrences.isNotEmpty() || state.todayTasks.isNotEmpty()
            if (hasTodayActivity) {
                item(key = "today_pulse") {
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today_overview_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (state.nextUpOccurrence != null) "TODAY'S HIGHLIGHT" else "TODAY'S OVERVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = state.nextUpOccurrence?.title
                                        ?: "${state.todayOccurrences.size} events • $totalTasks tasks planned",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = state.nextUpOccurrence?.let { occ ->
                                        if (occ.isAllDay) "All day"
                                        else "${CalendarMath.formatTime(occ.startDateTime.toLocalTime(), state.preferences.is24HourFormat)} – " +
                                            CalendarMath.formatTime(occ.endDateTime.toLocalTime(), state.preferences.is24HourFormat)
                                    } ?: if (state.overdueTasks.isNotEmpty()) {
                                        "${state.overdueTasks.size} overdue task(s) waiting"
                                    } else {
                                        "$completedTasks of $totalTasks task(s) completed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    progress = { if (totalTasks > 0) taskProgress else 1f },
                                    modifier = Modifier.size(54.dp),
                                    strokeWidth = 5.dp,
                                    color = if (totalTasks > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                )
                                Text(
                                    text = if (totalTasks > 0) "$completedTasks/$totalTasks" else "${state.todayOccurrences.size} ev",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // 5. Today's Schedule & Tasks
            if (state.todayOccurrences.isNotEmpty() || state.todayTasks.isNotEmpty()) {
                item(key = "today_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            onClick = onOpenCalendar,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Open Calendar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                items(
                    state.todayOccurrences,
                    key = { "dash_occ_${it.eventId}_${it.occurrenceDate}_${it.startDateTime}_${it.title}" }
                ) { occ ->
                    EventAgendaCard(
                        occurrence = occ,
                        is24Hour = state.preferences.is24HourFormat,
                        onClick = { if (!occ.isHoliday && occ.eventId > 0L) onOpenEventDetail(occ) }
                    )
                }

                items(state.todayTasks, key = { "dash_task_${it.id}" }) { task ->
                    TaskAgendaCard(
                        task = task,
                        is24Hour = state.preferences.is24HourFormat,
                        onToggleComplete = { viewModel.toggleTaskCompletion(task.id, it) },
                        onClick = { onOpenTaskEditor(task.id, null) },
                        onRescheduleTomorrow = { viewModel.rescheduleTaskTomorrow(task.id) }
                    )
                }
            }

            // 6. Upcoming Offline Holidays & Observances
            if (state.upcomingHolidays.isNotEmpty()) {
                item(key = "upcoming_holidays_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Upcoming Observances & Holidays",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.upcomingHolidays, key = { "hol_${it.occurrenceDate}_${it.title}" }) { holiday ->
                                val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
                                val hColor = Color(holiday.categoryColorArgb)
                                val readableHColor = hColor.readableOnSurface(isDark)
                                GlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.width(190.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(hColor)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = holiday.occurrenceDate.format(shortDateFormatter),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = readableHColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = holiday.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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

private fun formatCountdownBadge(now: ZonedDateTime, occ: EventOccurrence): String {
    if (!occ.startDateTime.isAfter(now)) return "Now"
    val dur = Duration.between(now, occ.startDateTime)
    val totalHours = dur.toHours()
    val days = dur.toDays()
    val remHours = totalHours % 24
    val remMinutes = dur.toMinutes() % 60
    return when {
        days > 0L -> if (remHours > 0L) "In ${days}d ${remHours}h" else "In ${days}d"
        totalHours > 0L -> if (remMinutes > 0L) "In ${totalHours}h ${remMinutes}m" else "In ${totalHours}h"
        else -> "In ${remMinutes.coerceAtLeast(1L)}m"
    }
}

@Composable
private fun QuickActionGlassTile(
    label: String,
    iconRes: Int,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
        alpha = 0.88f,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                SaxIcon(
                    resId = iconRes,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
