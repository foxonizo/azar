package ir.timeir.ui.planner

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.components.PhotoImage
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Wall-clock milliseconds for a running work timer. When [startedAt] (the
 * session start in epoch millis) is known, the state changes only at the whole
 * minute boundaries of the session, because that is when the displayed worked
 * minutes actually change. Without it, it ticks once a minute. This replaces
 * per-second recomposition with roughly one recomposition per minute and does
 * no background work at all when no timer is running. Place it in a small
 * composable scope so only that scope recomposes on a tick.
 */
@Composable
fun rememberRunningNow(running: Boolean, startedAt: Long? = null): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running, startedAt) {
        now = System.currentTimeMillis()
        if (!running) return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            val start = startedAt
            val nextTick = if (start != null) {
                val elapsed = (current - start).coerceAtLeast(0L)
                start + (elapsed / 60_000L + 1L) * 60_000L
            } else {
                current + 60_000L
            }
            // Wake slightly after the boundary so the new minute has begun.
            delay((nextTick - current).coerceAtLeast(100L) + 25L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** Formats a minute count as "۴۵ دقیقه" or "۲ ساعت و ۵ دقیقه". */
@Composable
fun minutesLabel(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hours = safe / 60
    val rest = safe % 60
    return if (hours > 0) {
        stringResource(R.string.hours_minutes, PersianDigits.toPersian(hours), PersianDigits.toPersian(rest))
    } else {
        stringResource(R.string.minutes_short, PersianDigits.toPersian(rest))
    }
}

/** Pastel task card with a round checkbox, time pill, reminder bell and work timer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCard(
    task: TaskItem,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onToggleTimer: (() -> Unit)? = null,
) {
    val accent = TaskPalette.accent(task.color)
    val soft = TaskPalette.soft(task.color)
    val onSoft = TaskPalette.onSoft(task.color)
    val pillContainer = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    val now = rememberRunningNow(task.isWorkRunning, task.workStartedAt)
    val workedMinutes = task.workedMinutes(now)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = soft,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (task.done) accent else Color.Transparent)
                    .border(2.dp, accent, CircleShape)
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (task.done) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.day_task_done_toggle),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else onSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSoft.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (task.time != null || task.photoIds.isNotEmpty() || task.work) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        task.time?.let { time ->
                            InfoPill(
                                icon = Icons.Filled.AccessTime,
                                text = DateFormatters.time(time.hour, time.minute),
                                tint = accent,
                                background = pillContainer,
                            )
                        }
                        if (task.reminder && task.time != null) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = stringResource(R.string.label_notification),
                                tint = accent,
                                modifier = Modifier.size(17.dp).align(Alignment.CenterVertically),
                            )
                        }
                        if (task.alarm && task.time != null) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = stringResource(R.string.label_alarm),
                                tint = accent,
                                modifier = Modifier.size(17.dp).align(Alignment.CenterVertically),
                            )
                        }
                        if (task.work) {
                            // Actual logged time uses the task's accent color;
                            // the estimate is a separate slate-colored pill so the
                            // two numbers can never be confused on the card.
                            InfoPill(
                                icon = Icons.Filled.Timer,
                                text = stringResource(R.string.task_work_logged_pill, minutesLabel(workedMinutes)),
                                tint = accent,
                                background = pillContainer,
                            )
                            if (task.estimateMinutes > 0) {
                                InfoPill(
                                    icon = Icons.Filled.HourglassBottom,
                                    text = stringResource(
                                        R.string.task_work_estimate_pill,
                                        minutesLabel(task.estimateMinutes),
                                    ),
                                    tint = TaskPalette.estimateTint(),
                                    background = TaskPalette.estimateContainer(),
                                )
                            }
                        }
                        task.photoIds.firstOrNull()?.let { photoId ->
                            PhotoImage(
                                photoId = photoId,
                                modifier = Modifier.size(34.dp),
                                corner = 10.dp,
                                contentDescription = stringResource(R.string.task_photo_of_task),
                            )
                            if (task.photoIds.size > 1) {
                                Text(
                                    text = stringResource(
                                        R.string.day_more_photos,
                                        PersianDigits.toPersian(task.photoIds.size - 1),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onSoft.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
            }
            if (task.work && onToggleTimer != null) {
                IconButton(onClick = onToggleTimer) {
                    Icon(
                        imageVector = if (task.isWorkRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (task.isWorkRunning) R.string.task_work_stop else R.string.task_work_start,
                        ),
                        tint = accent,
                    )
                }
            }
        }
    }
}

/** Preview card of one journal page, used in the day board strip and the planner list. */
@Composable
fun JournalPageCard(page: JournalPage, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier.width(190.dp),
    ) {
        Column {
            page.previewMediaId?.let { mediaId ->
                PhotoImage(
                    photoId = mediaId,
                    modifier = Modifier.fillMaxWidth().height(124.dp),
                    corner = 24.dp,
                    contentDescription = stringResource(R.string.journal_photo_of_page),
                )
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (page.title.isNotBlank()) {
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (page.textPreview.isNotBlank()) {
                    Text(
                        text = page.textPreview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (page.previewMediaId == null) {
                    Text(
                        text = stringResource(R.string.journal_page_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/** Card for an anniversary (سالگرد) or monthly anniversary (ماهگرد) that falls on the shown day. */
@Composable
fun AnniversaryCard(anniversary: Anniversary, date: LocalDate, onClick: () -> Unit) {
    val monthly = anniversary.recurrence == AnniversaryRecurrence.MONTHLY
    val count = if (monthly) {
        AnniversaryDates.monthsSince(anniversary, date)
    } else {
        AnniversaryDates.yearsSince(anniversary, date)
    }
    val elapsed = when {
        count > 0 && monthly -> stringResource(R.string.day_anniversary_months, PersianDigits.toPersian(count))
        count > 0 -> stringResource(R.string.day_anniversary_years, PersianDigits.toPersian(count))
        monthly -> stringResource(R.string.day_anniversary_first_month)
        else -> stringResource(R.string.day_anniversary_first)
    }
    val kind = stringResource(
        if (monthly) R.string.anniversary_kind_monthly else R.string.anniversary_kind_yearly,
    )
    val recurring = stringResource(
        if (monthly) R.string.day_anniversary_recurring_monthly else R.string.day_anniversary_recurring,
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftIconBadge(
                icon = Icons.Filled.Cake,
                tint = MaterialTheme.colorScheme.tertiary,
                background = MaterialTheme.colorScheme.tertiaryContainer,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anniversary.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$kind · $elapsed · $recurring",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (anniversary.reminder || anniversary.alarm) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (anniversary.reminder) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = stringResource(R.string.label_notification),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (anniversary.alarm) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = stringResource(R.string.label_alarm),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Official calendar event row (title, holiday badge, unverified lunar note). */
@Composable
fun EventRow(occurrence: EventOccurrence) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = occurrence.rule.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (occurrence.rule.isHoliday) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.holiday_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (!occurrence.verified) {
            Text(
                text = stringResource(R.string.event_unverified),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
    }
}
