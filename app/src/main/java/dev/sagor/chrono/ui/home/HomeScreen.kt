package dev.sagor.chrono.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.chrono.domain.model.CalendarViewType
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.home.components.FreeSlotSheet
import dev.sagor.chrono.ui.home.components.QuickAddBottomSheet
import dev.sagor.chrono.ui.home.views.AgendaView
import dev.sagor.chrono.ui.home.views.DayView
import dev.sagor.chrono.ui.home.views.MonthView
import dev.sagor.chrono.ui.home.views.WeekView
import dev.sagor.chrono.ui.home.views.YearView
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    showBottomBarPadding: Boolean = true,
    showSettingsAction: Boolean = true,
    externalJumpEpochDay: Long? = null,
    onConsumedExternalJump: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showJumpDatePicker by remember { mutableStateOf(false) }
    var showFreeSlotSheet by remember { mutableStateOf(false) }
    var quickAddDate by remember { mutableStateOf<LocalDate?>(null) }
    var showCategoryFilterMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(externalJumpEpochDay) {
        if (externalJumpEpochDay != null) {
            viewModel.selectDate(LocalDate.ofEpochDay(externalJumpEpochDay))
            onConsumedExternalJump()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.statusMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Month-only header (no year in TopAppBar)
    val monthOnlyFormatter = remember { DateTimeFormatter.ofPattern("MMMM", Locale.getDefault()) }
    val headingTitle = remember(uiState.visibleMonth, uiState.viewType) {
        when (uiState.viewType) {
            CalendarViewType.YEAR -> "Yearly"
            CalendarViewType.AGENDA -> "Agenda"
            else -> uiState.visibleMonth.format(monthOnlyFormatter)
        }
    }

    val fabRotation by animateFloatAsState(
        targetValue = if (fabExpanded) 45f else 0f,
        animationSpec = spring(),
        label = "fab_rotation"
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (showBottomBarPadding) Modifier.padding(bottom = 86.dp) else Modifier
            )
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showJumpDatePicker = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("month_year_header_button")
                    ) {
                        Text(
                            text = headingTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        SaxIcon(
                            resId = ChronoIcons.ArrowDown,
                            contentDescription = "Jump to date",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = { viewModel.jumpToToday() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .testTag("jump_to_today_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.CalendarDate,
                                contentDescription = "Jump to today",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = LocalDate.now().dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    IconButton(
                        onClick = { showFreeSlotSheet = true },
                        modifier = Modifier.testTag("free_slots_button")
                    ) {
                        SaxIcon(ChronoIcons.MagicStar, contentDescription = "Find free time", modifier = Modifier.size(20.dp))
                    }

                    Box {
                        IconButton(
                            onClick = { showCategoryFilterMenu = true },
                            modifier = Modifier.testTag("category_filter_button")
                        ) {
                            SaxIcon(ChronoIcons.Filter, contentDescription = "Filter calendars", modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = showCategoryFilterMenu,
                            onDismissRequest = { showCategoryFilterMenu = false }
                        ) {
                            uiState.categories.forEach { cat ->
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
                        modifier = Modifier.testTag("search_button")
                    ) {
                        SaxIcon(ChronoIcons.Search, contentDescription = "Search events and tasks", modifier = Modifier.size(20.dp))
                    }

                    if (showSettingsAction) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            SaxIcon(ChronoIcons.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                modifier = if (showBottomBarPadding) Modifier.navigationBarsPadding().padding(bottom = 78.dp) else Modifier,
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
                                onOpenTaskEditor(null, uiState.selectedDate)
                            },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = { SaxIcon(ChronoIcons.TickCircle, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text("New Task") },
                            modifier = Modifier.testTag("fab_new_task")
                        )
                        ExtendedFloatingActionButton(
                            onClick = {
                                fabExpanded = false
                                onOpenEventEditor(null, uiState.selectedDate, null)
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = { SaxIcon(ChronoIcons.CalendarAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            text = { Text("New Event") },
                            modifier = Modifier.testTag("fab_new_event")
                        )
                    }
                }

                FloatingActionButton(
                    onClick = { fabExpanded = !fabExpanded },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("main_fab")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (showBottomBarPadding) Modifier.padding(bottom = 80.dp) else Modifier)
        ) {
            // Segmented View Switcher (Month / Week / Day / Agenda / Year) for English Calendar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(18.dp),
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                alpha = 0.82f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CalendarViewType.entries.forEach { mode ->
                        val selected = uiState.viewType == mode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setViewType(mode) },
                            label = {
                                Text(
                                    text = mode.displayName,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("view_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isExpandedScreen = maxWidth >= 700.dp

                AnimatedContent(
                    targetState = uiState.viewType,
                    label = "calendar_view_switch"
                ) { viewType ->
                    when (viewType) {
                        CalendarViewType.MONTH -> MonthView(
                            visibleMonth = uiState.visibleMonth,
                            selectedDate = uiState.selectedDate,
                            occurrences = uiState.occurrences,
                            tasks = uiState.tasks,
                            weekStartDay = uiState.preferences.weekStartDay,
                            secondaryCalendar = uiState.preferences.secondaryCalendar,
                            hijriOffsetDays = uiState.preferences.hijriOffsetDays,
                            is24Hour = uiState.preferences.is24HourFormat,
                            isExpandedScreen = isExpandedScreen,
                            onVisibleMonthChanged = viewModel::setVisibleMonth,
                            onDateSelected = viewModel::selectDate,
                            onDateLongPressed = { date -> quickAddDate = date },
                            onEventClick = onOpenEventDetail,
                            onTaskClick = { task -> onOpenTaskEditor(task.id, null) },
                            onTaskToggle = viewModel::toggleTaskCompletion,
                            onRescheduleTaskTomorrow = viewModel::rescheduleTaskTomorrow,
                            onCreateEventForDate = { date -> onOpenEventEditor(null, date, null) }
                        )

                        CalendarViewType.WEEK -> WeekView(
                            selectedDate = uiState.selectedDate,
                            occurrences = uiState.occurrences,
                            tasks = uiState.tasks,
                            weekStartDay = uiState.preferences.weekStartDay,
                            is24Hour = uiState.preferences.is24HourFormat,
                            onDateSelected = viewModel::selectDate,
                            onEventClick = onOpenEventDetail,
                            onTaskClick = { task -> onOpenTaskEditor(task.id, null) },
                            onCreateEventAtHour = { date, time -> onOpenEventEditor(null, date, time) }
                        )

                        CalendarViewType.DAY -> DayView(
                            selectedDate = uiState.selectedDate,
                            occurrences = uiState.occurrences,
                            tasks = uiState.tasks,
                            secondaryCalendar = uiState.preferences.secondaryCalendar,
                            hijriOffsetDays = uiState.preferences.hijriOffsetDays,
                            is24Hour = uiState.preferences.is24HourFormat,
                            onDateSelected = viewModel::selectDate,
                            onEventClick = onOpenEventDetail,
                            onTaskClick = { task -> onOpenTaskEditor(task.id, null) },
                            onTaskToggle = viewModel::toggleTaskCompletion,
                            onCreateEventAtHour = { date, time -> onOpenEventEditor(null, date, time) }
                        )

                        CalendarViewType.AGENDA -> AgendaView(
                            selectedDate = uiState.selectedDate,
                            visibleYear = uiState.visibleMonth.year,
                            occurrences = uiState.occurrences,
                            tasks = uiState.tasks,
                            overdueTasks = uiState.overdueTasks,
                            secondaryCalendar = uiState.preferences.secondaryCalendar,
                            hijriOffsetDays = uiState.preferences.hijriOffsetDays,
                            is24Hour = uiState.preferences.is24HourFormat,
                            onEventClick = onOpenEventDetail,
                            onTaskClick = { task -> onOpenTaskEditor(task.id, null) },
                            onTaskToggle = viewModel::toggleTaskCompletion,
                            onRescheduleTaskTomorrow = viewModel::rescheduleTaskTomorrow,
                            onCreateEvent = { onOpenEventEditor(null, uiState.selectedDate, null) }
                        )

                        CalendarViewType.YEAR -> YearView(
                            year = uiState.visibleMonth.year,
                            occurrences = uiState.occurrences,
                            weekStartDay = uiState.preferences.weekStartDay,
                            onChangeYear = { newYear ->
                                viewModel.setVisibleMonth(YearMonth.of(newYear, uiState.visibleMonth.month))
                            },
                            onMonthClick = { ym -> viewModel.openMonthFromYear(ym) }
                        )
                    }
                }
            }
        }
    }

    if (showJumpDatePicker) {
        val initialMillis = remember(uiState.selectedDate) {
            uiState.selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showJumpDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.selectDate(picked)
                        }
                        showJumpDatePicker = false
                    }
                ) { Text("Jump") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showFreeSlotSheet) {
        FreeSlotSheet(
            selectedDate = uiState.selectedDate,
            occurrences = uiState.occurrences,
            is24Hour = uiState.preferences.is24HourFormat,
            onDismiss = { showFreeSlotSheet = false },
            onBookSlot = { date, startTime ->
                onOpenEventEditor(null, date, startTime)
            }
        )
    }

    quickAddDate?.let { targetDate ->
        QuickAddBottomSheet(
            targetDate = targetDate,
            categories = uiState.categories,
            is24Hour = uiState.preferences.is24HourFormat,
            onDismiss = { quickAddDate = null },
            onSaveEvent = viewModel::quickCreateEvent,
            onSaveTask = viewModel::quickCreateTask,
            onOpenFullEventEditor = { date -> onOpenEventEditor(null, date, null) },
            onOpenFullTaskEditor = { date -> onOpenTaskEditor(null, date) }
        )
    }
}
