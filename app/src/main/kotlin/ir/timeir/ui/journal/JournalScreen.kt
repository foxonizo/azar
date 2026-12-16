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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appContainer
import ir.timeir.di.appViewModel
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalDirection
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.ui.components.PhotoImage
import ir.timeir.ui.planner.PlannerViewModel
import ir.timeir.ui.theme.Vazirmatn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/** Test tag of the journal screen (used by the screenshot/UI tests). */
const val JOURNAL_SCREEN_TEST_TAG = "journal-screen"

/** Test tag of the "new page" button. */
const val JOURNAL_ADD_PAGE_TEST_TAG = "journal-add-page"

/** Test tag of the inline free document editor area. */
const val JOURNAL_EDITOR_TEST_TAG = "journal-editor"

/** Test tag of the "add item" button. */
const val JOURNAL_ADD_ITEM_TEST_TAG = "journal-add-item"

/** Test tag of the insert-item bottom sheet. */
const val JOURNAL_INSERT_SHEET_TEST_TAG = "journal-insert-sheet"

/** Test tag of the divider insert option in the bottom sheet. */
const val JOURNAL_INSERT_DIVIDER_TEST_TAG = "journal-insert-divider"

/** Test tag of a text-style insert option in the bottom sheet. */
fun journalInsertOptionTestTag(style: JournalBlockStyle): String = "journal-insert-${style.name}"

private val JournalInkColors = listOf(
    0xFF2B2740,
    0xFF6D5DF6,
    0xFFE85C86,
    0xFF1B8A63,
    0xFFB26B00,
    0xFF1F5FAF,
)

/** Highlight/marker palette; 0 means no highlight. */
private val JournalHighlightColors = listOf(
    0L,
    0xFFFFF3B0,
    0xFFFFD6E0,
    0xFFD7F5E3,
    0xFFDCEBFF,
    0xFFE8E0FF,
)

private const val PaperInk = 0xFF2B2740
private const val PaperMuted = 0xFF7C7791

private sealed interface JournalDocItem {
    val key: String
    data class Text(val block: JournalBlock, val number: Int? = null) : JournalDocItem {
        override val key: String get() = "text-${block.id}"
    }
    data class MediaGroup(val blocks: List<JournalBlock>) : JournalDocItem {
        override val key: String get() = "media-${blocks.first().id}"
    }
    data class Divider(val block: JournalBlock) : JournalDocItem {
        override val key: String get() = "divider-${block.id}"
    }
}

private fun isMedia(kind: JournalBlockKind): Boolean =
    kind == JournalBlockKind.PHOTO || kind == JournalBlockKind.VIDEO || kind == JournalBlockKind.DRAWING

/**
 * Groups consecutive media blocks into one automatic gallery and assigns
 * running numbers to consecutive NUMBERED blocks.
 */
private fun buildJournalDocItems(blocks: List<JournalBlock>): List<JournalDocItem> {
    val items = ArrayList<JournalDocItem>()
    var index = 0
    var number = 0
    while (index < blocks.size) {
        val block = blocks[index]
        if (isMedia(block.kind)) {
            val group = ArrayList<JournalBlock>()
            while (index < blocks.size && isMedia(blocks[index].kind)) {
                group += blocks[index]
                index++
            }
            items += JournalDocItem.MediaGroup(group)
            number = 0
            continue
        }
        when (block.kind) {
            JournalBlockKind.TEXT -> {
                if (block.style == JournalBlockStyle.NUMBERED) {
                    number += 1
                    items += JournalDocItem.Text(block, number)
                } else {
                    number = 0
                    items += JournalDocItem.Text(block)
                }
            }
            JournalBlockKind.DIVIDER -> {
                number = 0
                items += JournalDocItem.Divider(block)
            }
            else -> Unit
        }
        index++
    }
    return items
}

/**
 * The memories section as a free notebook page: a single flowing document per
 * page where items (text styles, checklists, quotes, photos, videos, drawings,
 * dividers) are added from one button and the app automatically chooses the
 * layout (media becomes an adaptive collage, text gets Word-like styles).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(
    date: LocalDate,
    onBack: () -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val container = appContainer()
    val photoStore = remember { container.photoStore }
    val data by viewModel.data.collectAsState()
    val pages = remember(data, date) { PlannerQueries.journalPagesOn(data, date) }

    val emptyDraft = remember(date) {
        JournalPage(
            id = UUID.randomUUID().toString(),
            date = date,
            title = "",
            paper = JournalPaper.LINED,
        )
    }
    var working by remember(date) { mutableStateOf<JournalPage?>(null) }
    var lastSaved by remember(date) { mutableStateOf<JournalPage?>(null) }
    var activeTextId by remember(date) { mutableStateOf<String?>(null) }
    var pendingFocusId by remember(date) { mutableStateOf<String?>(null) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showDrawing by remember { mutableStateOf(false) }
    var mediaToEditId by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val importedMedia = remember(date) { mutableStateListOf<String>() }

    val repoFirst = pages.firstOrNull()
    val current: JournalPage = working ?: repoFirst ?: emptyDraft

    fun updateCurrent(transform: (JournalPage) -> JournalPage) {
        val base = working ?: repoFirst ?: emptyDraft
        working = transform(base).copy(updatedAt = System.currentTimeMillis())
    }

    fun saveNow(snapshot: JournalPage?) {
        val page = snapshot ?: return
        val existing = pages.any { it.id == page.id }
        val hasContent = page.title.isNotBlank() || page.blocks.isNotEmpty()
        if ((hasContent || existing) && page != lastSaved) {
            lastSaved = page
            viewModel.saveJournalPage(page)
        }
    }

    // Debounced auto-save: edits persist automatically without a separate save
    // step, like modern notebook apps.
    val snapshot = working
    LaunchedEffect(snapshot) {
        val page = snapshot ?: return@LaunchedEffect
        if (page == lastSaved) return@LaunchedEffect
        val existing = pages.any { it.id == page.id }
        val hasContent = page.title.isNotBlank() || page.blocks.isNotEmpty()
        if (!hasContent && !existing) return@LaunchedEffect
        val sameAsRepo = pages.firstOrNull { it.id == page.id } == page
        if (sameAsRepo) {
            lastSaved = page
            return@LaunchedEffect
        }
        delay(450)
        lastSaved = page
        viewModel.saveJournalPage(page)
    }

    val chipPages = remember(pages, working) {
        val w = working
        when {
            w == null -> pages
            pages.any { it.id == w.id } -> pages.map { if (it.id == w.id) w else it }
            w.title.isNotBlank() || w.blocks.isNotEmpty() -> pages + w
            else -> pages
        }
    }

    fun switchToPage(page: JournalPage) {
        saveNow(working)
        working = page
        activeTextId = null
        pendingFocusId = null
        showInsertSheet = false
    }

    fun addBlock(block: JournalBlock, focusText: Boolean = false) {
        val id = UUID.randomUUID().toString()
        val withId = block.copy(id = id)
        updateCurrent { it.copy(blocks = it.blocks + withId) }
        if (block.kind == JournalBlockKind.TEXT) {
            activeTextId = id
            if (focusText) pendingFocusId = id
        }
    }

    fun updateBlock(id: String, transform: (JournalBlock) -> JournalBlock) {
        updateCurrent { page ->
            page.copy(blocks = page.blocks.map { if (it.id == id) transform(it) else it })
        }
    }

    fun removeBlock(id: String) {
        val page = current
        val block = page.blocks.firstOrNull { it.id == id } ?: return
        updateCurrent { it.copy(blocks = it.blocks.filterNot { b -> b.id == id }) }
        if (activeTextId == id) activeTextId = null
        if (mediaToEditId == id) mediaToEditId = null
        val media = listOf(block.mediaId, block.thumbId).filter { it.isNotBlank() }
        if (media.isNotEmpty() && media.any { importedMedia.contains(it) }) {
            viewModel.discardMedia(media)
            importedMedia.removeAll(media.toSet())
        }
    }

    fun finish() {
        saveNow(working)
        onBack()
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importPhoto(uri) { newId ->
                if (newId != null) {
                    importedMedia += newId
                    addBlock(
                        JournalBlock(
                            kind = JournalBlockKind.PHOTO,
                            mediaId = newId,
                            color = PaperInk,
                            widthFraction = 1f,
                            rotation = 0f,
                            shadow = false,
                        ),
                    )
                }
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importVideo(uri) { newId ->
                if (newId != null) {
                    importedMedia += newId
                    addBlock(
                        JournalBlock(
                            kind = JournalBlockKind.VIDEO,
                            mediaId = newId,
                            thumbId = photoStore.thumbnailId(newId),
                            color = PaperInk,
                            widthFraction = 1f,
                            rotation = 0f,
                            shadow = false,
                        ),
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(JOURNAL_SCREEN_TEST_TAG)
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::finish) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.journal_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = DateFormatters.jalaliWithWeekday(ir.timeir.domain.calendar.JalaliDate.fromGregorian(date)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    switchToPage(
                        JournalPage(
                            id = UUID.randomUUID().toString(),
                            date = date,
                            title = "",
                            paper = JournalPaper.LINED,
                        ),
                    )
                },
                modifier = Modifier.testTag(JOURNAL_ADD_PAGE_TEST_TAG),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.journal_new_page))
            }
            if (pages.any { it.id == current.id }) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.journal_delete_page),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (chipPages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chipPages.forEachIndexed { index, page ->
                    FilterChip(
                        selected = page.id == current.id,
                        onClick = { switchToPage(page) },
                        label = {
                            Text(
                                text = page.title.ifBlank {
                                    stringResource(
                                        R.string.journal_page_label,
                                        PersianDigits.toPersian(index + 1),
                                    )
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.widthIn(max = 170.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            val items = remember(current.blocks) { buildJournalDocItems(current.blocks) }
            JournalSheet(
                paper = current.paper,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag(JOURNAL_EDITOR_TEST_TAG),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BasicTextField(
                        value = current.title,
                        onValueChange = { value -> updateCurrent { it.copy(title = value) } },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = Vazirmatn,
                            fontWeight = FontWeight.Bold,
                            color = Color(PaperInk),
                        ),
                        cursorBrush = SolidColor(Color(0xFF6D5DF6)),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box {
                                if (current.title.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.journal_page_title_placeholder),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = Vazirmatn,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(PaperMuted).copy(alpha = 0.65f),
                                        ),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (items.isEmpty()) {
                        Text(
                            text = stringResource(R.string.journal_free_empty_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Vazirmatn),
                            color = Color(PaperMuted),
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    }

                    items.forEach { item ->
                        key(item.key) {
                            when (item) {
                                is JournalDocItem.Text -> {
                                    val block = item.block
                                    TextBlockEditor(
                                        block = block,
                                        number = item.number,
                                        active = block.id == activeTextId,
                                        autoFocus = block.id == pendingFocusId,
                                        onFocused = {
                                            activeTextId = block.id
                                            if (pendingFocusId == block.id) pendingFocusId = null
                                        },
                                        onChange = { transform -> updateBlock(block.id, transform) },
                                    )
                                }
                                is JournalDocItem.MediaGroup -> {
                                    AutoMediaGallery(
                                        blocks = item.blocks,
                                        onDelete = { block -> removeBlock(block.id) },
                                        onEdit = { block -> mediaToEditId = block.id },
                                    )
                                }
                                is JournalDocItem.Divider -> {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        color = Color(0xFF6D5DF6).copy(alpha = 0.35f),
                                        thickness = 1.5.dp,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }

        val activeText = current.blocks.firstOrNull { it.id == activeTextId && it.kind == JournalBlockKind.TEXT }
        if (activeText != null) {
            JournalTextToolbar(
                block = activeText,
                onChange = { transform -> updateBlock(activeText.id, transform) },
                onDelete = { removeBlock(activeText.id) },
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { showInsertSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag(JOURNAL_ADD_ITEM_TEST_TAG),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_add_item), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showInsertSheet) {
        InsertItemSheet(
            onDismiss = { showInsertSheet = false },
            onAddText = { style ->
                val (size, bold, italic) = when (style) {
                    JournalBlockStyle.TITLE -> Triple(26, true, false)
                    JournalBlockStyle.SUBTITLE -> Triple(21, true, false)
                    JournalBlockStyle.QUOTE -> Triple(17, false, true)
                    JournalBlockStyle.BULLET, JournalBlockStyle.NUMBERED, JournalBlockStyle.CHECKLIST -> Triple(17, false, false)
                    JournalBlockStyle.BODY -> Triple(18, false, false)
                }
                showInsertSheet = false
                addBlock(
                    JournalBlock(
                        kind = JournalBlockKind.TEXT,
                        style = style,
                        text = "",
                        fontSize = size,
                        bold = bold,
                        italic = italic,
                        color = PaperInk,
                    ),
                    focusText = true,
                )
            },
            onAddDivider = {
                showInsertSheet = false
                addBlock(JournalBlock(kind = JournalBlockKind.DIVIDER))
            },
            onAddPhoto = {
                showInsertSheet = false
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAddVideo = {
                showInsertSheet = false
                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onAddDrawing = {
                showInsertSheet = false
                showDrawing = true
            },
        )
    }

    if (showDrawing) {
        JournalDrawingDialog(
            onDone = { bitmap ->
                showDrawing = false
                viewModel.saveDrawing(bitmap) { newId ->
                    if (newId != null) {
                        importedMedia += newId
                        addBlock(
                            JournalBlock(
                                kind = JournalBlockKind.DRAWING,
                                mediaId = newId,
                                color = PaperInk,
                                widthFraction = 1f,
                                rotation = 0f,
                                shadow = false,
                            ),
                        )
                    }
                }
            },
            onDismiss = { showDrawing = false },
        )
    }

    val mediaBlock = mediaToEditId?.let { id -> current.blocks.firstOrNull { it.id == id } }
    if (mediaBlock != null) {
        MediaEditSheet(
            block = mediaBlock,
            onCaptionChange = { caption -> updateBlock(mediaBlock.id, { it.copy(caption = caption) }) },
            onDelete = { removeBlock(mediaBlock.id) },
            onDismiss = { mediaToEditId = null },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.journal_delete_confirm_title)) },
            text = { Text(stringResource(R.string.journal_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteJournalPage(current.id)
                    working = null
                    lastSaved = null
                    activeTextId = null
                }) {
                    Text(stringResource(R.string.journal_delete_page), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InsertItemSheet(
    onDismiss: () -> Unit,
    onAddText: (JournalBlockStyle) -> Unit,
    onAddDivider: () -> Unit,
    onAddPhoto: () -> Unit,
    onAddVideo: () -> Unit,
    onAddDrawing: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag(JOURNAL_INSERT_SHEET_TEST_TAG),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.journal_insert_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.journal_insert_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val textStyles = listOf(
                    JournalBlockStyle.BODY to R.string.journal_add_text,
                    JournalBlockStyle.TITLE to R.string.journal_add_heading,
                    JournalBlockStyle.SUBTITLE to R.string.journal_add_subheading,
                    JournalBlockStyle.QUOTE to R.string.journal_add_quote,
                    JournalBlockStyle.BULLET to R.string.journal_add_bullet,
                    JournalBlockStyle.NUMBERED to R.string.journal_add_numbered,
                    JournalBlockStyle.CHECKLIST to R.string.journal_add_checklist,
                )
                textStyles.forEach { (style, label) ->
                    FilledTonalButton(
                        onClick = { onAddText(style) },
                        modifier = Modifier.testTag(journalInsertOptionTestTag(style)),
                    ) {
                        Text(stringResource(label))
                    }
                }
                FilledTonalButton(
                    onClick = onAddDivider,
                    modifier = Modifier.testTag(JOURNAL_INSERT_DIVIDER_TEST_TAG),
                ) {
                    Text(stringResource(R.string.journal_add_divider))
                }
                FilledTonalButton(onClick = onAddPhoto) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_add_photo))
                }
                FilledTonalButton(onClick = onAddVideo) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_add_video))
                }
                FilledTonalButton(onClick = onAddDrawing) {
                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_add_drawing))
                }
            }
        }
    }
}

@Composable
private fun TextBlockEditor(
    block: JournalBlock,
    number: Int?,
    active: Boolean,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
) {
    val focusRequester = remember(block.id) { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    val style = journalTextStyle(block)
    val placeholder = stringResource(
        when (block.style) {
            JournalBlockStyle.TITLE -> R.string.journal_placeholder_title
            JournalBlockStyle.SUBTITLE -> R.string.journal_placeholder_subtitle
            JournalBlockStyle.QUOTE -> R.string.journal_placeholder_quote
            JournalBlockStyle.CHECKLIST -> R.string.journal_placeholder_checklist
            JournalBlockStyle.BULLET, JournalBlockStyle.NUMBERED -> R.string.journal_placeholder_list
            JournalBlockStyle.BODY -> R.string.journal_text_hint
        },
    )
    val highlight = if (block.highlight != 0L) Color(block.highlight) else Color.Transparent

    val inner: @Composable () -> Unit = {
        BasicTextField(
            value = block.text,
            onValueChange = { text -> onChange { it.copy(text = text) } },
            textStyle = style,
            cursorBrush = SolidColor(Color(0xFF6D5DF6)),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused) onFocused() },
            decorationBox = { field ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(highlight)
                        .padding(horizontal = 2.dp, vertical = 1.dp),
                ) {
                    if (block.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = style.copy(color = Color(PaperMuted).copy(alpha = 0.7f)),
                        )
                    }
                    field()
                }
            },
        )
    }

    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .border(
            width = if (active) 1.dp else 0.dp,
            color = if (active) Color(0xFF6D5DF6).copy(alpha = 0.55f) else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
        )
        .padding(horizontal = 4.dp, vertical = 3.dp)

    when (block.style) {
        JournalBlockStyle.QUOTE -> {
            Row(
                modifier = rowModifier
                    .height(IntrinsicSize.Min)
                    .background(Color(0xFF6D5DF6).copy(alpha = 0.06f), RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFE85C86)),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) { inner() }
            }
        }
        JournalBlockStyle.BULLET -> ListRow(rowModifier, marker = "•", inner)
        JournalBlockStyle.NUMBERED -> ListRow(
            rowModifier,
            marker = PersianDigits.toPersian(number ?: 1) + ".",
            inner,
        )
        JournalBlockStyle.CHECKLIST -> {
            Row(
                modifier = rowModifier.padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                val checked = block.checked
                Box(
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (checked) Color(0xFF6D5DF6) else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (checked) Color(0xFF6D5DF6) else Color(0xFF8F89A8),
                            shape = RoundedCornerShape(7.dp),
                        )
                        .clickable { onChange { it.copy(checked = !it.checked) } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) { inner() }
            }
        }
        else -> Box(modifier = rowModifier) { inner() }
    }
}

@Composable
private fun ListRow(
    modifier: Modifier,
    marker: String,
    inner: @Composable () -> Unit,
) {
    Row(modifier = modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = marker,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF6D5DF6),
            modifier = Modifier.widthIn(min = 24.dp).padding(top = 1.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier.weight(1f)) { inner() }
    }
}

@Composable
private fun AutoMediaGallery(
    blocks: List<JournalBlock>,
    onDelete: (JournalBlock) -> Unit,
    onEdit: (JournalBlock) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            blocks.size == 1 -> {
                MediaCell(
                    block = blocks.first(),
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
                    onDelete = onDelete,
                    onEdit = onEdit,
                )
            }
            blocks.size == 2 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    blocks.forEach { block ->
                        MediaCell(
                            block = block,
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                            onDelete = onDelete,
                            onEdit = onEdit,
                        )
                    }
                }
            }
            else -> {
                val featured = blocks.first()
                val rest = blocks.drop(1)
                MediaCell(
                    block = featured,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    onDelete = onDelete,
                    onEdit = onEdit,
                )
                rest.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { block ->
                            MediaCell(
                                block = block,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onDelete = onDelete,
                                onEdit = onEdit,
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCell(
    block: JournalBlock,
    modifier: Modifier,
    onDelete: (JournalBlock) -> Unit,
    onEdit: (JournalBlock) -> Unit,
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .aspectRatio(
                    when {
                        block.kind == JournalBlockKind.VIDEO -> 16f / 9f
                        block.kind == JournalBlockKind.DRAWING -> 0.8f
                        else -> 1f
                    },
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (block.kind == JournalBlockKind.DRAWING) {
                        Color(0xFFF7F2EA)
                    } else {
                        Color(0xFF1D1A2D).copy(alpha = 0.06f)
                    },
                )
                .clickable { onEdit(block) },
        ) {
            val mediaId = if (block.kind == JournalBlockKind.VIDEO) block.thumbId else block.mediaId
            PhotoImage(
                photoId = mediaId,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                contentDescription = stringResource(
                    when (block.kind) {
                        JournalBlockKind.VIDEO -> R.string.journal_video_of_page
                        else -> R.string.journal_photo_of_page
                    },
                ),
                contentScale = if (block.kind == JournalBlockKind.DRAWING || block.kind == JournalBlockKind.VIDEO) {
                    androidx.compose.ui.layout.ContentScale.Fit
                } else {
                    androidx.compose.ui.layout.ContentScale.Crop
                },
                showBackground = block.kind != JournalBlockKind.DRAWING,
            )
            if (block.kind == JournalBlockKind.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.journal_play_video),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { onDelete(block) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.journal_remove_block),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (block.caption.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = block.caption,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = Vazirmatn),
                color = Color(PaperInk).copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaEditSheet(
    block: JournalBlock,
    onCaptionChange: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var playing by remember(block.id) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.journal_media_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            PhotoImage(
                photoId = if (block.kind == JournalBlockKind.VIDEO) block.thumbId else block.mediaId,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = block.kind == JournalBlockKind.VIDEO) { playing = true },
                corner = 18.dp,
                contentDescription = stringResource(R.string.journal_photo_of_page),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                showBackground = block.kind != JournalBlockKind.DRAWING,
            )
            if (block.kind == JournalBlockKind.VIDEO) {
                FilledTonalButton(onClick = { playing = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_play_video))
                }
            }
            OutlinedTextField(
                value = block.caption,
                onValueChange = onCaptionChange,
                label = { Text(stringResource(R.string.journal_caption_label)) },
                placeholder = { Text(stringResource(R.string.journal_caption_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_remove_block), color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(onClick = onDismiss, shape = RoundedCornerShape(16.dp)) {
                    Text(stringResource(R.string.journal_done), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (playing) {
        JournalVideoDialog(videoId = block.mediaId, onDismiss = { playing = false })
    }
}

@Composable
private fun JournalTextToolbar(
    block: JournalBlock,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JournalBlockStyle.entries.forEach { style ->
                    FilterChip(
                        selected = block.style == style,
                        onClick = { onChange { it.copy(style = style) } },
                        label = { Text(styleLabel(style)) },
                    )
                }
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
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JournalFont.entries.forEach { font ->
                    FilterChip(
                        selected = block.font == font,
                        onClick = { onChange { it.copy(font = font) } },
                        label = { Text(fontLabel(font)) },
                    )
                }
                IconButton(onClick = {
                    onChange { it.copy(fontSize = (it.fontSize - 2).coerceAtLeast(10)) }
                }) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.journal_size_label))
                }
                Text(
                    text = PersianDigits.toPersian(block.fontSize),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = {
                    onChange { it.copy(fontSize = (it.fontSize + 2).coerceAtMost(48)) }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.journal_size_label))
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
                ToolButton(active = block.strike, onClick = { onChange { it.copy(strike = !it.strike) } }) {
                    Icon(
                        Icons.Filled.FormatStrikethrough,
                        contentDescription = stringResource(R.string.journal_strike),
                    )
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
                    Swatch(
                        color = ink,
                        selected = block.color == ink,
                        onClick = { onChange { it.copy(color = ink) } },
                    )
                }
                Text(
                    text = stringResource(R.string.journal_highlight_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
                JournalHighlightColors.forEach { highlight ->
                    Swatch(
                        color = highlight,
                        selected = block.highlight == highlight,
                        onClick = { onChange { it.copy(highlight = highlight) } },
                        showNoneMark = highlight == 0L,
                    )
                }
            }
        }
    }
}

@Composable
private fun Swatch(
    color: Long,
    selected: Boolean,
    onClick: () -> Unit,
    showNoneMark: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (color == 0L) Color.Transparent else Color(color))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (showNoneMark) {
            Text(
                text = "×",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
private fun styleLabel(style: JournalBlockStyle): String = stringResource(
    when (style) {
        JournalBlockStyle.BODY -> R.string.journal_style_body
        JournalBlockStyle.TITLE -> R.string.journal_style_title
        JournalBlockStyle.SUBTITLE -> R.string.journal_style_subtitle
        JournalBlockStyle.QUOTE -> R.string.journal_style_quote
        JournalBlockStyle.BULLET -> R.string.journal_style_bullet
        JournalBlockStyle.NUMBERED -> R.string.journal_style_numbered
        JournalBlockStyle.CHECKLIST -> R.string.journal_style_checklist
    },
)

@Composable
private fun fontLabel(font: JournalFont): String = stringResource(
    when (font) {
        JournalFont.VAZIR -> R.string.journal_font_vazir
        JournalFont.LALEZAR -> R.string.journal_font_lalezar
        JournalFont.AREF -> R.string.journal_font_aref
    },
)
