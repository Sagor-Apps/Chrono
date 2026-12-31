package dev.sagor.chrono.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class QuickEventPreset(
    val label: String,
    val title: String,
    val durationMinutes: Int,
    val isAllDay: Boolean,
    val preferredCategoryId: Long
)

private val quickPresets = listOf(
    QuickEventPreset("Deep Focus 1h", "Deep Focus Block", 60, false, 2L),
    QuickEventPreset("Coffee Chat 30m", "Coffee Chat", 30, false, 1L),
    QuickEventPreset("Workout 45m", "Workout Session", 45, false, 1L),
    QuickEventPreset("Birthday", "Birthday Celebration", 60, true, 3L)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(
    targetDate: LocalDate,
    categories: List<CalendarCategory>,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onSaveEvent: (title: String, date: LocalDate, isAllDay: Boolean, startTime: LocalTime, durationMinutes: Int, categoryId: Long) -> Unit,
    onSaveTask: (title: String, date: LocalDate, priority: TaskPriority, categoryId: Long) -> Unit,
    onOpenFullEventEditor: (LocalDate) -> Unit,
    onOpenFullTaskEditor: (LocalDate) -> Unit,
    initialDraft: dev.sagor.chrono.domain.parser.QuickAddDraft? = null,
    onSaveEventWithRecurrence: ((title: String, date: LocalDate, isAllDay: Boolean, startTime: LocalTime, durationMinutes: Int, categoryId: Long, recurrence: dev.sagor.chrono.domain.model.RecurrenceFrequency, weekday: java.time.DayOfWeek?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveDate = initialDraft?.date ?: targetDate
    var isTaskMode by remember(initialDraft) { mutableStateOf(initialDraft?.isTask ?: false) }
    var title by remember(initialDraft) { mutableStateOf(initialDraft?.title.orEmpty()) }
    var isAllDay by remember(initialDraft) { mutableStateOf(initialDraft?.isAllDay ?: false) }
    var startTime by remember(initialDraft) { mutableStateOf(initialDraft?.startTime ?: LocalTime.of(9, 0)) }
    var durationMinutes by remember(initialDraft) { mutableIntStateOf(initialDraft?.durationMinutes ?: 60) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var selectedCategoryId by remember(initialDraft, categories) {
        val suggested = initialDraft?.suggestedCategoryId
        val resolved = if (suggested != null && categories.any { it.id == suggested }) suggested
        else categories.firstOrNull()?.id ?: 1L
        mutableLongStateOf(resolved)
    }
    var selectedRecurrence by remember(initialDraft) {
        mutableStateOf(initialDraft?.suggestedRecurrence ?: dev.sagor.chrono.domain.model.RecurrenceFrequency.NONE)
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = effectiveDate.format(dateFormatter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isTaskMode,
                        onClick = { isTaskMode = false },
                        label = { Text("Event") },
                        leadingIcon = {
                            SaxIcon(ChronoIcons.Calendar, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("quick_add_event_tab")
                    )
                    FilterChip(
                        selected = isTaskMode,
                        onClick = { isTaskMode = true },
                        label = { Text("Task") },
                        leadingIcon = {
                            SaxIcon(ChronoIcons.TickCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("quick_add_task_tab")
                    )
                }
            }

            if (initialDraft?.isMidnightNextDay == true) {
                Text(
                    text = "রাত ১২টা = পরের দিনের 00:00 হিসেবে নির্ধারিত হয়েছে",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            if (!isTaskMode && selectedRecurrence != dev.sagor.chrono.domain.model.RecurrenceFrequency.NONE) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = true,
                        onClick = { selectedRecurrence = dev.sagor.chrono.domain.model.RecurrenceFrequency.NONE },
                        label = { Text("Repeat: ${selectedRecurrence.displayName} ✕") }
                    )
                }
            }

            if (!isTaskMode) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPresets.forEach { preset ->
                        AssistChip(
                            onClick = {
                                title = preset.title
                                durationMinutes = preset.durationMinutes
                                isAllDay = preset.isAllDay
                                if (categories.any { it.id == preset.preferredCategoryId }) {
                                    selectedCategoryId = preset.preferredCategoryId
                                }
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (isTaskMode) "Task title" else "Event title") },
                placeholder = { Text(if (isTaskMode) "e.g., Pay electricity bill" else "e.g., Team standup") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_title_input")
            )

            if (!isTaskMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All-day event", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = isAllDay,
                        onCheckedChange = { isAllDay = it },
                        modifier = Modifier.testTag("quick_add_all_day_switch")
                    )
                }
                if (!isAllDay) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            LocalTime.of(8, 0),
                            LocalTime.of(9, 0),
                            LocalTime.of(10, 30),
                            LocalTime.of(13, 0),
                            LocalTime.of(15, 0),
                            LocalTime.of(18, 0)
                        ).forEach { candidate ->
                            FilterChip(
                                selected = startTime == candidate,
                                onClick = { startTime = candidate },
                                label = { Text(CalendarMath.formatTime(candidate, is24Hour)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30m", 45 to "45m", 60 to "1h", 90 to "1.5h").forEach { (mins, label) ->
                            FilterChip(
                                selected = durationMinutes == mins,
                                onClick = { durationMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Priority:", style = MaterialTheme.typography.labelLarge)
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.displayName) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.filter { it.id != 4L }.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorArgb))
                            )
                        },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        if (isTaskMode) onOpenFullTaskEditor(effectiveDate)
                        else onOpenFullEventEditor(effectiveDate)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_more_options_button")
                ) {
                    SaxIcon(ChronoIcons.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("More options")
                }
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            if (isTaskMode) {
                                onSaveTask(title, effectiveDate, priority, selectedCategoryId)
                            } else if (onSaveEventWithRecurrence != null) {
                                onSaveEventWithRecurrence(
                                    title,
                                    effectiveDate,
                                    isAllDay,
                                    startTime,
                                    durationMinutes,
                                    selectedCategoryId,
                                    selectedRecurrence,
                                    initialDraft?.suggestedWeekday
                                )
                            } else {
                                onSaveEvent(title, effectiveDate, isAllDay, startTime, durationMinutes, selectedCategoryId)
                            }
                            onDismiss()
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_save_button")
                ) {
                    Text("Save")
                }
            }
        }
    }
}
