package dev.sagor.chrono.data.local

import dev.sagor.chrono.data.local.entity.CalendarCategoryEntity
import dev.sagor.chrono.data.local.entity.EventEntity
import dev.sagor.chrono.data.local.entity.EventWithDetails
import dev.sagor.chrono.data.local.entity.RecurrenceRuleEntity
import dev.sagor.chrono.data.local.entity.ReminderEntity
import dev.sagor.chrono.data.local.entity.TaskEntity
import dev.sagor.chrono.domain.model.CalendarCategory
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.Reminder
import java.time.LocalDate
import java.time.LocalTime

fun CalendarCategoryEntity.toDomain(): CalendarCategory = CalendarCategory(
    id = id,
    name = name,
    colorArgb = colorArgb,
    isVisible = isVisible,
    isDefault = isDefault
)

fun CalendarCategory.toEntity(): CalendarCategoryEntity = CalendarCategoryEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    isVisible = isVisible,
    isDefault = isDefault
)

fun RecurrenceRuleEntity.toDomain(): RecurrenceRule = RecurrenceRule(
    id = id,
    eventId = eventId,
    frequency = frequency,
    interval = interval,
    daysOfWeek = daysOfWeek,
    endType = endType,
    count = count,
    untilEpochDay = untilEpochDay,
    exceptionEpochDays = exceptionEpochDays
)

fun RecurrenceRule.toEntity(eventId: Long): RecurrenceRuleEntity = RecurrenceRuleEntity(
    id = id,
    eventId = eventId,
    frequency = frequency,
    interval = interval,
    daysOfWeek = daysOfWeek,
    endType = endType,
    count = count,
    untilEpochDay = untilEpochDay,
    exceptionEpochDays = exceptionEpochDays
)

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    eventId = eventId,
    taskId = taskId,
    minutesBefore = minutesBefore
)

fun EventWithDetails.toDomain(): CalendarEvent = CalendarEvent(
    id = event.id,
    title = event.title,
    description = event.description,
    location = event.location,
    startDate = LocalDate.ofEpochDay(event.startDateEpochDay),
    startTime = LocalTime.ofSecondOfDay(event.startSecondOfDay.toLong().coerceIn(0, 86399)),
    endDate = LocalDate.ofEpochDay(event.endDateEpochDay),
    endTime = LocalTime.ofSecondOfDay(event.endSecondOfDay.toLong().coerceIn(0, 86399)),
    isAllDay = event.isAllDay,
    zoneId = event.zoneId,
    categoryId = event.categoryId,
    recurrenceRule = recurrenceRule?.toDomain(),
    reminders = reminders.map { it.toDomain() },
    createdAtMillis = event.createdAtMillis,
    updatedAtMillis = event.updatedAtMillis
)

fun CalendarEvent.toEntity(): EventEntity = EventEntity(
    id = id,
    title = title,
    description = description,
    location = location,
    startDateEpochDay = startDate.toEpochDay(),
    startSecondOfDay = startTime.toSecondOfDay(),
    endDateEpochDay = endDate.toEpochDay(),
    endSecondOfDay = endTime.toSecondOfDay(),
    isAllDay = isAllDay,
    zoneId = zoneId,
    categoryId = categoryId,
    hasRecurrence = recurrenceRule != null && recurrenceRule.frequency != dev.sagor.chrono.domain.model.RecurrenceFrequency.NONE,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun TaskEntity.toDomain(categoryColorArgb: Long = 0xFF3949AB): CalendarTask = CalendarTask(
    id = id,
    title = title,
    notes = notes,
    dueDate = LocalDate.ofEpochDay(dueDateEpochDay),
    dueTime = dueSecondOfDay?.let { LocalTime.ofSecondOfDay(it.toLong().coerceIn(0, 86399)) },
    priority = priority,
    isCompleted = isCompleted,
    categoryId = categoryId,
    categoryColorArgb = categoryColorArgb,
    reminderMinutesBefore = reminderMinutesBefore,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun CalendarTask.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    notes = notes,
    dueDateEpochDay = dueDate.toEpochDay(),
    dueSecondOfDay = dueTime?.toSecondOfDay(),
    priority = priority,
    isCompleted = isCompleted,
    categoryId = categoryId,
    reminderMinutesBefore = reminderMinutesBefore,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)
