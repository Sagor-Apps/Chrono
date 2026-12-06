package dev.sagor.chrono.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.domain.repository.SearchResults
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.home.components.EmptyScheduleView
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

enum class SearchFilter { ALL, AGENDA, EVENTS, TASKS }

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<SearchResults> = _query
        .flatMapLatest { q -> repository.search(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
    }

    fun toggleTaskCompletion(taskId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(taskId, isCompleted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    val agendaDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    GlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SaxIcon(ChronoIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Search & Agenda") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::updateQuery,
                placeholder = { Text("Search events, upcoming agenda, or tasks...") },
                leadingIcon = {
                    SaxIcon(
                        ChronoIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            SaxIcon(
                                ChronoIcons.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == SearchFilter.ALL,
                    onClick = { filter = SearchFilter.ALL },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = filter == SearchFilter.AGENDA,
                    onClick = { filter = SearchFilter.AGENDA },
                    label = {
                        val count = results.agendaOccurrences.size + results.agendaTasks.size
                        Text("Agenda ($count)")
                    }
                )
                FilterChip(
                    selected = filter == SearchFilter.EVENTS,
                    onClick = { filter = SearchFilter.EVENTS },
                    label = { Text("Events (${results.occurrences.size})") }
                )
                FilterChip(
                    selected = filter == SearchFilter.TASKS,
                    onClick = { filter = SearchFilter.TASKS },
                    label = { Text("Tasks (${results.tasks.size})") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val isBlankQuery = query.isBlank()
            val showAgenda = filter == SearchFilter.ALL || filter == SearchFilter.AGENDA
            val showEvents = filter == SearchFilter.ALL || filter == SearchFilter.EVENTS
            val showTasks = filter == SearchFilter.ALL || filter == SearchFilter.TASKS

            val visibleAgendaOccs = if (showAgenda) results.agendaOccurrences else emptyList()
            val visibleAgendaTasks = if (showAgenda) results.agendaTasks else emptyList()
            val visibleEvents = if (showEvents && !isBlankQuery) results.occurrences else emptyList()
            val visibleTasks = if (showTasks && !isBlankQuery) results.tasks else emptyList()

            val hasNothing = visibleAgendaOccs.isEmpty() &&
                visibleAgendaTasks.isEmpty() &&
                visibleEvents.isEmpty() &&
                visibleTasks.isEmpty()

            if (hasNothing) {
                EmptyScheduleView(
                    title = if (isBlankQuery) "Search offline" else "No matching items",
                    subtitle = if (isBlankQuery) {
                        "Type a keyword to search events, upcoming agenda, and tasks."
                    } else {
                        "Try another keyword or clear filters."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (visibleAgendaOccs.isNotEmpty() || visibleAgendaTasks.isNotEmpty()) {
                        item(key = "header_agenda") {
                            SearchSectionHeader(
                                title = if (isBlankQuery) "Upcoming Agenda" else "Matching Agenda",
                                count = visibleAgendaOccs.size + visibleAgendaTasks.size
                            )
                        }
                        items(
                            visibleAgendaOccs,
                            key = { "search_ag_ev_${it.eventId}_${it.occurrenceDate}_${it.startDateTime}_${it.title}" }
                        ) { occ ->
                            SearchAgendaOccurrenceCard(
                                occurrence = occ,
                                dateFormatter = agendaDateFormatter,
                                is24Hour = prefs.is24HourFormat,
                                onClick = { if (!occ.isHoliday && occ.eventId > 0L) onEventClick(occ) }
                            )
                        }
                        items(
                            visibleAgendaTasks,
                            key = { "search_ag_task_${it.id}" }
                        ) { task ->
                            TaskAgendaCard(
                                task = task,
                                is24Hour = prefs.is24HourFormat,
                                onToggleComplete = { viewModel.toggleTaskCompletion(task.id, it) },
                                onClick = { onTaskClick(task) }
                            )
                        }
                    }

                    if (visibleEvents.isNotEmpty()) {
                        item(key = "header_events") {
                            SearchSectionHeader(title = "Events", count = visibleEvents.size)
                        }
                        items(visibleEvents, key = { "search_ev_${it.eventId}" }) { occ ->
                            EventAgendaCard(
                                occurrence = occ,
                                is24Hour = prefs.is24HourFormat,
                                onClick = { if (!occ.isHoliday && occ.eventId > 0L) onEventClick(occ) }
                            )
                        }
                    }

                    if (visibleTasks.isNotEmpty()) {
                        item(key = "header_tasks") {
                            SearchSectionHeader(title = "Tasks", count = visibleTasks.size)
                        }
                        items(visibleTasks, key = { "search_task_${it.id}" }) { task ->
                            TaskAgendaCard(
                                task = task,
                                is24Hour = prefs.is24HourFormat,
                                onToggleComplete = { viewModel.toggleTaskCompletion(task.id, it) },
                                onClick = { onTaskClick(task) }
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SearchSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SearchAgendaOccurrenceCard(
    occurrence: EventOccurrence,
    dateFormatter: DateTimeFormatter,
    is24Hour: Boolean,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = occurrence.occurrenceDate.format(dateFormatter),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
        EventAgendaCard(
            occurrence = occurrence,
            is24Hour = is24Hour,
            onClick = onClick
        )
    }
}
