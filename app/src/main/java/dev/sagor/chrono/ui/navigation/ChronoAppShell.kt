package dev.sagor.chrono.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.BuildConfig
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.ui.agenda.AgendaScreen
import dev.sagor.chrono.ui.cultural.BanglaCalendarScreen
import dev.sagor.chrono.ui.cultural.HijriCalendarScreen
import dev.sagor.chrono.ui.dashboard.HomeDashboardScreen
import dev.sagor.chrono.ui.fullmonth.FullMonthScreen
import dev.sagor.chrono.ui.home.HomeScreen
import dev.sagor.chrono.ui.settings.SettingsScreen
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.tools.DateCalculatorScreen
import dev.sagor.chrono.ui.tools.HolidaysMoonScreen
import dev.sagor.chrono.ui.world.WorldCalendarsScreen
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private object ChronoDestinations {
    const val DASHBOARD = "dashboard"
    const val ENGLISH_CALENDAR = "english_calendar"
    const val FULL_MONTH = "full_month"
    const val AGENDA = "agenda"
    const val BANGLA_CALENDAR = "bangla_calendar"
    const val HIJRI_CALENDAR = "hijri_calendar"
    const val WORLD_CALENDARS = "world_calendars"
    const val HOLIDAYS_MOON = "holidays_moon"
    const val DATE_CALCULATOR = "date_calculator"
    const val SETTINGS = "settings"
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
    onOpenCategories: () -> Unit,
    onOpenWidgetSettings: () -> Unit,
    onOpenHomeCustomize: () -> Unit = {}
) {
    var selectedDest by rememberSaveable { mutableStateOf(ChronoDestinations.DASHBOARD) }
    var internalJumpEpochDay by remember { mutableStateOf<Long?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val openDrawer: () -> Unit = {
        scope.launch { drawerState.open() }
    }

    val navigateTo: (String) -> Unit = { dest ->
        scope.launch {
            selectedDest = dest
            drawerState.close()
        }
    }

    LaunchedEffect(externalJumpEpochDay) {
        if (externalJumpEpochDay != null) {
            selectedDest = ChronoDestinations.ENGLISH_CALENDAR
        }
    }

    LaunchedEffect(externalCalendarTarget) {
        when (externalCalendarTarget) {
            "ENGLISH" -> {
                selectedDest = ChronoDestinations.ENGLISH_CALENDAR
                onConsumedExternalCalendarTarget()
            }
            "FULL_MONTH" -> {
                selectedDest = ChronoDestinations.FULL_MONTH
                onConsumedExternalCalendarTarget()
            }
            "AGENDA" -> {
                selectedDest = ChronoDestinations.AGENDA
                onConsumedExternalCalendarTarget()
            }
            "BANGLA" -> {
                selectedDest = ChronoDestinations.BANGLA_CALENDAR
                onConsumedExternalCalendarTarget()
            }
            "ARABIC", "HIJRI" -> {
                selectedDest = ChronoDestinations.HIJRI_CALENDAR
                onConsumedExternalCalendarTarget()
            }
            "TRIPLE" -> {
                selectedDest = ChronoDestinations.DASHBOARD
                onConsumedExternalCalendarTarget()
            }
            "WORLD" -> {
                selectedDest = ChronoDestinations.WORLD_CALENDARS
                onConsumedExternalCalendarTarget()
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen || selectedDest != ChronoDestinations.DASHBOARD) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            selectedDest = ChronoDestinations.DASHBOARD
        }
    }

    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }
    val today = remember { LocalDate.now() }
    val todayEnglish = remember(today, locale) {
        LocalizedFormat.dateMedium(today, locale)
    }
    val todayBangla = remember(today) { SecondaryCalendarConverter.toBangla(today) }
    val todayHijri = remember(today) { SecondaryCalendarConverter.toHijri(today) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 312.dp),
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Branded Chrono Header in Drawer
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_chrono_foreground),
                                    contentDescription = stringResource(R.string.chrono_logo_cd),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "v${LocalizedFormat.digits(BuildConfig.VERSION_NAME, locale)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.drawer_tagline),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                            ) {
                                val hijriMonthDisplay = if (LocalizedFormat.isBangla(locale)) {
                                    todayHijri.scriptMonthName
                                } else {
                                    todayHijri.monthName
                                }
                                Text(
                                    text = "$todayEnglish • ${LocalizedFormat.number(todayBangla.day, locale)} ${todayBangla.scriptMonthName} • ${LocalizedFormat.number(todayHijri.day, locale)} $hijriMonthDisplay",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_today_hub),
                        iconRes = ChronoIcons.Home,
                        selected = selectedDest == ChronoDestinations.DASHBOARD,
                        testTag = "drawer_home",
                        onClick = { navigateTo(ChronoDestinations.DASHBOARD) }
                    )

                    DrawerSectionLabel(stringResource(R.string.drawer_section_calendars))

                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_english_calendar),
                        iconRes = ChronoIcons.Calendar,
                        selected = selectedDest == ChronoDestinations.ENGLISH_CALENDAR,
                        testTag = "drawer_english",
                        onClick = { navigateTo(ChronoDestinations.ENGLISH_CALENDAR) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_full_month),
                        iconRes = ChronoIcons.Grid,
                        selected = selectedDest == ChronoDestinations.FULL_MONTH,
                        testTag = "drawer_full_month",
                        onClick = { navigateTo(ChronoDestinations.FULL_MONTH) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_agenda),
                        iconRes = ChronoIcons.Document,
                        selected = selectedDest == ChronoDestinations.AGENDA,
                        testTag = "drawer_agenda",
                        onClick = { navigateTo(ChronoDestinations.AGENDA) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_bangla_calendar),
                        iconRes = ChronoIcons.Sun,
                        selected = selectedDest == ChronoDestinations.BANGLA_CALENDAR,
                        testTag = "drawer_bangla",
                        onClick = { navigateTo(ChronoDestinations.BANGLA_CALENDAR) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_hijri_calendar),
                        iconRes = ChronoIcons.Moon,
                        selected = selectedDest == ChronoDestinations.HIJRI_CALENDAR,
                        testTag = "drawer_hijri",
                        onClick = { navigateTo(ChronoDestinations.HIJRI_CALENDAR) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_world_calendars),
                        iconRes = ChronoIcons.Global,
                        selected = selectedDest == ChronoDestinations.WORLD_CALENDARS,
                        badge = stringResource(R.string.drawer_six_systems),
                        testTag = "drawer_world_calendars",
                        onClick = { navigateTo(ChronoDestinations.WORLD_CALENDARS) }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    DrawerSectionLabel(stringResource(R.string.drawer_section_tools))

                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_holidays_moon),
                        iconRes = ChronoIcons.MagicStar,
                        selected = selectedDest == ChronoDestinations.HOLIDAYS_MOON,
                        testTag = "drawer_holidays_moon",
                        onClick = { navigateTo(ChronoDestinations.HOLIDAYS_MOON) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_date_calculator),
                        iconRes = ChronoIcons.Calculator,
                        selected = selectedDest == ChronoDestinations.DATE_CALCULATOR,
                        testTag = "drawer_date_calc",
                        onClick = { navigateTo(ChronoDestinations.DATE_CALCULATOR) }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_search),
                        iconRes = ChronoIcons.Search,
                        selected = false,
                        testTag = "drawer_search",
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenSearch()
                        }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_widgets),
                        iconRes = ChronoIcons.Widget,
                        selected = false,
                        testTag = "drawer_widgets",
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenWidgetSettings()
                        }
                    )
                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_categories),
                        iconRes = ChronoIcons.Palette,
                        selected = false,
                        testTag = "drawer_categories",
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenCategories()
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    DrawerSectionLabel(stringResource(R.string.drawer_section_preferences))

                    DrawerEntryItem(
                        label = stringResource(R.string.drawer_settings),
                        iconRes = ChronoIcons.Settings,
                        selected = selectedDest == ChronoDestinations.SETTINGS,
                        testTag = "drawer_settings",
                        onClick = { navigateTo(ChronoDestinations.SETTINGS) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    ) {
        Crossfade(
            targetState = selectedDest,
            animationSpec = tween(durationMillis = 140),
            label = "chrono_drawer_screen_swap",
            modifier = Modifier.fillMaxSize()
        ) { dest ->
            when (dest) {
                ChronoDestinations.DASHBOARD -> HomeDashboardScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch,
                    onOpenSettings = { selectedDest = ChronoDestinations.SETTINGS },
                    onOpenCustomize = onOpenHomeCustomize,
                    onOpenCalendar = { selectedDest = ChronoDestinations.ENGLISH_CALENDAR },
                    onOpenCalendarDay = { date ->
                        internalJumpEpochDay = date.toEpochDay()
                        selectedDest = ChronoDestinations.ENGLISH_CALENDAR
                    },
                    onOpenAgenda = { selectedDest = ChronoDestinations.AGENDA },
                    onOpenFullMonth = { selectedDest = ChronoDestinations.FULL_MONTH },
                    onOpenBangla = { selectedDest = ChronoDestinations.BANGLA_CALENDAR },
                    onOpenHijri = { selectedDest = ChronoDestinations.HIJRI_CALENDAR },
                    onOpenWorldCalendars = { selectedDest = ChronoDestinations.WORLD_CALENDARS },
                    onOpenHolidaysMoon = { selectedDest = ChronoDestinations.HOLIDAYS_MOON },
                    onOpenDateCalculator = { selectedDest = ChronoDestinations.DATE_CALCULATOR }
                )

                ChronoDestinations.ENGLISH_CALENDAR -> HomeScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch,
                    externalJumpEpochDay = internalJumpEpochDay ?: externalJumpEpochDay,
                    onConsumedExternalJump = {
                        internalJumpEpochDay = null
                        onConsumedExternalJump()
                    }
                )

                ChronoDestinations.FULL_MONTH -> FullMonthScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch
                )

                ChronoDestinations.AGENDA -> AgendaScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor,
                    onOpenSearch = onOpenSearch
                )

                ChronoDestinations.BANGLA_CALENDAR -> BanglaCalendarScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor
                )

                ChronoDestinations.HIJRI_CALENDAR -> HijriCalendarScreen(
                    onOpenDrawer = openDrawer,
                    onOpenEventDetail = onOpenEventDetail,
                    onOpenEventEditor = onOpenEventEditor,
                    onOpenTaskEditor = onOpenTaskEditor
                )

                ChronoDestinations.WORLD_CALENDARS -> WorldCalendarsScreen(
                    onOpenDrawer = openDrawer
                )

                ChronoDestinations.HOLIDAYS_MOON -> HolidaysMoonScreen(
                    onOpenDrawer = openDrawer,
                    onJumpToDate = { targetDate ->
                        internalJumpEpochDay = targetDate.toEpochDay()
                        selectedDest = ChronoDestinations.ENGLISH_CALENDAR
                    }
                )

                ChronoDestinations.DATE_CALCULATOR -> DateCalculatorScreen(
                    onOpenDrawer = openDrawer,
                    onCreateEventOnDate = { targetDate ->
                        onOpenEventEditor(null, targetDate, null)
                    }
                )

                ChronoDestinations.SETTINGS -> SettingsScreen(
                    onBack = { selectedDest = ChronoDestinations.DASHBOARD },
                    onManageCategories = onOpenCategories,
                    onOpenWidgetSettings = onOpenWidgetSettings,
                    onOpenHomeCustomize = onOpenHomeCustomize,
                    onOpenDrawer = openDrawer,
                    showBackButton = false,
                    showBottomBarPadding = false
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    )
}

@Composable
private fun DrawerEntryItem(
    label: String,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    testTag: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        icon = {
            SaxIcon(
                resId = iconRes,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
        },
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    )
}
