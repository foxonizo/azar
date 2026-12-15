package ir.timeir.ui.converter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.AgeCalculator
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.planner.PickerChip
import ir.timeir.ui.planner.SoftIconBadge
import java.time.LocalDate

@Composable
fun ConverterScreen(viewModel: ConverterViewModel = appViewModel()) {
    val result = viewModel.result()
    val source = viewModel.source

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.converter_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalendarKind.entries.forEach { kind ->
                FilterChip(
                    selected = source == kind,
                    onClick = { viewModel.selectSource(kind) },
                    label = { Text(calendarLabel(kind)) },
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        Stepper(
            label = stringResource(R.string.converter_year),
            onMinus = { viewModel.updateYear(viewModel.year - 1) },
            onPlus = { viewModel.updateYear(viewModel.year + 1) },
            display = PersianDigits.toPersian(viewModel.year),
        )
        Stepper(
            label = stringResource(R.string.converter_month),
            onMinus = { viewModel.updateMonth(viewModel.month - 1) },
            onPlus = { viewModel.updateMonth(viewModel.month + 1) },
            display = monthName(source, viewModel.month),
        )
        Stepper(
            label = stringResource(R.string.converter_day),
            onMinus = { viewModel.updateDay(viewModel.day - 1) },
            onPlus = { viewModel.updateDay(viewModel.day + 1) },
            display = PersianDigits.toPersian(viewModel.day),
        )

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.converter_result),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        result?.let {
            ResultRow(stringResource(R.string.jalali_label), DateFormatters.jalaliWithWeekday(it.jalali))
            ResultRow(stringResource(R.string.gregorian_label), DateFormatters.gregorianWithWeekday(it.gregorian))
            ResultRow(stringResource(R.string.hijri_label), DateFormatters.hijri(it.hijri))
        }

        Spacer(modifier = Modifier.height(22.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(18.dp))
        AgeSection()
    }
}

/**
 * Precise age from a chosen birth date, measured in Jalali years, months and
 * days, with the total days/weeks and a countdown to the next birthday.
 */
@Composable
private fun AgeSection() {
    var birthEpochDay by rememberSaveable {
        mutableLongStateOf(LocalDate.now().minusYears(20).toEpochDay())
    }
    var pickerOpen by remember { mutableStateOf(false) }
    val birth = LocalDate.ofEpochDay(birthEpochDay)
    val today = LocalDate.now()
    val age = remember(birthEpochDay, today) { AgeCalculator.between(birth, today) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        SoftIconBadge(
            icon = Icons.Filled.Cake,
            tint = MaterialTheme.colorScheme.tertiary,
            background = MaterialTheme.colorScheme.tertiaryContainer,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.age_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.age_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.age_birth_date),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        PickerChip(
            icon = Icons.Filled.CalendarMonth,
            text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(birth)),
            onClick = { pickerOpen = true },
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }

    Spacer(modifier = Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (age == null) {
                Text(
                    text = stringResource(R.string.age_future),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Text(
                    text = stringResource(R.string.age_result),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.age_exact,
                        PersianDigits.toPersian(age.years),
                        PersianDigits.toPersian(age.months),
                        PersianDigits.toPersian(age.days),
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.age_total_days, PersianDigits.toPersian(age.totalDays)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.age_total_weeks, PersianDigits.toPersian(age.totalWeeks)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (age.daysToNextBirthday == 0L) {
                        stringResource(R.string.age_birthday_today)
                    } else {
                        stringResource(
                            R.string.age_next_birthday,
                            PersianDigits.toPersian(age.daysToNextBirthday),
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = DateFormatters.jalaliWithWeekday(
                        JalaliDate.fromGregorian(age.nextBirthday),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (pickerOpen) {
        JalaliDatePickerDialog(
            initial = birth,
            onPick = {
                birthEpochDay = it.toEpochDay()
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    display: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(onClick = onMinus) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.converter_decrease))
        }
        Text(
            text = display,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        IconButton(onClick = onPlus) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.converter_increase))
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun calendarLabel(kind: CalendarKind): String = when (kind) {
    CalendarKind.JALALI -> stringResource(R.string.jalali_label)
    CalendarKind.GREGORIAN -> stringResource(R.string.gregorian_label)
    CalendarKind.HIJRI -> stringResource(R.string.hijri_label)
}

private fun monthName(source: CalendarKind, month: Int): String = when (source) {
    CalendarKind.JALALI -> CalendarNames.jalaliMonths[month - 1]
    CalendarKind.GREGORIAN -> CalendarNames.gregorianMonths[month - 1]
    CalendarKind.HIJRI -> CalendarNames.hijriMonths[month - 1]
}
