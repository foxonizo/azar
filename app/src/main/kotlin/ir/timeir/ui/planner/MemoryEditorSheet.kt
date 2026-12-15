package ir.timeir.ui.planner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.components.PhotoImage
import java.time.LocalDate

private const val MAX_MEMORY_PHOTOS = 4

/**
 * Bottom sheet for creating or editing a memory: up to four photos and a
 * caption, attached to a chosen day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryEditorSheet(
    initial: MemoryItem?,
    date: LocalDate,
    viewModel: PlannerViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var caption by remember { mutableStateOf(initial?.caption.orEmpty()) }
    var day by remember { mutableStateOf(initial?.date ?: date) }
    var photoIds by remember { mutableStateOf(initial?.photoIds.orEmpty()) }
    val importedIds = remember { mutableStateListOf<String>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val requiredMessage = stringResource(R.string.memory_save_needs_content)

    val multiplePicker = remember {
        ActivityResultContracts.PickMultipleVisualMedia(MAX_MEMORY_PHOTOS)
    }
    val photoPicker = rememberLauncherForActivityResult(multiplePicker) { uris ->
        val remaining = MAX_MEMORY_PHOTOS - photoIds.size
        uris.take(remaining).forEach { uri ->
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
        if (importedIds.remove(id)) viewModel.discardPhotos(listOf(id))
    }

    fun dismissWithoutSaving() {
        if (!saved) viewModel.discardPhotos(importedIds.toList())
        onDismiss()
    }

    fun save() {
        if (photoIds.isEmpty() && caption.isBlank()) {
            error = requiredMessage
            return
        }
        saved = true
        viewModel.saveMemory(
            MemoryItem(
                id = initial?.id.orEmpty(),
                date = day,
                caption = caption.trim(),
                photoIds = photoIds,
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
                text = stringResource(if (initial == null) R.string.memory_new_title else R.string.memory_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.secondary,
            )

            Text(
                text = stringResource(R.string.memory_photos_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (photoIds.isEmpty()) {
                Text(
                    text = stringResource(R.string.memory_photos_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                photoIds.forEach { id ->
                    Box {
                        PhotoImage(
                            photoId = id,
                            modifier = Modifier.size(88.dp),
                            corner = 20.dp,
                            contentDescription = stringResource(R.string.day_photo_of_memory),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                .clickable { removePhoto(id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.memory_photo_remove),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (photoIds.size < MAX_MEMORY_PHOTOS) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.memory_add_photos))
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = {
                    caption = it
                    error = null
                },
                label = { Text(stringResource(R.string.memory_caption_label)) },
                placeholder = { Text(stringResource(R.string.memory_caption_placeholder)) },
                minLines = 2,
                maxLines = 4,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            PickerChip(
                icon = Icons.Filled.CalendarMonth,
                text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(day)),
                onClick = { showDatePicker = true },
                tint = MaterialTheme.colorScheme.secondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (initial != null) {
                    TextButton(onClick = {
                        saved = true
                        viewModel.deleteMemory(initial.id)
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.memory_delete), color = MaterialTheme.colorScheme.error)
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
}
