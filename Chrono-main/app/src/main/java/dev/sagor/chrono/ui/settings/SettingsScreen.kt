package dev.sagor.chrono.ui.settings

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.chrono.BuildConfig
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.AppLanguage
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.ThemeMode
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.contrastingForeground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onManageCategories: () -> Unit,
    onOpenWidgetSettings: () -> Unit = {},
    onOpenHomeCustomize: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    showBackButton: Boolean = false,
    showBottomBarPadding: Boolean = false,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val locale = remember(config) {
        config.locales[0] ?: Locale.getDefault()
    }
    val activeAppLanguage = remember(config) {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        when {
            tags.isEmpty() -> AppLanguage.SYSTEM
            tags.startsWith("bn", ignoreCase = true) -> AppLanguage.BANGLA
            tags.startsWith("en", ignoreCase = true) -> AppLanguage.ENGLISH
            else -> AppLanguage.SYSTEM
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        viewModel.statusMessages.collect { msg ->
            val formattedArgs = msg.args.map { arg ->
                when (arg) {
                    is Int -> LocalizedFormat.number(arg, locale)
                    is Long -> LocalizedFormat.number(arg, locale)
                    else -> arg
                }
            }.toTypedArray()
            val text = if (formattedArgs.isEmpty()) {
                context.getString(msg.resId)
            } else {
                context.getString(msg.resId, *formattedArgs)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportBackup { json ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportIcs { ics ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(ics.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
            }
        }
    }

    val importIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importIcs {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportMonthPdf(YearMonth.now()) { bytes ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        }
                        true
                    }.getOrDefault(false)
                }
            }
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            viewModel.setNotificationSoundUri(uri)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    when {
                        onOpenDrawer != null -> IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("drawer_menu_button")
                        ) {
                            SaxIcon(ChronoIcons.Menu, contentDescription = stringResource(R.string.open_drawer_cd), modifier = Modifier.size(22.dp))
                        }
                        showBackButton -> IconButton(onClick = onBack) {
                            SaxIcon(ChronoIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 10.dp,
                    bottom = if (showBottomBarPadding) 104.dp else 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_language), iconRes = ChronoIcons.Global) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_language_label), style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = stringResource(R.string.settings_language_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AppLanguage.SYSTEM to stringResource(R.string.settings_language_system),
                        AppLanguage.BANGLA to stringResource(R.string.settings_language_bn),
                        AppLanguage.ENGLISH to stringResource(R.string.settings_language_en)
                    ).forEach { (lang, label) ->
                        val isSelected = activeAppLanguage == lang
                        FilterChip(
                            selected = isSelected,
                            leadingIcon = if (isSelected) {
                                {
                                    SaxIcon(
                                        resId = ChronoIcons.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                if (activeAppLanguage == lang) return@FilterChip
                                viewModel.setAppLanguage(lang) {
                                    val targetTag = lang.tag
                                    val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                                    val matches = if (targetTag.isEmpty()) {
                                        currentTags.isEmpty()
                                    } else {
                                        currentTags.equals(targetTag, ignoreCase = true) ||
                                            currentTags.startsWith("$targetTag-", ignoreCase = true)
                                    }
                                    if (!matches) {
                                        val locales = if (targetTag.isEmpty()) {
                                            LocaleListCompat.getEmptyLocaleList()
                                        } else {
                                            LocaleListCompat.forLanguageTags(targetTag)
                                        }
                                        AppCompatDelegate.setApplicationLocales(locales)
                                    }
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}")
                        )
                    }
                }
            }

            // Appearance Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_appearance), iconRes = ChronoIcons.Palette) {
                Text(stringResource(R.string.settings_theme_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val modeLabel = when (mode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                            ThemeMode.AMOLED -> stringResource(R.string.theme_amoled)
                        }
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(modeLabel) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_dynamic_color_title), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.settings_dynamic_color_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.useDynamicColor,
                            onCheckedChange = viewModel::setUseDynamicColor
                        )
                    }
                }

                Text(stringResource(R.string.settings_accent_palette), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = prefs.accentPreset == preset
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.setUseDynamicColor(false)
                                    viewModel.setAccentPreset(preset)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.primaryArgb))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    SaxIcon(
                                        resId = ChronoIcons.Check,
                                        contentDescription = preset.displayName,
                                        tint = Color(preset.primaryArgb).contrastingForeground(),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Home Screen Widgets & Hub Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_home_widgets), iconRes = ChronoIcons.Widget) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenHomeCustomize)
                        .padding(vertical = 6.dp)
                        .testTag("open_home_customize_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_home_customize_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.settings_home_customize_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SaxIcon(ChronoIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenWidgetSettings)
                        .padding(vertical = 6.dp)
                        .testTag("open_widget_studio_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_widget_studio_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.settings_widget_studio_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SaxIcon(ChronoIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            // Calendar Preferences Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_calendar_time), iconRes = ChronoIcons.Calendar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_24h_title), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.settings_24h_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.is24HourFormat,
                        onCheckedChange = viewModel::set24HourFormat,
                        modifier = Modifier.testTag("settings_24h_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(stringResource(R.string.settings_week_start), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeekStartDay.entries.forEach { day ->
                        FilterChip(
                            selected = prefs.weekStartDay == day,
                            onClick = { viewModel.setWeekStartDay(day) },
                            label = { Text(LocalizedFormat.weekdayName(day.toJavaDayOfWeek(), locale)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_weekend_days), style = MaterialTheme.typography.labelLarge)
                    Text(
                        stringResource(R.string.settings_weekend_days_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val orderedWeekendChoices = listOf(
                            DayOfWeek.FRIDAY,
                            DayOfWeek.SATURDAY,
                            DayOfWeek.SUNDAY,
                            DayOfWeek.MONDAY,
                            DayOfWeek.TUESDAY,
                            DayOfWeek.WEDNESDAY,
                            DayOfWeek.THURSDAY
                        )
                        orderedWeekendChoices.forEach { dow ->
                            FilterChip(
                                selected = dow in prefs.weekendDays,
                                onClick = { viewModel.toggleWeekendDay(dow) },
                                label = { Text(LocalizedFormat.weekdayName(dow, locale, short = true)) },
                                modifier = Modifier.testTag("weekend_chip_${dow.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(stringResource(R.string.settings_secondary_calendar), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryCalendarType.entries.forEach { type ->
                        val secLabel = when (type) {
                            SecondaryCalendarType.NONE -> stringResource(R.string.secondary_cal_none)
                            SecondaryCalendarType.BANGLA -> stringResource(R.string.secondary_cal_bangla)
                            SecondaryCalendarType.HIJRI -> stringResource(R.string.secondary_cal_hijri)
                        }
                        FilterChip(
                            selected = prefs.secondaryCalendar == type,
                            onClick = { viewModel.setSecondaryCalendar(type) },
                            label = { Text(secLabel) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(stringResource(R.string.settings_hijri_offset), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-2 to "-2d", -1 to "-1d", 0 to "0", 1 to "+1d", 2 to "+2d").forEach { (off, label) ->
                        FilterChip(
                            selected = prefs.hijriOffsetDays == off,
                            onClick = { viewModel.setHijriOffsetDays(off) },
                            label = { Text(LocalizedFormat.digits(label, locale)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onManageCategories)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_manage_categories_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.settings_manage_categories_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SaxIcon(ChronoIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            // Holidays & Days (3 independent toggles)
            SettingsSectionCard(title = stringResource(R.string.settings_section_holidays), iconRes = ChronoIcons.Moon) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_holidays_public_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.settings_holidays_public_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.showPublicHolidays,
                        onCheckedChange = viewModel::setShowPublicHolidays,
                        modifier = Modifier.testTag("toggle_public_holidays")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_holidays_national_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.settings_holidays_national_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.showNationalObservances,
                        onCheckedChange = viewModel::setShowNationalObservances,
                        modifier = Modifier.testTag("toggle_national_observances")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_holidays_international_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.settings_holidays_international_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.showInternationalDays,
                        onCheckedChange = viewModel::setShowInternationalDays,
                        modifier = Modifier.testTag("toggle_international_days")
                    )
                }
            }

            // Notifications & Reminders Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_reminders), iconRes = ChronoIcons.Notification) {
                Text(stringResource(R.string.settings_default_reminder), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        -1 to stringResource(R.string.reminder_none),
                        0 to stringResource(R.string.reminder_at_time),
                        10 to stringResource(R.string.reminder_10m),
                        30 to stringResource(R.string.reminder_30m),
                        60 to stringResource(R.string.reminder_1h)
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = prefs.defaultReminderMinutes == mins,
                            onClick = { viewModel.setDefaultReminderMinutes(mins) },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val currentUri = prefs.notificationSoundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, context.getString(R.string.settings_notification_sound))
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                            }
                            ringtoneLauncher.launch(intent)
                        }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SaxIcon(ChronoIcons.Music, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.settings_notification_sound), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (prefs.notificationSoundUri == null) stringResource(R.string.settings_sound_default)
                                else stringResource(R.string.settings_sound_custom),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    SaxIcon(ChronoIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !viewModel.canScheduleExactAlarms()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.exact_alarms_disabled_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    stringResource(R.string.exact_alarms_disabled_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            ) {
                                Text(stringResource(R.string.action_allow))
                            }
                        }
                    }
                }
            }

            // Local JSON, ICS & PDF Backup & Portability Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_backup), iconRes = ChronoIcons.Document) {
                Text(
                    text = stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val fileName = "chrono_backup_${LocalDate.now()}.json"
                            exportLauncher.launch(fileName)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_button")
                    ) {
                        SaxIcon(ChronoIcons.Export, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_export_json))
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_json_button")
                    ) {
                        SaxIcon(ChronoIcons.Import, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_import_json))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val fileName = "chrono_events_${LocalDate.now()}.ics"
                            exportIcsLauncher.launch(fileName)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_ics_button")
                    ) {
                        SaxIcon(ChronoIcons.Export, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_export_ics))
                    }
                    OutlinedButton(
                        onClick = {
                            importIcsLauncher.launch(arrayOf("text/calendar", "*/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_ics_button")
                    ) {
                        SaxIcon(ChronoIcons.Import, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_import_ics))
                    }
                }
                OutlinedButton(
                    onClick = {
                        val ym = YearMonth.now()
                        exportPdfLauncher.launch("chrono_schedule_${ym}.pdf")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_pdf_button")
                ) {
                    SaxIcon(ChronoIcons.Pdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_export_pdf))
                }
            }

            Text(
                text = stringResource(
                    R.string.settings_version_footer_fmt,
                    LocalizedFormat.digits(BuildConfig.VERSION_NAME, locale)
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        viewModel.importBackup {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                }.getOrNull()
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_restore_button")
                ) {
                    Text(stringResource(R.string.action_restore), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    iconRes: Int,
    content: @Composable () -> Unit
) {
    GlassCard(
        shape = RoundedCornerShape(24.dp),
        tintColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SaxIcon(iconRes, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}
