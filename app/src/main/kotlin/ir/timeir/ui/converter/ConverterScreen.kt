package ir.timeir.ui.converter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits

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
                    onClick = { viewModel.setSource(kind) },
                    label = { Text(calendarLabel(kind)) },
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        Stepper(
            label = stringResource(R.string.converter_year),
            value = viewModel.year,
            onMinus = { viewModel.setYear(viewModel.year - 1) },
            onPlus = { viewModel.setYear(viewModel.year + 1) },
            display = PersianDigits.toPersian(viewModel.year),
        )
        Stepper(
            label = stringResource(R.string.converter_month),
            value = viewModel.month,
            onMinus = { viewModel.setMonth(viewModel.month - 1) },
            onPlus = { viewModel.setMonth(viewModel.month + 1) },
            display = monthName(source, viewModel.month),
        )
        Stepper(
            label = stringResource(R.string.converter_day),
            value = viewModel.day,
            onMinus = { viewModel.setDay(viewModel.day - 1) },
            onPlus = { viewModel.setDay(viewModel.day + 1) },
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
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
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
            Icon(Icons.Filled.Remove, contentDescription = null)
        }
        Text(
            text = display,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        IconButton(onClick = onPlus) {
            Icon(Icons.Filled.Add, contentDescription = null)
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
