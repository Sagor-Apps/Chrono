package dev.sagor.chrono.data.local

import androidx.room.TypeConverter
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.TaskPriority
import java.time.DayOfWeek

class Converters {

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.MEDIUM)

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency): String = value.name

    @TypeConverter
    fun toRecurrenceFrequency(value: String): RecurrenceFrequency =
        runCatching { RecurrenceFrequency.valueOf(value) }.getOrDefault(RecurrenceFrequency.NONE)

    @TypeConverter
    fun fromRecurrenceEndType(value: RecurrenceEndType): String = value.name

    @TypeConverter
    fun toRecurrenceEndType(value: String): RecurrenceEndType =
        runCatching { RecurrenceEndType.valueOf(value) }.getOrDefault(RecurrenceEndType.NEVER)

    @TypeConverter
    fun fromDaysOfWeek(days: Set<DayOfWeek>): String =
        days.joinToString(",") { it.value.toString() }

    @TypeConverter
    fun toDaysOfWeek(raw: String): Set<DayOfWeek> =
        if (raw.isBlank()) emptySet()
        else raw.split(",").mapNotNull { it.trim().toIntOrNull()?.let(DayOfWeek::of) }.toSet()

    @TypeConverter
    fun fromEpochDaySet(days: Set<Long>): String =
        days.joinToString(",")

    @TypeConverter
    fun toEpochDaySet(raw: String): Set<Long> =
        if (raw.isBlank()) emptySet()
        else raw.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
}
