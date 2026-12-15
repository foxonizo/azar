package ir.timeir.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskItem
import java.time.LocalDate

private enum class PlannerTab { WORK, PERSONAL, JOURNAL, ANNIVERSARIES }

/**
 * The planner tab: work tasks, personal tasks, journal pages and anniversaries
 * in one place. Work and personal tasks are deliberately separate tabs; the FAB
 * adds an item to the current tab.
 */
@Composable
fun PlannerScreen(
    onOpenDay: (LocalDate) -> Unit,
    onOpenJournal: (LocalDate) -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(PlannerTab.WORK) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }

    var taskSheetOpen by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskItem?>(null) }
    var newTaskIsWork by remember { mutableStateOf(true) }
    var anniversarySheetOpen by remember { mutableStateOf(false) }
    var anniversaryToEdit by remember { mutableStateOf<Anniversary?>(null) }

    val addTask = { work: Boolean ->
        newTaskIsWork = work
        taskToEdit = null
        taskSheetOpen = true
    }
    val addAnniversary = {
        anniversaryToEdit = null
        anniversarySheetOpen = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.planner_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(today)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlannerTab.entries.forEach { entry ->
                    FilterChip(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        label = {
                            Text(
                                text = stringResource(entry.labelRes),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            when (tab) {
                PlannerTab.WORK -> TasksTab(
                    data = data,
                    today = today,
                    work = true,
                    onAdd = { addTask(true) },
                    onOpenDay = onOpenDay,
                    onToggle = { viewModel.setTaskDone(it.id, !it.done) },
                    onEdit = {
                        taskToEdit = it
                        newTaskIsWork = true
                        taskSheetOpen = true
                    },
                    onToggleTimer = { viewModel.toggleWorkTimer(it.id) },
                )

                PlannerTab.PERSONAL -> TasksTab(
                    data = data,
                    today = today,
                    work = false,
                    onAdd = { addTask(false) },
                    onOpenDay = onOpenDay,
                    onToggle = { viewModel.setTaskDone(it.id, !it.done) },
                    onEdit = {
                        taskToEdit = it
                        newTaskIsWork = false
                        taskSheetOpen = true
                    },
                    onToggleTimer = null,
                )

                PlannerTab.JOURNAL -> JournalTab(
                    data = data,
                    onOpenJournal = onOpenJournal,
                    onOpenDay = onOpenDay,
                )

                PlannerTab.ANNIVERSARIES -> AnniversariesTab(
                    data = data,
                    today = today,
                    onAdd = addAnniversary,
                    onEdit = {
                        anniversaryToEdit = it
                        anniversarySheetOpen = true
                    },
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                when (tab) {
                    PlannerTab.WORK -> addTask(true)
                    PlannerTab.PERSONAL -> addTask(false)
                    PlannerTab.JOURNAL -> onOpenJournal(today)
                    PlannerTab.ANNIVERSARIES -> addAnniversary()
                }
            },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(stringResource(tab.addLabelRes)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    if (taskSheetOpen) {
        TaskEditorSheet(
            initial = taskToEdit,
            date = today,
            defaultWork = newTaskIsWork,
            viewModel = viewModel,
            onDismiss = { taskSheetOpen = false },
        )
    }
    if (anniversarySheetOpen) {
        AnniversaryEditorSheet(
            initial = anniversaryToEdit,
            date = today,
            viewModel = viewModel,
            onDismiss = { anniversarySheetOpen = false },
        )
    }
}

private val PlannerTab.labelRes: Int
    get() = when (this) {
        PlannerTab.WORK -> R.string.planner_tab_work
        PlannerTab.PERSONAL -> R.string.planner_tab_personal
        PlannerTab.JOURNAL -> R.string.planner_tab_journal
        PlannerTab.ANNIVERSARIES -> R.string.planner_tab_anniversaries
    }

private val PlannerTab.addLabelRes: Int
    get() = when (this) {
        PlannerTab.WORK -> R.string.planner_new_work_task
        PlannerTab.PERSONAL -> R.string.planner_new_task
        PlannerTab.JOURNAL -> R.string.planner_new_journal_page
        PlannerTab.ANNIVERSARIES -> R.string.planner_new_anniversary
    }

@Composable
private fun TasksTab(
    data: PlannerData,
    today: LocalDate,
    work: Boolean,
    onAdd: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onEdit: (TaskItem) -> Unit,
    onToggleTimer: ((TaskItem) -> Unit)?,
) {
    val days = PlannerQueries.tasksByDay(data, work)
    if (days.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (work) {
                EmptyHint(
                    icon = Icons.Filled.Work,
                    title = stringResource(R.string.planner_work_empty_title),
                    hint = stringResource(R.string.planner_work_empty_hint),
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconBackground = MaterialTheme.colorScheme.tertiaryContainer,
                    actionLabel = stringResource(R.string.planner_new_work_task),
                    onAction = onAdd,
                )
            } else {
                EmptyHint(
                    icon = Icons.Filled.Checklist,
                    title = stringResource(R.string.planner_tasks_empty_title),
                    hint = stringResource(R.string.planner_tasks_empty_hint),
                    actionLabel = stringResource(R.string.planner_new_task),
                    onAction = onAdd,
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        days.forEach { (date, tasks) ->
            item(key = "header-$date") {
                DayHeaderRow(
                    date = date,
                    today = today,
                    detail = doneDetail(tasks),
                    onClick = { onOpenDay(date) },
                )
            }
            if (work) {
                item(key = "work-summary-$date") {
                    WorkDaySummary(data = data, date = date, tasks = tasks)
                }
            }
            items(tasks, key = { "${if (work) "work" else "task"}-${it.id}" }) { task ->
                TaskCard(
                    task = task,
                    onToggle = { onToggle(task) },
                    onClick = { onEdit(task) },
                    onToggleTimer = onToggleTimer?.let { toggle -> { toggle(task) } },
                )
            }
        }
    }
}

@Composable
private fun doneDetail(tasks: List<TaskItem>): String? {
    if (tasks.isEmpty()) return null
    return stringResource(
        R.string.planner_tasks_done_count,
        PersianDigits.toPersian(tasks.count { it.done }),
        PersianDigits.toPersian(tasks.size),
    )
}

@Composable
private fun WorkDaySummary(data: PlannerData, date: LocalDate, tasks: List<TaskItem>) {
    // Recomposes only at minute boundaries while a timer of this day is running.
    val startedAt = tasks.mapNotNull { it.workStartedAt }.minOrNull()
    val now = rememberRunningNow(startedAt != null, startedAt)
    val worked = PlannerQueries.workedMinutesOn(data, date, now)
    val estimate = tasks.sumOf { it.estimateMinutes }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftIconBadge(
                icon = Icons.Filled.Work,
                tint = MaterialTheme.colorScheme.tertiary,
                background = MaterialTheme.colorScheme.tertiaryContainer,
                size = 32.dp,
                iconSize = 16.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (worked > 0) {
                    stringResource(R.string.planner_work_summary, minutesLabel(worked), minutesLabel(estimate))
                } else {
                    stringResource(R.string.planner_work_summary_none)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun JournalTab(
    data: PlannerData,
    onOpenJournal: (LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val days = PlannerQueries.journalByDay(data)
    if (days.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyHint(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = stringResource(R.string.planner_journal_empty_title),
                hint = stringResource(R.string.planner_journal_empty_hint),
                iconTint = MaterialTheme.colorScheme.secondary,
                iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                actionLabel = stringResource(R.string.planner_new_journal_page),
                onAction = { onOpenJournal(LocalDate.now()) },
            )
        }
        return
    }
    val today = LocalDate.now()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        days.forEach { (date, pages) ->
            item(key = "header-$date") {
                DayHeaderRow(
                    date = date,
                    today = today,
                    detail = stringResource(R.string.day_journal_pages_count, PersianDigits.toPersian(pages.size)),
                    onClick = { onOpenDay(date) },
                )
            }
            item(key = "row-$date") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(pages, key = { "page-${it.id}" }) { page: JournalPage ->
                        JournalPageCard(page = page, onClick = { onOpenJournal(date) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AnniversariesTab(
    data: PlannerData,
    today: LocalDate,
    onAdd: () -> Unit,
    onEdit: (Anniversary) -> Unit,
) {
    if (data.anniversaries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyHint(
                icon = Icons.Filled.Cake,
                title = stringResource(R.string.planner_anniversaries_empty_title),
                hint = stringResource(R.string.planner_anniversaries_empty_hint),
                iconTint = MaterialTheme.colorScheme.tertiary,
                iconBackground = MaterialTheme.colorScheme.tertiaryContainer,
                actionLabel = stringResource(R.string.planner_new_anniversary),
                onAction = onAdd,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val entries = PlannerQueries.anniversariesByNext(data, today)
        items(entries, key = { "anniversary-${it.first.id}" }) { (anniversary, next) ->
            AnniversaryRow(anniversary = anniversary, next = next, today = today, onClick = { onEdit(anniversary) })
        }
    }
}

@Composable
private fun DayHeaderRow(date: LocalDate, today: LocalDate, detail: String?, onClick: () -> Unit) {
    val jalali = remember(date) { JalaliDate.fromGregorian(date) }
    val relative = when (PlannerQueries.daysUntil(today, date)) {
        0L -> stringResource(R.string.today)
        1L -> stringResource(R.string.tomorrow)
        else -> null
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (relative != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = (if (relative != null) "$relative · " else "") + DateFormatters.jalaliWithWeekday(jalali),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (relative != null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (detail != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnniversaryRow(anniversary: Anniversary, next: LocalDate, today: LocalDate, onClick: () -> Unit) {
    val nextJalali = remember(next) { JalaliDate.fromGregorian(next) }
    val days = PlannerQueries.daysUntil(today, next)
    val monthly = anniversary.recurrence == ir.timeir.domain.planner.AnniversaryRecurrence.MONTHLY
    val count = if (monthly) {
        ir.timeir.domain.planner.AnniversaryDates.monthsSince(anniversary, next)
    } else {
        ir.timeir.domain.planner.AnniversaryDates.yearsSince(anniversary, next)
    }
    val kind = stringResource(
        if (monthly) R.string.anniversary_kind_monthly else R.string.anniversary_kind_yearly,
    )
    val countLabel = when {
        count <= 0 -> ""
        monthly -> " · " + stringResource(R.string.day_anniversary_months, PersianDigits.toPersian(count))
        else -> " · " + stringResource(R.string.planner_years_count, PersianDigits.toPersian(count))
    }
    val countdown = when (days) {
        0L -> stringResource(R.string.planner_is_today)
        1L -> stringResource(R.string.tomorrow)
        else -> stringResource(R.string.planner_days_left, PersianDigits.toPersian(days))
    }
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$kind · " +
                        "${PersianDigits.toPersian(nextJalali.day)} ${ir.timeir.domain.format.CalendarNames.jalaliMonths[nextJalali.month - 1]} · " +
                        nextJalali.weekday.persianName + countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (days <= 1) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = countdown,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (days <= 1) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
