package dev.sagor.chrono

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.LocalConfiguration
import dev.sagor.chrono.domain.format.LocalizedFormat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.sagor.chrono.domain.model.ThemeMode
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.dashboard.HomeCustomizeScreen
import dev.sagor.chrono.ui.detail.EventDetailScreen
import dev.sagor.chrono.ui.editor.EventEditorScreen
import dev.sagor.chrono.ui.editor.TaskEditorScreen
import dev.sagor.chrono.ui.navigation.CategoriesRoute
import dev.sagor.chrono.ui.navigation.ChronoAppShell
import dev.sagor.chrono.ui.navigation.EventDetailRoute
import dev.sagor.chrono.ui.navigation.EventEditorRoute
import dev.sagor.chrono.ui.navigation.HomeCustomizeRoute
import dev.sagor.chrono.ui.navigation.HomeRoute
import dev.sagor.chrono.ui.navigation.SearchRoute
import dev.sagor.chrono.ui.navigation.SettingsRoute
import dev.sagor.chrono.ui.navigation.TaskEditorRoute
import dev.sagor.chrono.ui.navigation.WidgetSettingsRoute
import dev.sagor.chrono.ui.search.SearchScreen
import dev.sagor.chrono.ui.settings.CategoriesScreen
import dev.sagor.chrono.ui.settings.SettingsScreen
import dev.sagor.chrono.ui.settings.WidgetSettingsScreen
import dev.sagor.chrono.ui.theme.ChronoTheme
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var repository: CalendarRepository

    private var pendingDeepLinkIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkIntent = intent

        setContent {
            val loadedPrefs by repository.preferences.collectAsStateWithLifecycle(
                initialValue = null
            )
            val prefs = loadedPrefs ?: return@setContent
            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            val config = LocalConfiguration.current
            val activeLocale = config.locales[0] ?: java.util.Locale.getDefault()
            val isBangla = LocalizedFormat.isBangla(activeLocale)

            // One-way sync: AppCompatDelegate is the single source of truth for per-app locale.
            // Never call AppCompatDelegate.setApplicationLocales() here, otherwise initial default
            // DataStore values or system locale changes trigger an infinite recreate flicker loop.
            LaunchedEffect(Unit) {
                val appTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                val resolvedLanguage = when {
                    appTags.isEmpty() -> dev.sagor.chrono.domain.model.AppLanguage.SYSTEM
                    appTags.startsWith("bn", ignoreCase = true) -> dev.sagor.chrono.domain.model.AppLanguage.BANGLA
                    appTags.startsWith("en", ignoreCase = true) -> dev.sagor.chrono.domain.model.AppLanguage.ENGLISH
                    else -> dev.sagor.chrono.domain.model.AppLanguage.SYSTEM
                }
                if (prefs.appLanguage != resolvedLanguage) {
                    repository.updatePreferences { it.copy(appLanguage = resolvedLanguage) }
                }
            }

            ChronoTheme(
                themeMode = prefs.themeMode,
                accentPreset = prefs.accentPreset,
                useDynamicColor = prefs.useDynamicColor,
                isBangla = isBangla
            ) {
                GlassBackdrop {
                    ChronoNavHost(
                        deepLinkIntent = pendingDeepLinkIntent,
                        onConsumeDeepLink = { pendingDeepLinkIntent = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkIntent = intent
    }

    companion object {
        const val EXTRA_NAV_ACTION = "extra_nav_action"
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_EPOCH_DAY = "extra_epoch_day"
        const val EXTRA_CALENDAR_TAB = "extra_calendar_tab"

        const val ACTION_OPEN_DAY = "action_open_day"
        const val ACTION_OPEN_CALENDAR_TAB = "action_open_calendar_tab"
        const val ACTION_OPEN_EVENT = "action_open_event"
        const val ACTION_OPEN_TASK = "action_open_task"
        const val ACTION_NEW_EVENT = "action_new_event"
    }
}

@Composable
private fun ChronoNavHost(
    deepLinkIntent: Intent?,
    onConsumeDeepLink: () -> Unit
) {
    val navController = rememberNavController()
    var jumpEpochDay by remember { mutableStateOf<Long?>(null) }
    var calendarTabTarget by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deepLinkIntent) {
        val intent = deepLinkIntent ?: return@LaunchedEffect
        val action = intent.getStringExtra(MainActivity.EXTRA_NAV_ACTION)
        val epochDay = intent.getLongExtra(MainActivity.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
        val eventId = intent.getLongExtra(MainActivity.EXTRA_EVENT_ID, -1L)
        val taskId = intent.getLongExtra(MainActivity.EXTRA_TASK_ID, -1L)
        val tabTarget = intent.getStringExtra(MainActivity.EXTRA_CALENDAR_TAB)

        when (action) {
            MainActivity.ACTION_OPEN_DAY -> {
                jumpEpochDay = epochDay
                navController.popBackStack(HomeRoute(), inclusive = false)
            }
            MainActivity.ACTION_OPEN_CALENDAR_TAB -> {
                calendarTabTarget = tabTarget ?: "ENGLISH"
                navController.popBackStack(HomeRoute(), inclusive = false)
            }
            MainActivity.ACTION_NEW_EVENT -> {
                navController.navigate(EventEditorRoute(eventId = null, initialDateEpochDay = epochDay))
            }
            MainActivity.ACTION_OPEN_EVENT -> {
                if (eventId > 0L) {
                    navController.navigate(EventDetailRoute(eventId = eventId, occurrenceEpochDay = epochDay))
                }
            }
            MainActivity.ACTION_OPEN_TASK -> {
                if (taskId > 0L) {
                    navController.navigate(TaskEditorRoute(taskId = taskId))
                }
            }
        }
        onConsumeDeepLink()
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute(),
        enterTransition = { fadeIn(tween(190)) + slideInHorizontally(tween(210)) { it / 14 } },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(170)) },
        popExitTransition = { fadeOut(tween(170)) + slideOutHorizontally(tween(190)) { it / 14 } }
    ) {
        composable<HomeRoute> {
            ChronoAppShell(
                externalJumpEpochDay = jumpEpochDay,
                onConsumedExternalJump = { jumpEpochDay = null },
                externalCalendarTarget = calendarTabTarget,
                onConsumedExternalCalendarTarget = { calendarTabTarget = null },
                onOpenEventDetail = { occ ->
                    if (!occ.isHoliday && occ.eventId > 0L) {
                        navController.navigate(
                            EventDetailRoute(
                                eventId = occ.eventId,
                                occurrenceEpochDay = occ.occurrenceDate.toEpochDay()
                            )
                        )
                    }
                },
                onOpenEventEditor = { eventId, initialDate, initialTime ->
                    navController.navigate(
                        EventEditorRoute(
                            eventId = eventId,
                            initialDateEpochDay = initialDate?.toEpochDay(),
                            initialHour = initialTime?.hour,
                            initialMinute = initialTime?.minute
                        )
                    )
                },
                onOpenTaskEditor = { taskId, initialDate ->
                    navController.navigate(
                        TaskEditorRoute(
                            taskId = taskId,
                            initialDateEpochDay = initialDate?.toEpochDay()
                        )
                    )
                },
                onOpenSearch = { navController.navigate(SearchRoute) },
                onOpenCategories = { navController.navigate(CategoriesRoute) },
                onOpenWidgetSettings = { navController.navigate(WidgetSettingsRoute) },
                onOpenHomeCustomize = { navController.navigate(HomeCustomizeRoute) }
            )
        }

        composable<EventEditorRoute> {
            EventEditorScreen(onBack = { navController.popBackStack() })
        }

        composable<EventDetailRoute> {
            EventDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id ->
                    navController.navigate(EventEditorRoute(eventId = id))
                }
            )
        }

        composable<TaskEditorRoute> {
            TaskEditorScreen(onBack = { navController.popBackStack() })
        }

        composable<SearchRoute> {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onEventClick = { occ ->
                    if (!occ.isHoliday && occ.eventId > 0L) {
                        navController.navigate(
                            EventDetailRoute(
                                eventId = occ.eventId,
                                occurrenceEpochDay = occ.occurrenceDate.toEpochDay()
                            )
                        )
                    }
                },
                onTaskClick = { task ->
                    navController.navigate(TaskEditorRoute(taskId = task.id))
                },
                onCreateEventOnDate = { date ->
                    navController.navigate(
                        EventEditorRoute(
                            eventId = null,
                            initialDateEpochDay = date.toEpochDay()
                        )
                    )
                }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onManageCategories = { navController.navigate(CategoriesRoute) },
                onOpenWidgetSettings = { navController.navigate(WidgetSettingsRoute) },
                onOpenHomeCustomize = { navController.navigate(HomeCustomizeRoute) },
                showBackButton = true,
                showBottomBarPadding = false
            )
        }

        composable<CategoriesRoute> {
            CategoriesScreen(onBack = { navController.popBackStack() })
        }

        composable<WidgetSettingsRoute> {
            WidgetSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable<HomeCustomizeRoute> {
            HomeCustomizeScreen(onBack = { navController.popBackStack() })
        }
    }
}
