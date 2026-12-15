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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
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
import ir.timeir.di.appContainer
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.calendar.Weekday
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.theme.Vazirmatn
import java.time.LocalDate

/**
 * The "cute board" of a single day: a pastel hero with the three calendar
 * dates, then the day's tasks, memories (photos), anniversaries and official
 * calendar events. Everything can be added, ticked, edited and deleted here.
 */
@Composable
fun DayBoardScreen(
    date: LocalDate,
    onBack: () -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val container = appContainer()
    val jalali = remember(date) { JalaliDate.fromGregorian(date) }
    val events = remember(date) { container.eventsRepository.eventsForDate(jalali) }
    val tasks = PlannerQueries.tasksOn(data, date)
    val memories = PlannerQueries.memoriesOn(data, date)
    val anniversaries = PlannerQueries.anniversariesOn(data, date)

    var taskSheetOpen by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskItem?>(null) }
    var memorySheetOpen by remember { mutableStateOf(false) }
    var memoryToEdit by remember { mutableStateOf<MemoryItem?>(null) }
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

            item(key = "tasks-header") {
                SectionTitle(
                    title = stringResource(R.string.day_tasks_section),
                    count = tasks.size,
                    actionLabel = stringResource(R.string.day_add_task),
                    actionIcon = Icons.Filled.Add,
                    onAction = {
                        taskToEdit = null
                        taskSheetOpen = true
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (tasks.isEmpty()) {
                item(key = "tasks-empty") {
                    EmptyHint(
                        icon = Icons.Filled.Check,
                        title = stringResource(R.string.day_tasks_empty),
                        hint = stringResource(R.string.day_tasks_empty_hint),
                        iconTint = MaterialTheme.colorScheme.primary,
                        iconBackground = MaterialTheme.colorScheme.primaryContainer,
                        actionLabel = stringResource(R.string.day_add_task),
                        onAction = {
                            taskToEdit = null
                            taskSheetOpen = true
                        },
                    )
                }
            } else {
                items(tasks, key = { "task-${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        onToggle = { viewModel.setTaskDone(task.id, !task.done) },
                        onClick = {
                            taskToEdit = task
                            taskSheetOpen = true
                        },
                    )
                }
            }

            item(key = "memories-header") {
                SectionTitle(
                    title = stringResource(R.string.day_memories_section),
                    count = memories.size,
                    actionLabel = stringResource(R.string.day_add_memory),
                    actionIcon = Icons.Filled.Add,
                    onAction = {
                        memoryToEdit = null
                        memorySheetOpen = true
                    },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (memories.isEmpty()) {
                item(key = "memories-empty") {
                    EmptyHint(
                        icon = Icons.Filled.Cake,
                        title = stringResource(R.string.day_memories_empty),
                        hint = stringResource(R.string.day_memories_empty_hint),
                        iconTint = MaterialTheme.colorScheme.secondary,
                        iconBackground = MaterialTheme.colorScheme.secondaryContainer,
                        actionLabel = stringResource(R.string.day_add_memory),
                        onAction = {
                            memoryToEdit = null
                            memorySheetOpen = true
                        },
                    )
                }
            } else {
                item(key = "memories-row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(memories, key = { "memory-${it.id}" }) { memory ->
                            MemoryCard(
                                memory = memory,
                                onClick = {
                                    memoryToEdit = memory
                                    memorySheetOpen = true
                                },
                            )
                        }
                    }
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

            item(key = "events-header") {
                SectionTitle(
                    title = stringResource(R.string.day_events_section),
                    modifier = Modifier.padding(top = 10.dp),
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
        }
    }

    if (taskSheetOpen) {
        TaskEditorSheet(
            initial = taskToEdit,
            date = date,
            viewModel = viewModel,
            onDismiss = { taskSheetOpen = false },
        )
    }
    if (memorySheetOpen) {
        MemoryEditorSheet(
            initial = memoryToEdit,
            date = date,
            viewModel = viewModel,
            onDismiss = { memorySheetOpen = false },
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

@Composable
private fun DayHero(jalali: JalaliDate, events: List<EventOccurrence>) {
    val gregorian = jalali.toGregorian()
    val hijri = HijriCalendar.fromGregorian(gregorian)
    val holiday = events.firstOrNull { it.rule.isHoliday }
    val isRedDay = jalali.weekday == Weekday.FRIDAY || holiday != null
    val scheme = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(
        listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(gradient)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(82.dp),
            ) {
                Text(
                    text = PersianDigits.toPersian(jalali.day),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = Vazirmatn,
                        fontWeight = FontWeight.Bold,
                        fontSize = 54.sp,
                        lineHeight = 62.sp,
                    ),
                    color = if (isRedDay) scheme.error else scheme.primary,
                    maxLines = 1,
                )
                Text(
                    text = "${CalendarNames.jalaliMonths[jalali.month - 1]} ${PersianDigits.toPersian(jalali.year)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = jalali.weekday.persianName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isRedDay) scheme.error else scheme.onSurface,
                )
                HeroPill(text = "${stringResource(R.string.gregorian_label)}: ${DateFormatters.gregorian(gregorian)}")
                HeroPill(text = "${stringResource(R.string.hijri_label)}: ${DateFormatters.hijri(hijri)}")
                holiday?.let {
                    HeroPill(
                        text = "${stringResource(R.string.holiday_label)} · ${it.rule.title}",
                        container = scheme.error.copy(alpha = 0.14f),
                        content = scheme.error,
                    )
                }
            }
        }
    }
}


@Composable
private fun HeroPill(
    text: String,
    container: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    content: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(shape = CircleShape, color = container) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
