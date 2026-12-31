package dev.sagor.chrono.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import dev.sagor.chrono.data.local.entity.CalendarCategoryEntity
import dev.sagor.chrono.data.local.entity.EventEntity
import dev.sagor.chrono.data.local.entity.EventWithDetails
import dev.sagor.chrono.data.local.entity.HolidayOverrideEntity
import dev.sagor.chrono.data.local.entity.RecurrenceRuleEntity
import dev.sagor.chrono.data.local.entity.ReminderEntity
import dev.sagor.chrono.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM calendar_categories ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<CalendarCategoryEntity>>

    @Query("SELECT * FROM calendar_categories ORDER BY isDefault DESC, id ASC")
    suspend fun getAllOnce(): List<CalendarCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CalendarCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CalendarCategoryEntity>)

    @Query("UPDATE calendar_categories SET isVisible = :isVisible WHERE id = :id")
    suspend fun updateVisibility(id: Long, isVisible: Boolean)

    @Query("DELETE FROM calendar_categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustom(id: Long)

    @Query("DELETE FROM calendar_categories")
    suspend fun clearAll()
}

@Dao
interface EventDao {
    @Transaction
    @Query(
        """
        SELECT * FROM events 
        WHERE (hasRecurrence = 0 AND endDateEpochDay >= :rangeStartEpochDay AND startDateEpochDay <= :rangeEndEpochDay)
           OR (hasRecurrence = 1 AND startDateEpochDay <= :rangeEndEpochDay)
        ORDER BY startDateEpochDay ASC, startSecondOfDay ASC
        """
    )
    fun observeEventsForRange(rangeStartEpochDay: Long, rangeEndEpochDay: Long): Flow<List<EventWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM events 
        WHERE (hasRecurrence = 0 AND endDateEpochDay >= :rangeStartEpochDay AND startDateEpochDay <= :rangeEndEpochDay)
           OR (hasRecurrence = 1 AND startDateEpochDay <= :rangeEndEpochDay)
        ORDER BY startDateEpochDay ASC, startSecondOfDay ASC
        """
    )
    suspend fun getEventsForRangeOnce(rangeStartEpochDay: Long, rangeEndEpochDay: Long): List<EventWithDetails>

    @Transaction
    @Query("SELECT * FROM events ORDER BY startDateEpochDay ASC")
    suspend fun getAllEventsOnce(): List<EventWithDetails>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId")
    fun observeEventById(eventId: Long): Flow<EventWithDetails?>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId")
    suspend fun getEventById(eventId: Long): EventWithDetails?

    @Transaction
    @Query(
        """
        SELECT * FROM events 
        WHERE title LIKE '%' || :query || '%' 
           OR description LIKE '%' || :query || '%' 
           OR location LIKE '%' || :query || '%'
        ORDER BY startDateEpochDay DESC
        """
    )
    fun searchEvents(query: String): Flow<List<EventWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Long)

    @Query("DELETE FROM events")
    suspend fun clearAll()
}

@Dao
interface RecurrenceRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RecurrenceRuleEntity): Long

    @Query("DELETE FROM recurrence_rules WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: Long)
}

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: Long)

    @Query("SELECT * FROM reminders WHERE eventId = :eventId")
    suspend fun getForEvent(eventId: Long): List<ReminderEntity>
}

@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks 
        WHERE dueDateEpochDay BETWEEN :startEpochDay AND :endEpochDay 
        ORDER BY dueDateEpochDay ASC, isCompleted ASC, priority DESC, dueSecondOfDay ASC
        """
    )
    fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks 
        WHERE dueDateEpochDay BETWEEN :startEpochDay AND :endEpochDay 
        ORDER BY dueDateEpochDay ASC, isCompleted ASC, priority DESC
        """
    )
    suspend fun getTasksInRangeOnce(startEpochDay: Long, endEpochDay: Long): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks 
        WHERE dueDateEpochDay >= :fromEpochDay OR isCompleted = 0 
        ORDER BY dueDateEpochDay ASC, isCompleted ASC, priority DESC
        """
    )
    fun observeUpcomingTasks(fromEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks 
        WHERE isCompleted = 0 AND dueDateEpochDay < :todayEpochDay 
        ORDER BY dueDateEpochDay ASC, priority DESC, dueSecondOfDay ASC
        """
    )
    fun observeOverdueTasks(todayEpochDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY dueDateEpochDay ASC")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeTaskById(taskId: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query(
        """
        SELECT * FROM tasks 
        WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%'
        ORDER BY dueDateEpochDay DESC
        """
    )
    fun searchTasks(query: String): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Query("UPDATE tasks SET isCompleted = :isCompleted, updatedAtMillis = :updatedAt WHERE id = :taskId")
    suspend fun updateCompletion(taskId: Long, isCompleted: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface HolidayOverrideDao {
    @Query("SELECT * FROM holiday_overrides")
    fun observeAll(): Flow<List<HolidayOverrideEntity>>

    @Query("SELECT * FROM holiday_overrides")
    suspend fun getAllOnce(): List<HolidayOverrideEntity>

    @Query("SELECT * FROM holiday_overrides WHERE year = :year")
    suspend fun getForYearOnce(year: Int): List<HolidayOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(override: HolidayOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(overrides: List<HolidayOverrideEntity>)

    @Query("DELETE FROM holiday_overrides WHERE holidayKey = :holidayKey AND year = :year")
    suspend fun delete(holidayKey: String, year: Int)

    @Query("DELETE FROM holiday_overrides")
    suspend fun clearAll()
}
