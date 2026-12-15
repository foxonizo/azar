package ir.timeir.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.ui.components.rememberDayEvents
import ir.timeir.ui.planner.DayHero
import ir.timeir.ui.planner.EventRow
import ir.timeir.ui.planner.PlannerViewModel
import ir.timeir.ui.planner.SoftIconBadge
import ir.timeir.ui.planner.minutesLabel
import ir.timeir.ui.planner.rememberRunningNow
import java.time.LocalDate

/**
 * Compact day overview opened from the date notification: the three calendar
 * dates, counts of tasks/work time/journal pages/anniversaries and, at the
 * bottom, the day's official events. Tapping the summary opens the full day
 * board.
 */
@Composable
fun SummaryScreen(
    date: LocalDate,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val jalali = remember(date) { JalaliDate.fromGregorian(date) }
    val events = rememberDayEvents(jalali)

    val tasks = PlannerQueries.tasksOn(data, date)
    val openTasks = tasks.count { !it.done }
    val workTasks = PlannerQueries.workTasksOn(data, date)
    val startedAt = workTasks.mapNotNull { it.workStartedAt }.minOrNull()
    val now = rememberRunningNow(startedAt != null, startedAt)
    val worked = PlannerQueries.workedMinutesOn(data, date, now)
    val estimate = PlannerQueries.estimateMinutesOn(data, date)
    val pages = PlannerQueries.journalPagesOn(data, date)
    val anniversaries = PlannerQueries.anniversariesOn(data, date)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                text = stringResource(R.string.summary_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DayHero(jalali = jalali, events = events)

            Surface(
                onClick = { onOpenDay(date) },
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    CountRow(
                        icon = Icons.Filled.Checklist,
                        tint = MaterialTheme.colorScheme.primary,
                        background = MaterialTheme.colorScheme.primaryContainer,
                        label = stringResource(R.string.summary_tasks),
                        value = if (tasks.isEmpty()) {
                            stringResource(R.string.summary_tasks_none)
                        } else {
                            stringResource(
                                R.string.summary_tasks_value,
                                PersianDigits.toPersian(openTasks),
                                PersianDigits.toPersian(tasks.size),
                            )
                        },
                    )
                    CountRow(
                        icon = Icons.Filled.Work,
                        tint = MaterialTheme.colorScheme.tertiary,
                        background = MaterialTheme.colorScheme.tertiaryContainer,
                        label = stringResource(R.string.summary_work),
                        value = when {
                            workTasks.isEmpty() -> stringResource(R.string.summary_work_none)
                            else -> stringResource(
                                R.string.summary_work_value,
                                minutesLabel(worked),
                                minutesLabel(estimate),
                            )
                        },
                    )
                    CountRow(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        tint = MaterialTheme.colorScheme.secondary,
                        background = MaterialTheme.colorScheme.secondaryContainer,
                        label = stringResource(R.string.summary_journal),
                        value = if (pages.isEmpty()) {
                            stringResource(R.string.summary_journal_none)
                        } else {
                            stringResource(R.string.summary_journal_value, PersianDigits.toPersian(pages.size))
                        },
                    )
                    CountRow(
                        icon = Icons.Filled.Cake,
                        tint = MaterialTheme.colorScheme.tertiary,
                        background = MaterialTheme.colorScheme.tertiaryContainer,
                        label = stringResource(R.string.summary_anniversaries),
                        value = if (anniversaries.isEmpty()) {
                            stringResource(R.string.summary_anniversaries_none)
                        } else {
                            stringResource(
                                R.string.summary_anniversaries_value,
                                PersianDigits.toPersian(anniversaries.size),
                            )
                        },
                    )
                }
            }

            Button(
                onClick = { onOpenDay(date) },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.summary_open_day), fontWeight = FontWeight.Bold)
            }

            Text(
                text = stringResource(R.string.summary_events),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.summary_events_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                events.forEach { occurrence -> EventRow(occurrence) }
            }
        }
    }
}

@Composable
private fun CountRow(
    icon: ImageVector,
    tint: Color,
    background: Color,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = false) {}
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SoftIconBadge(icon = icon, tint = tint, background = background, size = 38.dp, iconSize = 19.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
