package ir.timeir.ui.journal

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.timeir.R
import ir.timeir.di.appContainer
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalDirection
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.components.PhotoImage
import ir.timeir.ui.planner.PickerChip
import ir.timeir.ui.planner.PlannerViewModel
import java.time.LocalDate
import java.util.UUID

/** Test tag of the journal page editor dialog (used by the UI tests). */
const val JOURNAL_EDITOR_TEST_TAG = "journal-editor"

private val JournalInkColors = listOf(
    0xFF2B2740,
    0xFF6D5DF6,
    0xFFE85C86,
    0xFF1B8A63,
    0xFFB26B00,
    0xFF1F5FAF,
)

/**
 * Full-screen editor for one journal page: title, date, paper and a free list of
 * text, photo, video and drawing blocks.
 *
 * Text blocks get the standard writing tools (three bundled fonts, size, ink
 * color, bold/italic/underline, alignment and RTL/LTR). Photos keep the
 * Polaroid-style white frame and can be rotated, resized and given a shadow.
 * Media imported for an editor that is cancelled is deleted again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalPageEditorDialog(
    initial: JournalPage?,
    date: LocalDate,
    viewModel: PlannerViewModel,
    onDismiss: () -> Unit,
) {
    val container = appContainer()
    val photoStore = remember { container.photoStore }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var day by remember { mutableStateOf(initial?.date ?: date) }
    var paper by remember { mutableStateOf(initial?.paper ?: JournalPaper.LINED) }
    val blocks = remember {
        mutableStateListOf<JournalBlock>().apply { addAll(initial?.blocks.orEmpty()) }
    }
    val importedIds = remember { mutableStateListOf<String>() }
    var activeTextId by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDrawing by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    fun updateBlock(id: String, transform: (JournalBlock) -> JournalBlock) {
        val index = blocks.indexOfFirst { it.id == id }
        if (index >= 0) blocks[index] = transform(blocks[index])
    }

    fun removeBlock(id: String) {
        val index = blocks.indexOfFirst { it.id == id }
        if (index < 0) return
        val block = blocks.removeAt(index)
        val media = listOf(block.mediaId, block.thumbId).firstOrNull { it.isNotBlank() }
        if (media != null && importedIds.remove(media)) {
            viewModel.discardMedia(listOf(media))
        }
        if (activeTextId == id) activeTextId = null
    }

    fun addBlock(block: JournalBlock) {
        blocks += block.copy(id = UUID.randomUUID().toString())
        if (block.kind == JournalBlockKind.TEXT) activeTextId = blocks.last().id
    }

    fun dismissWithoutSaving() {
        if (!saved) viewModel.discardMedia(importedIds.toList())
        onDismiss()
    }

    fun save() {
        saved = true
        viewModel.saveJournalPage(
            JournalPage(
                id = initial?.id.orEmpty(),
                date = day,
                title = title.trim(),
                paper = paper,
                blocks = blocks.toList(),
                createdAt = initial?.createdAt ?: 0L,
            ),
        )
        onDismiss()
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importPhoto(uri) { newId ->
                if (newId != null) {
                    importedIds += newId
                    addBlock(JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = newId))
                }
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importVideo(uri) { newId ->
                if (newId != null) {
                    importedIds += newId
                    addBlock(
                        JournalBlock(
                            kind = JournalBlockKind.VIDEO,
                            mediaId = newId,
                            thumbId = photoStore.thumbnailId(newId),
                            widthFraction = 0.9f,
                        ),
                    )
                }
            }
        }
    }

    Dialog(
        onDismissRequest = ::dismissWithoutSaving,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(JOURNAL_EDITOR_TEST_TAG)
                .background(MaterialTheme.colorScheme.background)
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (initial == null) R.string.journal_new_page else R.string.journal_edit_page,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = ::dismissWithoutSaving) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = ::save, shape = RoundedCornerShape(16.dp)) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.journal_page_title_label)) },
                    placeholder = { Text(stringResource(R.string.journal_page_title_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PickerChip(
                        icon = Icons.Filled.CalendarMonth,
                        text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(day)),
                        onClick = { showDatePicker = true },
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }

                Text(
                    text = stringResource(R.string.journal_paper_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paper == JournalPaper.PLAIN,
                        onClick = { paper = JournalPaper.PLAIN },
                        label = { Text(stringResource(R.string.journal_paper_plain)) },
                    )
                    FilterChip(
                        selected = paper == JournalPaper.LINED,
                        onClick = { paper = JournalPaper.LINED },
                        label = { Text(stringResource(R.string.journal_paper_lined)) },
                    )
                    FilterChip(
                        selected = paper == JournalPaper.DOTTED,
                        onClick = { paper = JournalPaper.DOTTED },
                        label = { Text(stringResource(R.string.journal_paper_dotted)) },
                    )
                }

                val activeText = blocks.firstOrNull { it.id == activeTextId && it.kind == JournalBlockKind.TEXT }
                if (activeText != null) {
                    TextToolbar(
                        block = activeText,
                        onChange = { transform -> updateBlock(activeText.id, transform) },
                        onDelete = { removeBlock(activeText.id) },
                    )
                }

                blocks.forEach { block ->
                    key(block.id) {
                        when (block.kind) {
                            JournalBlockKind.TEXT -> TextBlockEditor(
                                block = block,
                                active = block.id == activeTextId,
                                onFocus = { activeTextId = block.id },
                                onChange = { transform -> updateBlock(block.id, transform) },
                                onDelete = { removeBlock(block.id) },
                            )

                            JournalBlockKind.PHOTO -> MediaBlockEditor(
                                block = block,
                                onChange = { transform -> updateBlock(block.id, transform) },
                                onDelete = { removeBlock(block.id) },
                            )

                            JournalBlockKind.VIDEO -> MediaBlockEditor(
                                block = block,
                                onChange = { transform -> updateBlock(block.id, transform) },
                                onDelete = { removeBlock(block.id) },
                                allowRotation = false,
                            )

                            JournalBlockKind.DRAWING -> MediaBlockEditor(
                                block = block,
                                onChange = { transform -> updateBlock(block.id, transform) },
                                onDelete = { removeBlock(block.id) },
                                allowRotation = true,
                                allowShadow = false,
                            )
                        }
                    }
                }

                if (blocks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.journal_page_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = stringResource(R.string.journal_new_page),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FilledTonalButton(
                        onClick = { addBlock(JournalBlock(kind = JournalBlockKind.TEXT)) },
                    ) {
                        Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.journal_add_text))
                    }
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.journal_add_photo))
                    }
                    FilledTonalButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                            )
                        },
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.journal_add_video))
                    }
                    FilledTonalButton(onClick = { showDrawing = true }) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.journal_add_drawing))
                    }
                }

                if (initial != null) {
                    TextButton(
                        onClick = {
                            saved = true
                            viewModel.deleteJournalPage(initial.id)
                            onDismiss()
                        },
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.journal_delete_page),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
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

    if (showDrawing) {
        JournalDrawingDialog(
            onDone = { bitmap ->
                showDrawing = false
                viewModel.saveDrawing(bitmap) { newId ->
                    if (newId != null) {
                        importedIds += newId
                        addBlock(
                            JournalBlock(
                                kind = JournalBlockKind.DRAWING,
                                mediaId = newId,
                                widthFraction = 0.8f,
                            ),
                        )
                    }
                }
            },
            onDismiss = { showDrawing = false },
        )
    }
}

@Composable
private fun TextBlockEditor(
    block: JournalBlock,
    active: Boolean,
    onFocus: () -> Unit,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
    onDelete: () -> Unit,
) {
    OutlinedTextField(
        value = block.text,
        onValueChange = { text -> onChange { it.copy(text = text) } },
        placeholder = { Text(stringResource(R.string.journal_text_hint)) },
        textStyle = journalTextStyle(block),
        minLines = 3,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) onFocus() }
            .border(
                width = if (active) 1.5.dp else 0.dp,
                color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(18.dp),
            ),
        trailingIcon = {
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.journal_remove_block),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}

@Composable
private fun TextToolbar(
    block: JournalBlock,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JournalFont.entries.forEach { font ->
                    FilterChip(
                        selected = block.font == font,
                        onClick = { onChange { it.copy(font = font) } },
                        label = { Text(fontLabel(font)) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    onChange { it.copy(fontSize = (it.fontSize - 2).coerceAtLeast(10)) }
                }) {
                    Icon(Icons.Filled.Remove, contentDescription = null)
                }
                Text(
                    text = PersianDigits.toPersian(block.fontSize),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = {
                    onChange { it.copy(fontSize = (it.fontSize + 2).coerceAtMost(48)) }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                }
                ToolButton(active = block.bold, onClick = { onChange { it.copy(bold = !it.bold) } }) {
                    Icon(Icons.Filled.FormatBold, contentDescription = stringResource(R.string.journal_bold))
                }
                ToolButton(active = block.italic, onClick = { onChange { it.copy(italic = !it.italic) } }) {
                    Icon(Icons.Filled.FormatItalic, contentDescription = stringResource(R.string.journal_italic))
                }
                ToolButton(active = block.underline, onClick = { onChange { it.copy(underline = !it.underline) } }) {
                    Icon(Icons.Filled.FormatUnderlined, contentDescription = stringResource(R.string.journal_underline))
                }
                ToolButton(
                    active = block.align == JournalAlign.START,
                    onClick = { onChange { it.copy(align = JournalAlign.START) } },
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.FormatAlignLeft,
                        contentDescription = stringResource(R.string.journal_align_start),
                    )
                }
                ToolButton(
                    active = block.align == JournalAlign.CENTER,
                    onClick = { onChange { it.copy(align = JournalAlign.CENTER) } },
                ) {
                    Icon(
                        Icons.Filled.FormatAlignCenter,
                        contentDescription = stringResource(R.string.journal_align_center),
                    )
                }
                ToolButton(
                    active = block.align == JournalAlign.END,
                    onClick = { onChange { it.copy(align = JournalAlign.END) } },
                ) {
                    Icon(
                        Icons.Filled.FormatAlignRight,
                        contentDescription = stringResource(R.string.journal_align_end),
                    )
                }
                FilterChip(
                    selected = block.direction == JournalDirection.RTL,
                    onClick = {
                        onChange {
                            it.copy(
                                direction = if (it.direction == JournalDirection.RTL) {
                                    JournalDirection.LTR
                                } else {
                                    JournalDirection.RTL
                                },
                            )
                        }
                    },
                    label = {
                        Text(
                            if (block.direction == JournalDirection.RTL) {
                                stringResource(R.string.journal_direction_rtl)
                            } else {
                                stringResource(R.string.journal_direction_ltr)
                            },
                        )
                    },
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.journal_remove_block),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.journal_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                JournalInkColors.forEach { ink ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(ink))
                            .border(
                                width = if (block.color == ink) 3.dp else 1.dp,
                                color = if (block.color == ink) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            )
                            .clickable { onChange { it.copy(color = ink) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolButton(active: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier.size(40.dp),
    ) {
        Box(modifier = Modifier.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun MediaBlockEditor(
    block: JournalBlock,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
    onDelete: () -> Unit,
    allowRotation: Boolean = true,
    allowShadow: Boolean = true,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        when (block.kind) {
                            JournalBlockKind.PHOTO -> R.string.journal_add_photo
                            JournalBlockKind.VIDEO -> R.string.journal_add_video
                            else -> R.string.journal_drawing_title
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.journal_remove_block),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(block.widthFraction)
                        .graphicsLayer { rotationZ = block.rotation }
                        .then(
                            if (block.shadow && allowShadow) {
                                Modifier.background(Color.White, RoundedCornerShape(4.dp))
                            } else {
                                Modifier
                            },
                        )
                        .padding(if (block.shadow && allowShadow) 6.dp else 0.dp),
                ) {
                    PhotoImage(
                        photoId = when (block.kind) {
                            JournalBlockKind.VIDEO -> block.thumbId
                            else -> block.mediaId
                        },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        corner = 4.dp,
                        contentDescription = stringResource(R.string.journal_photo_of_page),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        showBackground = block.kind != JournalBlockKind.DRAWING,
                    )
                }
            }

            Text(
                text = stringResource(R.string.journal_width),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = block.widthFraction,
                onValueChange = { value -> onChange { it.copy(widthFraction = value) } },
                valueRange = 0.35f..1f,
            )

            if (allowRotation) {
                Text(
                    text = stringResource(R.string.journal_rotation),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = block.rotation,
                    onValueChange = { value -> onChange { it.copy(rotation = value) } },
                    valueRange = -30f..30f,
                )
            }

            if (allowShadow) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.journal_shadow),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = block.shadow,
                        onCheckedChange = { value -> onChange { it.copy(shadow = value) } },
                    )
                }
            }

            if (block.kind == JournalBlockKind.PHOTO || block.kind == JournalBlockKind.VIDEO) {
                OutlinedTextField(
                    value = block.caption,
                    onValueChange = { value -> onChange { it.copy(caption = value) } },
                    label = { Text(stringResource(R.string.journal_caption_label)) },
                    placeholder = { Text(stringResource(R.string.journal_caption_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun fontLabel(font: JournalFont): String = when (font) {
    JournalFont.VAZIR -> stringResource(R.string.journal_font_vazir)
    JournalFont.LALEZAR -> stringResource(R.string.journal_font_lalezar)
    JournalFont.AREF -> stringResource(R.string.journal_font_aref)
}
