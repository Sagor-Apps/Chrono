package dev.sagor.chrono.ui.tools

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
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
import dev.sagor.chrono.data.assets.HolidayAssetLoader
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HolidaysMoonViewModel @Inject constructor(
    private val holidayAssetLoader: HolidayAssetLoader,
    repository: CalendarRepository
) : ViewModel() {
    val preferences = repository.preferences

    fun holidaysForYear(year: Int): List<EventOccurrence> {
        return holidayAssetLoader.getHolidaysInRange(
            startDate = LocalDate.of(year, 1, 1),
            endDate = LocalDate.of(year, 12, 31)
        )
    }
}

private enum class HolidaysMoonTab(val label: String) {
    MOON("Lunar Calendar"),
    HOLIDAYS("Holidays")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidaysMoonScreen(
    onOpenDrawer: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    viewModel: HolidaysMoonViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val today = remember { LocalDate.now() }
    var activeTab by remember { mutableStateOf(HolidaysMoonTab.MOON) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }

    val hijriOffset = prefs.hijriOffsetDays
    val selectedHijri = remember(selectedDate, hijriOffset) {
        SecondaryCalendarConverter.toHijri(selectedDate, hijriOffset)
    }
    val selectedMoon = remember(selectedHijri) {
        SecondaryCalendarConverter.calculateMoonPhase(selectedHijri.day)
    }
    val selectedBangla = remember(selectedDate) {
        SecondaryCalendarConverter.toBangla(selectedDate)
    }

    val yearHolidays = remember(visibleMonth.year) {
        viewModel.holidaysForYear(visibleMonth.year)
    }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val weekdays = remember(prefs.weekStartDay) { CalendarMath.orderedDaysOfWeek(prefs.weekStartDay) }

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
                        text = "Holidays & Moon",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Surface(
                        onClick = {
                            visibleMonth = YearMonth.from(today)
                            selectedDate = today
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
            item(key = "hm_tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HolidaysMoonTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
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

            if (activeTab == HolidaysMoonTab.MOON) {
                // Featured Moon Phase Orb Card
                item(key = "moon_hero") {
                    val moonGlow = MaterialTheme.colorScheme.tertiary
                    val darkDisc = MaterialTheme.colorScheme.surfaceContainerHighest
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        alpha = 0.92f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(darkDisc),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(52.dp)) {
                                    val r = size.minDimension / 2f
                                    drawCircle(color = moonGlow.copy(alpha = 0.22f), radius = r)
                                    val litRadius = r * (selectedMoon.illuminationPercent.coerceIn(8, 100) / 100f)
                                    drawCircle(
                                        color = moonGlow,
                                        radius = litRadius,
                                        center = Offset(size.width / 2f, size.height / 2f)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${selectedMoon.name} • ${selectedMoon.illuminationPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${selectedDate.format(dateFormatter)} • ${selectedHijri.day} ${selectedHijri.scriptMonthName} ${selectedHijri.year} AH",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${SecondaryCalendarConverter.toBanglaDigits(selectedBangla.day)} ${selectedBangla.scriptMonthName}" +
                                        if (selectedMoon.isWhiteDay) " • White Day (Ayyam al-Bid)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Month Lunar Calendar Grid
                item(key = "moon_grid") {
                    val gridDates = remember(visibleMonth, prefs.weekStartDay) {
                        val all42 = CalendarMath.buildMonthGrid(visibleMonth, prefs.weekStartDay)
                        val hasRow6 = (35 until 42).any { all42[it].month == visibleMonth.month }
                        if (hasRow6) all42 else all42.take(35)
                    }
                    val rows = remember(gridDates) { gridDates.chunked(7) }

                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        alpha = 0.90f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                                    SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                                }
                                Text(
                                    text = visibleMonth.format(monthFormatter),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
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

                            rows.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    week.forEach { date ->
                                        val inMonth = date.month == visibleMonth.month
                                        val isToday = date == today
                                        val isSelected = date == selectedDate
                                        val hijri = remember(date, hijriOffset) {
                                            SecondaryCalendarConverter.toHijri(date, hijriOffset)
                                        }
                                        val moon = remember(hijri.day) {
                                            SecondaryCalendarConverter.calculateMoonPhase(hijri.day)
                                        }
                                        val primary = MaterialTheme.colorScheme.primary

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(0.84f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    when {
                                                        isSelected && !isToday -> Modifier.border(
                                                            1.5.dp,
                                                            primary,
                                                            RoundedCornerShape(12.dp)
                                                        )
                                                        moon.isWhiteDay && inMonth -> Modifier.background(
                                                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f)
                                                        )
                                                        else -> Modifier
                                                    }
                                                )
                                                .clickable { selectedDate = date }
                                                .padding(vertical = 3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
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
                                                    text = date.dayOfMonth.toString(),
                                                    style = CalendarDayNumberStyle.copy(
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = when {
                                                        isToday -> MaterialTheme.colorScheme.onPrimary
                                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                        inMonth -> MaterialTheme.colorScheme.onSurface
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                                                    }
                                                )
                                            }
                                            Text(
                                                text = "${moon.illuminationPercent}%",
                                                style = CalendarDayNumberStyle.copy(fontSize = 8.5.sp),
                                                color = when {
                                                    moon.isWhiteDay && inMonth -> MaterialTheme.colorScheme.tertiary
                                                    inMonth -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                },
                                                fontWeight = if (moon.isWhiteDay) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Holidays Year Header & List
                item(key = "holidays_year_bar") {
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { visibleMonth = visibleMonth.minusYears(1) }) {
                                SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous year", modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = "${visibleMonth.year} Offline Holidays (${yearHolidays.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { visibleMonth = visibleMonth.plusYears(1) }) {
                                SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next year", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                if (yearHolidays.isEmpty()) {
                    item(key = "holidays_empty") {
                        GlassCard(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No offline holiday entries stored for ${visibleMonth.year}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(yearHolidays, key = { "hol_item_${it.eventId}_${it.occurrenceDate}" }) { hol ->
                        val daysDelta = ChronoUnit.DAYS.between(today, hol.occurrenceDate)
                        val badge = when {
                            daysDelta == 0L -> "Today"
                            daysDelta == 1L -> "Tomorrow"
                            daysDelta > 1L -> "In ${daysDelta}d"
                            else -> "Passed"
                        }
                        GlassCard(
                            shape = RoundedCornerShape(18.dp),
                            tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = { onJumpToDate(hol.occurrenceDate) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = hol.occurrenceDate.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = hol.occurrenceDate.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hol.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (hol.description.isNotBlank()) {
                                        Text(
                                            text = hol.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (daysDelta >= 0) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (daysDelta >= 0) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
