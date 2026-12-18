package dev.sagor.chrono.ui.tools

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private enum class DateCalcMode(val label: String) {
    BETWEEN("Difference & Age"),
    OFFSET("Add / Subtract Days")
}

private enum class PickingField { START, END, BASE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCalculatorScreen(
    onOpenDrawer: () -> Unit,
    onCreateEventOnDate: (LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    var mode by remember { mutableStateOf(DateCalcMode.BETWEEN) }

    var startDate by remember { mutableStateOf(today.minusYears(1)) }
    var endDate by remember { mutableStateOf(today) }

    var baseDate by remember { mutableStateOf(today) }
    var addOperation by remember { mutableStateOf(true) } // true = Add, false = Subtract
    var offsetDaysText by remember { mutableStateOf("30") }
    var offsetWeeksText by remember { mutableStateOf("0") }
    var offsetMonthsText by remember { mutableStateOf("0") }

    var pickingField by remember { mutableStateOf<PickingField?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("drawer_menu_button")) {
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
                        text = "Date Calculator",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "calc_mode") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateCalcMode.entries.forEach { m ->
                        val selected = mode == m
                        FilterChip(
                            selected = selected,
                            onClick = { mode = m },
                            label = {
                                Text(
                                    text = m.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null
                        )
                    }
                }
            }

            if (mode == DateCalcMode.BETWEEN) {
                item(key = "between_inputs") {
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DatePickerButtonRow(
                                label = "From / Birth Date",
                                date = startDate,
                                formatter = dateFormatter,
                                onClick = { pickingField = PickingField.START }
                            )
                            DatePickerButtonRow(
                                label = "To / Target Date",
                                date = endDate,
                                formatter = dateFormatter,
                                onClick = { pickingField = PickingField.END }
                            )
                        }
                    }
                }

                item(key = "between_result") {
                    val orderedStart = if (!startDate.isAfter(endDate)) startDate else endDate
                    val orderedEnd = if (!startDate.isAfter(endDate)) endDate else startDate
                    val period = Period.between(orderedStart, orderedEnd)
                    val totalDays = ChronoUnit.DAYS.between(orderedStart, orderedEnd)
                    val totalWeeks = totalDays / 7L
                    val remDays = totalDays % 7L
                    val weekdaysCount = remember(orderedStart, orderedEnd) {
                        if (totalDays > 50000L) -1L else {
                            var workdays = 0L
                            var cur = orderedStart
                            while (cur.isBefore(orderedEnd)) {
                                if (cur.dayOfWeek != DayOfWeek.SATURDAY && cur.dayOfWeek != DayOfWeek.SUNDAY) {
                                    workdays++
                                }
                                cur = cur.plusDays(1)
                            }
                            workdays
                        }
                    }

                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "EXACT DURATION",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${period.years}y • ${period.months}m • ${period.days}d",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPill(
                                    label = "Total Days",
                                    value = "$totalDays",
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill(
                                    label = "Weeks",
                                    value = "${totalWeeks}w ${remDays}d",
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill(
                                    label = "Weekdays",
                                    value = if (weekdaysCount >= 0L) "$weekdaysCount" else "~${(totalDays * 5) / 7}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "offset_inputs") {
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DatePickerButtonRow(
                                label = "Starting Date",
                                date = baseDate,
                                formatter = dateFormatter,
                                onClick = { pickingField = PickingField.BASE }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = addOperation,
                                    onClick = { addOperation = true },
                                    label = { Text("+ Add") }
                                )
                                FilterChip(
                                    selected = !addOperation,
                                    onClick = { addOperation = false },
                                    label = { Text("- Subtract") }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = offsetMonthsText,
                                    onValueChange = { offsetMonthsText = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Months") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = offsetWeeksText,
                                    onValueChange = { offsetWeeksText = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Weeks") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = offsetDaysText,
                                    onValueChange = { offsetDaysText = it.filter(Char::isDigit).take(5) },
                                    label = { Text("Days") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item(key = "offset_result") {
                    val mVal = (offsetMonthsText.toLongOrNull() ?: 0L).coerceAtMost(1200L)
                    val wVal = (offsetWeeksText.toLongOrNull() ?: 0L).coerceAtMost(5000L)
                    val dVal = (offsetDaysText.toLongOrNull() ?: 0L).coerceAtMost(36500L)
                    val sign = if (addOperation) 1L else -1L
                    val resultDate = remember(baseDate, mVal, wVal, dVal, sign) {
                        baseDate.plusMonths(mVal * sign).plusWeeks(wVal * sign).plusDays(dVal * sign)
                    }
                    val resultBangla = remember(resultDate) { SecondaryCalendarConverter.toBangla(resultDate) }
                    val resultHijri = remember(resultDate) { SecondaryCalendarConverter.toHijri(resultDate) }

                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "RESULT DATE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = resultDate.format(dateFormatter),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${SecondaryCalendarConverter.toBanglaDigits(resultBangla.day)} ${resultBangla.scriptMonthName} ${SecondaryCalendarConverter.toBanglaDigits(resultBangla.year)} • " +
                                    "${resultHijri.day} ${resultHijri.scriptMonthName} ${resultHijri.year} AH",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { onCreateEventOnDate(resultDate) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SaxIcon(ChronoIcons.CalendarAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Schedule Event on This Date")
                            }
                        }
                    }
                }
            }
        }
    }

    pickingField?.let { field ->
        val current = when (field) {
            PickingField.START -> startDate
            PickingField.END -> endDate
            PickingField.BASE -> baseDate
        }
        val initialMillis = remember(current) {
            current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            when (field) {
                                PickingField.START -> startDate = picked
                                PickingField.END -> endDate = picked
                                PickingField.BASE -> baseDate = picked
                            }
                        }
                        pickingField = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingField = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun DatePickerButtonRow(
    label: String,
    date: LocalDate,
    formatter: DateTimeFormatter,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = date.format(formatter),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) {
            Text("Change")
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
