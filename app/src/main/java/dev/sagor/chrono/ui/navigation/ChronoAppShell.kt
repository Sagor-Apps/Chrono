package dev.sagor.chrono.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.ui.components.ChronoBottomNavItem
import dev.sagor.chrono.ui.components.ChronoGlassBottomBar
import dev.sagor.chrono.ui.cultural.CulturalCalendarScreen
import dev.sagor.chrono.ui.cultural.CulturalCalendarTab
import dev.sagor.chrono.ui.dashboard.HomeDashboardScreen
import dev.sagor.chrono.ui.fullmonth.FullMonthScreen
import dev.sagor.chrono.ui.home.HomeScreen
import dev.sagor.chrono.ui.theme.ChronoIcons
import java.time.LocalDate
import java.time.LocalTime

private object ChronoTabs {
    const val DASHBOARD = "dashboard"
    const val CALENDAR = "calendar"
    const val FULL_MONTH = "full_month"
    const val CULTURAL = "cultural"

    fun indexOf(tab: String): Int = when (tab) {
        DASHBOARD -> 0
        CALENDAR -> 1
        FULL_MONTH -> 2
        CULTURAL -> 3
        else -> 0
    }
}

@Composable
fun ChronoAppShell(
    externalJumpEpochDay: Long?,
    onConsumedExternalJump: () -> Unit,
    externalCalendarTarget: String? = null,
    onConsumedExternalCalendarTarget: () -> Unit = {},
    onOpenEventDetail: (EventOccurrence) -> Unit,
    onOpenEventEditor: (eventId: Long?, initialDate: LocalDate?, initialTime: LocalTime?) -> Unit,
    onOpenTaskEditor: (taskId: Long?, initialDate: LocalDate?) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(ChronoTabs.DASHBOARD) }
    var externalCulturalTab by remember { mutableStateOf<CulturalCalendarTab?>(null) }

    LaunchedEffect(externalJumpEpochDay) {
        if (externalJumpEpochDay != null) {
            selectedTab = ChronoTabs.CALENDAR
        }
    }

    LaunchedEffect(externalCalendarTarget) {
        when (externalCalendarTarget) {
            "ENGLISH" -> {
                selectedTab = ChronoTabs.CALENDAR
                onConsumedExternalCalendarTarget()
            }
            "FULL_MONTH" -> {
                selectedTab = ChronoTabs.FULL_MONTH
                onConsumedExternalCalendarTarget()
            }
            "BANGLA" -> {
                externalCulturalTab = CulturalCalendarTab.BANGLA
                selectedTab = ChronoTabs.CULTURAL
                onConsumedExternalCalendarTarget()
            }
            "ARABIC", "HIJRI", "TRIPLE" -> {
                externalCulturalTab = CulturalCalendarTab.HIJRI
                selectedTab = ChronoTabs.CULTURAL
                onConsumedExternalCalendarTarget()
            }
        }
    }

    BackHandler(enabled = selectedTab != ChronoTabs.DASHBOARD) {
        selectedTab = ChronoTabs.DASHBOARD
    }

    val navItems = remember {
        listOf(
            ChronoBottomNavItem(
                id = ChronoTabs.DASHBOARD,
                label = "Home",
                iconRes = ChronoIcons.Home,
                testTag = "nav_tab_home"
            ),
            ChronoBottomNavItem(
                id = ChronoTabs.CALENDAR,
                label = "Calendar",
                iconRes = ChronoIcons.Calendar,
                testTag = "nav_tab_calendar"
            ),
            ChronoBottomNavItem(
                id = ChronoTabs.FULL_MONTH,
                label = "Month+",
                iconRes = ChronoIcons.Grid,
                testTag = "nav_tab_full_month"
            ),
            ChronoBottomNavItem(
                id = ChronoTabs.CULTURAL,
                label = "Bn & Hijri",
                iconRes = ChronoIcons.Moon,
                testTag = "nav_tab_cultural"
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = ChronoTabs.indexOf(targetState) >= ChronoTabs.indexOf(initialState)
                val dir = if (forward) 1 else -1
                (fadeIn(tween(170)) + slideInHorizontally(tween(190)) { it / 16 * dir }) togetherWith
                    (fadeOut(tween(130)) + slideOutHorizontally(tween(150)) { -it / 16 * dir })
            },
            label = "chrono_shell_tab_transition",
            modifier = Modifier.fillMaxSize()
        ) { tab ->
            when (tab) {
                ChronoTabs.DASHBOARD -> HomeDashboardScreen(
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch,
                    onOpenCalendar = { selectedTab = ChronoTabs.CALENDAR },
                    onOpenFullMonth = { selectedTab = ChronoTabs.FULL_MONTH },
                    onOpenCulturalTab = { cTab ->
                        externalCulturalTab = cTab
                        selectedTab = ChronoTabs.CULTURAL
                    },
                    onOpenSettings = onOpenSettings
                )

                ChronoTabs.CALENDAR -> HomeScreen(
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch,
                    onOpenSettings = onOpenSettings,
                    showBottomBarPadding = true,
                    showSettingsAction = true,
                    externalJumpEpochDay = externalJumpEpochDay,
                    onConsumedExternalJump = onConsumedExternalJump
                )

                ChronoTabs.FULL_MONTH -> FullMonthScreen(
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch,
                    onOpenSettings = onOpenSettings
                )

                ChronoTabs.CULTURAL -> CulturalCalendarScreen(
                    initialTab = externalCulturalTab,
                    onConsumedInitialTab = { externalCulturalTab = null },
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        ChronoGlassBottomBar(
            items = navItems,
            selectedId = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 500.dp)
        )
    }
}
