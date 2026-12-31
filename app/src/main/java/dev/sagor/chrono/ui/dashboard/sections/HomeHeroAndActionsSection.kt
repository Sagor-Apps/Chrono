package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.LocalDate
import java.time.Year
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HomeTripleDateHeroCard(
    today: LocalDate,
    hijriOffsetDays: Int,
    onOpenCalendar: () -> Unit,
    onOpenBangla: () -> Unit,
    onOpenHijri: () -> Unit,
    onOpenFullMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }
    val isBn = LocalizedFormat.isBangla(locale)

    val bangla = remember(today) { SecondaryCalendarConverter.toBangla(today) }
    val hijri = remember(today, hijriOffsetDays) { SecondaryCalendarConverter.toHijri(today, hijriOffsetDays) }
    val moon = remember(hijri) { SecondaryCalendarConverter.calculateMoonPhase(hijri.day) }
    val banglaSeason = remember(bangla) { SecondaryCalendarConverter.getBanglaSeason(bangla.monthNumber) }
    val banglaWeekday = remember(today) { SecondaryCalendarConverter.getBanglaWeekday(today.dayOfWeek) }

    val weekdayLabel = remember(today, locale) {
        LocalizedFormat.weekdayName(today.dayOfWeek, locale, short = false)
    }
    val fullDateLabel = remember(today, locale) {
        if (isBn) {
            "${LocalizedFormat.number(today.dayOfMonth, locale)} ${LocalizedFormat.monthName(today.month, locale)} ${LocalizedFormat.number(today.year, locale)}"
        } else {
            "${LocalizedFormat.monthName(today.month, locale)} ${today.dayOfMonth}, ${today.year}"
        }
    }

    val dayOfYear = today.dayOfYear
    val daysInYear = if (Year.isLeap(today.year.toLong())) 366 else 365
    val yearProgress by animateFloatAsState(
        targetValue = dayOfYear.toFloat() / daysInYear.toFloat(),
        animationSpec = tween(550),
        label = "year_progress"
    )
    val weekNumber = remember(today, locale) {
        today.get(WeekFields.of(locale).weekOfWeekBasedYear())
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    GlassCard(
        shape = RoundedCornerShape(28.dp),
        tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        alpha = 0.94f,
        onClick = onOpenCalendar,
        modifier = modifier
            .fillMaxWidth()
            .testTag("triple_calendar_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.chip_english),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = weekdayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fullDateLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = LocalizedFormat.digits(stringResource(R.string.week_number_fmt, weekNumber), locale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(
                            R.string.label_day_progress_fmt,
                            LocalizedFormat.number(dayOfYear, locale),
                            LocalizedFormat.number(daysInYear, locale)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${LocalizedFormat.number((yearProgress * 100).toInt(), locale)}% (${LocalizedFormat.number(today.year, locale)})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primary
                    )
                }
                LinearProgressIndicator(
                    progress = { yearProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = primary,
                    trackColor = primary.copy(alpha = 0.20f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenBangla,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_bangla_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.Sun,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.chip_bangla),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "${LocalizedFormat.number(bangla.day, locale)} ${if (isBn) bangla.scriptMonthName else bangla.monthName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.home_bangla_era_fmt,
                                LocalizedFormat.number(bangla.year, locale)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBn) {
                                "$banglaWeekday • ${banglaSeason.substringBefore(" (")}"
                            } else {
                                banglaSeason.substringAfter("(", "").removeSuffix(")").ifBlank { banglaSeason }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onOpenHijri,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    border = BorderStroke(1.dp, tertiary.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_hijri_tile")
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.Moon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.chip_hijri),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text(
                            text = "${LocalizedFormat.number(hijri.day, locale)} ${if (isBn) hijri.scriptMonthName else hijri.monthName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.home_hijri_era_fmt,
                                LocalizedFormat.number(hijri.year, locale)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${moon.name} (${LocalizedFormat.number(moon.illuminationPercent, locale)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (moon.isWhiteDay) {
                        stringResource(
                            R.string.home_white_day_fmt,
                            LocalizedFormat.number(moon.illuminationPercent, locale)
                        )
                    } else {
                        stringResource(
                            R.string.home_moon_phase_fmt,
                            moon.name,
                            LocalizedFormat.number(moon.illuminationPercent, locale)
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onOpenFullMonth,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("hero_full_month_chip")
                ) {
                    Text(
                        text = stringResource(R.string.home_full_month_btn),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HomeQuickActionsRow(
    onNewEvent: () -> Unit,
    onNewTask: () -> Unit,
    onOpenFullMonth: () -> Unit,
    onOpenFreeTime: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionTile(
            label = stringResource(R.string.action_new_event),
            iconRes = ChronoIcons.CalendarAdd,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .testTag("dash_new_event_btn"),
            onClick = onNewEvent
        )
        QuickActionTile(
            label = stringResource(R.string.action_new_task),
            iconRes = ChronoIcons.TaskSquare,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .weight(1f)
                .testTag("dash_new_task_btn"),
            onClick = onNewTask
        )
        QuickActionTile(
            label = stringResource(R.string.action_full_month),
            iconRes = ChronoIcons.Grid,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier
                .weight(1f)
                .testTag("dash_full_month_btn"),
            onClick = onOpenFullMonth
        )
        QuickActionTile(
            label = stringResource(R.string.action_free_time),
            iconRes = ChronoIcons.MagicStar,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .testTag("dash_free_time_btn"),
            onClick = onOpenFreeTime
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    iconRes: Int,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
        alpha = 0.90f,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                SaxIcon(
                    resId = iconRes,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
