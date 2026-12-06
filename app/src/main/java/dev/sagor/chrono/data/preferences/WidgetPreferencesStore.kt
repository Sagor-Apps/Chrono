package dev.sagor.chrono.data.preferences

import android.content.Context
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.model.WidgetConfig
import dev.sagor.chrono.domain.model.WidgetNumberAlignment
import dev.sagor.chrono.domain.model.WidgetThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences("chrono_widget_configs", Context.MODE_PRIVATE)
    }

    fun getDefaultConfig(defaultWeekStart: WeekStartDay = WeekStartDay.MONDAY): WidgetConfig =
        readRawConfig(DEFAULT_WIDGET_ID, defaultWeekStart)

    fun getConfig(appWidgetId: Int, defaultWeekStart: WeekStartDay = WeekStartDay.MONDAY): WidgetConfig {
        val prefix = "widget_${appWidgetId}_"
        val fallback = readRawConfig(DEFAULT_WIDGET_ID, defaultWeekStart)
        if (!prefs.contains("${prefix}opacity") &&
            !prefs.contains("${prefix}theme") &&
            !prefs.contains("${prefix}number_alignment")
        ) {
            return fallback.copy(appWidgetId = appWidgetId)
        }
        return readRawConfig(appWidgetId, fallback.weekStartDay, fallback)
    }

    private fun readRawConfig(
        widgetId: Int,
        defaultWeekStart: WeekStartDay,
        fallback: WidgetConfig? = null
    ): WidgetConfig {
        val prefix = "widget_${widgetId}_"
        val opacity = prefs.getFloat("${prefix}opacity", fallback?.opacity ?: 0.88f).coerceIn(0.25f, 1.0f)
        val themeStr = prefs.getString("${prefix}theme", fallback?.themeMode?.name ?: WidgetThemeMode.SYSTEM.name)
        val themeMode = themeStr?.let { runCatching { WidgetThemeMode.valueOf(it) }.getOrNull() }
            ?: WidgetThemeMode.SYSTEM
        val weekStr = prefs.getString("${prefix}week_start", defaultWeekStart.name)
        val weekStartDay = weekStr?.let { runCatching { WeekStartDay.valueOf(it) }.getOrNull() }
            ?: defaultWeekStart
        val showAgenda = prefs.getBoolean("${prefix}show_agenda", fallback?.showAgendaStrip ?: true)
        val glassBorder = prefs.getBoolean("${prefix}glass_border", fallback?.glassBorder ?: true)
        val showSecondary = prefs.getBoolean("${prefix}show_secondary", fallback?.showSecondaryDate ?: true)
        val rawTargetId = prefs.getLong("${prefix}target_event_id", fallback?.targetEventId ?: -1L)
        val alignStr = prefs.getString(
            "${prefix}number_alignment",
            fallback?.numberAlignment?.name ?: WidgetNumberAlignment.CENTER.name
        )
        val numberAlignment = alignStr?.let { runCatching { WidgetNumberAlignment.valueOf(it) }.getOrNull() }
            ?: WidgetNumberAlignment.CENTER
        return WidgetConfig(
            appWidgetId = widgetId,
            opacity = opacity,
            themeMode = themeMode,
            weekStartDay = weekStartDay,
            showAgendaStrip = showAgenda,
            glassBorder = glassBorder,
            showSecondaryDate = showSecondary,
            targetEventId = rawTargetId.takeIf { it > 0L },
            numberAlignment = numberAlignment
        )
    }

    fun saveConfig(config: WidgetConfig) {
        val prefix = "widget_${config.appWidgetId}_"
        prefs.edit()
            .putFloat("${prefix}opacity", config.opacity.coerceIn(0.25f, 1.0f))
            .putString("${prefix}theme", config.themeMode.name)
            .putString("${prefix}week_start", config.weekStartDay.name)
            .putBoolean("${prefix}show_agenda", config.showAgendaStrip)
            .putBoolean("${prefix}glass_border", config.glassBorder)
            .putBoolean("${prefix}show_secondary", config.showSecondaryDate)
            .putLong("${prefix}target_event_id", config.targetEventId ?: -1L)
            .putString("${prefix}number_alignment", config.numberAlignment.name)
            .apply()
    }

    fun deleteConfig(appWidgetId: Int) {
        val prefix = "widget_${appWidgetId}_"
        prefs.edit()
            .remove("${prefix}opacity")
            .remove("${prefix}theme")
            .remove("${prefix}week_start")
            .remove("${prefix}show_agenda")
            .remove("${prefix}glass_border")
            .remove("${prefix}show_secondary")
            .remove("${prefix}target_event_id")
            .remove("${prefix}number_alignment")
            .apply()
    }

    companion object {
        const val DEFAULT_WIDGET_ID = -1
    }
}
