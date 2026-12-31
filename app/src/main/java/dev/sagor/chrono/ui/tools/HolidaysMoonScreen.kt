package dev.sagor.chrono.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.holiday.HolidayColors
import dev.sagor.chrono.domain.holiday.HolidayOverrideRecord
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.HolidayType
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HolidaysMoonViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {
    val preferences = repository.preferences
    val overrides = repository.holidayOverrides
    val loadError = repository.holidayLoadError

    fun resolveYear(
        year: Int,
        overrides: List<HolidayOverrideRecord>,
        hijriOffsetDays: Int
    ): HolidayRuleEngine.YearResolution {
        // Show all categories in the dedicated explorer screen so the user can filter across them.
        return repository.resolveHolidaysForYear(
            year = year,
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            showPublicHolidays = true,
            showNationalObservances = true,
            showInternationalDays = true
        )
    }

    fun saveHolidayOverride(holidayKey: String, year: Int, newDate: LocalDate) {
        viewModelScope.launch {
            repository.saveHolidayOverride(holidayKey, year, newDate)
        }
    }

    fun resetHolidayOverride(holidayKey: String, year: Int) {
        viewModelScope.launch {
            repository.resetHolidayOverride(holidayKey, year)
        }
    }
}

private enum class HolidaysMoonTab {
    MOON,
    HOLIDAYS
}

private enum class HolidayFilter {
    ALL,
    PUBLIC,
    NATIONAL,
    INTERNATIONAL
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HolidaysMoonScreen(
    onOpenDrawer: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    viewModel: HolidaysMoonViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val overrides by viewModel.overrides.collectAsStateWithLifecycle(initialValue = emptyList())
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()

    val config = LocalConfiguration.current
    val locale = remember(config, prefs.appLanguage) {
        val sysLocale = config.locales[0] ?: Locale.getDefault()
        if (LocalizedFormat.isBangla(prefs.appLanguage, sysLocale)) Locale("bn") else Locale.ENGLISH
    }
    val isBangla = LocalizedFormat.isBangla(locale)

    val today = remember { LocalDate.now() }
    var activeTab by remember { mutableStateOf(HolidaysMoonTab.HOLIDAYS) }
    var activeFilter by remember { mutableStateOf(HolidayFilter.ALL) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var editingHoliday by remember { mutableStateOf<ResolvedHoliday?>(null) }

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

    val yearResolution = remember(visibleMonth.year, overrides, hijriOffset) {
        viewModel.resolveYear(visibleMonth.year, overrides, hijriOffset)
    }
    val filteredHolidays = remember(yearResolution, activeFilter) {
        yearResolution.holidays.filter { hol ->
            when (activeFilter) {
                HolidayFilter.ALL -> true
                HolidayFilter.PUBLIC -> hol.isOffDay
                HolidayFilter.NATIONAL -> hol.type == HolidayType.NATIONAL_OBSERVANCE
                HolidayFilter.INTERNATIONAL -> hol.type == HolidayType.INTERNATIONAL
            }
        }
    }
    val groupedByMonth = remember(filteredHolidays) {
        filteredHolidays.groupBy { it.date.month }
    }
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
                            contentDescription = stringResource(R.string.open_drawer_cd),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.holidays_moon_title),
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
                            text = stringResource(R.string.action_today),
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "hm_tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        HolidaysMoonTab.HOLIDAYS to stringResource(R.string.tab_holidays),
                        HolidaysMoonTab.MOON to stringResource(R.string.tab_lunar)
                    ).forEach { (tab, label) ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            label = {
                                Text(
                                    text = label,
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
                                    text = "${selectedMoon.name} • ${LocalizedFormat.number(selectedMoon.illuminationPercent, locale)}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${LocalizedFormat.dateMedium(selectedDate, locale)} • ${LocalizedFormat.number(selectedHijri.day, locale)} ${if (isBangla) selectedHijri.scriptMonthName else selectedHijri.monthName} ${LocalizedFormat.number(selectedHijri.year, locale)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val whiteDaySuffix = if (selectedMoon.isWhiteDay) " • ${stringResource(R.string.moon_white_day)}" else ""
                                Text(
                                    text = "${LocalizedFormat.number(selectedBangla.day, locale)} ${selectedBangla.scriptMonthName}$whiteDaySuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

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
                                    text = LocalizedFormat.yearMonth(visibleMonth, locale),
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
                                        text = LocalizedFormat.weekdayName(dow, locale, short = true),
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
                                                    text = LocalizedFormat.number(date.dayOfMonth, locale),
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
                                                text = "${LocalizedFormat.number(moon.illuminationPercent, locale)}%",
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
                // Year selector header
                item(key = "holidays_year_bar") {
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { visibleMonth = visibleMonth.minusYears(1) }) {
                                SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous year", modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = stringResource(
                                    R.string.holidays_year_header_fmt,
                                    LocalizedFormat.number(visibleMonth.year, locale),
                                    LocalizedFormat.number(filteredHolidays.size, locale)
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            IconButton(onClick = { visibleMonth = visibleMonth.plusYears(1) }) {
                                SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next year", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Filter chips row
                item(key = "holidays_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val counts = remember(yearResolution) {
                            mapOf(
                                HolidayFilter.ALL to yearResolution.holidays.size,
                                HolidayFilter.PUBLIC to yearResolution.holidays.count { it.isOffDay },
                                HolidayFilter.NATIONAL to yearResolution.holidays.count { it.type == HolidayType.NATIONAL_OBSERVANCE },
                                HolidayFilter.INTERNATIONAL to yearResolution.holidays.count { it.type == HolidayType.INTERNATIONAL }
                            )
                        }
                        listOf(
                            HolidayFilter.ALL to stringResource(R.string.filter_all),
                            HolidayFilter.PUBLIC to stringResource(R.string.filter_public),
                            HolidayFilter.NATIONAL to stringResource(R.string.filter_national),
                            HolidayFilter.INTERNATIONAL to stringResource(R.string.filter_international)
                        ).forEach { (filter, label) ->
                            val selected = activeFilter == filter
                            val count = LocalizedFormat.number(counts[filter] ?: 0, locale)
                            FilterChip(
                                selected = selected,
                                onClick = { activeFilter = filter },
                                label = {
                                    Text(
                                        text = "$label ($count)",
                                        maxLines = 1,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("holiday_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (loadError != null) {
                    item(key = "holidays_load_error") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.holidays_load_error),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (!yearResolution.hasOfficialFile) {
                    item(key = "holidays_no_official_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.holidays_no_official_banner,
                                    LocalizedFormat.number(visibleMonth.year, locale)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (filteredHolidays.isEmpty()) {
                    item(key = "holidays_empty") {
                        GlassCard(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.holidays_empty_fmt,
                                    LocalizedFormat.number(visibleMonth.year, locale)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    Month.entries.forEach { month ->
                        val monthItems = groupedByMonth[month].orEmpty()
                        if (monthItems.isNotEmpty()) {
                            item(key = "hol_month_${visibleMonth.year}_${month.value}") {
                                Text(
                                    text = LocalizedFormat.monthName(month, locale),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(
                                items = monthItems,
                                key = { "hol_item_${it.key}_${it.date}" }
                            ) { hol ->
                                val daysDelta = ChronoUnit.DAYS.between(today, hol.date)
                                val deltaBadge = when {
                                    daysDelta == 0L -> stringResource(R.string.badge_today)
                                    daysDelta == 1L -> stringResource(R.string.badge_tomorrow)
                                    daysDelta > 1L -> stringResource(
                                        R.string.badge_in_days_fmt,
                                        LocalizedFormat.number(daysDelta, locale)
                                    )
                                    else -> stringResource(R.string.badge_passed)
                                }
                                val typeColor = Color(HolidayColors.colorForType(hol.type))
                                val typeLabel = when (hol.type) {
                                    HolidayType.PUBLIC_GENERAL -> stringResource(R.string.badge_public_general)
                                    HolidayType.PUBLIC_EXECUTIVE -> stringResource(R.string.badge_public_executive)
                                    HolidayType.PUBLIC_REGIONAL -> stringResource(R.string.badge_public_regional)
                                    HolidayType.NATIONAL_OBSERVANCE -> stringResource(R.string.badge_national)
                                    HolidayType.INTERNATIONAL -> stringResource(R.string.badge_international)
                                }

                                GlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    onClick = { onJumpToDate(hol.date) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("holiday_card_${hol.key}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = typeColor.copy(alpha = 0.16f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = LocalizedFormat.monthName(hol.date.month, locale, short = true),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = typeColor
                                                    )
                                                    Text(
                                                        text = LocalizedFormat.number(hol.date.dayOfMonth, locale),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = typeColor
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = hol.localizedTitle(isBangla),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val desc = hol.localizedDescription(isBangla)
                                                if (desc.isNotBlank()) {
                                                    Text(
                                                        text = desc,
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
                                                    text = deltaBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (daysDelta >= 0) MaterialTheme.colorScheme.onSecondaryContainer
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = typeColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = typeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = typeColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            if (hol.tentative) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.badge_tentative),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (hol.isOverridden) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.badge_overridden),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (!hol.regionNote.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                                ) {
                                                    Text(
                                                        text = hol.regionNote,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (hol.tentative || hol.isOverridden) {
                                                Surface(
                                                    onClick = { editingHoliday = hol },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.tap_to_adjust_date),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "holidays_footnote") {
                        Text(
                            text = stringResource(R.string.holidays_footnote),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }

    editingHoliday?.let { hol ->
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = hol.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { editingHoliday = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val newDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.saveHolidayOverride(hol.key, visibleMonth.year, newDate)
                        }
                        editingHoliday = null
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hol.isOverridden) {
                        TextButton(
                            onClick = {
                                viewModel.resetHolidayOverride(hol.key, visibleMonth.year)
                                editingHoliday = null
                            }
                        ) {
                            Text(stringResource(R.string.override_dialog_reset))
                        }
                    }
                    TextButton(onClick = { editingHoliday = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        ) {
            Column {
                Text(
                    text = stringResource(R.string.override_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
                )
                Text(
                    text = hol.localizedTitle(isBangla),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp)
                )
                DatePicker(state = pickerState)
            }
        }
    }
}
