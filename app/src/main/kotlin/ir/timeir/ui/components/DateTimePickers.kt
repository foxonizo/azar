package ir.timeir.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.ui.theme.Vazirmatn
import java.time.LocalDate
import java.time.LocalTime

private const val PICKER_MIN_YEAR = 1300
private const val PICKER_MAX_YEAR = 1500

/** Test tag of one day chip in [JalaliDatePickerDialog] (used by UI tests). */
fun pickerDayTestTag(date: LocalDate): String = "picker-day-$date"

/**
 * A compact Jalali (Shamsi) month picker. Tapping a day picks it immediately;
 * the "today" button picks today. Used wherever a task, memory or anniversary
 * needs a date, so the user never has to think in Gregorian dates.
 */
@Composable
fun JalaliDatePickerDialog(
    initial: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialJalali = remember(initial) { JalaliDate.fromGregorian(initial) }
    val today = remember { JalaliDate.fromGregorian(LocalDate.now()) }
    var year by remember(initial) { mutableIntStateOf(initialJalali.year) }
    var month by remember(initial) { mutableIntStateOf(initialJalali.month) }
    val weekdays = stringArrayResource(R.array.weekday_short)

    val first = JalaliDate(year, month, 1)
    val leading = first.weekday.ordinal
    val daysInMonth = first.monthLength
    val totalCells = ((leading + daysInMonth + 6) / 7) * 7
    val initialDay = if (initialJalali.year == year && initialJalali.month == month) initialJalali.day else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.picker_date_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (year > PICKER_MIN_YEAR) year -= 1 }) {
                        Icon(Icons.Filled.KeyboardDoubleArrowRight, contentDescription = stringResource(R.string.picker_prev_year))
                    }
                    Text(
                        text = PersianDigits.toPersian(year),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { if (year < PICKER_MAX_YEAR) year += 1 }) {
                        Icon(Icons.Filled.KeyboardDoubleArrowLeft, contentDescription = stringResource(R.string.picker_next_year))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (month == 1) {
                            if (year > PICKER_MIN_YEAR) {
                                year -= 1
                                month = 12
                            }
                        } else {
                            month -= 1
                        }
                    }) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.picker_prev_month))
                    }
                    Text(
                        text = CalendarNames.jalaliMonths[month - 1],
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    IconButton(onClick = {
                        if (month == 12) {
                            if (year < PICKER_MAX_YEAR) {
                                year += 1
                                month = 1
                            }
                        } else {
                            month += 1
                        }
                    }) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.picker_next_month))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
                    weekdays.forEachIndexed { index, label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == 6) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                for (week in 0 until totalCells / 7) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val day = (week * 7 + col - leading + 1).takeIf { it in 1..daysInMonth }
                            val isToday = day != null && year == today.year && month == today.month && day == today.day
                            val isSelected = day != null && day == initialDay
                            Box(
                                modifier = Modifier.weight(1f).height(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day != null) {
                                    val cellDate = JalaliDate(year, month, day).toGregorian()
                                    val chip = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .then(
                                            when {
                                                isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                                isToday -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                else -> Modifier
                                            },
                                        )
                                        .testTag(pickerDayTestTag(cellDate))
                                        .clickable { onPick(cellDate) }
                                    Box(modifier = chip, contentAlignment = Alignment.Center) {
                                        Text(
                                            text = PersianDigits.toPersian(day),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                col == 6 -> MaterialTheme.colorScheme.error
                                                isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(LocalDate.now()) }) {
                Text(stringResource(R.string.today))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * 24-hour time picker dialog built from the app's own Persian-digit grids.
 * The platform Material time picker always renders Latin digits, so this dialog
 * keeps the "Persian digits everywhere" rule and matches the pastel theme.
 */
@Composable
fun TimePickerDialog(
    initial: LocalTime?,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null,
) {
    var hour by remember { mutableIntStateOf(initial?.hour ?: 9) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 0) }
    var editingHour by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.time_picker_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = DateFormatters.time(hour, minute),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = Vazirmatn,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = editingHour,
                        onClick = { editingHour = true },
                        label = { Text(stringResource(R.string.time_picker_hour)) },
                    )
                    FilterChip(
                        selected = !editingHour,
                        onClick = { editingHour = false },
                        label = { Text(stringResource(R.string.time_picker_minute)) },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (editingHour) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.fillMaxWidth().height(196.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items((0..23).toList()) { value ->
                            TimeCell(
                                text = PersianDigits.toPersian(value),
                                selected = value == hour,
                                onClick = { hour = value },
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.fillMaxWidth().height(196.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items((0..59).toList()) { value ->
                            TimeCell(
                                text = PersianDigits.toPersian(value.toString().padStart(2, '0')),
                                selected = value == minute,
                                onClick = { minute = value },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(hour, minute)) }) {
                Text(stringResource(R.string.picker_confirm))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onClear != null) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.time_picker_clear), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun TimeCell(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
