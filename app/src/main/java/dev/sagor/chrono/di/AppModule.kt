package dev.sagor.chrono.di

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import dev.sagor.chrono.data.local.ChronoDatabase
import dev.sagor.chrono.data.local.dao.CategoryDao
import dev.sagor.chrono.data.local.dao.EventDao
import dev.sagor.chrono.data.local.dao.HolidayOverrideDao
import dev.sagor.chrono.data.local.dao.RecurrenceRuleDao
import dev.sagor.chrono.data.local.dao.ReminderDao
import dev.sagor.chrono.data.local.dao.TaskDao
import dev.sagor.chrono.data.repository.CalendarRepositoryImpl
import dev.sagor.chrono.domain.repository.CalendarRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideAlarmManager(@ApplicationContext context: Context): AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ChronoDatabase {
        return Room.databaseBuilder(
            context,
            ChronoDatabase::class.java,
            ChronoDatabase.DATABASE_NAME
        )
            .addMigrations(
                ChronoDatabase.MIGRATION_1_2,
                ChronoDatabase.MIGRATION_2_3,
                ChronoDatabase.MIGRATION_3_4
            )
            .addCallback(ChronoDatabase.defaultCategoriesCallback())
            .build()
    }

    @Provides
    fun provideCategoryDao(db: ChronoDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideEventDao(db: ChronoDatabase): EventDao = db.eventDao()

    @Provides
    fun provideRecurrenceRuleDao(db: ChronoDatabase): RecurrenceRuleDao = db.recurrenceRuleDao()

    @Provides
    fun provideReminderDao(db: ChronoDatabase): ReminderDao = db.reminderDao()

    @Provides
    fun provideTaskDao(db: ChronoDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideHolidayOverrideDao(db: ChronoDatabase): HolidayOverrideDao = db.holidayOverrideDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCalendarRepository(impl: CalendarRepositoryImpl): CalendarRepository
}
