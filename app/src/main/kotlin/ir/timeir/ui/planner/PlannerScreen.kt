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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.PhotoLibrary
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
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskItem
import java.time.LocalDate

private enum class PlannerTab { TASKS, MEMORIES, ANNIVERSARIES }

/**
 * The planner tab: every task, memory and anniversary in one place, grouped by
 * day or sorted by what is coming next. A floating button adds a new item to
 * the current tab.
 */
@Composable
fun PlannerScreen(
    onOpenDay: (LocalDate) -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(PlannerTab.TASKS) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }

    var taskSheetOpen by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskItem?>(null) }
    var memorySheetOpen by remember { mutableStateOf(false) }
    var memoryToEdit by remember { mutableStateOf<MemoryItem?>(null) }
    var anniversarySheetOpen by remember { mutableStateOf(false) }
    var anniversaryToEdit by remember { mutableStateOf<Anniversary?>(null) }

    val addTask = {
        taskToEdit = null
        taskSheetOpen = true
    }
    val addMemory = {
        memoryToEdit = null
        memorySheetOpen = true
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlannerTab.entries.forEach { entry ->
                    FilterChip(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        label = {
                            Text(
                                text = stringResource(entry.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            when (tab) {
                PlannerTab.TASKS -> TasksTab(
                    data = data,
                    today = today,
                    onAdd = addTask,
                    onOpenDay = onOpenDay,
                    onToggle = { viewModel.setTaskDone(it.id, !it.done) },
                    onEdit = {
                        taskToEdit = it
                        taskSheetOpen = true
                    },
                )

                PlannerTab.MEMORIES -> MemoriesTab(
                    data = data,
                    onAdd = addMemory,
                    onOpenDay = onOpenDay,
                    onEdit = {
                        memoryToEdit = it
                        memorySheetOpen = true
                    },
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
                    PlannerTab.TASKS -> addTask()
                    PlannerTab.MEMORIES -> addMemory()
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
            viewModel = viewModel,
            onDismiss = { taskSheetOpen = false },
        )
    }
    if (memorySheetOpen) {
        MemoryEditorSheet(
            initial = memoryToEdit,
            date = today,
            viewModel = viewModel,
            onDismiss = { memorySheetOpen = false },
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
        PlannerTab.TASKS -> R.string.planner_tab_tasks
        PlannerTab.MEMORIES -> R.string.planner_tab_memories
        PlannerTab.ANNIVERSARIES -> R.string.planner_tab_anniversaries
    }

private val PlannerTab.addLabelRes: Int
    get() = when (this) {
        PlannerTab.TASKS -> R.string.planner_new_task
        PlannerTab.MEMORIES -> R.string.planner_new_memory
        PlannerTab.ANNIVERSARIES -> R.string.planner_new_anniversary
    }

@Composable
private fun TasksTab(
    data: PlannerData,
    today: LocalDate,
    onAdd: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onEdit: (TaskItem) -> Unit,
) {
    if (data.tasks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyHint(
                icon = Icons.Filled.Checklist,
                title = stringResource(R.string.planner_tasks_empty_title),
                hint = stringResource(R.string.planner_tasks_empty_hint),
                actionLabel = stringResource(R.string.planner_new_task),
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
        val days = PlannerQueries.tasksByDay(data)
        days.forEach { (date, tasks) ->
            item(key = "header-$date") {
                DayHeaderRow(
                    date = date,
                    today = today,
                    detail = doneDetail(tasks),
                    onClick = { onOpenDay(date) },
                )
            }
            items(tasks, key = { "task-${it.id}" }) { task ->
                TaskCard(
                    task = task,
                    onToggle = { onToggle(task) },
                    onClick = { onEdit(task) },
                )
            }
        }
    }
}

@Composable
private fun doneDetail(tasks: List<TaskItem>): String? {
    val done = tasks.count { it.done }
    if (done == 0) return null
    return stringResource(
        R.string.planner_tasks_done_count,
        PersianDigits.toPersian(done),
        PersianDigits.toPersian(tasks.size),
    )
}

@Composable
private fun MemoriesTab(
    data: PlannerData,
    onAdd: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onEdit: (MemoryItem) -> Unit,
) {
    if (data.memories.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyHint(
                icon = Icons.Filled.PhotoLibrary,
                title = stringResource(R.string.planner_memories_empty_title),
                hint = stringResource(R.string.planner_memories_empty_hint),
                iconTint = MaterialTheme.colorScheme.secondary,
                iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                actionLabel = stringResource(R.string.planner_new_memory),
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
        val days = PlannerQueries.memoriesByDay(data)
        val today = LocalDate.now()
        days.forEach { (date, memories) ->
            item(key = "header-$date") {
                DayHeaderRow(date = date, today = today, detail = null, onClick = { onOpenDay(date) })
            }
            item(key = "row-$date") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(memories, key = { "memory-${it.id}" }) { memory ->
                        MemoryCard(memory = memory, onClick = { onEdit(memory) })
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
    val years = ir.timeir.domain.planner.AnniversaryDates.yearsSince(anniversary, next)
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
                    text = "${PersianDigits.toPersian(nextJalali.day)} ${ir.timeir.domain.format.CalendarNames.jalaliMonths[nextJalali.month - 1]} · " +
                        nextJalali.weekday.persianName +
                        if (years > 0) " · " + stringResource(R.string.planner_years_count, PersianDigits.toPersian(years)) else "",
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
