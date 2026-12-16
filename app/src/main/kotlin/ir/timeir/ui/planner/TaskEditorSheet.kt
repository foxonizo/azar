package ir.timeir.ui.planner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.components.PhotoImage
import ir.timeir.ui.components.TimePickerDialog
import java.time.LocalDate

private const val MAX_TASK_PHOTOS = 3

/** Test tags of the date/time selector chips, targeted by on-device UI tests. */
internal const val TASK_EDITOR_DATE_TAG = "task_editor_date"
internal const val TASK_EDITOR_TIME_TAG = "task_editor_time"

/**
 * Bottom sheet for creating or editing a task: title, note, day, optional time
 * and reminder, pastel card color and up to three photos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    initial: TaskItem?,
    date: LocalDate,
    viewModel: PlannerViewModel,
    onDismiss: () -> Unit,
    defaultWork: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var day by remember { mutableStateOf(initial?.date ?: date) }
    var time by remember { mutableStateOf(initial?.time) }
    var reminder by remember { mutableStateOf(initial?.reminder ?: true) }
    var alarm by remember { mutableStateOf(initial?.alarm ?: false) }
    var color by remember { mutableStateOf(initial?.color ?: TaskColor.VIOLET) }
    var photoIds by remember { mutableStateOf(initial?.photoIds.orEmpty()) }
    var work by remember { mutableStateOf(initial?.work ?: defaultWork) }
    var estimateText by remember {
        mutableStateOf(initial?.estimateMinutes?.takeIf { it > 0 }?.toString().orEmpty())
    }
    val importedIds = remember { mutableStateListOf<String>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val requiredMessage = stringResource(R.string.task_title_required)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importPhoto(uri) { newId ->
                if (newId != null) {
                    photoIds = photoIds + newId
                    importedIds += newId
                }
            }
        }
    }

    fun removePhoto(id: String) {
        photoIds = photoIds - id
        if (importedIds.remove(id)) viewModel.discardMedia(listOf(id))
    }

    fun dismissWithoutSaving() {
        if (!saved) viewModel.discardMedia(importedIds.toList())
        onDismiss()
    }

    fun save() {
        val clean = title.trim()
        if (clean.isEmpty()) {
            error = requiredMessage
            return
        }
        saved = true
        viewModel.saveTask(
            TaskItem(
                id = initial?.id.orEmpty(),
                date = day,
                title = clean,
                note = note.trim(),
                time = time,
                reminder = reminder && time != null,
                alarm = alarm && time != null,
                done = initial?.done ?: false,
                color = color,
                photoIds = photoIds,
                work = work,
                estimateMinutes = estimateText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                loggedMinutes = initial?.loggedMinutes ?: 0,
                workStartedAt = initial?.workStartedAt,
                createdAt = initial?.createdAt ?: 0L,
            ),
        )
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = ::dismissWithoutSaving,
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
                text = stringResource(if (initial == null) R.string.task_new_title else R.string.task_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    error = null
                },
                label = { Text(stringResource(R.string.task_title_label)) },
                placeholder = { Text(stringResource(R.string.task_title_placeholder)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.task_note_label)) },
                placeholder = { Text(stringResource(R.string.task_note_placeholder)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerChip(
                    icon = Icons.Filled.CalendarMonth,
                    text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(day)),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.3f).testTag(TASK_EDITOR_DATE_TAG),
                )
                PickerChip(
                    icon = Icons.Filled.AccessTime,
                    text = time?.let { DateFormatters.time(it.hour, it.minute) }
                        ?: stringResource(R.string.task_time_add),
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f).testTag(TASK_EDITOR_TIME_TAG),
                )
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = stringResource(R.string.label_notification),
                            tint = if (time != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_notification),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (time != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    if (time == null) R.string.task_reminder_needs_time else R.string.reminder_notify_desc,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = reminder && time != null,
                            onCheckedChange = { reminder = it },
                            enabled = time != null,
                        )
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
                            tint = if (time != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_alarm),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (time != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    if (time == null) R.string.task_reminder_needs_time else R.string.reminder_alarm_desc,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = alarm && time != null,
                            onCheckedChange = { alarm = it },
                            enabled = time != null,
                        )
                    }
                }
            }

            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Work,
                        contentDescription = null,
                        tint = if (work) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.task_work_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.task_work_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = work, onCheckedChange = { work = it })
                }
            }

            if (work) {
                OutlinedTextField(
                    value = estimateText,
                    onValueChange = { input ->
                        estimateText = input.filter { it.isDigit() }.take(4)
                    },
                    label = { Text(stringResource(R.string.task_estimate_label)) },
                    placeholder = { Text(stringResource(R.string.task_estimate_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = stringResource(R.string.task_color_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TaskColor.entries.forEach { option ->
                    val selected = option == color
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(TaskPalette.accent(option))
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
                            )
                            .clickable { color = option },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.task_photo_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                photoIds.forEach { id ->
                    Box {
                        PhotoImage(
                            photoId = id,
                            modifier = Modifier.size(68.dp),
                            corner = 16.dp,
                            contentDescription = stringResource(R.string.task_photo_of_task),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .clickable { removePhoto(id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.task_remove_photo),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                if (photoIds.size < MAX_TASK_PHOTOS) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.task_add_photo))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (initial != null) {
                    TextButton(onClick = {
                        saved = true
                        viewModel.deleteTask(initial.id)
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.task_delete), color = MaterialTheme.colorScheme.error)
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
            initial = day,
            onPick = {
                day = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        TimePickerDialog(
            initial = time,
            onPick = {
                time = it
                reminder = true
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
            onClear = {
                time = null
                showTimePicker = false
            },
        )
    }
}
