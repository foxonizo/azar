package ir.timeir.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.calendar.Weekday
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.components.rememberDayEvents
import ir.timeir.ui.theme.Vazirmatn
import java.time.LocalDate

/**
 * The "cute board" of a single day: a pastel hero with the three calendar
 * dates, then the day's official calendar events, anniversaries (سالگردها و
 * ماهگردها), work tasks (with the day's work log), personal tasks and journal
 * pages.
 */
@Composable
fun DayBoardScreen(
    date: LocalDate,
    onBack: () -> Unit,
    onOpenJournal: (LocalDate) -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val jalali = remember(date) { JalaliDate.fromGregorian(date) }
    val events = rememberDayEvents(jalali)
    val workTasks = PlannerQueries.workTasksOn(data, date)
    val personalTasks = PlannerQueries.personalTasksOn(data, date)
    val journalPages = PlannerQueries.journalPagesOn(data, date)
    val anniversaries = PlannerQueries.anniversariesOn(data, date)
    val estimateMinutes = PlannerQueries.estimateMinutesOn(data, date)

    var taskSheetOpen by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskItem?>(null) }
    var newTaskIsWork by remember { mutableStateOf(false) }
    var anniversarySheetOpen by remember { mutableStateOf(false) }
    var anniversaryToEdit by remember { mutableStateOf<Anniversary?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                text = stringResource(R.string.day_board_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") { DayHero(jalali = jalali, events = events) }

            item(key = "events-header") {
                SectionTitle(
                    title = stringResource(R.string.day_events_section),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (events.isEmpty()) {
                item(key = "events-empty") {
                    Text(
                        text = stringResource(R.string.no_events),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            } else {
                items(events, key = { "event-${it.rule.key}" }) { occurrence ->
                    EventRow(occurrence)
                }
            }

            item(key = "anniversaries-header") {
                SectionTitle(
                    title = stringResource(R.string.day_anniversaries_section),
                    count = anniversaries.size,
                    actionLabel = stringResource(R.string.day_add_anniversary),
                    actionIcon = Icons.Filled.Add,
                    onAction = {
                        anniversaryToEdit = null
                        anniversarySheetOpen = true
                    },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (anniversaries.isEmpty()) {
                item(key = "anniversaries-empty") {
                    Text(
                        text = stringResource(R.string.day_anniversaries_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            } else {
                items(anniversaries, key = { "anniversary-${it.id}" }) { anniversary ->
                    AnniversaryCard(
                        anniversary = anniversary,
                        date = date,
                        onClick = {
                            anniversaryToEdit = anniversary
                            anniversarySheetOpen = true
                        },
                    )
                }
            }

            item(key = "work-header") {
                SectionTitle(
                    title = stringResource(R.string.day_work_section),
                    count = workTasks.size,
                    actionLabel = stringResource(R.string.day_add_work_task),
                    actionIcon = Icons.Filled.Add,
                    onAction = {
                        newTaskIsWork = true
                        taskToEdit = null
                        taskSheetOpen = true
                    },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            item(key = "work-summary") {
                // Recomposes only at minute boundaries while a work timer is running.
                val startedAt = workTasks.mapNotNull { it.workStartedAt }.minOrNull()
                val now = rememberRunningNow(startedAt != null, startedAt)
                WorkSummary(
                    workedMinutes = PlannerQueries.workedMinutesOn(data, date, now),
                    estimateMinutes = estimateMinutes,
                    hasWork = workTasks.isNotEmpty(),
                )
            }
            if (workTasks.isEmpty()) {
                item(key = "work-empty") {
                    EmptyHint(
                        icon = Icons.Filled.Work,
                        title = stringResource(R.string.day_work_empty),
                        hint = stringResource(R.string.day_work_empty_hint),
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        iconBackground = MaterialTheme.colorScheme.tertiaryContainer,
                        actionLabel = stringResource(R.string.day_add_work_task),
                        onAction = {
                            newTaskIsWork = true
                            taskToEdit = null
                            taskSheetOpen = true
                        },
                    )
                }
            } else {
                items(workTasks, key = { "work-${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        onToggle = { viewModel.setTaskDone(task.id, !task.done) },
                        onClick = {
                            newTaskIsWork = true
                            taskToEdit = task
                            taskSheetOpen = true
                        },
                        onToggleTimer = { viewModel.toggleWorkTimer(task.id) },
                    )
                }
            }

            item(key = "tasks-header") {
                SectionTitle(
                    title = stringResource(R.string.day_tasks_section),
                    count = personalTasks.size,
                    actionLabel = stringResource(R.string.day_add_task),
                    actionIcon = Icons.Filled.Add,
                    onAction = {
                        newTaskIsWork = false
                        taskToEdit = null
                        taskSheetOpen = true
                    },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (personalTasks.isEmpty()) {
                item(key = "tasks-empty") {
                    EmptyHint(
                        icon = Icons.Filled.Check,
                        title = stringResource(R.string.day_tasks_empty),
                        hint = stringResource(R.string.day_tasks_empty_hint),
                        iconTint = MaterialTheme.colorScheme.primary,
                        iconBackground = MaterialTheme.colorScheme.primaryContainer,
                        actionLabel = stringResource(R.string.day_add_task),
                        onAction = {
                            newTaskIsWork = false
                            taskToEdit = null
                            taskSheetOpen = true
                        },
                    )
                }
            } else {
                items(personalTasks, key = { "task-${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        onToggle = { viewModel.setTaskDone(task.id, !task.done) },
                        onClick = {
                            newTaskIsWork = false
                            taskToEdit = task
                            taskSheetOpen = true
                        },
                    )
                }
            }

            item(key = "journal-header") {
                SectionTitle(
                    title = stringResource(R.string.day_journal_section),
                    count = journalPages.size,
                    actionLabel = stringResource(R.string.day_add_journal_page),
                    actionIcon = Icons.Filled.Add,
                    onAction = { onOpenJournal(date) },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (journalPages.isEmpty()) {
                item(key = "journal-empty") {
                    EmptyHint(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = stringResource(R.string.day_journal_empty),
                        hint = stringResource(R.string.day_journal_empty_hint),
                        iconTint = MaterialTheme.colorScheme.secondary,
                        iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                        actionLabel = stringResource(R.string.day_add_journal_page),
                        onAction = { onOpenJournal(date) },
                    )
                }
            } else {
                item(key = "journal-row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(journalPages, key = { "page-${it.id}" }) { page ->
                            JournalPageCard(page = page, onClick = { onOpenJournal(date) })
                        }
                    }
                }
            }
        }
    }

    if (taskSheetOpen) {
        TaskEditorSheet(
            initial = taskToEdit,
            date = date,
            defaultWork = newTaskIsWork,
            viewModel = viewModel,
            onDismiss = { taskSheetOpen = false },
        )
    }
    if (anniversarySheetOpen) {
        AnniversaryEditorSheet(
            initial = anniversaryToEdit,
            date = date,
            viewModel = viewModel,
            onDismiss = { anniversarySheetOpen = false },
        )
    }
}

/** The day's work log: worked vs estimated minutes and a zero-work hint. */
@Composable
private fun WorkSummary(workedMinutes: Int, estimateMinutes: Int, hasWork: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftIconBadge(
                icon = Icons.Filled.Work,
                tint = scheme.tertiary,
                background = scheme.tertiaryContainer,
                size = 38.dp,
                iconSize = 19.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (workedMinutes > 0) {
                        stringResource(R.string.day_work_logged_summary, minutesLabel(workedMinutes))
                    } else {
                        stringResource(R.string.day_work_logged_none)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (workedMinutes > 0) scheme.onSurface else scheme.onSurfaceVariant,
                )
                if (hasWork && estimateMinutes > 0) {
                    Text(
                        text = stringResource(R.string.day_work_estimate_summary, minutesLabel(estimateMinutes)),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
