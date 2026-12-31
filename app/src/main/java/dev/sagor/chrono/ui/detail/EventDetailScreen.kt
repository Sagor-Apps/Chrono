package dev.sagor.chrono.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

data class EventDetailUiState(
    val event: CalendarEvent? = null,
    val category: CalendarCategory? = null,
    val occurrenceDate: LocalDate = LocalDate.now(),
    val preferences: UserPreferences = UserPreferences()
)

sealed interface EventDetailMessage {
    data class Info(val text: String) : EventDetailMessage
    data class Duplicated(val newEventId: Long, val title: String) : EventDetailMessage
}

@HiltViewModel
class EventDetailViewModel @Inject constructor(
    private val repository: CalendarRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val eventId: Long = savedStateHandle.get<Long>("eventId") ?: -1L
    private val occurrenceDate: LocalDate = savedStateHandle.get<Long>("occurrenceEpochDay")
        ?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()

    private val _messages = MutableSharedFlow<EventDetailMessage>()
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<EventDetailUiState> = combine(
        repository.observeEventById(eventId),
        repository.categories,
        repository.preferences
    ) { event, cats, prefs ->
        EventDetailUiState(
            event = event,
            category = cats.firstOrNull { it.id == event?.categoryId },
            occurrenceDate = occurrenceDate,
            preferences = prefs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EventDetailUiState(occurrenceDate = occurrenceDate))

    fun deleteEvent(onDeleted: () -> Unit) {
        if (eventId <= 0) return
        viewModelScope.launch {
            repository.deleteEvent(eventId)
            onDeleted()
        }
    }

    fun skipOccurrence(onSkipped: () -> Unit) {
        if (eventId <= 0) return
        viewModelScope.launch {
            repository.skipRecurringOccurrence(eventId, occurrenceDate)
            onSkipped()
        }
    }

    fun duplicateEvent() {
        if (eventId <= 0) return
        viewModelScope.launch {
            val newId = repository.duplicateEvent(eventId)
            if (newId != null) {
                val title = uiState.value.event?.title ?: "Event"
                _messages.emit(EventDetailMessage.Duplicated(newId, "$title (Copy)"))
            } else {
                _messages.emit(EventDetailMessage.Info("Could not duplicate event"))
            }
        }
    }

    fun exportSingleIcs(writeIcs: suspend (String) -> Boolean) {
        if (eventId <= 0) return
        viewModelScope.launch {
            val ics = repository.exportToIcs(eventId)
            val ok = writeIcs(ics)
            _messages.emit(
                EventDetailMessage.Info(
                    if (ok) "Exported .ics calendar file" else "Failed to export .ics file"
                )
            )
        }
    }

    fun exportSinglePdf(writePdf: suspend (ByteArray) -> Boolean) {
        if (eventId <= 0) return
        viewModelScope.launch {
            val bytes = repository.exportSingleEventToPdf(eventId, occurrenceDate)
            val ok = if (bytes != null) writePdf(bytes) else false
            _messages.emit(
                EventDetailMessage.Info(
                    if (ok) "Exported event summary PDF" else "Failed to export PDF"
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: EventDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault()) }

    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
    val event = state.event
    val accent = Color(state.category?.colorArgb ?: 0xFF3949AB)
    val readableAccent = accent.readableOnSurface(isDark)
    val isRecurring = event?.recurrenceRule != null && event.recurrenceRule.frequency != RecurrenceFrequency.NONE

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is EventDetailMessage.Info -> {
                    snackbarHostState.showSnackbar(msg.text)
                }
                is EventDetailMessage.Duplicated -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Created \"${msg.title}\"",
                        actionLabel = "Edit",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onEdit(msg.newEventId)
                    }
                }
            }
        }
    }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportSingleIcs { ics ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(ics.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportSinglePdf { bytes ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        }
                        true
                    }.getOrDefault(false)
                }
            }
        }
    }

    GlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SaxIcon(ChronoIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Event Details") },
                actions = {
                    if (event != null) {
                        IconButton(
                            onClick = { onEdit(event.id) },
                            modifier = Modifier.testTag("edit_event_button")
                        ) {
                            SaxIcon(ChronoIcons.Edit, contentDescription = "Edit event")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_event_button")
                        ) {
                            SaxIcon(ChronoIcons.Trash, contentDescription = "Delete event")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (event == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Event not found", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            val statusBadge = remember(event, state.occurrenceDate) {
                computeStatusBadge(event, state.occurrenceDate)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero header card with subtle gradient & live status pill
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.22f),
                                        accent.copy(alpha = 0.09f)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = state.category?.name ?: "Personal",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = readableAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (statusBadge.isLive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    }
                                ) {
                                    Text(
                                        text = statusBadge.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (statusBadge.isLive) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Quick actions strip (Duplicate, Share offline, Export .ics, Export PDF)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.duplicateEvent() },
                        modifier = Modifier.testTag("duplicate_event_button")
                    ) {
                        SaxIcon(ChronoIcons.Copy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Duplicate")
                    }

                    FilledTonalButton(
                        onClick = {
                            val shareText = buildShareSummary(
                                event = event,
                                occurrenceDate = state.occurrenceDate,
                                dateFormatter = dateFormatter,
                                is24Hour = state.preferences.is24HourFormat
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, event.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Event"))
                        },
                        modifier = Modifier.testTag("share_event_button")
                    ) {
                        SaxIcon(ChronoIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }

                    OutlinedButton(
                        onClick = {
                            val safeName = event.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "event" }
                            exportIcsLauncher.launch("$safeName.ics")
                        },
                        modifier = Modifier.testTag("export_single_ics_button")
                    ) {
                        SaxIcon(ChronoIcons.Export, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export .ics")
                    }

                    OutlinedButton(
                        onClick = {
                            val safeName = event.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "event" }
                            exportPdfLauncher.launch("$safeName.pdf")
                        },
                        modifier = Modifier.testTag("export_single_pdf_button")
                    ) {
                        SaxIcon(ChronoIcons.Pdf, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }

                // Details card
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            SaxIcon(ChronoIcons.Clock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = state.occurrenceDate.format(dateFormatter),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                val timeText = if (event.isAllDay) {
                                    "All day"
                                } else {
                                    "${CalendarMath.formatTime(event.startTime, state.preferences.is24HourFormat)} – " +
                                        CalendarMath.formatTime(event.endTime, state.preferences.is24HourFormat)
                                }
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (event.location.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SaxIcon(ChronoIcons.Location, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(event.location, style = MaterialTheme.typography.bodyLarge)
                            }
                        }

                        val rule = event.recurrenceRule
                        if (rule != null && rule.frequency != RecurrenceFrequency.NONE) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SaxIcon(ChronoIcons.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Repeats ${rule.frequency.displayName.lowercase()} (every ${rule.interval})",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }

                        if (event.reminders.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.Top) {
                                SaxIcon(ChronoIcons.Notification, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    event.reminders.forEach { r ->
                                        Text(
                                            text = CalendarMath.formatReminderOffset(r.minutesBefore),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (event.description.isNotBlank()) {
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Notes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(event.description, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
    }

    if (showDeleteConfirm) {
        if (isRecurring) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete recurring event?") },
                text = {
                    Text("You can skip only this occurrence (${state.occurrenceDate.format(dateFormatter)}) or delete the entire repeating series.")
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                showDeleteConfirm = false
                                viewModel.skipOccurrence(onBack)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skip_occurrence_button")
                        ) {
                            Text("Skip this occurrence only")
                        }
                        FilledTonalButton(
                            onClick = {
                                showDeleteConfirm = false
                                viewModel.deleteEvent(onBack)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_series_button")
                        ) {
                            Text("Delete entire series")
                        }
                        TextButton(
                            onClick = { showDeleteConfirm = false },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete event?") },
                text = { Text("This removes the event and all upcoming reminders.") },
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
}

private data class EventStatusBadge(
    val label: String,
    val isLive: Boolean
)

private fun computeStatusBadge(event: CalendarEvent, occurrenceDate: LocalDate): EventStatusBadge {
    val today = LocalDate.now()
    if (event.isAllDay) {
        val daysDiff = ChronoUnit.DAYS.between(today, occurrenceDate)
        return when {
            daysDiff == 0L -> EventStatusBadge("Today • All day", isLive = true)
            daysDiff == 1L -> EventStatusBadge("Tomorrow", isLive = false)
            daysDiff > 1L -> EventStatusBadge("In $daysDiff days", isLive = false)
            daysDiff == -1L -> EventStatusBadge("Yesterday", isLive = false)
            else -> EventStatusBadge("Past event", isLive = false)
        }
    }

    val zone = runCatching { ZoneId.of(event.zoneId) }.getOrDefault(ZoneId.systemDefault())
    val now = ZonedDateTime.now(zone)
    val start = ZonedDateTime.of(occurrenceDate, event.startTime, zone)
    val daySpan = ChronoUnit.DAYS.between(event.startDate, event.endDate).coerceAtLeast(0L)
    val end = ZonedDateTime.of(occurrenceDate.plusDays(daySpan), event.endTime, zone)

    return when {
        !now.isBefore(start) && now.isBefore(end) -> EventStatusBadge("Happening now", isLive = true)
        now.isBefore(start) -> {
            val minutes = Duration.between(now, start).toMinutes()
            val label = when {
                minutes < 1L -> "Starting soon"
                minutes < 60L -> "In ${minutes}m"
                minutes < 24 * 60L -> {
                    val hrs = minutes / 60L
                    val rem = minutes % 60L
                    if (rem == 0L) "In ${hrs}h" else "In ${hrs}h ${rem}m"
                }
                else -> {
                    val days = ChronoUnit.DAYS.between(today, occurrenceDate)
                    if (days <= 1L) "Tomorrow" else "In $days days"
                }
            }
            EventStatusBadge(label, isLive = false)
        }
        else -> EventStatusBadge("Ended", isLive = false)
    }
}

private fun buildShareSummary(
    event: CalendarEvent,
    occurrenceDate: LocalDate,
    dateFormatter: DateTimeFormatter,
    is24Hour: Boolean
): String = buildString {
    appendLine(event.title)
    append(occurrenceDate.format(dateFormatter))
    if (event.isAllDay) {
        appendLine(" (All day)")
    } else {
        appendLine(" • ${CalendarMath.formatTime(event.startTime, is24Hour)} – ${CalendarMath.formatTime(event.endTime, is24Hour)}")
    }
    if (event.location.isNotBlank()) {
        appendLine("Location: ${event.location}")
    }
    if (event.description.isNotBlank()) {
        appendLine()
        append(event.description)
    }
}.trim()
