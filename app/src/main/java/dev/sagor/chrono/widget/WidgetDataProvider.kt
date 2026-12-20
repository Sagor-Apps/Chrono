package dev.sagor.chrono.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.sagor.chrono.data.assets.HolidayRepository
import dev.sagor.chrono.data.local.dao.CategoryDao
import dev.sagor.chrono.data.local.dao.EventDao
import dev.sagor.chrono.data.local.dao.TaskDao
import dev.sagor.chrono.data.local.toDomain
import dev.sagor.chrono.data.preferences.SettingsDataStore
import dev.sagor.chrono.data.preferences.WidgetPreferencesStore
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.WidgetConfig
import dev.sagor.chrono.domain.model.WidgetNumberAlignment
import dev.sagor.chrono.domain.model.WidgetThemeMode
import dev.sagor.chrono.domain.recurrence.RecurrenceExpander
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WidgetMonthSnapshot(
    val yearMonth: YearMonth,
    val occurrencesByDate: Map<LocalDate, List<EventOccurrence>>,
    val tasksByDate: Map<LocalDate, List<CalendarTask>>,
    val todayOccurrences: List<EventOccurrence>,
    val todayTasks: List<CalendarTask>,
    val config: WidgetConfig,
    val accentPreset: AccentPreset,
    val is24Hour: Boolean,
    val secondaryCalendar: SecondaryCalendarType = SecondaryCalendarType.NONE,
    val hijriOffsetDays: Int = 0
)

data class WidgetBanglaMonthSnapshot(
    val bundle: SecondaryCalendarConverter.BanglaMonthBundle,
    val occurrencesByDate: Map<LocalDate, List<EventOccurrence>>,
    val tasksByDate: Map<LocalDate, List<CalendarTask>>,
    val config: WidgetConfig,
    val accentPreset: AccentPreset
)

data class WidgetHijriMonthSnapshot(
    val bundle: SecondaryCalendarConverter.HijriMonthBundle,
    val occurrencesByDate: Map<LocalDate, List<EventOccurrence>>,
    val tasksByDate: Map<LocalDate, List<CalendarTask>>,
    val config: WidgetConfig,
    val accentPreset: AccentPreset,
    val hijriOffsetDays: Int = 0
)

data class WidgetTripleTodaySnapshot(
    val today: LocalDate,
    val bangla: SecondaryCalendarConverter.SecondaryDate,
    val banglaWeekday: String,
    val banglaSeason: String,
    val hijri: SecondaryCalendarConverter.SecondaryDate,
    val moonPhase: SecondaryCalendarConverter.MoonPhaseInfo,
    val todayEventCount: Int,
    val todayPendingTaskCount: Int,
    val nextEventTitle: String?,
    val config: WidgetConfig,
    val accentPreset: AccentPreset
)

data class WidgetClockSnapshot(
    val today: LocalDate,
    val bangla: SecondaryCalendarConverter.SecondaryDate,
    val banglaWeekday: String,
    val hijri: SecondaryCalendarConverter.SecondaryDate,
    val moonPhase: SecondaryCalendarConverter.MoonPhaseInfo,
    val nextEventTitle: String?,
    val nextEventTimeLabel: String?,
    val is24Hour: Boolean,
    val config: WidgetConfig,
    val accentPreset: AccentPreset
)

data class WidgetCountdownSnapshot(
    val event: EventOccurrence?,
    val daysRemaining: Long,
    val hoursRemaining: Long,
    val minutesRemaining: Long,
    val isHappeningNow: Boolean,
    val dateLabel: String,
    val timeLabel: String,
    val is24Hour: Boolean,
    val config: WidgetConfig,
    val accentPreset: AccentPreset
)

data class WidgetAgendaDayGroup(
    val date: LocalDate,
    val occurrences: List<EventOccurrence>,
    val tasks: List<CalendarTask>
)

data class WidgetAgendaSnapshot(
    val today: LocalDate,
    val dayGroups: List<WidgetAgendaDayGroup>,
    val config: WidgetConfig,
    val accentPreset: AccentPreset,
    val is24Hour: Boolean,
    val secondaryCalendar: SecondaryCalendarType,
    val hijriOffsetDays: Int = 0
)

data class WidgetEnglishTodaySnapshot(
    val today: LocalDate,
    val config: WidgetConfig,
    val accentPreset: AccentPreset
)

data class WidgetVisualTokens(
    val useDark: Boolean,
    val bgColor: Color,
    val surfaceTile: Color,
    val borderRimColor: Color,
    val cellBorderColor: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val onAccent: Color,
    val secondaryAccent: Color,
    val onSecondaryAccent: Color,
    val tertiaryAccent: Color,
    val onTertiaryAccent: Color
)

fun WidgetNumberAlignment.toGlanceHorizontal(): androidx.glance.layout.Alignment.Horizontal = when (this) {
    WidgetNumberAlignment.CENTER -> androidx.glance.layout.Alignment.CenterHorizontally
    WidgetNumberAlignment.START -> androidx.glance.layout.Alignment.Start
    WidgetNumberAlignment.END -> androidx.glance.layout.Alignment.End
}

fun WidgetNumberAlignment.toGlanceBoxAlignment(): androidx.glance.layout.Alignment = when (this) {
    WidgetNumberAlignment.CENTER -> androidx.glance.layout.Alignment.Center
    WidgetNumberAlignment.START -> androidx.glance.layout.Alignment.CenterStart
    WidgetNumberAlignment.END -> androidx.glance.layout.Alignment.CenterEnd
}

fun WidgetNumberAlignment.toGlanceTextAlign(): androidx.glance.text.TextAlign = when (this) {
    WidgetNumberAlignment.CENTER -> androidx.glance.text.TextAlign.Center
    WidgetNumberAlignment.START -> androidx.glance.text.TextAlign.Start
    WidgetNumberAlignment.END -> androidx.glance.text.TextAlign.End
}

private fun contrastingForeground(bg: Color): Color =
    if (bg.luminance() > 0.48f) Color(0xFF0D111A) else Color.White

fun resolveWidgetCategoryTextColor(colorArgb: Long, useDark: Boolean): Color {
    val raw = Color(colorArgb)
    return if (useDark) {
        if (raw.luminance() < 0.45f) lerp(raw, Color.White, 0.54f) else raw
    } else {
        if (raw.luminance() > 0.46f) lerp(raw, Color.Black, 0.42f) else raw
    }
}

fun resolveWidgetChipColors(colorArgb: Long, useDark: Boolean): Pair<Color, Color> {
    val raw = Color(colorArgb)
    val bgAlpha = if (useDark) 0.28f else 0.18f
    val chipBg = raw.copy(alpha = bgAlpha)
    val textColor = if (useDark) Color.White else resolveWidgetCategoryTextColor(colorArgb, useDark = false)
    return chipBg to textColor
}

fun resolveWidgetVisualTokens(
    context: Context,
    config: WidgetConfig,
    accentPreset: AccentPreset
): WidgetVisualTokens {
    val isNightSystem = (context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    val useDark = when (config.themeMode) {
        WidgetThemeMode.SYSTEM -> isNightSystem
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.DARK -> true
    }

    val bgBase = if (useDark) Color(0xFF111623) else Color(0xFFFFFFFF)
    val bgColor = bgBase.copy(alpha = config.opacity)
    val tileAlpha = (config.opacity + 0.10f).coerceIn(0.45f, 0.96f)
    val surfaceTile = if (useDark) {
        Color(0xFF1D2538).copy(alpha = tileAlpha)
    } else {
        Color(0xFFEFF3FA).copy(alpha = tileAlpha)
    }
    val borderRimColor = if (config.glassBorder) {
        if (useDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.90f)
    } else {
        Color.Transparent
    }
    val cellBorderColor = if (useDark) Color(0xFF283148) else Color(0xFFE0E6F2)
    val textPrimary = if (useDark) Color(0xFFFFFFFF) else Color(0xFF0D111A)
    val textMuted = if (useDark) Color(0xFFC5CEE3) else Color(0xFF3E475D)
    val textSubtle = if (useDark) Color(0xFF838FA9) else Color(0xFF7B8499)

    val accent = Color(accentPreset.primaryArgb).let {
        if (useDark && it.luminance() < 0.45f) lerp(it, Color.White, 0.48f) else it
    }
    val onAccent = contrastingForeground(accent)

    val secondaryAccent = Color(accentPreset.secondaryArgb).let {
        if (useDark && it.luminance() < 0.45f) lerp(it, Color.White, 0.45f) else it
    }
    val onSecondaryAccent = contrastingForeground(secondaryAccent)

    val tertiaryAccent = Color(0xFF0E9F6E).let {
        if (useDark && it.luminance() < 0.45f) lerp(it, Color.White, 0.42f) else it
    }
    val onTertiaryAccent = contrastingForeground(tertiaryAccent)

    return WidgetVisualTokens(
        useDark = useDark,
        bgColor = bgColor,
        surfaceTile = surfaceTile,
        borderRimColor = borderRimColor,
        cellBorderColor = cellBorderColor,
        textPrimary = textPrimary,
        textMuted = textMuted,
        textSubtle = textSubtle,
        accent = accent,
        onAccent = onAccent,
        secondaryAccent = secondaryAccent,
        onSecondaryAccent = onSecondaryAccent,
        tertiaryAccent = tertiaryAccent,
        onTertiaryAccent = onTertiaryAccent
    )
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun eventDao(): EventDao
    fun taskDao(): TaskDao
    fun categoryDao(): CategoryDao
    fun settingsDataStore(): SettingsDataStore
    fun widgetPreferencesStore(): WidgetPreferencesStore
    fun holidayRepository(): HolidayRepository
}

object WidgetDataProvider {

    private data class QueryData(
        val occurrences: List<EventOccurrence>,
        val tasks: List<CalendarTask>,
        val config: WidgetConfig,
        val accentPreset: AccentPreset,
        val is24Hour: Boolean,
        val secondaryCalendar: SecondaryCalendarType,
        val hijriOffsetDays: Int
    )

    private suspend fun queryRange(
        context: Context,
        appWidgetId: Int,
        queryStart: LocalDate,
        queryEnd: LocalDate
    ): QueryData {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val prefs = entryPoint.settingsDataStore().preferencesFlow.first()
        val config = entryPoint.widgetPreferencesStore().getConfig(
            appWidgetId = appWidgetId,
            defaultWeekStart = prefs.weekStartDay
        )

        val categories = entryPoint.categoryDao().getAllOnce().map { it.toDomain() }
        val catMap = categories.associateBy { it.id }

        val events = entryPoint.eventDao()
            .getEventsForRangeOnce(queryStart.toEpochDay(), queryEnd.toEpochDay())
            .map { it.toDomain() }

        val expanded = RecurrenceExpander.expandEvents(
            events = events,
            categoriesById = catMap,
            rangeStart = queryStart,
            rangeEnd = queryEnd
        )

        val holidayCat = catMap[4L]
        val holidayVisible = holidayCat?.isVisible ?: true
        val holidays = if (holidayVisible && (prefs.showPublicHolidays || prefs.showNationalObservances || prefs.showInternationalDays)) {
            val overrides = entryPoint.holidayRepository().getAllOverridesOnce()
            val isBangla = dev.sagor.chrono.domain.format.LocalizedFormat.isBangla(prefs.appLanguage)
            entryPoint.holidayRepository().getHolidaysInRange(
                startDate = queryStart,
                endDate = queryEnd,
                overrides = overrides,
                hijriOffsetDays = prefs.hijriOffsetDays,
                showPublicHolidays = prefs.showPublicHolidays,
                showNationalObservances = prefs.showNationalObservances,
                showInternationalDays = prefs.showInternationalDays,
                isBangla = isBangla
            )
        } else {
            emptyList()
        }

        val allOccurrences = (expanded + holidays).sortedWith(
            compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime })
        )

        val tasks = entryPoint.taskDao()
            .getTasksInRangeOnce(queryStart.toEpochDay(), queryEnd.toEpochDay())
            .mapNotNull { t ->
                val cat = catMap[t.categoryId]
                if (cat != null && !cat.isVisible) null
                else t.toDomain(cat?.colorArgb ?: 0xFF3949AB)
            }

        return QueryData(
            occurrences = allOccurrences,
            tasks = tasks,
            config = config,
            accentPreset = prefs.accentPreset,
            is24Hour = prefs.is24HourFormat,
            secondaryCalendar = prefs.secondaryCalendar,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
    }

    suspend fun loadMonthSnapshot(
        context: Context,
        appWidgetId: Int,
        monthOffset: Int
    ): WidgetMonthSnapshot {
        val targetMonth = YearMonth.now().plusMonths(monthOffset.toLong())
        val rangeStart = targetMonth.atDay(1).minusDays(7)
        val rangeEnd = targetMonth.atEndOfMonth().plusDays(7)
        val today = LocalDate.now()
        val queryStart = minOf(rangeStart, today)
        val queryEnd = maxOf(rangeEnd, today.plusDays(1))

        val data = queryRange(context, appWidgetId, queryStart, queryEnd)
        return WidgetMonthSnapshot(
            yearMonth = targetMonth,
            occurrencesByDate = data.occurrences.groupBy { it.occurrenceDate },
            tasksByDate = data.tasks.groupBy { it.dueDate },
            todayOccurrences = data.occurrences.filter { it.occurrenceDate == today },
            todayTasks = data.tasks.filter { it.dueDate == today },
            config = data.config,
            accentPreset = data.accentPreset,
            is24Hour = data.is24Hour,
            secondaryCalendar = data.secondaryCalendar,
            hijriOffsetDays = data.hijriOffsetDays
        )
    }

    suspend fun loadBanglaMonthSnapshot(
        context: Context,
        appWidgetId: Int,
        monthOffset: Int
    ): WidgetBanglaMonthSnapshot {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val prefs = entryPoint.settingsDataStore().preferencesFlow.first()
        val config = entryPoint.widgetPreferencesStore().getConfig(appWidgetId, prefs.weekStartDay)

        val todayBangla = SecondaryCalendarConverter.toBangla(LocalDate.now())
        val zeroBased = (todayBangla.year * 12) + (todayBangla.monthNumber - 1) + monthOffset
        val targetYear = zeroBased.floorDiv(12)
        val targetMonth = zeroBased.mod(12) + 1

        val bundle = SecondaryCalendarConverter.buildBanglaMonthBundle(
            banglaYear = targetYear,
            monthNumber = targetMonth,
            weekStartDayValue = config.weekStartDay.toJavaDayOfWeek().value,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        val queryStart = bundle.gridDays.first().gregorianDate
        val queryEnd = bundle.gridDays.last().gregorianDate
        val data = queryRange(context, appWidgetId, queryStart, queryEnd)

        return WidgetBanglaMonthSnapshot(
            bundle = bundle,
            occurrencesByDate = data.occurrences.groupBy { it.occurrenceDate },
            tasksByDate = data.tasks.groupBy { it.dueDate },
            config = data.config,
            accentPreset = data.accentPreset
        )
    }

    suspend fun loadHijriMonthSnapshot(
        context: Context,
        appWidgetId: Int,
        monthOffset: Int
    ): WidgetHijriMonthSnapshot {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val prefs = entryPoint.settingsDataStore().preferencesFlow.first()
        val config = entryPoint.widgetPreferencesStore().getConfig(appWidgetId, prefs.weekStartDay)

        val todayHijri = SecondaryCalendarConverter.toHijri(LocalDate.now(), prefs.hijriOffsetDays)
        val zeroBased = (todayHijri.year * 12) + (todayHijri.monthNumber - 1) + monthOffset
        val targetYear = zeroBased.floorDiv(12)
        val targetMonth = zeroBased.mod(12) + 1

        val bundle = SecondaryCalendarConverter.buildHijriMonthBundle(
            hijriYear = targetYear,
            monthNumber = targetMonth,
            weekStartDayValue = config.weekStartDay.toJavaDayOfWeek().value,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        val queryStart = bundle.gridDays.first().gregorianDate
        val queryEnd = bundle.gridDays.last().gregorianDate
        val data = queryRange(context, appWidgetId, queryStart, queryEnd)

        return WidgetHijriMonthSnapshot(
            bundle = bundle,
            occurrencesByDate = data.occurrences.groupBy { it.occurrenceDate },
            tasksByDate = data.tasks.groupBy { it.dueDate },
            config = data.config,
            accentPreset = data.accentPreset,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
    }

    suspend fun loadTripleTodaySnapshot(
        context: Context,
        appWidgetId: Int
    ): WidgetTripleTodaySnapshot {
        val today = LocalDate.now()
        val data = queryRange(context, appWidgetId, today, today)
        val bangla = SecondaryCalendarConverter.toBangla(today)
        val hijri = SecondaryCalendarConverter.toHijri(today, data.hijriOffsetDays)
        val moon = SecondaryCalendarConverter.calculateMoonPhase(hijri.day)

        return WidgetTripleTodaySnapshot(
            today = today,
            bangla = bangla,
            banglaWeekday = SecondaryCalendarConverter.getBanglaWeekday(today.dayOfWeek),
            banglaSeason = SecondaryCalendarConverter.getBanglaSeason(bangla.monthNumber),
            hijri = hijri,
            moonPhase = moon,
            todayEventCount = data.occurrences.size,
            todayPendingTaskCount = data.tasks.count { !it.isCompleted },
            nextEventTitle = data.occurrences.firstOrNull()?.title,
            config = data.config,
            accentPreset = data.accentPreset
        )
    }

    suspend fun loadEnglishTodaySnapshot(
        context: Context,
        appWidgetId: Int
    ): WidgetEnglishTodaySnapshot {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val prefs = entryPoint.settingsDataStore().preferencesFlow.first()
        val config = entryPoint.widgetPreferencesStore().getConfig(
            appWidgetId = appWidgetId,
            defaultWeekStart = prefs.weekStartDay
        )
        return WidgetEnglishTodaySnapshot(
            today = LocalDate.now(),
            config = config,
            accentPreset = prefs.accentPreset
        )
    }

    suspend fun loadClockSnapshot(
        context: Context,
        appWidgetId: Int
    ): WidgetClockSnapshot {
        val today = LocalDate.now()
        val nowZdt = ZonedDateTime.now()
        val data = queryRange(context, appWidgetId, today, today.plusDays(1))
        val bangla = SecondaryCalendarConverter.toBangla(today)
        val hijri = SecondaryCalendarConverter.toHijri(today, data.hijriOffsetDays)
        val moon = SecondaryCalendarConverter.calculateMoonPhase(hijri.day)
        val nextOcc = data.occurrences
            .filter { !it.isHoliday && it.endDateTime.isAfter(nowZdt) }
            .minByOrNull { it.startDateTime }
            ?: data.occurrences.firstOrNull { it.occurrenceDate == today }
        val nextTimeLabel = nextOcc?.let { occ ->
            if (occ.isAllDay) "All day"
            else CalendarMath.formatTime(occ.startDateTime.toLocalTime(), data.is24Hour)
        }

        return WidgetClockSnapshot(
            today = today,
            bangla = bangla,
            banglaWeekday = SecondaryCalendarConverter.getBanglaWeekday(today.dayOfWeek),
            hijri = hijri,
            moonPhase = moon,
            nextEventTitle = nextOcc?.title,
            nextEventTimeLabel = nextTimeLabel,
            is24Hour = data.is24Hour,
            config = data.config,
            accentPreset = data.accentPreset
        )
    }

    suspend fun loadCountdownSnapshot(
        context: Context,
        appWidgetId: Int
    ): WidgetCountdownSnapshot {
        val today = LocalDate.now()
        val nowZdt = ZonedDateTime.now()
        val data = queryRange(context, appWidgetId, today, today.plusDays(365))
        val futureEvents = data.occurrences
            .filter { !it.isHoliday && it.eventId > 0L && it.endDateTime.isAfter(nowZdt) }
            .sortedBy { it.startDateTime }

        val targetId = data.config.targetEventId
        val selected = if (targetId != null && targetId > 0L) {
            futureEvents.firstOrNull { it.eventId == targetId } ?: futureEvents.firstOrNull()
        } else {
            futureEvents.firstOrNull()
        }

        val (days, hours, mins, happening) = if (selected != null) {
            if (!selected.startDateTime.isAfter(nowZdt)) {
                Quad(0L, 0L, 0L, true)
            } else {
                val dur = Duration.between(nowZdt, selected.startDateTime)
                val d = dur.toDays()
                val h = dur.toHours() % 24
                val m = dur.toMinutes() % 60
                Quad(d, h, m, false)
            }
        } else {
            Quad(0L, 0L, 0L, false)
        }

        val dateLabel = selected?.occurrenceDate?.format(
            DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
        ) ?: ""
        val timeLabel = selected?.let { occ ->
            if (occ.isAllDay) "All day"
            else CalendarMath.formatTime(occ.startDateTime.toLocalTime(), data.is24Hour)
        } ?: ""

        return WidgetCountdownSnapshot(
            event = selected,
            daysRemaining = days,
            hoursRemaining = hours,
            minutesRemaining = mins,
            isHappeningNow = happening,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            is24Hour = data.is24Hour,
            config = data.config,
            accentPreset = data.accentPreset
        )
    }

    suspend fun loadUpcomingEventsForConfig(context: Context): List<EventOccurrence> {
        val today = LocalDate.now()
        val nowZdt = ZonedDateTime.now()
        val data = queryRange(context, WidgetPreferencesStore.DEFAULT_WIDGET_ID, today, today.plusDays(365))
        return data.occurrences
            .filter { !it.isHoliday && it.eventId > 0L && it.endDateTime.isAfter(nowZdt) }
            .distinctBy { it.eventId }
            .take(15)
    }

    private data class Quad(val d: Long, val h: Long, val m: Long, val now: Boolean)

    suspend fun loadAgendaSnapshot(
        context: Context,
        appWidgetId: Int,
        daysAhead: Long = 14L
    ): WidgetAgendaSnapshot {
        val today = LocalDate.now()
        val rangeEnd = today.plusDays(daysAhead)
        val data = queryRange(context, appWidgetId, today, rangeEnd)

        val occByDate = data.occurrences.groupBy { it.occurrenceDate }
        val tasksByDate = data.tasks.groupBy { it.dueDate }
        val activeDates = (occByDate.keys + tasksByDate.keys + today).distinct().sorted()
        val dayGroups = activeDates.mapNotNull { d ->
            val dayOccs = occByDate[d].orEmpty()
            val dayTasks = tasksByDate[d].orEmpty()
            if (d != today && dayOccs.isEmpty() && dayTasks.isEmpty()) null
            else WidgetAgendaDayGroup(d, dayOccs, dayTasks)
        }

        return WidgetAgendaSnapshot(
            today = today,
            dayGroups = dayGroups,
            config = data.config,
            accentPreset = data.accentPreset,
            is24Hour = data.is24Hour,
            secondaryCalendar = data.secondaryCalendar,
            hijriOffsetDays = data.hijriOffsetDays
        )
    }
}
