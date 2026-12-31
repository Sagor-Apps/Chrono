package dev.sagor.chrono.data.backup

import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.TaskPriority
import kotlinx.serialization.Serializable

@Serializable
data class ChronoBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val categories: List<CategoryBackup> = emptyList(),
    val events: List<EventBackup> = emptyList(),
    val tasks: List<TaskBackup> = emptyList(),
    val holidayOverrides: List<HolidayOverrideBackup> = emptyList()
)

@Serializable
data class HolidayOverrideBackup(
    val holidayKey: String,
    val year: Int,
    val overrideEpochDay: Long? = null,
    val isHidden: Boolean = false
)

@Serializable
data class CategoryBackup(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    val isVisible: Boolean,
    val isDefault: Boolean
)

@Serializable
data class EventBackup(
    val id: Long,
    val title: String,
    val description: String,
    val location: String,
    val startDateEpochDay: Long,
    val startSecondOfDay: Int,
    val endDateEpochDay: Long,
    val endSecondOfDay: Int,
    val isAllDay: Boolean,
    val zoneId: String,
    val categoryId: Long,
    val recurrenceRule: RecurrenceRuleBackup? = null,
    val reminderMinutes: List<Int> = emptyList()
)

@Serializable
data class RecurrenceRuleBackup(
    val frequency: RecurrenceFrequency,
    val interval: Int,
    val daysOfWeek: List<Int>,
    val endType: RecurrenceEndType,
    val count: Int? = null,
    val untilEpochDay: Long? = null,
    val exceptionEpochDays: List<Long> = emptyList()
)

@Serializable
data class TaskBackup(
    val id: Long,
    val title: String,
    val notes: String,
    val dueDateEpochDay: Long,
    val dueSecondOfDay: Int? = null,
    val priority: TaskPriority,
    val isCompleted: Boolean,
    val categoryId: Long,
    val reminderMinutesBefore: Int? = null
)
