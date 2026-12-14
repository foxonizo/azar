package ir.timeir.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Today
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.PersianDigits
import kotlinx.coroutines.launch

private const val MIN_YEAR = 1300
private const val MAX_YEAR = 1500
private val PAGE_COUNT = (MAX_YEAR - MIN_YEAR + 1) * 12

private fun pageOf(year: Int, month: Int) = (year - MIN_YEAR) * 12 + (month - 1)
private fun monthOf(page: Int) = (MIN_YEAR + page / 12) to (page % 12 + 1)

@Composable
fun CalendarScreen(viewModel: CalendarViewModel = appViewModel()) {
    val today = viewModel.today
    val todayPage = pageOf(today.year, today.month)
    val pagerState = rememberPagerState(initialPage = todayPage) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val currentMonth = monthOf(pagerState.currentPage)
    var selectedDay by remember { mutableStateOf<JalaliDate?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MonthHeader(
            year = currentMonth.first,
            month = currentMonth.second,
            isToday = pagerState.currentPage == todayPage,
            onBackToToday = { scope.launch { pagerState.animateScrollToPage(todayPage) } },
        )
        WeekdayHeader()
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val (year, month) = monthOf(page)
            val events = viewModel.eventsForMonth(year, month)
            MonthGrid(
                year = year,
                month = month,
                today = today,
                selectedDay = selectedDay,
                events = events,
                onDayClick = { selectedDay = it },
            )
        }
    }

    selectedDay?.let { day ->
        DaySheet(
            day = day,
            occurrences = viewModel.eventsForDate(day),
            onDismiss = { selectedDay = null },
        )
    }
}

@Composable
private fun MonthHeader(
    year: Int,
    month: Int,
    isToday: Boolean,
    onBackToToday: () -> Unit,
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${CalendarNames.jalaliMonths[month - 1]} ${PersianDigits.toPersian(year)}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = gregorianRange,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = hijriRange,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!isToday) {
            IconButton(onClick = onBackToToday) {
                Icon(
                    imageVector = Icons.Filled.Today,
                    contentDescription = stringResource(R.string.back_to_today),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun gregorianRangeText(first: java.time.LocalDate, last: java.time.LocalDate): String {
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
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        weekdays.forEachIndexed { index, label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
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
    today: JalaliDate,
    selectedDay: JalaliDate?,
    events: Map<Int, List<ir.timeir.domain.event.EventOccurrence>>,
    onDayClick: (JalaliDate) -> Unit,
) {
    val first = JalaliDate(year, month, 1)
    val leadingBlanks = first.weekday.ordinal
    val daysInMonth = first.monthLength

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
        repeat(totalCells / 7) { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val cellIndex = week * 7 + col
                    val dayNumber = (cellIndex - leadingBlanks + 1).takeIf { it in 1..daysInMonth }
                    DayCell(
                        day = dayNumber,
                        isFriday = col == 6,
                        isToday = dayNumber != null && dayNumber == today.day && year == today.year && month == today.month,
                        isSelected = dayNumber != null && selectedDay?.let { it.year == year && it.month == month && it.day == dayNumber } == true,
                        occurrences = dayNumber?.let { events[it] } ?: emptyList(),
                        onClick = { if (dayNumber != null) onDayClick(JalaliDate(year, month, dayNumber)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(
    day: Int?,
    isFriday: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    occurrences: List<ir.timeir.domain.event.EventOccurrence>,
    onClick: () -> Unit,
) {
    val isHoliday = occurrences.any { it.rule.isHoliday }
    val background = when {
        day == null -> Color.Transparent
        isToday -> MaterialTheme.colorScheme.primary
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val textColor = when {
        day == null -> Color.Transparent
        isToday -> MaterialTheme.colorScheme.onPrimary
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isFriday || isHoliday -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val dotColor = if (isHoliday) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    val description = if (day == null) null else buildString {
        append(PersianDigits.toPersian(day))
        if (occurrences.isNotEmpty()) {
            append("، ")
            append(occurrences.joinToString("، ") { it.rule.title })
        }
    }

    Box(
        modifier = Modifier
            .weight(1f)
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .background(background)
            .then(if (day != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(
                if (description != null) {
                    Modifier.semantics { contentDescription = description }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = PersianDigits.toPersian(day),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = textColor,
                )
                if (occurrences.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}
