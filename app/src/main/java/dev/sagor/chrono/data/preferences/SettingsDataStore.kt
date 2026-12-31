package dev.sagor.chrono.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.AppLanguage
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.ThemeMode
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.model.WeekStartDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "chrono_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val IS_24_HOUR = booleanPreferencesKey("is_24_hour")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val DEFAULT_REMINDER_MINUTES = intPreferencesKey("default_reminder_minutes")
        val SECONDARY_CALENDAR = stringPreferencesKey("secondary_calendar")
        val HIJRI_OFFSET_DAYS = intPreferencesKey("hijri_offset_days")
        val SHOW_OFFLINE_HOLIDAYS = booleanPreferencesKey("show_offline_holidays")
        val SHOW_PUBLIC_HOLIDAYS = booleanPreferencesKey("show_public_holidays")
        val SHOW_NATIONAL_OBSERVANCES = booleanPreferencesKey("show_national_observances")
        val SHOW_INTERNATIONAL_DAYS = booleanPreferencesKey("show_international_days")
        val WEEKEND_DAYS = stringPreferencesKey("weekend_days")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val NOTIFICATION_SOUND_URI = stringPreferencesKey("notification_sound_uri")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val HOME_SECTIONS_ORDER = stringPreferencesKey("home_sections_order")
        val HOME_SECTIONS_DISABLED = stringPreferencesKey("home_sections_disabled")
    }

    private companion object {
        const val SEARCH_SEPARATOR = "\u001F"
        const val MAX_RECENT_SEARCHES = 8
        val DEFAULT_WEEKENDS = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
    }

    private fun parsePreferences(prefs: Preferences): UserPreferences {
        val legacyShowHolidays = prefs[Keys.SHOW_OFFLINE_HOLIDAYS] ?: true
        val weekendSet = prefs[Keys.WEEKEND_DAYS]?.let { raw ->
            if (raw.isBlank()) emptySet()
            else raw.split(",")
                .mapNotNull { token -> token.trim().toIntOrNull()?.let { runCatching { DayOfWeek.of(it) }.getOrNull() } }
                .toSet()
        } ?: DEFAULT_WEEKENDS

        val showPublic = prefs[Keys.SHOW_PUBLIC_HOLIDAYS] ?: legacyShowHolidays
        val showNational = prefs[Keys.SHOW_NATIONAL_OBSERVANCES] ?: true
        val showInternational = prefs[Keys.SHOW_INTERNATIONAL_DAYS] ?: true

        return UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let {
                runCatching { AccentPreset.valueOf(it) }.getOrNull()
            } ?: AccentPreset.CORAL_INDIGO,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
            is24HourFormat = prefs[Keys.IS_24_HOUR] ?: false,
            weekStartDay = prefs[Keys.WEEK_START_DAY]?.let {
                runCatching { WeekStartDay.valueOf(it) }.getOrNull()
            } ?: WeekStartDay.MONDAY,
            defaultReminderMinutes = prefs[Keys.DEFAULT_REMINDER_MINUTES] ?: 10,
            secondaryCalendar = prefs[Keys.SECONDARY_CALENDAR]?.let {
                runCatching { SecondaryCalendarType.valueOf(it) }.getOrNull()
            } ?: SecondaryCalendarType.NONE,
            hijriOffsetDays = (prefs[Keys.HIJRI_OFFSET_DAYS] ?: 0).coerceIn(-2, 2),
            showOfflineHolidays = showPublic || showNational || showInternational,
            showPublicHolidays = showPublic,
            showNationalObservances = showNational,
            showInternationalDays = showInternational,
            weekendDays = weekendSet,
            appLanguage = prefs[Keys.APP_LANGUAGE]?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.SYSTEM,
            notificationSoundUri = prefs[Keys.NOTIFICATION_SOUND_URI]
        )
    }

    val recentSearchesFlow: Flow<List<String>> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.RECENT_SEARCHES]
            ?.split(SEARCH_SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        context.settingsDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_SEARCHES]
                ?.split(SEARCH_SEPARATOR)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(cleaned, ignoreCase = true) }
                .orEmpty()
            val updated = (listOf(cleaned) + existing).take(MAX_RECENT_SEARCHES)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString(SEARCH_SEPARATOR)
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.settingsDataStore.edit { prefs ->
            val updated = prefs[Keys.RECENT_SEARCHES]
                ?.split(SEARCH_SEPARATOR)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(query.trim(), ignoreCase = true) }
                .orEmpty()
            if (updated.isEmpty()) {
                prefs.remove(Keys.RECENT_SEARCHES)
            } else {
                prefs[Keys.RECENT_SEARCHES] = updated.joinToString(SEARCH_SEPARATOR)
            }
        }
    }

    suspend fun clearRecentSearches() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }

    val homeCustomizationFlow: Flow<HomeCustomization> = context.settingsDataStore.data.map { prefs ->
        HomeCustomization.parse(
            rawOrder = prefs[Keys.HOME_SECTIONS_ORDER],
            rawDisabled = prefs[Keys.HOME_SECTIONS_DISABLED]
        )
    }

    suspend fun updateHomeCustomization(transform: (HomeCustomization) -> HomeCustomization) {
        context.settingsDataStore.edit { prefs ->
            val current = HomeCustomization.parse(
                rawOrder = prefs[Keys.HOME_SECTIONS_ORDER],
                rawDisabled = prefs[Keys.HOME_SECTIONS_DISABLED]
            )
            val updated = transform(current)
            prefs[Keys.HOME_SECTIONS_ORDER] = updated.serializeOrder()
            prefs[Keys.HOME_SECTIONS_DISABLED] = updated.serializeDisabled()
        }
    }

    suspend fun resetHomeCustomization() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.HOME_SECTIONS_ORDER)
            prefs.remove(Keys.HOME_SECTIONS_DISABLED)
        }
    }

    val preferencesFlow: Flow<UserPreferences> = context.settingsDataStore.data.map { parsePreferences(it) }

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.settingsDataStore.edit { prefs ->
            val current = parsePreferences(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.ACCENT_PRESET] = updated.accentPreset.name
            prefs[Keys.USE_DYNAMIC_COLOR] = updated.useDynamicColor
            prefs[Keys.IS_24_HOUR] = updated.is24HourFormat
            prefs[Keys.WEEK_START_DAY] = updated.weekStartDay.name
            prefs[Keys.DEFAULT_REMINDER_MINUTES] = updated.defaultReminderMinutes
            prefs[Keys.SECONDARY_CALENDAR] = updated.secondaryCalendar.name
            prefs[Keys.HIJRI_OFFSET_DAYS] = updated.hijriOffsetDays.coerceIn(-2, 2)
            prefs[Keys.SHOW_PUBLIC_HOLIDAYS] = updated.showPublicHolidays
            prefs[Keys.SHOW_NATIONAL_OBSERVANCES] = updated.showNationalObservances
            prefs[Keys.SHOW_INTERNATIONAL_DAYS] = updated.showInternationalDays
            prefs[Keys.SHOW_OFFLINE_HOLIDAYS] = updated.showPublicHolidays || updated.showNationalObservances || updated.showInternationalDays
            prefs[Keys.WEEKEND_DAYS] = updated.weekendDays.sortedBy { it.value }.joinToString(",") { it.value.toString() }
            prefs[Keys.APP_LANGUAGE] = updated.appLanguage.name
            if (updated.notificationSoundUri != null) {
                prefs[Keys.NOTIFICATION_SOUND_URI] = updated.notificationSoundUri
            } else {
                prefs.remove(Keys.NOTIFICATION_SOUND_URI)
            }
        }
    }
}
