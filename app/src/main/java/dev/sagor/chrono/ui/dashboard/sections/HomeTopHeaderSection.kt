package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.parser.QuickAddDraft
import dev.sagor.chrono.domain.parser.QuickAddParser
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTopBar(
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCustomize: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.testTag("drawer_menu_button")
            ) {
                SaxIcon(
                    resId = ChronoIcons.Menu,
                    contentDescription = "মেনু খুলুন",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = "Chrono Today",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("dashboard_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "অনুসন্ধান",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("dashboard_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "সেটিংস",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("dashboard_overflow_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "আরও অপশন",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("হোম সাজান (Customize)") },
                        onClick = {
                            menuExpanded = false
                            onOpenCustomize()
                        },
                        modifier = Modifier.testTag("menu_customize_home")
                    )
                }
            }
        }
    )
}

@Composable
fun GreetingAndQuickAddSection(
    currentDateTime: LocalDateTime,
    is24Hour: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitDraft: (QuickAddDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember(currentDateTime.hour) {
        when (currentDateTime.hour) {
            in 5..11 -> "সুপ্রভাত"
            in 12..16 -> "শুভ অপরাহ্ন"
            in 17..20 -> "শুভ সন্ধ্যা"
            else -> "শুভ রাত্রি"
        }
    }

    val draft = remember(query, currentDateTime.toLocalDate(), currentDateTime.hour) {
        if (query.isBlank()) null else QuickAddParser.parse(query, currentDateTime)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = CalendarMath.formatTime(currentDateTime.toLocalTime(), is24Hour),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Compact single-line Smart Quick-Add bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = 1.dp,
                color = if (query.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            ),
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("smart_quick_add_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SaxIcon(
                    resId = ChronoIcons.MagicStar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "লিখুন: কাল বিকাল ৫টায় মিটিং…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                draft?.let { if (it.title.isNotBlank()) onSubmitDraft(it) }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_quick_add_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("smart_quick_add_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "মুছে ফেলুন",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            draft?.let { if (it.title.isNotBlank()) onSubmitDraft(it) }
                        },
                        modifier = Modifier.testTag("smart_quick_add_submit")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "প্রিভিউ ও সংরক্ষণ",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = draft != null && draft.title.isNotBlank()) {
            draft?.let { parsed ->
                val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }
                val today = currentDateTime.toLocalDate()
                val dateLabel = when (parsed.date) {
                    today -> "আজ"
                    today.plusDays(1) -> "কাল"
                    today.plusDays(2) -> "পরশু"
                    else -> parsed.date.format(dateFmt)
                }
                val timeLabel = if (parsed.isAllDay) {
                    "সারাদিন"
                } else {
                    val start = CalendarMath.formatTime(parsed.startTime ?: LocalTime.NOON, is24Hour)
                    val end = CalendarMath.formatTime(parsed.endTime ?: LocalTime.NOON, is24Hour)
                    if (parsed.isMidnightNextDay) "$start (পরের দিন রাত ১২টা)" else "$start – $end"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreviewChip(
                        label = if (parsed.isTask) "কাজ: ${parsed.title}" else parsed.title,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onSubmitDraft(parsed) }
                    )
                    PreviewChip(
                        label = dateLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = { onSubmitDraft(parsed) }
                    )
                    PreviewChip(
                        label = timeLabel,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = { onSubmitDraft(parsed) }
                    )
                    if (parsed.isBirthdayOrAnniversary) {
                        PreviewChip(
                            label = "জন্মদিন / বার্ষিকী",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onSubmitDraft(parsed) }
                        )
                    }
                    if (parsed.suggestedRecurrence != RecurrenceFrequency.NONE) {
                        val recLabel = when (parsed.suggestedRecurrence) {
                            RecurrenceFrequency.DAILY -> "প্রতিদিন"
                            RecurrenceFrequency.WEEKLY -> "প্রতি সপ্তাহে"
                            RecurrenceFrequency.MONTHLY -> "প্রতি মাসে"
                            RecurrenceFrequency.YEARLY -> "প্রতি বছর"
                            else -> parsed.suggestedRecurrence.displayName
                        }
                        PreviewChip(
                            label = recLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = { onSubmitDraft(parsed) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

internal fun toBanglaDigits(value: Int): String = SecondaryCalendarConverter.toBanglaDigits(value)
internal fun toBanglaDigits(value: Long): String = SecondaryCalendarConverter.toBanglaDigits(value.toInt())
internal fun formatRelativeDateLabel(today: LocalDate, target: LocalDate): String {
    val diff = java.time.temporal.ChronoUnit.DAYS.between(today, target)
    return when (diff) {
        0L -> "আজ"
        1L -> "কাল"
        else -> "${toBanglaDigits(diff)} দিন পর"
    }
}
