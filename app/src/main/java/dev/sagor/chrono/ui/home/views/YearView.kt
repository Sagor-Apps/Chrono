package dev.sagor.chrono.ui.home.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.WeekStartDay
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.CalendarDayNumberStyle
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun YearView(
    year: Int,
    occurrences: List<EventOccurrence>,
    weekStartDay: WeekStartDay,
    onChangeYear: (Int) -> Unit,
    onMonthClick: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val months = remember(year) { Month.entries.map { YearMonth.of(year, it) } }
    val eventDates = remember(occurrences) { occurrences.map { it.occurrenceDate }.toSet() }
    val weekdays = remember(weekStartDay) { CalendarMath.orderedDaysOfWeek(weekStartDay) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onChangeYear(year - 1) }) {
                SaxIcon(ChronoIcons.ArrowLeft, contentDescription = "Previous year")
            }
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = { onChangeYear(year + 1) }) {
                SaxIcon(ChronoIcons.ArrowRight, contentDescription = "Next year")
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 116.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("year_grid")
        ) {
            items(months, key = { it.monthValue }) { ym ->
                MiniMonthCard(
                    yearMonth = ym,
                    today = today,
                    weekdays = weekdays,
                    weekStartDay = weekStartDay,
                    eventDates = eventDates,
                    onClick = { onMonthClick(ym) }
                )
            }
        }
    }
}

@Composable
private fun MiniMonthCard(
    yearMonth: YearMonth,
    today: LocalDate,
    weekdays: List<java.time.DayOfWeek>,
    weekStartDay: WeekStartDay,
    eventDates: Set<LocalDate>,
    onClick: () -> Unit
) {
    val cells = remember(yearMonth, weekStartDay) {
        CalendarMath.buildMonthGrid(yearMonth, weekStartDay)
    }
    val isCurrentMonth = YearMonth.from(today) == yearMonth

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("year_month_card_${yearMonth.monthValue}"),
        shape = RoundedCornerShape(20.dp),
        tintColor = if (isCurrentMonth) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        alpha = if (isCurrentMonth) 0.55f else 0.78f,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isCurrentMonth) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { dow ->
                    Text(
                        text = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = CalendarDayNumberStyle.copy(fontSize = 8.5.sp, lineHeight = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            for (week in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val date = cells[week * 7 + col]
                        val inMonth = date.month == yearMonth.month
                        val isToday = date == today
                        val hasEvent = inMonth && date in eventDates

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (inMonth) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday -> MaterialTheme.colorScheme.primary
                                                hasEvent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
                                                else -> Color.Transparent
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = CalendarDayNumberStyle.copy(
                                            fontSize = 9.sp,
                                            lineHeight = 9.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isToday) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
