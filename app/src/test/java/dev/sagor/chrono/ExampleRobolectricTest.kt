package dev.sagor.chrono

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.sagor.chrono.data.assets.HolidayAssetLoader
import dev.sagor.chrono.data.preferences.WidgetPreferencesStore
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.model.WidgetConfig
import dev.sagor.chrono.domain.model.WidgetThemeMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string, package, and offline holidays from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Chrono", appName)
        assertEquals("dev.sagor.chrono", context.packageName)

        val holidays = HolidayAssetLoader(
            context = context,
            json = Json { ignoreUnknownKeys = true }
        ).getHolidaysInRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))
        assertTrue(holidays.isNotEmpty())
    }

    @Test
    fun `widget preferences store persists global default and widget configs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetPreferencesStore(context)

        val globalConfig = WidgetConfig(
            appWidgetId = WidgetPreferencesStore.DEFAULT_WIDGET_ID,
            opacity = 0.65f,
            themeMode = WidgetThemeMode.DARK,
            weekStartDay = WeekStartDay.SATURDAY,
            showAgendaStrip = false,
            glassBorder = true,
            showSecondaryDate = false,
            targetEventId = 99L
        )
        store.saveConfig(globalConfig)

        val inherited = store.getConfig(appWidgetId = 42, defaultWeekStart = WeekStartDay.MONDAY)
        assertEquals(0.65f, inherited.opacity, 0.001f)
        assertEquals(WidgetThemeMode.DARK, inherited.themeMode)
        assertEquals(WeekStartDay.SATURDAY, inherited.weekStartDay)
        assertFalse(inherited.showAgendaStrip)
        assertTrue(inherited.glassBorder)
        assertFalse(inherited.showSecondaryDate)
        assertEquals(99L, inherited.targetEventId)

        assertTrue(context.getString(R.string.widget_clock_description).isNotBlank())
        assertTrue(context.getString(R.string.widget_countdown_description).isNotBlank())
    }
}
