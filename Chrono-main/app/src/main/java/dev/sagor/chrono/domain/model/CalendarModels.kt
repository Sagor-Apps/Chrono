package dev.sagor.chrono.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

enum class WeekStartDay(val displayName: String) {
    SATURDAY("Saturday"),
    SUNDAY("Sunday"),
    MONDAY("Monday");

    fun toJavaDayOfWeek(): DayOfWeek = when (this) {
        SATURDAY -> DayOfWeek.SATURDAY
        SUNDAY -> DayOfWeek.SUNDAY
        MONDAY -> DayOfWeek.MONDAY
    }
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

enum class AppLanguage(val tag: String, val displayName: String) {
    SYSTEM("", "System default"),
    BANGLA("bn", "বাংলা"),
    ENGLISH("en", "English")
}

enum class AccentPreset(val displayName: String, val primaryArgb: Long, val secondaryArgb: Long) {
    CORAL_INDIGO("Indigo & Coral", 0xFF3949AB, 0xFFFF6B4A),
    SAGE_EMERALD("Forest Sage", 0xFF1B7A5E, 0xFF4CA88B),
    AMBER_OCHRE("Warm Ochre", 0xFFB85D19, 0xFFE68A3C),
    COBALT_AZURE("Cobalt Sky", 0xFF1565C0, 0xFF42A5F5),
    PLUM_ROSE("Plum Rose", 0xFF7B2D6F, 0xFFD9659A)
}

enum class SecondaryCalendarType(val displayName: String) {
    NONE("None"),
    HIJRI("Hijri (Islamic)"),
    BANGLA("Bangla (Solar)")
}

enum class CalendarViewType(val displayName: String) {
    MONTH("Month"),
    WEEK("Week"),
    DAY("Day"),
    YEAR("Year")
}

enum class TaskPriority(val displayName: String, val rank: Int) {
    LOW("Low", 0),
    MEDIUM("Medium", 1),
    HIGH("High", 2)
}

enum class RecurrenceFrequency(val displayName: String) {
    NONE("Does not repeat"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom")
}

enum class RecurrenceEndType(val displayName: String) {
    NEVER("Never"),
    COUNT("After occurrences"),
    UNTIL_DATE("On date")
}

data class RecurrenceRule(
    val id: Long = 0,
    val eventId: Long = 0,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.NONE,
    val interval: Int = 1,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endType: RecurrenceEndType = RecurrenceEndType.NEVER,
    val count: Int? = null,
    val untilEpochDay: Long? = null,
    val exceptionEpochDays: Set<Long> = emptySet()
)

data class Reminder(
    val id: Long = 0,
    val eventId: Long? = null,
    val taskId: Long? = null,
    val minutesBefore: Int = 10
)

data class CalendarCategory(
    val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val isVisible: Boolean = true,
    val isDefault: Boolean = false
)

data class CalendarEvent(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startDate: LocalDate,
    val startTime: LocalTime,
    val endDate: LocalDate,
    val endTime: LocalTime,
    val isAllDay: Boolean = false,
    val zoneId: String = java.time.ZoneId.systemDefault().id,
    val categoryId: Long = 1L,
    val recurrenceRule: RecurrenceRule? = null,
    val reminders: List<Reminder> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class EventOccurrence(
    val eventId: Long,
    val title: String,
    val description: String,
    val location: String,
    val occurrenceDate: LocalDate,
    val startDateTime: ZonedDateTime,
    val endDateTime: ZonedDateTime,
    val isAllDay: Boolean,
    val categoryId: Long,
    val categoryName: String,
    val categoryColorArgb: Long,
    val isRecurring: Boolean,
    val isHoliday: Boolean = false,
    val holidayType: dev.sagor.chrono.domain.holiday.HolidayType? = null,
    val isTentativeHoliday: Boolean = false,
    val holidayRegionNote: String? = null,
    val holidayKey: String? = null,
    val reminders: List<Reminder> = emptyList()
)

data class CalendarTask(
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dueDate: LocalDate,
    val dueTime: LocalTime? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val categoryId: Long = 1L,
    val categoryColorArgb: Long = 0xFF3949AB,
    val reminderMinutesBefore: Int? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.CORAL_INDIGO,
    val useDynamicColor: Boolean = true,
    val is24HourFormat: Boolean = false,
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val defaultReminderMinutes: Int = 10,
    val secondaryCalendar: SecondaryCalendarType = SecondaryCalendarType.NONE,
    val hijriOffsetDays: Int = 0,
    val showOfflineHolidays: Boolean = true,
    val showPublicHolidays: Boolean = true,
    val showNationalObservances: Boolean = true,
    val showInternationalDays: Boolean = true,
    val weekendDays: Set<DayOfWeek> = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val notificationSoundUri: String? = null
)

enum class WidgetThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class WidgetNumberAlignment(val displayName: String) {
    CENTER("Center"),
    START("Left"),
    END("Right")
}

data class WidgetConfig(
    val appWidgetId: Int,
    val opacity: Float = 0.88f,
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val showAgendaStrip: Boolean = true,
    val glassBorder: Boolean = true,
    val showSecondaryDate: Boolean = true,
    val targetEventId: Long? = null,
    val numberAlignment: WidgetNumberAlignment = WidgetNumberAlignment.CENTER
)
