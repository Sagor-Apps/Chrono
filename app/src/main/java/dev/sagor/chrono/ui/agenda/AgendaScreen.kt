package dev.sagor.chrono.ui.agenda

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.home.views.AgendaView
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class AgendaUiState(
    val visibleYear: Int = LocalDate.now().year,
    val occurrences: List<EventOccurrence> = emptyList(),
    val tasks: List<CalendarTask> = emptyList(),
    val overdueTasks: List<CalendarTask> = emptyList(),
    val categories: List<CalendarCategory> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
)

@HiltViewModel
class AgendaViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _visibleYear = MutableStateFlow(LocalDate.now().year)
    private val _today = MutableStateFlow(LocalDate.now())

    private val yearRangeFlow = combine(_visibleYear, _today) { yr, today ->
        val start = LocalDate.of(yr, 1, 1)
        val end = LocalDate.of(yr, 12, 31)
        minOf(start, today) to maxOf(end, today)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = yearRangeFlow.flatMapLatest { (start, end) ->
        repository.observeOccurrencesInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tasksFlow = yearRangeFlow.flatMapLatest { (start, end) ->
        repository.observeTasksInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val upcomingTasksFlow = _today.flatMapLatest { today ->
        repository.observeUpcomingTasks(today)
    }

    val uiState: StateFlow<AgendaUiState> = combine(
        _visibleYear,
        occurrencesFlow,
        tasksFlow,
        upcomingTasksFlow,
        repository.categories,
        repository.preferences
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val year = values[0] as Int
        val occurrences = values[1] as List<EventOccurrence>
        val tasks = values[2] as List<CalendarTask>
        val allActiveTasks = values[3] as List<CalendarTask>
        val categories = values[4] as List<CalendarCategory>
        val prefs = values[5] as UserPreferences
        val today = LocalDate.now()
        val overdue = allActiveTasks.filter { !it.isCompleted && it.dueDate.isBefore(today) }

        AgendaUiState(
            visibleYear = year,
            occurrences = occurrences,
            tasks = tasks,
            overdueTasks = overdue,
            categories = categories,
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AgendaUiState()
        )

    fun shiftYear(delta: Int) {
        _visibleYear.value = (_visibleYear.value + delta).coerceIn(1970, 2100)
    }

    fun jumpToCurrentYear() {
        val now = LocalDate.now()
        _today.value = now
        _visibleYear.value = now.year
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: AgendaViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    val fabRotation by animateFloatAsState(
        targetValue = if (fabExpanded) 45f else 0f,
        animationSpec = spring(),
        label = "agenda_fab_rotation"
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("agenda_drawer_menu_button")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Agenda",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.shiftYear(-1) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    SaxIcon(
                                        resId = ChronoIcons.ArrowLeft,
                                        contentDescription = "Previous year",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = state.visibleYear.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { viewModel.shiftYear(1) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    SaxIcon(
                                        resId = ChronoIcons.ArrowRight,
                                        contentDescription = "Next year",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (state.visibleYear != today.year) {
                        Surface(
                            onClick = { viewModel.jumpToCurrentYear() },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showCategoryMenu = true }) {
                            SaxIcon(ChronoIcons.Filter, contentDescription = "Filter calendars", modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            state.categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(cat.colorArgb))
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(cat.name)
                                        }
                                    },
                                    trailingIcon = {
                                        Checkbox(
                                            checked = cat.isVisible,
                                            onCheckedChange = { checked ->
                                                viewModel.toggleCategoryVisibility(cat.id, checked)
                                            }
                                        )
                                    },
                                    onClick = {
                                        viewModel.toggleCategoryVisibility(cat.id, !cat.isVisible)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("agenda_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search agenda"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                modifier = Modifier.navigationBarsPadding(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenTaskEditor(null, today)
                            },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = { SaxIcon(ChronoIcons.TickCircle, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text("New Task") }
                        )
                        ExtendedFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenEventEditor(null, today, null)
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = { SaxIcon(ChronoIcons.CalendarAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text("New Event") }
                        )
                    }
                }

                FloatingActionButton(
                    onClick = { fabExpanded = !fabExpanded },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("agenda_fab")
                ) {
                    SaxIcon(
                        resId = ChronoIcons.Add,
                        contentDescription = if (fabExpanded) "Close create menu" else "Create event or task",
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(fabRotation)
                    )
                }
            }
        }
    ) { innerPadding ->
        AgendaView(
            selectedDate = today,
            visibleYear = state.visibleYear,
            occurrences = state.occurrences,
            tasks = state.tasks,
            overdueTasks = state.overdueTasks,
            secondaryCalendar = state.preferences.secondaryCalendar,
            hijriOffsetDays = state.preferences.hijriOffsetDays,
            is24Hour = state.preferences.is24HourFormat,
            onEventClick = onOpenEventDetail,
            onTaskClick = { task -> onOpenTaskEditor(task.id, null) },
            onTaskToggle = viewModel::toggleTaskCompletion,
            onRescheduleTaskTomorrow = viewModel::rescheduleTaskTomorrow,
            onCreateEvent = { onOpenEventEditor(null, today, null) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        )
    }
}
