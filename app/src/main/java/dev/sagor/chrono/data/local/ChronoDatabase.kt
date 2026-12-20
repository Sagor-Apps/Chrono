package dev.sagor.chrono.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.sagor.chrono.data.local.dao.CategoryDao
import dev.sagor.chrono.data.local.dao.EventDao
import dev.sagor.chrono.data.local.dao.HolidayOverrideDao
import dev.sagor.chrono.data.local.dao.RecurrenceRuleDao
import dev.sagor.chrono.data.local.dao.ReminderDao
import dev.sagor.chrono.data.local.dao.TaskDao
import dev.sagor.chrono.data.local.entity.CalendarCategoryEntity
import dev.sagor.chrono.data.local.entity.EventEntity
import dev.sagor.chrono.data.local.entity.HolidayOverrideEntity
import dev.sagor.chrono.data.local.entity.RecurrenceRuleEntity
import dev.sagor.chrono.data.local.entity.ReminderEntity
import dev.sagor.chrono.data.local.entity.TaskEntity

@Database(
    entities = [
        CalendarCategoryEntity::class,
        EventEntity::class,
        RecurrenceRuleEntity::class,
        ReminderEntity::class,
        TaskEntity::class,
        HolidayOverrideEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ChronoDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun eventDao(): EventDao
    abstract fun recurrenceRuleDao(): RecurrenceRuleDao
    abstract fun reminderDao(): ReminderDao
    abstract fun taskDao(): TaskDao
    abstract fun holidayOverrideDao(): HolidayOverrideDao

    companion object {
        const val DATABASE_NAME = "chrono_calendar.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `colorArgb` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notes_isPinned_updatedAtMillis` ON `notes` (`isPinned`, `updatedAtMillis`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `notes`")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `holiday_overrides` (
                        `holidayKey` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `overrideEpochDay` INTEGER,
                        `isHidden` INTEGER NOT NULL,
                        PRIMARY KEY(`holidayKey`, `year`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun defaultCategoriesCallback(): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    """
                    INSERT INTO calendar_categories (id, name, colorArgb, isVisible, isDefault) VALUES
                    (1, 'Personal', ${0xFF3949AB}, 1, 1),
                    (2, 'Work', ${0xFF00897B}, 1, 1),
                    (3, 'Birthday', ${0xFFE91E63}, 1, 1),
                    (4, 'Holiday', ${0xFFFF6B4A}, 1, 1)
                    """.trimIndent()
                )
            }
        }
    }
}
