package dev.sagor.chrono.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.domain.repository.SearchResults
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.TreeMap
import javax.inject.Inject

enum class SearchFilter(val label: String) {
    ALL("All"),
    AGENDA("Agenda"),
    EVENTS("Events"),
    TASKS("Tasks")
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _isSearching = MutableStateFlow(false)

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val recentSearches: StateFlow<List<String>> = repository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debouncedQuery: StateFlow<String> = _query
        .map { it.trim() }
        .onEach { trimmed ->
            if (trimmed != _debouncedSnapshot) {
                _isSearching.value = true
            }
        }
        .debounce(300L)
        .distinctUntilChanged()
        .onEach { _debouncedSnapshot = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    @Volatile
    private var _debouncedSnapshot: String = ""

    val results: StateFlow<SearchResults> = debouncedQuery
        .onEach { _isSearching.value = true }
        .flatMapLatest { q ->
            repository.search(q).onEach { _isSearching.value = false }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    val isSearching: StateFlow<Boolean> = combine(_query, debouncedQuery, _isSearching) { raw, debounced, loading ->
        raw.trim() != debounced || loading
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
    }

    fun submitSearch(rawQuery: String = _query.value) {
        val cleaned = rawQuery.trim()
        if (cleaned.length >= 2) {
            viewModelScope.launch {
                repository.addRecentSearch(cleaned)
            }
        }
    }

    fun applyRecentSearch(term: String) {
        _query.value = term
        submitSearch(term)
    }

    fun removeRecentSearch(term: String) {
        viewModelScope.launch {
            repository.removeRecentSearch(term)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearches()
        }
    }

    fun toggleTaskCompletion(taskId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(taskId, isCompleted)
        }
    }
}

private data class DateGroupItems(
    val date: LocalDate,
    val events: List<EventOccurrence>,
    val tasks: List<CalendarTask>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onTaskClick: (CalendarTask) -> Unit,
    onCreateEventOnDate: (LocalDate) -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val debouncedQuery by viewModel.debouncedQuery.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var selectedHoliday by remember { mutableStateOf<EventOccurrence?>(null) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.isImeVisible

    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }
    val today = remember { LocalDate.now() }

    // Auto-focus search input on open
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Hide keyboard cleanly when user scrolls results
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && isImeVisible) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }

    // Back press closes keyboard first before navigating away
    BackHandler(enabled = isImeVisible) {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    // Unified deduplicated items ensuring filter counts match visible cards 1:1
    val allEvents = remember(results.occurrences) {
        results.occurrences
            .distinctBy { Triple(it.eventId, it.occurrenceDate, it.title) }
            .sortedWith(compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime }))
    }
    val allTasks = remember(results.tasks) {
        results.tasks
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.dueDate }, { it.dueTime ?: java.time.LocalTime.MAX }, { it.id }))
    }
    val agendaEvents = remember(allEvents, today) {
        allEvents.filter { !it.occurrenceDate.isBefore(today) }
    }
    val agendaTasks = remember(allTasks, today) {
        allTasks.filter { !it.dueDate.isBefore(today) }
    }

    val allCount = allEvents.size + allTasks.size
    val agendaCount = agendaEvents.size + agendaTasks.size
    val eventsCount = allEvents.size
    val tasksCount = allTasks.size

    val groupedResults = remember(filter, allEvents, allTasks, agendaEvents, agendaTasks) {
        val (filteredEvents, filteredTasks) = when (filter) {
            SearchFilter.ALL -> allEvents to allTasks
            SearchFilter.AGENDA -> agendaEvents to agendaTasks
            SearchFilter.EVENTS -> allEvents to emptyList()
            SearchFilter.TASKS -> emptyList<EventOccurrence>() to allTasks
        }
        val map = TreeMap<LocalDate, Pair<MutableList<EventOccurrence>, MutableList<CalendarTask>>>()
        filteredEvents.forEach { occ ->
            val bucket = map.getOrPut(occ.occurrenceDate) { mutableListOf<EventOccurrence>() to mutableListOf() }
            bucket.first.add(occ)
        }
        filteredTasks.forEach { task ->
            val bucket = map.getOrPut(task.dueDate) { mutableListOf<EventOccurrence>() to mutableListOf() }
            bucket.second.add(task)
        }
        map.entries.map { (date, pair) ->
            DateGroupItems(
                date = date,
                events = pair.first,
                tasks = pair.second
            )
        }
    }

    val isBlankQuery = query.isBlank()

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            onBack()
                        },
                        modifier = Modifier.testTag("search_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.search_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // Compact single-line Search Bar (54dp)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(54.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = viewModel::updateQuery,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    viewModel.submitSearch()
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("search_input")
                        )
                    }
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.updateQuery("")
                                focusRequester.requestFocus()
                            },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.search_clear_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Consistent Filter Chips Row (full-width scrollable with proper end padding)
            val chipOptions = listOf(
                Triple(SearchFilter.ALL, stringResource(R.string.search_filter_all_fmt, LocalizedFormat.number(allCount, locale)), "filter_chip_all"),
                Triple(SearchFilter.AGENDA, stringResource(R.string.search_filter_agenda_fmt, LocalizedFormat.number(agendaCount, locale)), "filter_chip_agenda"),
                Triple(SearchFilter.EVENTS, stringResource(R.string.search_filter_events_fmt, LocalizedFormat.number(eventsCount, locale)), "filter_chip_events"),
                Triple(SearchFilter.TASKS, stringResource(R.string.search_filter_tasks_fmt, LocalizedFormat.number(tasksCount, locale)), "filter_chip_tasks")
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chipOptions, key = { it.first.name }) { (chipFilter, label, tag) ->
                    val selected = filter == chipFilter
                    FilterChip(
                        selected = selected,
                        onClick = { filter = chipFilter },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = Color.Transparent,
                            borderWidth = 1.dp,
                            selectedBorderWidth = 0.dp
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag(tag)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main Results / Recent Searches / Empty State
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("search_results_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Recent Searches when query is empty
                if (isBlankQuery && recentSearches.isNotEmpty()) {
                    item(key = "recent_searches_block") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SaxIcon(
                                        resId = ChronoIcons.Clock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.search_recent_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                TextButton(
                                    onClick = viewModel::clearRecentSearches,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_clear),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recentSearches.forEach { term ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.clickable { viewModel.applyRecentSearch(term) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.search_remove_term_cd, term),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.removeRecentSearch(term) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (groupedResults.isEmpty()) {
                    item(key = "search_empty_state") {
                        SearchEmptyStateCard(
                            isBlankQuery = isBlankQuery,
                            filter = filter,
                            query = query,
                            onResetFilter = if (filter != SearchFilter.ALL) {
                                { filter = SearchFilter.ALL }
                            } else null
                        )
                    }
                } else {
                    item(key = "results_summary_banner") {
                        val sectionTitle = when {
                            !isBlankQuery -> stringResource(R.string.search_results_title)
                            filter == SearchFilter.AGENDA -> stringResource(R.string.search_upcoming_agenda)
                            filter == SearchFilter.EVENTS -> stringResource(R.string.search_upcoming_events)
                            filter == SearchFilter.TASKS -> stringResource(R.string.search_upcoming_tasks)
                            else -> stringResource(R.string.search_upcoming_agenda)
                        }
                        val shownTotal = groupedResults.sumOf { it.events.size + it.tasks.size }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = sectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = LocalizedFormat.number(shownTotal, locale),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    groupedResults.forEach { group ->
                        item(key = "date_hdr_${group.date}") {
                            SearchDateHeader(
                                date = group.date,
                                today = today,
                                locale = locale,
                                itemCount = group.events.size + group.tasks.size
                            )
                        }
                        items(
                            items = group.events,
                            key = { "sr_ev_${it.eventId}_${it.occurrenceDate}_${it.startDateTime}_${it.title}" }
                        ) { occ ->
                            EventAgendaCard(
                                occurrence = occ,
                                is24Hour = prefs.is24HourFormat,
                                highlightQuery = debouncedQuery,
                                onClick = {
                                    if (!isBlankQuery) viewModel.submitSearch(query)
                                    if (occ.isHoliday || occ.eventId <= 0L) {
                                        selectedHoliday = occ
                                    } else {
                                        onEventClick(occ)
                                    }
                                }
                            )
                        }
                        items(
                            items = group.tasks,
                            key = { "sr_task_${it.id}" }
                        ) { task ->
                            TaskAgendaCard(
                                task = task,
                                is24Hour = prefs.is24HourFormat,
                                highlightQuery = debouncedQuery,
                                onToggleComplete = { viewModel.toggleTaskCompletion(task.id, it) },
                                onClick = {
                                    if (!isBlankQuery) viewModel.submitSearch(query)
                                    onTaskClick(task)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedHoliday?.let { holiday ->
        val hDate = holiday.occurrenceDate
        val banglaStr = SecondaryCalendarConverter.formatFull(hDate, SecondaryCalendarType.BANGLA)
        val hijriStr = SecondaryCalendarConverter.formatFull(hDate, SecondaryCalendarType.HIJRI, prefs.hijriOffsetDays)
        ModalBottomSheet(onDismissRequest = { selectedHoliday = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(holiday.categoryColorArgb).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = holiday.categoryName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(holiday.categoryColorArgb),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = holiday.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = LocalizedFormat.dateFull(hDate, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$banglaStr • $hijriStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (holiday.description.isNotBlank()) {
                    Text(
                        text = holiday.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            selectedHoliday = null
                            onCreateEventOnDate(hDate)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.search_add_event_date))
                    }
                    TextButton(onClick = { selectedHoliday = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchDateHeader(
    date: LocalDate,
    today: LocalDate,
    locale: Locale,
    itemCount: Int
) {
    val dayDelta = ChronoUnit.DAYS.between(today, date)
    val relativeHint = when {
        dayDelta == 0L -> stringResource(R.string.relative_today)
        dayDelta == 1L -> stringResource(R.string.relative_tomorrow)
        dayDelta == -1L -> stringResource(R.string.relative_yesterday)
        dayDelta > 1L -> stringResource(R.string.relative_in_days_fmt, LocalizedFormat.number(dayDelta, locale))
        else -> stringResource(R.string.relative_days_ago_fmt, LocalizedFormat.number(-dayDelta, locale))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = LocalizedFormat.dateFull(date, locale),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (dayDelta == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = when (dayDelta) {
                    0L -> MaterialTheme.colorScheme.primaryContainer
                    1L -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = relativeHint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when (dayDelta) {
                        0L -> MaterialTheme.colorScheme.onPrimaryContainer
                        1L -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = LocalizedFormat.number(itemCount, locale),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SearchEmptyStateCard(
    isBlankQuery: Boolean,
    filter: SearchFilter,
    query: String,
    onResetFilter: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .testTag("search_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (filter == SearchFilter.TASKS && isBlankQuery) {
                    stringResource(R.string.search_empty_tasks)
                } else {
                    stringResource(R.string.search_empty_events)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isBlankQuery) {
                    when (filter) {
                        SearchFilter.TASKS -> stringResource(R.string.search_empty_tasks_hint)
                        SearchFilter.EVENTS -> stringResource(R.string.search_empty_events_hint)
                        else -> stringResource(R.string.search_empty_default_hint)
                    }
                } else {
                    stringResource(R.string.search_empty_query_fmt, query.trim(), filter.label)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (onResetFilter != null) {
                TextButton(onClick = onResetFilter) {
                    Text(stringResource(R.string.search_show_all))
                }
            }
        }
    }
}
