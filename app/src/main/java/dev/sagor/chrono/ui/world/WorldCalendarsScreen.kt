package dev.sagor.chrono.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.calendar.WorldCalendarConverter
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class WorldCalendarsViewModel @Inject constructor(
    repository: CalendarRepository
) : ViewModel() {
    val preferences = repository.preferences
}

/**
 * Multi-calendar explorer & converter showing Persian (Solar Hijri),
 * Indian Saka, Japanese Imperial Era, বাংলা, Arabic (Hijri), and Gregorian ISO Week
 * cleanly in one lightweight offline screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldCalendarsScreen(
    onOpenDrawer: () -> Unit,
    viewModel: WorldCalendarsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val today = remember { LocalDate.now() }
    val todayPersian = remember(today) { WorldCalendarConverter.toPersian(today) }

    var selectedDate by remember { mutableStateOf(today) }
    var persianYear by remember { mutableIntStateOf(todayPersian.year) }
    var persianMonth by remember { mutableIntStateOf(todayPersian.month) }
    var showDatePicker by remember { mutableStateOf(false) }

    val weekStart = prefs.weekStartDay
    val weekdays = remember(weekStart) { CalendarMath.orderedDaysOfWeek(weekStart) }
    val persianBundle = remember(persianYear, persianMonth, weekStart) {
        WorldCalendarConverter.buildPersianMonthBundle(
            pYear = persianYear,
            pMonth = persianMonth,
            weekStartDayValue = weekStart.toJavaDayOfWeek().value
        )
    }

    val selBangla = remember(selectedDate) { SecondaryCalendarConverter.toBangla(selectedDate) }
    val selHijri = remember(selectedDate, prefs.hijriOffsetDays) {
        SecondaryCalendarConverter.toHijri(selectedDate, prefs.hijriOffsetDays)
    }
    val selPersian = remember(selectedDate) { WorldCalendarConverter.toPersian(selectedDate) }
    val selSaka = remember(selectedDate) { WorldCalendarConverter.toSaka(selectedDate) }
    val selJapanese = remember(selectedDate) { WorldCalendarConverter.toJapaneseEra(selectedDate) }
    val selIso = remember(selectedDate) { WorldCalendarConverter.toIsoWeekSummary(selectedDate) }
    val fullDateFmt = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault()) }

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
                        text = "World Calendars",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            text = "Pick Date",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            selectedDate = today
                            persianYear = todayPersian.year
                            persianMonth = todayPersian.month
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 10.dp)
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Persian (Solar Hijri) Monthly Calendar Grid
            item(key = "persian_grid_card") {
                GlassCard(
                    shape = RoundedCornerShape(26.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    alpha = 0.90f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    val total = persianYear * 12 + (persianMonth - 1) - 1
                                    persianYear = Math.floorDiv(total, 12)
                                    persianMonth = Math.floorMod(total, 12) + 1
                                }
                            ) {
                                SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${persianBundle.banglaMonthName} ${persianBundle.year} SH",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Persian Solar Hijri • ${persianBundle.monthName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    val total = persianYear * 12 + (persianMonth - 1) + 1
                                    persianYear = Math.floorDiv(total, 12)
                                    persianMonth = Math.floorMod(total, 12) + 1
                                }
                            ) {
                                SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekdays.forEach { dow ->
                                Text(
                                    text = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val rows = remember(persianBundle.cells) { persianBundle.cells.chunked(7) }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    week.forEach { cell ->
                                        val isToday = cell.gregorianDate == today
                                        val isSelected = cell.gregorianDate == selectedDate
                                        val primary = MaterialTheme.colorScheme.primary

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(0.92f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    if (isSelected && !isToday) {
                                                        Modifier.border(1.5.dp, primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                                    } else Modifier
                                                )
                                                .clickable { selectedDate = cell.gregorianDate }
                                                .padding(vertical = 3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(27.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isToday -> primary
                                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                            else -> Color.Transparent
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = cell.dayNumber.toString(),
                                                    style = CalendarDayNumberStyle.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = when {
                                                        isToday -> MaterialTheme.colorScheme.onPrimary
                                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                        cell.inMonth -> MaterialTheme.colorScheme.onSurface
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                                                    }
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(1.dp))
                                            Text(
                                                text = cell.gregorianDate.dayOfMonth.toString(),
                                                style = CalendarDayNumberStyle.copy(fontSize = 9.sp),
                                                color = if (cell.inMonth) MaterialTheme.colorScheme.onSurfaceVariant
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Six-Calendar Instant Conversion Bridge
            item(key = "six_calendar_bridge") {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    alpha = 0.92f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = selectedDate.format(fullDateFmt),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Instant 6-System Offline Date Bridge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalendarBridgeTile(
                                badge = "বাংলা",
                                value = "${SecondaryCalendarConverter.toBanglaDigits(selBangla.day)} ${selBangla.scriptMonthName}",
                                sub = "${selBangla.monthName} ${selBangla.year} • ${SecondaryCalendarConverter.getBanglaSeason(selBangla.monthNumber).substringBefore(" (")}",
                                container = MaterialTheme.colorScheme.secondaryContainer,
                                onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            CalendarBridgeTile(
                                badge = "ARABIC (HIJRI)",
                                value = "${selHijri.day} ${selHijri.scriptMonthName}",
                                sub = "${selHijri.monthName} • ${selHijri.year} AH",
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalendarBridgeTile(
                                badge = "PERSIAN (SH)",
                                value = "${selPersian.day} ${selPersian.banglaMonthName}",
                                sub = "${selPersian.monthName} ${selPersian.year} SH",
                                container = MaterialTheme.colorScheme.primaryContainer,
                                onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            CalendarBridgeTile(
                                badge = "INDIAN SAKA",
                                value = "${selSaka.day} ${selSaka.banglaMonthName}",
                                sub = "${selSaka.monthName} ${selSaka.year} SE",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                onContainer = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalendarBridgeTile(
                                badge = "JAPANESE ERA",
                                value = "${selJapanese.eraLabel} ${selJapanese.year}",
                                sub = "${selJapanese.day} ${selJapanese.monthName}",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                onContainer = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            CalendarBridgeTile(
                                badge = "ISO 8601 WEEK",
                                value = selIso,
                                sub = "Day ${selectedDate.dayOfYear} of year",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                onContainer = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            selectedDate = picked
                            val p = WorldCalendarConverter.toPersian(picked)
                            persianYear = p.year
                            persianMonth = p.month
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun CalendarBridgeTile(
    badge: String,
    value: String,
    sub: String,
    container: Color,
    onContainer: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = container
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = onContainer.copy(alpha = 0.85f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = onContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = onContainer.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
