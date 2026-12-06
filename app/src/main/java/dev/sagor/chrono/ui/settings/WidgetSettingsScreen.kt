package dev.sagor.chrono.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sagor.chrono.data.preferences.WidgetPreferencesStore
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.UserPreferences
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.domain.model.WidgetConfig
import dev.sagor.chrono.domain.model.WidgetNumberAlignment
import dev.sagor.chrono.domain.model.WidgetThemeMode
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassBackdrop
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.widget.BanglaMonthWidgetReceiver
import dev.sagor.chrono.widget.ClockWidgetReceiver
import dev.sagor.chrono.widget.EnglishMonthWidgetReceiver
import dev.sagor.chrono.widget.EnglishToday2x2WidgetReceiver
import dev.sagor.chrono.widget.EventCountdownWidgetReceiver
import dev.sagor.chrono.widget.HijriMonthWidgetReceiver
import dev.sagor.chrono.widget.LargeMonthEventsWidgetReceiver
import dev.sagor.chrono.widget.ScheduleAgendaWidgetReceiver
import dev.sagor.chrono.widget.SmallMonthWidgetReceiver
import dev.sagor.chrono.widget.TripleDateTodayWidgetReceiver
import dev.sagor.chrono.widget.WidgetUpdateCoordinator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

data class PlacedWidgetInfo(
    val appWidgetId: Int,
    val label: String
)

@HiltViewModel
class WidgetSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val widgetPreferencesStore: WidgetPreferencesStore,
    private val widgetUpdateCoordinator: WidgetUpdateCoordinator,
    repository: CalendarRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    fun getPlacedWidgets(): List<PlacedWidgetInfo> {
        val manager = AppWidgetManager.getInstance(context)
        val result = mutableListOf<PlacedWidgetInfo>()
        runCatching {
            val mappings = listOf(
                SmallMonthWidgetReceiver::class.java to "Compact Month",
                LargeMonthEventsWidgetReceiver::class.java to "Full Month & Events",
                ScheduleAgendaWidgetReceiver::class.java to "Schedule Agenda",
                EnglishMonthWidgetReceiver::class.java to "English Calendar",
                BanglaMonthWidgetReceiver::class.java to "বাংলা Calendar",
                HijriMonthWidgetReceiver::class.java to "Arabic (Hijri) Calendar",
                TripleDateTodayWidgetReceiver::class.java to "Today (En/Bn/Hijri)",
                ClockWidgetReceiver::class.java to "Cute Clock",
                EventCountdownWidgetReceiver::class.java to "Event Countdown",
                EnglishToday2x2WidgetReceiver::class.java to "Today Date (2x2)"
            )
            mappings.forEach { (cls, label) ->
                manager.getAppWidgetIds(ComponentName(context, cls))
                    .forEach { id -> result += PlacedWidgetInfo(id, "$label #$id") }
            }
        }
        return result
    }

    fun loadConfig(appWidgetId: Int, defaultWeekStart: WeekStartDay): WidgetConfig =
        widgetPreferencesStore.getConfig(appWidgetId, defaultWeekStart)

    fun saveAndApply(config: WidgetConfig, applyToAllPlaced: Boolean) {
        viewModelScope.launch {
            widgetPreferencesStore.saveConfig(config)
            if (applyToAllPlaced || config.appWidgetId == WidgetPreferencesStore.DEFAULT_WIDGET_ID) {
                widgetPreferencesStore.saveConfig(config.copy(appWidgetId = WidgetPreferencesStore.DEFAULT_WIDGET_ID))
                getPlacedWidgets().forEach { info ->
                    widgetPreferencesStore.saveConfig(config.copy(appWidgetId = info.appWidgetId))
                }
            }
            widgetUpdateCoordinator.updateAllWidgets()
            _messages.emit("Widget appearance updated")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WidgetSettingsScreen(
    onBack: () -> Unit,
    viewModel: WidgetSettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val placedWidgets = remember { viewModel.getPlacedWidgets() }
    var selectedWidgetId by remember { mutableIntStateOf(WidgetPreferencesStore.DEFAULT_WIDGET_ID) }
    val initialConfig = remember(selectedWidgetId, prefs.weekStartDay) {
        viewModel.loadConfig(selectedWidgetId, prefs.weekStartDay)
    }

    var opacity by remember(initialConfig) { mutableFloatStateOf(initialConfig.opacity) }
    var themeMode by remember(initialConfig) { mutableStateOf(initialConfig.themeMode) }
    var weekStartDay by remember(initialConfig) { mutableStateOf(initialConfig.weekStartDay) }
    var glassBorder by remember(initialConfig) { mutableStateOf(initialConfig.glassBorder) }
    var showSecondaryDate by remember(initialConfig) { mutableStateOf(initialConfig.showSecondaryDate) }
    var numberAlignment by remember(initialConfig) { mutableStateOf(initialConfig.numberAlignment) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    GlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SaxIcon(ChronoIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Widget Studio") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedWidgetId == WidgetPreferencesStore.DEFAULT_WIDGET_ID,
                    onClick = { selectedWidgetId = WidgetPreferencesStore.DEFAULT_WIDGET_ID },
                    label = { Text("Global Default") }
                )
                placedWidgets.forEach { placed ->
                    FilterChip(
                        selected = selectedWidgetId == placed.appWidgetId,
                        onClick = { selectedWidgetId = placed.appWidgetId },
                        label = { Text(placed.label) }
                    )
                }
            }

            LiveWidgetPreviewCard(
                opacity = opacity,
                themeMode = themeMode,
                weekStartDay = weekStartDay,
                glassBorder = glassBorder,
                showSecondaryDate = showSecondaryDate,
                numberAlignment = numberAlignment,
                hijriOffsetDays = prefs.hijriOffsetDays,
                accentPreset = prefs.accentPreset
            )

                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Background Opacity: ${(opacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.25f..1.0f,
                            modifier = Modifier.testTag("widget_opacity_slider")
                        )

                        Text("Widget Theme", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { themeMode = mode },
                                    label = { Text(mode.displayName) }
                                )
                            }
                        }

                        Text("Week Starts On", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeekStartDay.entries.forEach { day ->
                                FilterChip(
                                    selected = weekStartDay == day,
                                    onClick = { weekStartDay = day },
                                    label = { Text(day.displayName) }
                                )
                            }
                        }

                        Text("Number Alignment", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetNumberAlignment.entries.forEach { alignment ->
                                FilterChip(
                                    selected = numberAlignment == alignment,
                                    onClick = { numberAlignment = alignment },
                                    label = { Text(alignment.displayName) },
                                    modifier = Modifier.testTag("widget_align_${alignment.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Glass border highlight", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Subtle luminous rim around widgets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = glassBorder, onCheckedChange = { glassBorder = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bangla & Hijri header", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Display today's cultural date on month widgets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = showSecondaryDate, onCheckedChange = { showSecondaryDate = it })
                        }
                    }
                }

                Button(
                    onClick = {
                        viewModel.saveAndApply(
                            config = WidgetConfig(
                                appWidgetId = selectedWidgetId,
                                opacity = opacity,
                                themeMode = themeMode,
                                weekStartDay = weekStartDay,
                                showAgendaStrip = false,
                                glassBorder = glassBorder,
                                showSecondaryDate = showSecondaryDate,
                                numberAlignment = numberAlignment
                            ),
                            applyToAllPlaced = selectedWidgetId == WidgetPreferencesStore.DEFAULT_WIDGET_ID
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("apply_widget_settings_button")
                ) {
                    SaxIcon(ChronoIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedWidgetId == WidgetPreferencesStore.DEFAULT_WIDGET_ID)
                            "Save & Apply to All Widgets"
                        else "Update This Widget",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SaxIcon(
                                ChronoIcons.Widget,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Add Widget to Home Screen",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Tap any widget below to pin it directly to your home screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        OutlinedButton(onClick = { pinWidget(context, EnglishToday2x2WidgetReceiver::class.java) }) {
                            Text("+ Today Date (2×2)")
                        }
                        OutlinedButton(onClick = { pinWidget(context, TripleDateTodayWidgetReceiver::class.java) }) {
                            Text("+ Today (En / Bn / Hijri)")
                        }
                        OutlinedButton(onClick = { pinWidget(context, ClockWidgetReceiver::class.java) }) {
                            Text("+ Cute Clock")
                        }
                        OutlinedButton(onClick = { pinWidget(context, EventCountdownWidgetReceiver::class.java) }) {
                            Text("+ Event Countdown")
                        }
                        OutlinedButton(onClick = { pinWidget(context, EnglishMonthWidgetReceiver::class.java) }) {
                            Text("+ English Calendar")
                        }
                        OutlinedButton(onClick = { pinWidget(context, BanglaMonthWidgetReceiver::class.java) }) {
                            Text("+ বাংলা Calendar")
                        }
                        OutlinedButton(onClick = { pinWidget(context, HijriMonthWidgetReceiver::class.java) }) {
                            Text("+ Arabic (Hijri) Calendar")
                        }
                        OutlinedButton(onClick = { pinWidget(context, LargeMonthEventsWidgetReceiver::class.java) }) {
                            Text("+ Full Month & Events")
                        }
                        OutlinedButton(onClick = { pinWidget(context, SmallMonthWidgetReceiver::class.java) }) {
                            Text("+ Compact Calendar")
                        }
                        OutlinedButton(onClick = { pinWidget(context, ScheduleAgendaWidgetReceiver::class.java) }) {
                            Text("+ Schedule Agenda")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
    }
}

private fun pinWidget(context: Context, receiverClass: Class<*>) {
    val manager = AppWidgetManager.getInstance(context)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(ComponentName(context, receiverClass), null, null)
    } else {
        Toast.makeText(context, "Long-press home screen to add widgets", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun LiveWidgetPreviewCard(
    opacity: Float,
    themeMode: WidgetThemeMode,
    weekStartDay: WeekStartDay,
    glassBorder: Boolean,
    showSecondaryDate: Boolean,
    numberAlignment: WidgetNumberAlignment,
    hijriOffsetDays: Int,
    accentPreset: AccentPreset
) {
    val sysDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        WidgetThemeMode.SYSTEM -> sysDark
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.DARK -> true
    }
    val bgBase = if (useDark) Color(0xFF111623) else Color(0xFFFFFFFF)
    val textPrimary = if (useDark) Color(0xFFFFFFFF) else Color(0xFF0D111A)
    val textMuted = if (useDark) Color(0xFFC5CEE3) else Color(0xFF3E475D)
    val rawAccent = Color(accentPreset.primaryArgb)
    val accent = if (useDark) lerp(rawAccent, Color.White, 0.48f) else rawAccent
    val onAccent = if (accent.luminance() > 0.48f) Color(0xFF0D111A) else Color.White
    val today = LocalDate.now()
    val ym = YearMonth.from(today)
    val weekdays = CalendarMath.orderedDaysOfWeek(weekStartDay)
    val b = SecondaryCalendarConverter.toBangla(today)
    val h = SecondaryCalendarConverter.toHijri(today, hijriOffsetDays)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                    )
                )
            )
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .then(
                    if (glassBorder) {
                        Modifier.border(
                            1.5.dp,
                            if (useDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.9f),
                            RoundedCornerShape(22.dp)
                        )
                    } else Modifier
                )
                .background(bgBase.copy(alpha = opacity))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    if (showSecondaryDate) {
                        Text(
                            text = "${SecondaryCalendarConverter.toBanglaDigits(b.day)} ${b.scriptMonthName} • ${h.day} ${h.scriptMonthName}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = accent
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("‹", "›").forEach { glyph ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(textPrimary.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(glyph, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { dow ->
                    Text(
                        text = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        fontSize = 10.sp,
                        color = textMuted,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }

            val previewBoxAlign = when (numberAlignment) {
                WidgetNumberAlignment.CENTER -> Alignment.Center
                WidgetNumberAlignment.START -> Alignment.CenterStart
                WidgetNumberAlignment.END -> Alignment.CenterEnd
            }
            val firstWeek = CalendarMath.buildMonthGrid(ym, weekStartDay).drop(7).take(7)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                firstWeek.forEach { d ->
                    val isToday = d == today
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp),
                        contentAlignment = previewBoxAlign
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (isToday) accent else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = d.dayOfMonth.toString(),
                                style = CalendarDayNumberStyle.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 11.5.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isToday) onAccent else textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
