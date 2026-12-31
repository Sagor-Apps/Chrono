package dev.sagor.chrono.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.format.LocalizedFormat
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class ActiveDateTarget { START, END, UNTIL }
private enum class ActiveTimeTarget { START, END }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorScreen(
    onBack: () -> Unit,
    viewModel: EventEditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val exactAlarmHint = stringResource(R.string.reminder_exact_alarm_hint)
    val notifDeniedHint = stringResource(R.string.reminder_notif_denied_hint)
    val grantLabel = stringResource(R.string.action_grant_permission)

    var activeDateTarget by remember { mutableStateOf<ActiveDateTarget?>(null) }
    var activeTimeTarget by remember { mutableStateOf<ActiveTimeTarget?>(null) }
    var showCustomReminderDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    GlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SaxIcon(ChronoIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(if (state.eventId == null) "New Event" else "Edit Event")
                },
                actions = {
                    if (state.eventId != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_event_button")
                        ) {
                            SaxIcon(ChronoIcons.Trash, contentDescription = "Delete event")
                        }
                    }
                    Button(
                        onClick = {
                            val hasReminders = state.reminderMinutes.isNotEmpty()
                            val missingNotif = hasReminders &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            val missingExact = hasReminders &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                                    .canScheduleExactAlarms()
                            viewModel.saveEvent {
                                if (!missingNotif && !missingExact) {
                                    onBack()
                                } else {
                                    scope.launch {
                                        val msg = if (missingNotif) notifDeniedHint else exactAlarmHint
                                        val res = snackbarHostState.showSnackbar(
                                            message = msg,
                                            actionLabel = grantLabel,
                                            duration = SnackbarDuration.Long
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            val settingsIntent = if (missingNotif) {
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                            } else {
                                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                }
                                            }
                                            runCatching { context.startActivity(settingsIntent) }
                                        }
                                        onBack()
                                    }
                                }
                            }
                        },
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("save_event_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("Event title") },
                placeholder = { Text("Add title") },
                isError = state.titleError != null,
                supportingText = state.titleError?.let { { Text(it) } },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_title_input")
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Calendar", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.filter { it.id != 4L }.forEach { cat ->
                        FilterChip(
                            selected = state.categoryId == cat.id,
                            onClick = { viewModel.updateCategory(cat.id) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorArgb))
                                )
                            },
                            label = { Text(LocalizedFormat.displayCategoryName(cat, locale)) }
                        )
                    }
                }
            }

            // Date & Time card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SaxIcon(ChronoIcons.Clock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("All-day", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = state.isAllDay,
                            onCheckedChange = viewModel::updateAllDay,
                            modifier = Modifier.testTag("event_all_day_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeDateTarget = ActiveDateTarget.START }
                                .padding(vertical = 6.dp)
                        ) {
                            Text("Starts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(state.startDate.format(dateFormatter), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        if (!state.isAllDay) {
                            Surface(
                                onClick = { activeTimeTarget = ActiveTimeTarget.START },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = CalendarMath.formatTime(state.startTime, state.is24Hour),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeDateTarget = ActiveDateTarget.END }
                                .padding(vertical = 6.dp)
                        ) {
                            Text("Ends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(state.endDate.format(dateFormatter), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        if (!state.isAllDay) {
                            Surface(
                                onClick = { activeTimeTarget = ActiveTimeTarget.END },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = CalendarMath.formatTime(state.endTime, state.is24Hour),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Location & Description
            OutlinedTextField(
                value = state.location,
                onValueChange = viewModel::updateLocation,
                label = { Text("Location") },
                leadingIcon = { SaxIcon(ChronoIcons.Location, contentDescription = null, modifier = Modifier.size(20.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::updateDescription,
                label = { Text("Description / Notes") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Recurrence Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SaxIcon(ChronoIcons.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Repeat", style = MaterialTheme.typography.titleMedium)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecurrenceFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = state.frequency == freq,
                                onClick = { viewModel.updateFrequency(freq) },
                                label = { Text(freq.displayName) }
                            )
                        }
                    }

                    if (state.frequency != RecurrenceFrequency.NONE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Every", style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(
                                onClick = { viewModel.updateInterval(state.interval - 1) },
                                enabled = state.interval > 1
                            ) { Text("-") }
                            Text(
                                text = state.interval.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { viewModel.updateInterval(state.interval + 1) }
                            ) { Text("+") }
                            Text(
                                text = when (state.frequency) {
                                    RecurrenceFrequency.DAILY -> "day(s)"
                                    RecurrenceFrequency.WEEKLY, RecurrenceFrequency.CUSTOM -> "week(s)"
                                    RecurrenceFrequency.MONTHLY -> "month(s)"
                                    RecurrenceFrequency.YEARLY -> "year(s)"
                                    RecurrenceFrequency.NONE -> ""
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (state.frequency == RecurrenceFrequency.WEEKLY || state.frequency == RecurrenceFrequency.CUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                DayOfWeek.entries.forEach { dow ->
                                    val selected = dow in state.daysOfWeek
                                    Surface(
                                        onClick = { viewModel.toggleDayOfWeek(dow) },
                                        shape = CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecurrenceEndType.entries.forEach { endType ->
                                FilterChip(
                                    selected = state.endType == endType,
                                    onClick = { viewModel.updateEndType(endType) },
                                    label = { Text(endType.displayName) }
                                )
                            }
                        }

                        when (state.endType) {
                            RecurrenceEndType.COUNT -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Occurrences:", style = MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(onClick = { viewModel.updateCount(state.count - 1) }) { Text("-") }
                                    Text("${state.count}", style = MaterialTheme.typography.titleMedium)
                                    OutlinedButton(onClick = { viewModel.updateCount(state.count + 1) }) { Text("+") }
                                }
                            }
                            RecurrenceEndType.UNTIL_DATE -> {
                                OutlinedButton(
                                    onClick = { activeDateTarget = ActiveDateTarget.UNTIL }
                                ) {
                                    Text("Until: ${(state.untilDate ?: state.startDate.plusMonths(3)).format(dateFormatter)}")
                                }
                            }
                            RecurrenceEndType.NEVER -> Unit
                        }
                    }
                }
            }

            // Multiple Reminders Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SaxIcon(ChronoIcons.Notification, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Reminders", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { showCustomReminderDialog = true }) {
                            SaxIcon(ChronoIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Custom")
                        }
                    }

                    // Active reminders
                    if (state.reminderMinutes.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.reminderMinutes.forEach { mins ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.removeReminder(mins) },
                                    label = { Text(CalendarMath.formatReminderOffset(mins)) },
                                    trailingIcon = {
                                        SaxIcon(
                                            ChronoIcons.Close,
                                            contentDescription = "Remove reminder",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Preset quick-add chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 5, 10, 30, 60, 1440).forEach { preset ->
                            if (preset !in state.reminderMinutes) {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.addReminder(preset) },
                                    label = { Text("+ ${CalendarMath.formatReminderOffset(preset)}") }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
    }

    activeDateTarget?.let { target ->
        val current = when (target) {
            ActiveDateTarget.START -> state.startDate
            ActiveDateTarget.END -> state.endDate
            ActiveDateTarget.UNTIL -> state.untilDate ?: state.startDate.plusMonths(3)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { activeDateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            when (target) {
                                ActiveDateTarget.START -> viewModel.updateStartDate(picked)
                                ActiveDateTarget.END -> viewModel.updateEndDate(picked)
                                ActiveDateTarget.UNTIL -> viewModel.updateUntilDate(picked)
                            }
                        }
                        activeDateTarget = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { activeDateTarget = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    activeTimeTarget?.let { target ->
        val initial = if (target == ActiveTimeTarget.START) state.startTime else state.endTime
        val timePickerState = rememberTimePickerState(
            initialHour = initial.hour,
            initialMinute = initial.minute,
            is24Hour = state.is24Hour
        )
        AlertDialog(
            onDismissRequest = { activeTimeTarget = null },
            title = { Text(if (target == ActiveTimeTarget.START) "Start time" else "End time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        if (target == ActiveTimeTarget.START) viewModel.updateStartTime(picked)
                        else viewModel.updateEndTime(picked)
                        activeTimeTarget = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { activeTimeTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showCustomReminderDialog) {
        var customMinutesText by remember { mutableStateOf("15") }
        AlertDialog(
            onDismissRequest = { showCustomReminderDialog = false },
            title = { Text("Custom reminder (minutes before)") },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { customMinutesText = it.filter { ch -> ch.isDigit() } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    label = { Text("Minutes") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        customMinutesText.toIntOrNull()?.let { viewModel.addReminder(it) }
                        showCustomReminderDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomReminderDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete event?") },
            text = { Text("This will permanently remove the event and all of its reminders.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteEvent(onBack)
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
