package ir.timeir.ui.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.ui.components.JalaliDatePickerDialog
import java.time.LocalDate

/**
 * Bottom sheet for creating or editing an anniversary: a yearly `سالگرد`
 * (same Jalali month/day every year) or a monthly `ماهگرد` (same Jalali day of
 * every month). The picked day defines the first occurrence; its month and day
 * are stored with the start year for the "N years / N months" count.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnniversaryEditorSheet(
    initial: Anniversary?,
    date: LocalDate,
    viewModel: PlannerViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var recurrence by remember { mutableStateOf(initial?.recurrence ?: AnniversaryRecurrence.YEARLY) }
    var picked by remember {
        mutableStateOf(
            if (initial != null) AnniversaryDates.firstOccurrence(initial) else date,
        )
    }
    var reminder by remember { mutableStateOf(initial?.reminder ?: true) }
    var alarm by remember { mutableStateOf(initial?.alarm ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val requiredMessage = stringResource(R.string.anniversary_title_required)
    val pickedJalali = JalaliDate.fromGregorian(picked)

    fun save() {
        val clean = title.trim()
        if (clean.isEmpty()) {
            error = requiredMessage
            return
        }
        viewModel.saveAnniversary(
            Anniversary(
                id = initial?.id.orEmpty(),
                title = clean,
                month = pickedJalali.month,
                day = pickedJalali.day,
                startYear = pickedJalali.year,
                reminder = reminder,
                alarm = alarm,
                recurrence = recurrence,
                createdAt = initial?.createdAt ?: 0L,
            ),
        )
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (initial == null) R.string.anniversary_new_title else R.string.anniversary_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    error = null
                },
                label = { Text(stringResource(R.string.anniversary_title_label)) },
                placeholder = { Text(stringResource(R.string.anniversary_title_placeholder)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.anniversary_kind_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = recurrence == AnniversaryRecurrence.YEARLY,
                    onClick = { recurrence = AnniversaryRecurrence.YEARLY },
                    label = { Text(stringResource(R.string.anniversary_kind_yearly)) },
                )
                FilterChip(
                    selected = recurrence == AnniversaryRecurrence.MONTHLY,
                    onClick = { recurrence = AnniversaryRecurrence.MONTHLY },
                    label = { Text(stringResource(R.string.anniversary_kind_monthly)) },
                )
            }

            Text(
                text = stringResource(R.string.anniversary_date_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PickerChip(
                icon = Icons.Filled.CalendarMonth,
                text = DateFormatters.jalaliWithWeekday(pickedJalali),
                onClick = { showDatePicker = true },
                tint = MaterialTheme.colorScheme.tertiary,
            )
            val recurringText = if (recurrence == AnniversaryRecurrence.MONTHLY) {
                stringResource(R.string.day_anniversary_recurring_monthly) + ": " +
                    PersianDigits.toPersian(pickedJalali.day)
            } else {
                stringResource(R.string.day_anniversary_recurring) + ": " +
                    "${PersianDigits.toPersian(pickedJalali.day)} ${CalendarNames.jalaliMonths[pickedJalali.month - 1]}"
            }
            Text(
                text = recurringText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = stringResource(R.string.label_notification),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_notification),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.reminder_notify_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = reminder, onCheckedChange = { reminder = it })
                    }
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = stringResource(R.string.label_alarm),
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_alarm),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = stringResource(R.string.reminder_alarm_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = alarm, onCheckedChange = { alarm = it })
                    }
                }
            }
            Text(
                text = stringResource(R.string.anniversary_reminder_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (initial != null) {
                    TextButton(onClick = {
                        viewModel.deleteAnniversary(initial.id)
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.anniversary_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(onClick = ::save, shape = RoundedCornerShape(18.dp)) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initial = picked,
            onPick = {
                picked = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}
