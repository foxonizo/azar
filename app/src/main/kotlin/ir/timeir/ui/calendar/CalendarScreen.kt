package ir.timeir.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.health.CycleInsights
import ir.timeir.domain.health.CyclePhase
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.components.rememberDayEvents
import ir.timeir.ui.components.rememberMonthEvents
import ir.timeir.ui.health.HealthPalette
import ir.timeir.ui.health.HealthViewModel
import ir.timeir.ui.planner.PlannerViewModel
import ir.timeir.ui.planner.SoftIconBadge
import ir.timeir.ui.planner.TaskPalette
import ir.timeir.ui.theme.appTextStyle
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val MIN_YEAR = 1300
private const val MAX_YEAR = 1500
private val PAGE_COUNT = (MAX_YEAR - MIN_YEAR + 1) * 12

/**
 * Test tag on the grid cell of the current day. Several pages of the month pager
 * are composed at once, so a day number alone is ambiguous in UI tests.
 */
internal const val TODAY_CELL_TEST_TAG = "calendar_today_cell"

/** Test tag of the "برو به" (go to date) button in the month header. */
const val GO_TO_DATE_TEST_TAG = "calendar_go_to"

/** Test tag of a non-today day cell (today keeps [TODAY_CELL_TEST_TAG]). */
fun calendarDayTestTag(date: LocalDate): String = "calendar-day-$date"

private fun pageOf(year: Int, month: Int) = (year - MIN_YEAR) * 12 + (month - 1)
private fun monthOf(page: Int) = (MIN_YEAR + page / 12) to (page % 12 + 1)

/** Everything that puts a colored dot under a day in the month grid. */
private data class DayMarker(
    val hasEvent: Boolean = false,
    val isHoliday: Boolean = false,
    val hasTask: Boolean = false,
    val hasJournal: Boolean = false,
    val hasAnniversary: Boolean = false,
    /** Cycle phase dot, only shown while the women's health feature is on. */
    val healthPhase: CyclePhase? = null,
) {
    val isEmpty: Boolean
        get() = !hasEvent && !hasTask && !hasJournal && !hasAnniversary && healthPhase == null
}

@Composable
fun CalendarScreen(
    onOpenDay: (LocalDate) -> Unit,
    plannerViewModel: PlannerViewModel = appViewModel(),
    healthViewModel: HealthViewModel = appViewModel(),
) {
    val planner by plannerViewModel.data.collectAsState()
    val healthEnabled by healthViewModel.enabled.collectAsState()
    val healthData by healthViewModel.data.collectAsState()
    var today by remember { mutableStateOf(JalaliDate.fromGregorian(LocalDate.now())) }
    // Coming back to the app on a new day must move "today" without a restart.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        today = JalaliDate.fromGregorian(LocalDate.now())
    }
    val todayPage = pageOf(today.year, today.month)
    val pagerState = rememberPagerState(initialPage = todayPage) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val currentMonth = monthOf(pagerState.currentPage)
    val todayGregorian = remember(today) { today.toGregorian() }
    val healthInsights = remember(healthEnabled, healthData, todayGregorian) {
        if (healthEnabled) CycleCalculator.analyze(healthData, todayGregorian) else null
    }

    // The active day: tapping a day selects it (blue) and shows only its counts
    // and events below; tapping the already-active day opens its details board.
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(todayGregorian.toEpochDay()) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    var goToPickerOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        MonthHeader(
            year = currentMonth.first,
            month = currentMonth.second,
            isToday = pagerState.currentPage == todayPage,
            onBackToToday = {
                selectedEpochDay = todayGregorian.toEpochDay()
                scope.launch { pagerState.animateScrollToPage(todayPage) }
            },
            onGoToDate = { goToPickerOpen = true },
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                WeekdayHeader()
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) { page ->
                    val (year, month) = monthOf(page)
                    // Events load off the main thread (cached per year afterwards)
                    // and the markers are remembered so swiping pages does not
                    // recompute them on every scroll frame.
                    val events = rememberMonthEvents(year, month)
                    val markers = remember(planner, events, year, month, healthInsights) {
                        markersForMonth(planner, events, year, month, healthInsights)
                    }
                    MonthGrid(
                        year = year,
                        month = month,
                        today = todayGregorian,
                        selectedDate = selectedDate,
                        markers = markers,
                        onDayClick = { date ->
                            if (date == selectedDate) {
                                onOpenDay(date)
                            } else {
                                selectedEpochDay = date.toEpochDay()
                            }
                        },
                    )
                }
            }
        }

        SelectedDayCard(
            date = selectedDate,
            today = todayGregorian,
            planner = planner,
            onClick = { onOpenDay(selectedDate) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }

    if (goToPickerOpen) {
        JalaliDatePickerDialog(
            initial = selectedDate,
            onPick = { picked ->
                selectedEpochDay = picked.toEpochDay()
                val pickedJalali = JalaliDate.fromGregorian(picked)
                scope.launch {
                    pagerState.animateScrollToPage(pageOf(pickedJalali.year, pickedJalali.month))
                }
                goToPickerOpen = false
            },
            onDismiss = { goToPickerOpen = false },
        )
    }
}

private fun markersForMonth(
    planner: PlannerData,
    events: Map<Int, List<EventOccurrence>>,
    year: Int,
    month: Int,
    healthInsights: CycleInsights? = null,
): Map<Int, DayMarker> {
    val result = HashMap<Int, DayMarker>()
    fun update(day: Int, transform: (DayMarker) -> DayMarker) {
        result[day] = transform(result[day] ?: DayMarker())
    }
    for ((day, list) in events) {
        update(day) { it.copy(hasEvent = true, isHoliday = it.isHoliday || list.any { e -> e.rule.isHoliday }) }
    }
    fun jalaliOf(date: LocalDate): JalaliDate = JalaliDate.fromGregorian(date)
    for (task in planner.tasks) {
        val j = jalaliOf(task.date)
        if (j.year == year && j.month == month) update(j.day) { it.copy(hasTask = true) }
    }
    for (page in planner.journal) {
        val j = jalaliOf(page.date)
        if (j.year == year && j.month == month) update(j.day) { it.copy(hasJournal = true) }
    }
    for (anniversary in planner.anniversaries) {
        val occurrence = AnniversaryDates.occurrenceInMonth(anniversary, year, month) ?: continue
        val day = JalaliDate.fromGregorian(occurrence).day
        update(day) { it.copy(hasAnniversary = true) }
    }
    if (healthInsights != null && healthInsights.hasData) {
        val daysInMonth = JalaliDate(year, month, 1).monthLength
        for (day in 1..daysInMonth) {
            val phase = healthInsights.primaryPhaseOn(JalaliDate(year, month, day).toGregorian())
            if (phase != null) update(day) { it.copy(healthPhase = phase) }
        }
    }
    return result
}

@Composable
private fun MonthHeader(
    year: Int,
    month: Int,
    isToday: Boolean,
    onBackToToday: () -> Unit,
    onGoToDate: () -> Unit,
) {
    val first = JalaliDate(year, month, 1)
    val last = JalaliDate(year, month, first.monthLength)
    val gregorian = first.toGregorian() to last.toGregorian()
    val hijriFirst = HijriCalendar.fromGregorian(gregorian.first)
    val hijriLast = HijriCalendar.fromGregorian(gregorian.second)

    val gregorianRange = gregorianRangeText(gregorian.first, gregorian.second)
    val hijriRange = hijriRangeText(hijriFirst, hijriLast)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${CalendarNames.jalaliMonths[month - 1]} ${PersianDigits.toPersian(year)}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = gregorianRange,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = hijriRange,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // On the left of the month title: "برو به" (pick a date and jump to it)
        // and, while browsing another month, the "امروز" button underneath.
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilledTonalButton(
                onClick = onGoToDate,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag(GO_TO_DATE_TEST_TAG),
            ) {
                Text(stringResource(R.string.calendar_go_to), fontWeight = FontWeight.Medium)
            }
            if (!isToday) {
                FilledTonalButton(
                    onClick = onBackToToday,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.today), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun gregorianRangeText(first: LocalDate, last: LocalDate): String {
    val months = CalendarNames.gregorianMonths
    val to = stringResource(R.string.range_to)
    return if (first.monthValue == last.monthValue) {
        "${PersianDigits.toPersian(first.dayOfMonth)}–${PersianDigits.toPersian(last.dayOfMonth)} " +
            "${months[first.monthValue - 1]} ${PersianDigits.toPersian(first.year)}"
    } else {
        "${PersianDigits.toPersian(first.dayOfMonth)} ${months[first.monthValue - 1]} $to " +
            "${PersianDigits.toPersian(last.dayOfMonth)} ${months[last.monthValue - 1]} ${PersianDigits.toPersian(last.year)}"
    }
}

@Composable
private fun hijriRangeText(first: ir.timeir.domain.calendar.HijriDate, last: ir.timeir.domain.calendar.HijriDate): String {
    val months = CalendarNames.hijriMonths
    val to = stringResource(R.string.range_to)
    return if (first.year == last.year) {
        "${PersianDigits.toPersian(first.day)} ${months[first.month - 1]} $to " +
            "${PersianDigits.toPersian(last.day)} ${months[last.month - 1]} ${PersianDigits.toPersian(first.year)}"
    } else {
        "${PersianDigits.toPersian(first.day)} ${months[first.month - 1]} ${PersianDigits.toPersian(first.year)} $to " +
            "${PersianDigits.toPersian(last.day)} ${months[last.month - 1]} ${PersianDigits.toPersian(last.year)}"
    }
}

@Composable
private fun WeekdayHeader() {
    val weekdays = stringArrayResource(R.array.weekday_short)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        weekdays.forEachIndexed { index, label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (index == 6) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    month: Int,
    today: LocalDate,
    selectedDate: LocalDate,
    markers: Map<Int, DayMarker>,
    onDayClick: (LocalDate) -> Unit,
) {
    val first = JalaliDate(year, month, 1)
    val leadingBlanks = first.weekday.ordinal
    val daysInMonth = first.monthLength
    val weeks = (leadingBlanks + daysInMonth + 6) / 7

    Column(modifier = Modifier.fillMaxSize()) {
        repeat(weeks) { week ->
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                for (col in 0 until 7) {
                    val dayNumber = (week * 7 + col - leadingBlanks + 1).takeIf { it in 1..daysInMonth }
                    val date = dayNumber?.let { JalaliDate(year, month, it).toGregorian() }
                    DayCell(
                        day = dayNumber,
                        date = date,
                        isFriday = col == 6,
                        isToday = date != null && date == today,
                        isSelected = date != null && date == selectedDate,
                        marker = dayNumber?.let { markers[it] } ?: DayMarker(),
                        onClick = { if (date != null) onDayClick(date) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(
    day: Int?,
    date: LocalDate?,
    isFriday: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    marker: DayMarker,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background = if (isSelected) scheme.primary else Color.Transparent
    val textColor = when {
        day == null -> Color.Transparent
        isSelected -> scheme.onPrimary
        isToday -> scheme.primary
        isFriday || marker.isHoliday -> scheme.error
        else -> scheme.onSurface
    }

    val taskDot = TaskPalette.accent(ir.timeir.domain.planner.TaskColor.VIOLET)
    val description = if (day == null) null else PersianDigits.toPersian(day)
    val tag = when {
        date == null -> null
        isToday -> TODAY_CELL_TEST_TAG
        else -> calendarDayTestTag(date)
    }
    val dotColor = if (isSelected) scheme.onPrimary else null

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(background)
                    .then(
                        if (isToday && !isSelected) {
                            Modifier.border(1.5.dp, scheme.primary, RoundedCornerShape(18.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable(onClick = onClick)
                    .then(
                        if (description != null) {
                            Modifier.semantics { contentDescription = description }
                        } else {
                            Modifier
                        },
                    )
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = PersianDigits.toPersian(day),
                    style = appTextStyle(
                        size = 18,
                        lineHeight = 24,
                        weight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                )
                if (!marker.isEmpty) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (marker.hasEvent) Dot(dotColor ?: scheme.error)
                        if (marker.hasTask) Dot(dotColor ?: taskDot)
                        if (marker.hasJournal) Dot(dotColor ?: scheme.secondary)
                        if (marker.hasAnniversary) Dot(dotColor ?: scheme.tertiary)
                        marker.healthPhase?.let { phase ->
                            Dot(dotColor ?: HealthPalette.phaseColor(phase))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * In-place summary of the active (selected) day, shown under the calendar.
 *
 * In the selection mode only the *counts* of tasks, journal pages and
 * anniversaries are shown (no task titles/notes/details); at the bottom of the
 * card the day's official events are listed. Tapping the card (or tapping the
 * blue active day again) opens the full day board.
 */
@Composable
private fun SelectedDayCard(
    date: LocalDate,
    today: LocalDate,
    planner: PlannerData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jalali = remember(date) { JalaliDate.fromGregorian(date) }
    val tasks = PlannerQueries.tasksOn(planner, date)
    val journalPages = PlannerQueries.journalPagesOn(planner, date)
    val anniversaries = PlannerQueries.anniversariesOn(planner, date)
    val events = rememberDayEvents(jalali)

    val counts = listOf(
        stringResource(R.string.calendar_peek_tasks, PersianDigits.toPersian(tasks.size)),
        stringResource(R.string.calendar_peek_journal, PersianDigits.toPersian(journalPages.size)),
        stringResource(R.string.calendar_peek_anniversaries, PersianDigits.toPersian(anniversaries.size)),
    ).joinToString("  ·  ")
    val title = if (date == today) {
        stringResource(R.string.today) + " · " + DateFormatters.jalaliWithWeekday(jalali)
    } else {
        DateFormatters.jalaliWithWeekday(jalali)
    }
    val scheme = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoftIconBadge(
                    icon = Icons.Filled.CalendarToday,
                    tint = scheme.primary,
                    background = scheme.primaryContainer,
                    size = 42.dp,
                    iconSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = counts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = stringResource(R.string.calendar_open_day),
                    tint = scheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 5.dp),
                color = scheme.outlineVariant.copy(alpha = 0.6f),
            )
            Text(
                text = stringResource(R.string.summary_events),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
            )
            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.calendar_peek_no_events),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
                events.forEach { occurrence ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (occurrence.rule.isHoliday) scheme.error else scheme.primary),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = occurrence.rule.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (occurrence.rule.isHoliday) FontWeight.Medium else FontWeight.Normal,
                            color = if (occurrence.rule.isHoliday) scheme.error else scheme.onSurface,
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp, bottom = 5.dp),
                color = scheme.outlineVariant.copy(alpha = 0.6f),
            )
            Text(
                text = stringResource(R.string.calendar_anniversaries_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
            )
            if (anniversaries.isEmpty()) {
                Text(
                    text = stringResource(R.string.calendar_no_anniversaries),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
                anniversaries.forEach { anniversary ->
                    val monthly = anniversary.recurrence == AnniversaryRecurrence.MONTHLY
                    val count = if (monthly) {
                        AnniversaryDates.monthsSince(anniversary, date)
                    } else {
                        AnniversaryDates.yearsSince(anniversary, date)
                    }
                    val kind = stringResource(
                        if (monthly) R.string.anniversary_kind_monthly else R.string.anniversary_kind_yearly,
                    )
                    val elapsed = when {
                        count <= 0 -> stringResource(
                            if (monthly) R.string.day_anniversary_first_month else R.string.day_anniversary_first,
                        )
                        monthly -> stringResource(R.string.day_anniversary_months, PersianDigits.toPersian(count))
                        else -> stringResource(R.string.day_anniversary_years, PersianDigits.toPersian(count))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(scheme.tertiary),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = anniversary.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$kind · $elapsed",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.tertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
