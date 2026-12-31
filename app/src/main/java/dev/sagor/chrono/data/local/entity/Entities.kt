package dev.sagor.chrono.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.sagor.chrono.domain.model.RecurrenceEndType
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.TaskPriority
import java.time.DayOfWeek

@Entity(tableName = "calendar_categories")
data class CalendarCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val isVisible: Boolean = true,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = CalendarCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_DEFAULT
        )
    ],
    indices = [
        Index(value = ["startDateEpochDay", "endDateEpochDay"]),
        Index(value = ["hasRecurrence", "startDateEpochDay"]),
        Index(value = ["categoryId"])
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startDateEpochDay: Long,
    val startSecondOfDay: Int,
    val endDateEpochDay: Long,
    val endSecondOfDay: Int,
    val isAllDay: Boolean = false,
    val zoneId: String,
    val categoryId: Long = 1L,
    val hasRecurrence: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurrence_rules",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["eventId"], unique = true)]
)
data class RecurrenceRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.NONE,
    val interval: Int = 1,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endType: RecurrenceEndType = RecurrenceEndType.NEVER,
    val count: Int? = null,
    val untilEpochDay: Long? = null,
    val exceptionEpochDays: Set<Long> = emptySet()
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["eventId"]),
        Index(value = ["taskId"])
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long? = null,
    val taskId: Long? = null,
    val minutesBefore: Int = 10
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CalendarCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_DEFAULT
        )
    ],
    indices = [
        Index(value = ["dueDateEpochDay"]),
        Index(value = ["categoryId"]),
        Index(value = ["isCompleted"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dueDateEpochDay: Long,
    val dueSecondOfDay: Int? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val categoryId: Long = 1L,
    val reminderMinutesBefore: Int? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class EventWithDetails(
    @Embedded val event: EventEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "eventId"
    )
    val recurrenceRule: RecurrenceRuleEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "eventId"
    )
    val reminders: List<ReminderEntity>
)

@Entity(
    tableName = "holiday_overrides",
    primaryKeys = ["holidayKey", "year"]
)
data class HolidayOverrideEntity(
    val holidayKey: String,
    val year: Int,
    val overrideEpochDay: Long? = null,
    val isHidden: Boolean = false
)


