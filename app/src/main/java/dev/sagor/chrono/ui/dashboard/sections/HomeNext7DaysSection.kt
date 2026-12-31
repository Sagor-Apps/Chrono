package dev.sagor.chrono.ui.dashboard.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.ui.dashboard.DayStripSummary
import java.time.LocalDate
import java.util.Locale

@Composable
fun HomeNext7DaysSection(
    days: List<DayStripSummary>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    if (days.isEmpty()) return

    val config = LocalConfiguration.current
    val locale = remember(config) { config.locales[0] ?: Locale.getDefault() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_next_7_days_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.home_next_7_days),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { day ->
                val bgColor = when {
                    day.isToday -> MaterialTheme.colorScheme.primary
                    day.isOffDayHoliday -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val fgColor = when {
                    day.isToday -> MaterialTheme.colorScheme.onPrimary
                    day.isOffDayHoliday -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val borderStroke = when {
                    day.isToday -> null
                    day.isOffDayHoliday -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                    else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }

                Surface(
                    onClick = { onDayClick(day.date) },
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    contentColor = fgColor,
                    border = borderStroke,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 68.dp)
                        .testTag("next7_day_${day.date.toEpochDay()}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = LocalizedFormat.weekdayName(day.date.dayOfWeek, locale, short = true),
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor.copy(alpha = if (day.isToday) 0.9f else 0.72f),
                            maxLines = 1
                        )
                        Text(
                            text = LocalizedFormat.number(day.date.dayOfMonth, locale),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = fgColor
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (day.isOffDayHoliday) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (day.isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error)
                                )
                            }
                            day.dotColorsArgb.take(if (day.isOffDayHoliday) 2 else 3).forEach { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (day.isToday) MaterialTheme.colorScheme.onPrimary else Color(argb))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
