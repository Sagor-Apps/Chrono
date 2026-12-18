package dev.sagor.chrono.ui.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.R
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.ui.components.GlassCard
import dev.sagor.chrono.ui.theme.ChronoIcons
import dev.sagor.chrono.ui.theme.SaxIcon
import dev.sagor.chrono.ui.theme.isDarkBackground
import dev.sagor.chrono.ui.theme.readableOnSurface

@Composable
fun rememberHighlightedText(
    text: String,
    query: String,
    highlightTextColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    highlightBackground: Color = MaterialTheme.colorScheme.primaryContainer
): AnnotatedString {
    val trimmed = query.trim()
    return remember(text, trimmed, highlightTextColor, highlightBackground) {
        if (trimmed.isEmpty()) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                val lowerText = text.lowercase()
                val lowerQuery = trimmed.lowercase()
                var startIndex = 0
                while (startIndex < lowerText.length) {
                    val idx = lowerText.indexOf(lowerQuery, startIndex)
                    if (idx < 0) break
                    addStyle(
                        style = SpanStyle(
                            color = highlightTextColor,
                            background = highlightBackground,
                            fontWeight = FontWeight.Bold
                        ),
                        start = idx,
                        end = idx + lowerQuery.length
                    )
                    startIndex = idx + lowerQuery.length
                }
            }
        }
    }
}

@Composable
fun EventAgendaCard(
    occurrence: EventOccurrence,
    is24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String = ""
) {
    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
    val accent = Color(occurrence.categoryColorArgb)
    val readableAccent = accent.readableOnSurface(isDark)
    val highlightedTitle = rememberHighlightedText(
        text = occurrence.title,
        query = highlightQuery
    )
    val highlightedLocation = rememberHighlightedText(
        text = occurrence.location,
        query = highlightQuery
    )
    val trimmedQuery = highlightQuery.trim()
    val matchedDescription = remember(occurrence.description, trimmedQuery) {
        if (trimmedQuery.isNotEmpty() &&
            occurrence.description.isNotBlank() &&
            occurrence.description.contains(trimmedQuery, ignoreCase = true)
        ) {
            occurrence.description
        } else {
            ""
        }
    }
    val highlightedDescription = rememberHighlightedText(
        text = matchedDescription,
        query = trimmedQuery
    )

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("event_card_${occurrence.eventId}"),
        shape = RoundedCornerShape(18.dp),
        tintColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        alpha = 0.94f,
        elevation = 2.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = highlightedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (occurrence.isRecurring) {
                        SaxIcon(
                            resId = ChronoIcons.Repeat,
                            contentDescription = "Recurring event",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val timeLabel = if (occurrence.isAllDay) {
                        "All day"
                    } else {
                        "${CalendarMath.formatTime(occurrence.startDateTime.toLocalTime(), is24Hour)} – " +
                            CalendarMath.formatTime(occurrence.endDateTime.toLocalTime(), is24Hour)
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (occurrence.location.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            SaxIcon(
                                resId = ChronoIcons.Location,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = highlightedLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (matchedDescription.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = highlightedDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = if (isDark) 0.24f else 0.14f)
            ) {
                Text(
                    text = occurrence.categoryName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = readableAccent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun TaskAgendaCard(
    task: CalendarTask,
    is24Hour: Boolean,
    onToggleComplete: (Boolean) -> Unit,
    onClick: () -> Unit,
    onRescheduleTomorrow: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    highlightQuery: String = ""
) {
    val isDark = MaterialTheme.colorScheme.background.isDarkBackground()
    val accent = Color(task.categoryColorArgb)
    val readableAccent = accent.readableOnSurface(isDark)
    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> MaterialTheme.colorScheme.error
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondary
        TaskPriority.LOW -> MaterialTheme.colorScheme.tertiary
    }
    val checkScale by animateFloatAsState(
        targetValue = if (task.isCompleted) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "task_check_scale"
    )
    val cardAlpha by animateColorAsState(
        targetValue = if (task.isCompleted) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        label = "task_card_bg"
    )
    val highlightedTitle = rememberHighlightedText(
        text = task.title,
        query = highlightQuery
    )
    val trimmedQuery = highlightQuery.trim()
    val matchedNotes = remember(task.notes, trimmedQuery) {
        if (trimmedQuery.isNotEmpty() &&
            task.notes.isNotBlank() &&
            task.notes.contains(trimmedQuery, ignoreCase = true)
        ) {
            task.notes
        } else {
            ""
        }
    }
    val highlightedNotes = rememberHighlightedText(
        text = matchedNotes,
        query = trimmedQuery
    )

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        shape = RoundedCornerShape(18.dp),
        tintColor = cardAlpha,
        alpha = if (task.isCompleted) 0.72f else 0.94f,
        elevation = if (task.isCompleted) 1.dp else 2.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onToggleComplete(!task.isCompleted) },
                modifier = Modifier
                    .size(48.dp)
                    .scale(checkScale)
                    .testTag("task_checkbox_${task.id}")
            ) {
                if (task.isCompleted) {
                    SaxIcon(
                        resId = ChronoIcons.TickCircle,
                        contentDescription = "Mark task incomplete",
                        tint = readableAccent,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), CircleShape)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = task.dueTime?.let {
                            "Task • ${CalendarMath.formatTime(it, is24Hour)}"
                        } ?: "Task",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = priorityColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = task.priority.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = priorityColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                if (matchedNotes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = highlightedNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!task.isCompleted && onRescheduleTomorrow != null) {
                Surface(
                    onClick = onRescheduleTomorrow,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = "+1d",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyScheduleView(
    title: String = "Clear schedule ahead",
    subtitle: String = "Tap + or long-press any day to plan an event or task.",
    onCreateEvent: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_schedule),
            contentDescription = "Empty schedule illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(148.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onCreateEvent != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onCreateEvent,
                modifier = Modifier.testTag("empty_state_add_event_button")
            ) {
                SaxIcon(
                    resId = ChronoIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Event")
            }
        }
    }
}
