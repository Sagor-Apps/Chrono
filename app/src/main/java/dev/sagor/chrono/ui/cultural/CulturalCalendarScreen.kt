package dev.sagor.chrono.ui.cultural

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.sagor.chrono.ui.home.components.EmptyScheduleView
import dev.sagor.chrono.ui.home.components.EventAgendaCard
import dev.sagor.chrono.ui.home.components.TaskAgendaCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

enum class CulturalCalendarTab(val label: String) {
    BANGLA("বাংলা"),
    HIJRI("Arabic (Hijri)")
}

data class CulturalCalendarUiState(
    val activeTab: CulturalCalendarTab = CulturalCalendarTab.BANGLA,
    val selectedDate: LocalDate = LocalDate.now(),
    val banglaYear: Int = SecondaryCalendarConverter.toBangla(LocalDate.now()).year,
    val banglaMonth: Int = SecondaryCalendarConverter.toBangla(LocalDate.now()).monthNumber,
    val hijriYear: Int = SecondaryCalendarConverter.toHijri(LocalDate.now()).year,
    val hijriMonth: Int = SecondaryCalendarConverter.toHijri(LocalDate.now()).monthNumber,
    val useBanglaDigits: Boolean = true,
    val occurrences: List<EventOccurrence> = emptyList(),
    val tasks: List<CalendarTask> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
)

@HiltViewModel
class CulturalCalendarViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    private val today = LocalDate.now()
    private val todayBangla = SecondaryCalendarConverter.toBangla(today)
    private val todayHijri = SecondaryCalendarConverter.toHijri(today)

    private val _tab = MutableStateFlow(CulturalCalendarTab.BANGLA)
    private val _selectedDate = MutableStateFlow(today)
    private val _banglaYm = MutableStateFlow(todayBangla.year to todayBangla.monthNumber)
    private val _hijriYm = MutableStateFlow(todayHijri.year to todayHijri.monthNumber)
    private val _useBanglaDigits = MutableStateFlow(true)

    init {
        viewModelScope.launch {
            val prefs = repository.preferences.first()
            if (prefs.hijriOffsetDays != 0) {
                val h = SecondaryCalendarConverter.toHijri(LocalDate.now(), prefs.hijriOffsetDays)
                _hijriYm.value = h.year to h.monthNumber
            }
        }
    }

    private val rangeFlow = combine(_tab, _banglaYm, _hijriYm, repository.preferences) { tab, bYm, hYm, prefs ->
        when (tab) {
            CulturalCalendarTab.BANGLA -> {
                val start = SecondaryCalendarConverter.getBanglaMonthStartGregorian(bYm.first, bYm.second)
                start.minusDays(7) to start.plusDays(42)
            }
            CulturalCalendarTab.HIJRI -> {
                val bundle = SecondaryCalendarConverter.buildHijriMonthBundle(
                    hijriYear = hYm.first,
                    monthNumber = hYm.second,
                    weekStartDayValue = 1,
                    hijriOffsetDays = prefs.hijriOffsetDays
                )
                bundle.startGregorianDate.minusDays(7) to bundle.endGregorianDate.plusDays(7)
            }
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occFlow = rangeFlow.flatMapLatest { (s, e) ->
        repository.observeOccurrencesInRange(s, e)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val taskFlow = rangeFlow.flatMapLatest { (s, e) ->
        repository.observeTasksInRange(s, e)
    }

    val uiState: StateFlow<CulturalCalendarUiState> = combine(
        _tab,
        _selectedDate,
        _banglaYm,
        _hijriYm,
        _useBanglaDigits,
        occFlow,
        taskFlow,
        repository.preferences
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CulturalCalendarUiState(
            activeTab = values[0] as CulturalCalendarTab,
            selectedDate = values[1] as LocalDate,
            banglaYear = (values[2] as Pair<Int, Int>).first,
            banglaMonth = (values[2] as Pair<Int, Int>).second,
            hijriYear = (values[3] as Pair<Int, Int>).first,
            hijriMonth = (values[3] as Pair<Int, Int>).second,
            useBanglaDigits = values[4] as Boolean,
            occurrences = values[5] as List<EventOccurrence>,
            tasks = values[6] as List<CalendarTask>,
            preferences = values[7] as UserPreferences
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CulturalCalendarUiState()
        )

    fun setTab(tab: CulturalCalendarTab) {
        if (_tab.value != tab) {
            _tab.value = tab
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun toggleBanglaDigits() {
        _useBanglaDigits.value = !_useBanglaDigits.value
    }

    fun setHijriOffsetDays(offset: Int) {
        viewModelScope.launch {
            val coerced = offset.coerceIn(-2, 2)
            repository.updatePreferences { it.copy(hijriOffsetDays = coerced) }
            val h = SecondaryCalendarConverter.toHijri(_selectedDate.value, coerced)
            _hijriYm.value = h.year to h.monthNumber
        }
    }

    fun jumpToToday(tab: CulturalCalendarTab) {
        val now = LocalDate.now()
        val offset = uiState.value.preferences.hijriOffsetDays
        _selectedDate.value = now
        when (tab) {
            CulturalCalendarTab.BANGLA -> {
                val b = SecondaryCalendarConverter.toBangla(now)
                _banglaYm.value = b.year to b.monthNumber
            }
            CulturalCalendarTab.HIJRI -> {
                val h = SecondaryCalendarConverter.toHijri(now, offset)
                _hijriYm.value = h.year to h.monthNumber
            }
        }
    }

    fun stepMonth(tab: CulturalCalendarTab, delta: Int) {
        when (tab) {
            CulturalCalendarTab.BANGLA -> {
                val (y, m) = _banglaYm.value
                val total = y * 12 + (m - 1) + delta
                val newY = Math.floorDiv(total, 12)
                val newM = Math.floorMod(total, 12) + 1
                _banglaYm.value = newY to newM
            }
            CulturalCalendarTab.HIJRI -> {
                val (y, m) = _hijriYm.value
                val total = y * 12 + (m - 1) + delta
                val newY = Math.floorDiv(total, 12)
                val newM = Math.floorMod(total, 12) + 1
                _hijriYm.value = newY to newM
            }
        }
    }

    fun toggleTaskCompletion(taskId: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(taskId, completed)
        }
    }

    fun rescheduleTaskTomorrow(taskId: Long) {
        viewModelScope.launch {
            repository.rescheduleTaskTomorrow(taskId)
        }
    }
}

/**
 * Dedicated standalone বাংলা (Bangla) Calendar screen following Bangla Academy 2019 Bangladesh rules.
 */
@Composable
fun BanglaCalendarScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    viewModel: CulturalCalendarViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) {
        viewModel.setTab(CulturalCalendarTab.BANGLA)
    }
    DedicatedCulturalCalendarScaffold(
        tab = CulturalCalendarTab.BANGLA,
        onOpenDrawer = onOpenDrawer,
        onOpenEventDetail = onOpenEventDetail,
        onOpenEventEditor = onOpenEventEditor,
        onOpenTaskEditor = onOpenTaskEditor,
        viewModel = viewModel
    )
}

/**
 * Dedicated standalone Arabic (Hijri) Calendar screen in Bangla & English letters/numbers only,
 * with adjustable Bangladesh moon-sighting offset, moon phases, and White Days indicator.
 */
@Composable
fun HijriCalendarScreen(
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    viewModel: CulturalCalendarViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) {
        viewModel.setTab(CulturalCalendarTab.HIJRI)
    }
    DedicatedCulturalCalendarScaffold(
        tab = CulturalCalendarTab.HIJRI,
        onOpenDrawer = onOpenDrawer,
        onOpenEventDetail = onOpenEventDetail,
        onOpenEventEditor = onOpenEventEditor,
        onOpenTaskEditor = onOpenTaskEditor,
        viewModel = viewModel
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DedicatedCulturalCalendarScaffold(
    tab: CulturalCalendarTab,
    onOpenDrawer: () -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    viewModel: CulturalCalendarViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                    Text(
                        text = if (tab == CulturalCalendarTab.BANGLA) "বাংলা Calendar" else "Arabic (Hijri)",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Surface(
                        onClick = { viewModel.toggleBanglaDigits() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("cultural_digit_toggle")
                    ) {
                        val toggleLabel = when (tab) {
                            CulturalCalendarTab.BANGLA -> if (state.useBanglaDigits) "১২৩" else "123"
                            CulturalCalendarTab.HIJRI -> if (state.useBanglaDigits) "বাং" else "EN"
                        }
                        Text(
                            text = toggleLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        onClick = { viewModel.jumpToToday(tab) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("cultural_today_btn")
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        CulturalCalendarBody(
            tab = tab,
            state = state,
            onSelectDate = viewModel::selectDate,
            onStepMonth = { delta -> viewModel.stepMonth(tab, delta) },
            onSetHijriOffset = viewModel::setHijriOffsetDays,
            onToggleTask = viewModel::toggleTaskCompletion,
            onRescheduleTaskTomorrow = viewModel::rescheduleTaskTomorrow,
            onOpenEventDetail = onOpenEventDetail,
            onOpenEventEditor = onOpenEventEditor,
            onOpenTaskEditor = onOpenTaskEditor,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        )
    }
}

@Composable
private fun CulturalCalendarBody(
    tab: CulturalCalendarTab,
    state: CulturalCalendarUiState,
    onSelectDate: (LocalDate) -> Unit,
    onStepMonth: (Int) -> Unit,
    onSetHijriOffset: (Int) -> Unit,
    onToggleTask: (Long, Boolean) -> Unit,
    onRescheduleTaskTomorrow: (Long) -> Unit,
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastDirection by remember { mutableIntStateOf(1) }
    val weekStart = state.preferences.weekStartDay
    val hijriOffset = state.preferences.hijriOffsetDays
    val weekdays = remember(weekStart) { CalendarMath.orderedDaysOfWeek(weekStart) }
    val today = remember { LocalDate.now() }
    val fullDateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()) }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    val banglaBundle = remember(tab, state.banglaYear, state.banglaMonth, weekStart, hijriOffset) {
        if (tab == CulturalCalendarTab.BANGLA) {
            SecondaryCalendarConverter.buildBanglaMonthBundle(
                banglaYear = state.banglaYear,
                monthNumber = state.banglaMonth,
                weekStartDayValue = weekStart.toJavaDayOfWeek().value,
                hijriOffsetDays = hijriOffset
            )
        } else null
    }
    val hijriBundle = remember(tab, state.hijriYear, state.hijriMonth, weekStart, hijriOffset) {
        if (tab == CulturalCalendarTab.HIJRI) {
            SecondaryCalendarConverter.buildHijriMonthBundle(
                hijriYear = state.hijriYear,
                monthNumber = state.hijriMonth,
                weekStartDayValue = weekStart.toJavaDayOfWeek().value,
                hijriOffsetDays = hijriOffset
            )
        } else null
    }

    val occurrencesByDate = remember(state.occurrences) { state.occurrences.groupBy { it.occurrenceDate } }
    val tasksByDate = remember(state.tasks) { state.tasks.groupBy { it.dueDate } }

    val selectedBangla = remember(state.selectedDate) { SecondaryCalendarConverter.toBangla(state.selectedDate) }
    val selectedHijri = remember(state.selectedDate, hijriOffset) {
        SecondaryCalendarConverter.toHijri(state.selectedDate, hijriOffset)
    }
    val selectedMoon = remember(selectedHijri) { SecondaryCalendarConverter.calculateMoonPhase(selectedHijri.day) }

    val selectedOccurrences = occurrencesByDate[state.selectedDate].orEmpty()
    val selectedTasks = tasksByDate[state.selectedDate].orEmpty()

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Calendar Grid Card
        item(key = "cultural_grid_card") {
            GlassCard(
                shape = RoundedCornerShape(26.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                alpha = 0.90f,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(tab) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                            onDragEnd = {
                                if (totalDrag > 90f) {
                                    lastDirection = -1
                                    onStepMonth(-1)
                                } else if (totalDrag < -90f) {
                                    lastDirection = 1
                                    onStepMonth(1)
                                }
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                lastDirection = -1
                                onStepMonth(-1)
                            },
                            modifier = Modifier.testTag("cultural_prev_month")
                        ) {
                            SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            val title = when (tab) {
                                CulturalCalendarTab.BANGLA -> {
                                    val b = banglaBundle!!
                                    if (state.useBanglaDigits) {
                                        "${b.scriptMonthName} ${SecondaryCalendarConverter.toBanglaDigits(b.banglaYear)}"
                                    } else {
                                        "${b.monthName} ${b.banglaYear}"
                                    }
                                }
                                CulturalCalendarTab.HIJRI -> {
                                    val h = hijriBundle!!
                                    if (state.useBanglaDigits) {
                                        "${h.scriptMonthName} ${h.hijriYear} AH"
                                    } else {
                                        "${h.monthName} ${h.hijriYear} AH"
                                    }
                                }
                            }
                            val subtitle = when (tab) {
                                CulturalCalendarTab.BANGLA -> {
                                    val b = banglaBundle!!
                                    "${b.monthName} • ${b.seasonName}"
                                }
                                CulturalCalendarTab.HIJRI -> {
                                    val h = hijriBundle!!
                                    val altName = if (state.useBanglaDigits) h.monthName else h.scriptMonthName
                                    "$altName • ${selectedMoon.name} (${selectedMoon.illuminationPercent}%)" +
                                        if (selectedMoon.isWhiteDay) " • White Day" else ""
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                lastDirection = 1
                                onStepMonth(1)
                            },
                            modifier = Modifier.testTag("cultural_next_month")
                        ) {
                            SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                        }
                    }

                    // Bangladesh Moon-Sighting Offset bar exclusively on Hijri Calendar
                    if (tab == CulturalCalendarTab.HIJRI) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BD Moon Sighting:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            listOf(-1 to "-1d", 0 to "Standard", 1 to "+1d").forEach { (off, lbl) ->
                                val selected = hijriOffset == off
                                Surface(
                                    onClick = { onSetHijriOffset(off) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(horizontal = 3.dp)
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Weekday Header Row
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdays.forEach { dow ->
                            val wdLabel = when {
                                tab == CulturalCalendarTab.BANGLA && state.useBanglaDigits ->
                                    SecondaryCalendarConverter.getBanglaWeekdayShort(dow)
                                else ->
                                    dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
                            }
                            Text(
                                text = wdLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val gridTarget = remember(
                        tab,
                        state.banglaYear,
                        state.banglaMonth,
                        state.hijriYear,
                        state.hijriMonth,
                        hijriOffset
                    ) {
                        when (tab) {
                            CulturalCalendarTab.BANGLA -> Triple(tab, state.banglaYear, state.banglaMonth)
                            CulturalCalendarTab.HIJRI -> Triple(tab, state.hijriYear, state.hijriMonth)
                        }
                    }

                    AnimatedContent(
                        targetState = gridTarget,
                        transitionSpec = {
                            (fadeIn() + slideInHorizontally { it / 10 * lastDirection }) togetherWith
                                (fadeOut() + slideOutHorizontally { -it / 10 * lastDirection })
                        },
                        label = "cultural_month_grid_anim"
                    ) { target ->
                        val targetDays = remember(target, weekStart, hijriOffset) {
                            when (target.first) {
                                CulturalCalendarTab.BANGLA ->
                                    banglaBundle?.gridDays ?: SecondaryCalendarConverter.buildBanglaMonthBundle(
                                        banglaYear = target.second,
                                        monthNumber = target.third,
                                        weekStartDayValue = weekStart.toJavaDayOfWeek().value,
                                        hijriOffsetDays = hijriOffset
                                    ).gridDays
                                CulturalCalendarTab.HIJRI ->
                                    hijriBundle?.gridDays ?: SecondaryCalendarConverter.buildHijriMonthBundle(
                                        hijriYear = target.second,
                                        monthNumber = target.third,
                                        weekStartDayValue = weekStart.toJavaDayOfWeek().value,
                                        hijriOffsetDays = hijriOffset
                                    ).gridDays
                            }
                        }
                        val rows = remember(targetDays) { targetDays.chunked(7) }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    week.forEach { dayItem ->
                                        val isToday = dayItem.gregorianDate == today
                                        val isSelected = dayItem.gregorianDate == state.selectedDate
                                        val occs = occurrencesByDate[dayItem.gregorianDate].orEmpty()
                                        val dayTasks = tasksByDate[dayItem.gregorianDate].orEmpty()

                                        CulturalSingleDayCell(
                                            item = dayItem,
                                            tab = tab,
                                            useBanglaDigits = state.useBanglaDigits,
                                            isToday = isToday,
                                            isSelected = isSelected,
                                            indicatorColors = (occs.map { Color(it.categoryColorArgb) } +
                                                dayTasks.map { Color(it.categoryColorArgb) }).take(3),
                                            onClick = { onSelectDate(dayItem.gregorianDate) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected Date Bridge Card
        item(key = "selected_triple_detail") {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                alpha = 0.90f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.selectedDate.format(fullDateFormatter),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (tab == CulturalCalendarTab.BANGLA) {
                                    "Bangla Academy Standard • ${SecondaryCalendarConverter.getBanglaWeekday(state.selectedDate.dayOfWeek)}"
                                } else {
                                    "Hijri Lunar • ${selectedMoon.name} (${selectedMoon.illuminationPercent}%)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onOpenEventEditor(null, state.selectedDate, null) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            SaxIcon(ChronoIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Add Event", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "বাংলা তারিখ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${SecondaryCalendarConverter.toBanglaDigits(selectedBangla.day)} ${selectedBangla.scriptMonthName} ${SecondaryCalendarConverter.toBanglaDigits(selectedBangla.year)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "${SecondaryCalendarConverter.getBanglaWeekday(state.selectedDate.dayOfWeek)} • ${SecondaryCalendarConverter.getBanglaSeason(selectedBangla.monthNumber).substringBefore(" (")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Arabic (Hijri)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (state.useBanglaDigits) {
                                        "${selectedHijri.day} ${selectedHijri.scriptMonthName} ${selectedHijri.year} AH"
                                    } else {
                                        "${selectedHijri.day} ${selectedHijri.monthName} ${selectedHijri.year} AH"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (selectedMoon.isWhiteDay) {
                                        "White Day • ${selectedMoon.illuminationPercent}% Moon"
                                    } else {
                                        "${selectedMoon.name} (${selectedMoon.illuminationPercent}%)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "selected_day_events_title") {
            Text(
                text = "Schedule on ${state.selectedDate.format(shortDateFormatter)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (selectedOccurrences.isEmpty() && selectedTasks.isEmpty()) {
            item(key = "selected_day_empty") {
                EmptyScheduleView(
                    title = "Nothing scheduled",
                    subtitle = "Tap Add Event to create something on this date.",
                    onCreateEvent = { onOpenEventEditor(null, state.selectedDate, null) }
                )
            }
        } else {
            items(selectedOccurrences, key = { "cult_occ_${it.eventId}_${it.startDateTime}_${it.title}" }) { occ ->
                EventAgendaCard(
                    occurrence = occ,
                    is24Hour = state.preferences.is24HourFormat,
                    onClick = { if (!occ.isHoliday && occ.eventId > 0L) onOpenEventDetail(occ) }
                )
            }
            items(selectedTasks, key = { "cult_task_${it.id}" }) { task ->
                TaskAgendaCard(
                    task = task,
                    is24Hour = state.preferences.is24HourFormat,
                    onToggleComplete = { onToggleTask(task.id, it) },
                    onClick = { onOpenTaskEditor(task.id, null) },
                    onRescheduleTomorrow = { onRescheduleTaskTomorrow(task.id) }
                )
            }
        }
    }
}

@Composable
private fun CulturalSingleDayCell(
    item: SecondaryCalendarConverter.CulturalMonthDay,
    tab: CulturalCalendarTab,
    useBanglaDigits: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    indicatorColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryNumText = when (tab) {
        CulturalCalendarTab.BANGLA ->
            if (useBanglaDigits) SecondaryCalendarConverter.toBanglaDigits(item.banglaDate.day)
            else item.banglaDate.day.toString()
        CulturalCalendarTab.HIJRI ->
            item.hijriDate.day.toString()
    }
    val subText = "${item.gregorianDate.dayOfMonth}"
    val isWhiteDay = tab == CulturalCalendarTab.HIJRI && item.inPrimaryMonth && item.hijriDate.day in 13..15

    val primary = MaterialTheme.colorScheme.primary
    val circleTextColor = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        item.inPrimaryMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
    }

    Column(
        modifier = modifier
            .aspectRatio(0.84f)
            .clip(RoundedCornerShape(12.dp))
            .then(
                when {
                    isSelected && !isToday -> Modifier.border(
                        1.5.dp,
                        primary.copy(alpha = 0.65f),
                        RoundedCornerShape(12.dp)
                    )
                    isWhiteDay && !isToday -> Modifier.background(
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                    )
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isToday -> Modifier.background(primary)
                        isSelected -> Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = primaryNumText,
                style = CalendarDayNumberStyle.copy(
                    fontSize = 13.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = circleTextColor
            )
        }

        Text(
            text = subText,
            style = CalendarDayNumberStyle.copy(fontSize = 9.sp, lineHeight = 9.sp),
            color = if (item.inPrimaryMonth) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
            maxLines = 1
        )

        Row(
            modifier = Modifier.height(5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            indicatorColors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}
