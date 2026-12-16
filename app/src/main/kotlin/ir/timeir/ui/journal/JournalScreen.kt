package ir.timeir.ui.journal

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import ir.timeir.R
import ir.timeir.data.AppSettings
import ir.timeir.di.appContainer
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalDirection
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalInkStroke
import ir.timeir.domain.planner.JournalInkTool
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import android.widget.Toast

/** Test tag of the journal screen (used by the screenshot/UI tests). */
const val JOURNAL_SCREEN_TEST_TAG = "journal-screen"

/** Test tag of the inline free document editor area. */
const val JOURNAL_EDITOR_TEST_TAG = "journal-editor"

/** Test tag of the "add item" button. */
const val JOURNAL_ADD_ITEM_TEST_TAG = "journal-add-item"

/** Test tag of the insert-item bottom sheet. */
const val JOURNAL_INSERT_SHEET_TEST_TAG = "journal-insert-sheet"

/** Test tag of the divider insert option in the bottom sheet. */
const val JOURNAL_INSERT_DIVIDER_TEST_TAG = "journal-insert-divider"

/** Test tag of the quick pen button that turns the note page into a canvas. */
const val JOURNAL_DRAW_FAB_TEST_TAG = "journal-draw-fab"

/** Test tag of the page-level ink canvas overlay. */
const val JOURNAL_INK_OVERLAY_TEST_TAG = "journal-ink-overlay"

/** Test tag of the inline ink tools strip shown while drawing on the page. */
const val JOURNAL_DRAW_TOOLBAR_TEST_TAG = "journal-draw-toolbar"

/** Test tag of a media collage stage and its individual movable pictures. */
const val JOURNAL_MEDIA_STAGE_TEST_TAG = "journal-media-stage"
fun journalMediaItemTestTag(id: String): String = "journal-media-$id"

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

private val JournalHighlightColors = listOf(
    0L,
    0xFFFFF3B0,
    0xFFFFD6E0,
    0xFFD7F5E3,
    0xFFDCEBFF,
    0xFFE8E0FF,
)

private val JournalBackgrounds = listOf(
    0L,
    0xFFFFF5E1,
    0xFFF4E4C8,
    0xFFFFEFF4,
    0xFFEDF8F2,
    0xFFEEF4FF,
    0xFF23212E,
    0xFF1C2030,
)

private const val INK_ASPECT_RATIO = 1.35f

private sealed interface JournalDocItem {
    val key: String
    data class Text(val block: JournalBlock, val number: Int? = null) : JournalDocItem {
        override val key: String get() = "text-${block.id}"
    }
    data class MediaGroup(val blocks: List<JournalBlock>) : JournalDocItem {
        override val key: String get() = "media-${blocks.first().id}"
    }
    data class Ink(val block: JournalBlock) : JournalDocItem {
        override val key: String get() = "ink-${block.id}"
    }
    data class Divider(val block: JournalBlock) : JournalDocItem {
        override val key: String get() = "divider-${block.id}"
    }
}

private fun isMedia(kind: JournalBlockKind): Boolean =
    kind == JournalBlockKind.PHOTO || kind == JournalBlockKind.VIDEO || kind == JournalBlockKind.DRAWING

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
            JournalBlockKind.INK -> {
                number = 0
                items += JournalDocItem.Ink(block)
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
 * Samsung-Notes-inspired diary editor: editable title, read-only mode,
 * page templates/backgrounds, tags/folder/lock/pin actions and a free hybrid
 * document with rich text, automatic media collages and vector-ink drawings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(
    date: LocalDate,
    initialPageId: String? = null,
    startNew: Boolean = false,
    onBack: () -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val context = LocalContext.current
    val container = appContainer()
    val photoStore = remember { container.photoStore }
    val data by viewModel.data.collectAsState()
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
    val pages = remember(data, date) { PlannerQueries.journalPagesOn(data, date) }
    val allFolders = remember(data) {
        PlannerQueries.activeJournal(data).map { it.folder.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val basePage = remember(pages, initialPageId, startNew) {
        when {
            startNew -> null
            initialPageId != null -> pages.firstOrNull { it.id == initialPageId }
            else -> pages.firstOrNull()
        }
    }
    val emptyDraft = remember(date, initialPageId, startNew) {
        JournalPage(
            id = UUID.randomUUID().toString(),
            date = date,
            title = "",
            paper = JournalPaper.LINED,
        )
    }
    var working by remember(date, initialPageId, startNew) { mutableStateOf<JournalPage?>(null) }
    var lastSaved by remember(date, initialPageId, startNew) { mutableStateOf<JournalPage?>(null) }
    var activeTextId by remember { mutableStateOf<String?>(null) }
    var pendingFocusId by remember { mutableStateOf<String?>(null) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var mediaToEditId by remember { mutableStateOf<String?>(null) }
    var drawMode by remember { mutableStateOf(false) }
    var readOnly by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var templateDialog by remember { mutableStateOf(false) }
    var backgroundDialog by remember { mutableStateOf(false) }
    var folderDialog by remember { mutableStateOf(false) }
    var tagsDialog by remember { mutableStateOf(false) }
    var setPinDialog by remember { mutableStateOf(false) }
    var lockAfterPin by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    val importedMedia = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()

    val lockedBase = basePage?.takeIf { it.locked }
    var unlocked by remember(basePage?.id) {
        mutableStateOf(lockedBase == null || JournalUnlockSession.isUnlocked(lockedBase.id))
    }
    LaunchedEffect(basePage?.id, basePage?.locked) {
        val page = basePage
        if (page != null && (!page.locked || JournalUnlockSession.isUnlocked(page.id))) {
            unlocked = true
        }
    }

    val current: JournalPage = working ?: basePage ?: emptyDraft
    val currentState = rememberUpdatedState(current)
    val pageBackground = journalPageBackground(current.backgroundColor)
    val inkColor = readableInkColor(0xFF2B2740, pageBackground)
    val jalaliDate = remember(date) { JalaliDate.fromGregorian(date) }

    var inkTool by remember { mutableStateOf(JournalInkTool.PEN) }
    var inkEraser by remember { mutableStateOf(false) }
    var inkStrokeColor by remember { mutableStateOf(0xFF2B2740) }
    var inkWidth by remember { mutableFloatStateOf(0.015f) }
    var inkOpacity by remember { mutableFloatStateOf(1f) }
    var inkStroke by remember { mutableStateOf<JournalInkStroke?>(null) }
    val inkUndo = remember { mutableStateListOf<List<JournalInkStroke>>() }
    val inkRedo = remember { mutableStateListOf<List<JournalInkStroke>>() }

    fun updateCurrent(transform: (JournalPage) -> JournalPage) {
        val base = working ?: basePage ?: emptyDraft
        working = transform(base).copy(updatedAt = System.currentTimeMillis())
    }

    fun saveNow(snapshot: JournalPage?) {
        val page = snapshot ?: return
        val existing = pages.any { it.id == page.id }
        val hasContent = page.title.isNotBlank() || page.blocks.isNotEmpty() || page.ink.isNotEmpty()
        if ((hasContent || existing) && page != lastSaved && page.trashedAt == null) {
            lastSaved = page
            viewModel.saveJournalPage(page)
        }
    }

    val snapshot = working
    LaunchedEffect(snapshot) {
        val page = snapshot ?: return@LaunchedEffect
        if (page == lastSaved) return@LaunchedEffect
        val existing = pages.any { it.id == page.id }
        val hasContent = page.title.isNotBlank() || page.blocks.isNotEmpty() || page.ink.isNotEmpty()
        if (!hasContent && !existing) return@LaunchedEffect
        if (pages.firstOrNull { it.id == page.id } == page) {
            lastSaved = page
            return@LaunchedEffect
        }
        delay(450)
        lastSaved = page
        viewModel.saveJournalPage(page)
    }

    fun addBlock(block: JournalBlock, focusText: Boolean = false): String {
        val id = UUID.randomUUID().toString()
        val withId = block.copy(id = id)
        updateCurrent { it.copy(blocks = it.blocks + withId) }
        if (block.kind == JournalBlockKind.TEXT) {
            activeTextId = id
            if (focusText) pendingFocusId = id
        }
        return id
    }

    fun updateBlock(id: String, transform: (JournalBlock) -> JournalBlock) {
        updateCurrent { page ->
            page.copy(blocks = page.blocks.map { if (it.id == id) transform(it) else it })
        }
    }

    fun commitInk(newStrokes: List<JournalInkStroke>) {
        val old = currentState.value.ink
        if (old == newStrokes) return
        inkUndo.add(old)
        if (inkUndo.size > 60) inkUndo.removeAt(0)
        inkRedo.clear()
        updateCurrent { it.copy(ink = newStrokes) }
    }

    fun undoInk() {
        val previous = inkUndo.removeLastOrNull() ?: return
        inkRedo.add(currentState.value.ink)
        updateCurrent { it.copy(ink = previous) }
    }

    fun redoInk() {
        val next = inkRedo.removeLastOrNull() ?: return
        inkUndo.add(currentState.value.ink)
        updateCurrent { it.copy(ink = next) }
    }

    fun eraseInkAt(nx: Float, ny: Float) {
        val strokes = currentState.value.ink
        val kept = strokes.filterNot { stroke -> strokeIsNear(stroke, nx, ny) }
        if (kept.size != strokes.size) commitInk(kept)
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

    fun setLocked(locked: Boolean) {
        if (locked && settings.journalPin.isEmpty()) {
            lockAfterPin = true
            setPinDialog = true
        } else {
            updateCurrent { it.copy(locked = locked) }
            if (locked) JournalUnlockSession.lock(current.id) else JournalUnlockSession.unlock(current.id)
        }
    }

    fun exportAs(format: JournalExportFormat) {
        if (exporting) return
        exporting = true
        val target = current
        Toast.makeText(context, context.getString(R.string.journal_exporting), Toast.LENGTH_SHORT).show()
        scope.launch {
            val file = exportJournalNote(context, target, photoStore, format)
            exporting = false
            if (file != null) {
                shareJournalExport(context, file, format)
            } else {
                Toast.makeText(context, context.getString(R.string.journal_export_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shareText() {
        val text = buildNoteShareText(current)
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, current.title.ifBlank { DateFormatters.jalaliWithWeekday(jalaliDate) })
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(android.content.Intent.createChooser(intent, context.getString(R.string.journal_share))) }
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
                            color = 0xFF2B2740,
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
                            color = 0xFF2B2740,
                            widthFraction = 1f,
                            rotation = 0f,
                            shadow = false,
                        ),
                    )
                }
            }
        }
    }

    val gatedPage = lockedBase?.takeIf { !unlocked }
    if (gatedPage != null) {
        LockedNoteGate(
            page = gatedPage,
            expectedPin = settings.journalPin,
            inkColor = inkColor,
            background = pageBackground,
            date = date,
            onBack = onBack,
            onUnlocked = {
                JournalUnlockSession.unlock(gatedPage.id)
                unlocked = true
            },
        )
        return
    }

    BackHandler { finish() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(JOURNAL_SCREEN_TEST_TAG)
            .background(pageBackground)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::finish) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = inkColor)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.journal_note_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = inkColor,
                )
                Text(
                    text = DateFormatters.jalaliWithWeekday(jalaliDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = inkColor.copy(alpha = 0.65f),
                    maxLines = 1,
                )
            }
            if (!readOnly) {
                IconButton(
                    onClick = {
                        inkStroke = null
                        drawMode = false
                        showInsertSheet = true
                    },
                    modifier = Modifier.testTag(JOURNAL_ADD_ITEM_TEST_TAG),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.journal_add_item), tint = inkColor)
                }
            }
            IconButton(onClick = {
                if (!readOnly) {
                    inkStroke = null
                    drawMode = false
                }
                readOnly = !readOnly
            }) {
                Icon(
                    imageVector = if (readOnly) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = stringResource(
                        if (readOnly) R.string.journal_read_mode_exit else R.string.journal_read_mode,
                    ),
                    tint = inkColor,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.journal_more), tint = inkColor)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_menu_template)) },
                        onClick = { menuOpen = false; templateDialog = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_menu_background)) },
                        onClick = { menuOpen = false; backgroundDialog = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_menu_folder)) },
                        onClick = { menuOpen = false; folderDialog = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_menu_tags)) },
                        onClick = { menuOpen = false; tagsDialog = true },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (current.favorite) R.string.journal_action_unfavorite else R.string.journal_action_favorite))
                        },
                        onClick = {
                            menuOpen = false
                            updateCurrent { it.copy(favorite = !it.favorite) }
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (current.pinned) R.string.journal_action_unpin else R.string.journal_action_pin))
                        },
                        onClick = {
                            menuOpen = false
                            updateCurrent { it.copy(pinned = !it.pinned) }
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (current.locked) R.string.journal_action_unlock else R.string.journal_action_lock))
                        },
                        onClick = {
                            menuOpen = false
                            setLocked(!current.locked)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_share)) },
                        onClick = { menuOpen = false; shareText() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_export_image)) },
                        enabled = !exporting,
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                        onClick = { menuOpen = false; exportAs(JournalExportFormat.PNG) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_export_pdf)) },
                        enabled = !exporting,
                        leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                        onClick = { menuOpen = false; exportAs(JournalExportFormat.PDF) },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.journal_action_delete), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuOpen = false
                            val saved = pages.any { it.id == current.id }
                            working = null
                            if (saved) viewModel.trashJournalPage(current.id)
                            onBack()
                        },
                    )
                }
            }
        }

        if (!readOnly && !drawMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = {
                        activeTextId = null
                        pendingFocusId = null
                        inkStroke = null
                        inkUndo.clear()
                        inkRedo.clear()
                        drawMode = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag(JOURNAL_DRAW_FAB_TEST_TAG),
                ) {
                    Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.journal_draw_button), fontWeight = FontWeight.Bold)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
        ) {
            val items = remember(current.blocks) { buildJournalDocItems(current.blocks) }
            JournalSheet(
                paper = current.paper,
                backgroundColor = current.backgroundColor,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag(JOURNAL_EDITOR_TEST_TAG),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BasicTextField(
                        value = current.title,
                        onValueChange = { value -> updateCurrent { it.copy(title = value) } },
                        enabled = !readOnly,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = Vazirmatn,
                            fontWeight = FontWeight.Bold,
                            color = inkColor,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box {
                                if (current.title.isEmpty()) {
                                    Text(
                                        text = DateFormatters.jalaliWithWeekday(jalaliDate),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = Vazirmatn,
                                            fontWeight = FontWeight.Bold,
                                            color = inkColor.copy(alpha = 0.5f),
                                        ),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    if (current.title.isNotBlank()) {
                        Text(
                            text = DateFormatters.jalaliWithWeekday(jalaliDate),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Vazirmatn),
                            color = inkColor.copy(alpha = 0.55f),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    if (items.isEmpty()) {
                        Text(
                            text = stringResource(R.string.journal_free_empty_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Vazirmatn),
                            color = inkColor.copy(alpha = 0.65f),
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
                                        active = block.id == activeTextId && !readOnly,
                                        readOnly = readOnly,
                                        pageBackground = pageBackground,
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
                                        readOnly = readOnly,
                                        pageBackground = pageBackground,
                                        onDelete = { block -> removeBlock(block.id) },
                                        onTransform = { id, posX, posY, widthFraction ->
                                            updateBlock(id) {
                                                it.copy(posX = posX, posY = posY, widthFraction = widthFraction)
                                            }
                                        },
                                        onEdit = { frozen ->
                                            updateBlock(frozen.id) {
                                                it.copy(
                                                    posX = frozen.posX,
                                                    posY = frozen.posY,
                                                    widthFraction = frozen.widthFraction,
                                                )
                                            }
                                            mediaToEditId = frozen.id
                                        },
                                    )
                                }
                                is JournalDocItem.Ink -> {
                                    InkBlockView(
                                        block = item.block,
                                        readOnly = readOnly,
                                        pageBackground = pageBackground,
                                        onDelete = { removeBlock(item.block.id) },
                                    )
                                }
                                is JournalDocItem.Divider -> {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        thickness = 1.5.dp,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Page-level vector ink layer drawn directly over the note page.
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .testTag(JOURNAL_INK_OVERLAY_TEST_TAG)
                    .then(
                        if (drawMode) {
                            Modifier.border(
                                2.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                RoundedCornerShape(18.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (drawMode) {
                            Modifier.pointerInput(drawMode, inkEraser, inkTool, inkStrokeColor, inkWidth, inkOpacity) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val startX = (down.position.x / w).coerceIn(0f, 1f)
                                    val startY = (down.position.y / h).coerceIn(0f, 1f)
                                    if (inkEraser) {
                                        eraseInkAt(startX, startY)
                                        drag(down.id) { change ->
                                            eraseInkAt(
                                                (change.position.x / w).coerceIn(0f, 1f),
                                                (change.position.y / h).coerceIn(0f, 1f),
                                            )
                                            change.consume()
                                        }
                                    } else {
                                        val points = mutableListOf(startX, startY)
                                        val baseStroke = JournalInkStroke(
                                            points = points.toList(),
                                            color = inkStrokeColor,
                                            width = inkWidth,
                                            opacity = if (inkTool == JournalInkTool.HIGHLIGHTER) inkOpacity * 0.5f else inkOpacity,
                                            tool = inkTool,
                                        )
                                        inkStroke = baseStroke
                                        drag(down.id) { change ->
                                            points.add((change.position.x / w).coerceIn(0f, 1f))
                                            points.add((change.position.y / h).coerceIn(0f, 1f))
                                            inkStroke = baseStroke.copy(points = points.toList())
                                            change.consume()
                                        }
                                        val finished = inkStroke
                                        if (finished != null && finished.points.size >= 4) {
                                            commitInk(currentState.value.ink + finished)
                                        }
                                        inkStroke = null
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                drawInkStrokes(current.ink, pageBackground)
                inkStroke?.let { drawInkStroke(it, pageBackground) }
            }

            if (drawMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp, start = 12.dp, end = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.journal_draw_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        val activeText = current.blocks.firstOrNull { it.id == activeTextId && it.kind == JournalBlockKind.TEXT }
        if (drawMode && !readOnly) {
            JournalPageInkToolbar(
                tool = inkTool,
                eraser = inkEraser,
                color = inkStrokeColor,
                width = inkWidth,
                opacity = inkOpacity,
                canUndo = inkUndo.isNotEmpty(),
                canRedo = inkRedo.isNotEmpty(),
                canClear = current.ink.isNotEmpty(),
                onTool = { selected ->
                    inkEraser = false
                    inkTool = selected
                    inkWidth = when (selected) {
                        JournalInkTool.PEN -> 0.015f
                        JournalInkTool.PENCIL -> 0.008f
                        JournalInkTool.MARKER -> 0.03f
                        JournalInkTool.HIGHLIGHTER -> 0.045f
                    }
                },
                onEraser = { inkEraser = true },
                onColor = {
                    inkStrokeColor = it
                    inkEraser = false
                },
                onWidth = { inkWidth = it },
                onOpacity = { inkOpacity = it },
                onUndo = { undoInk() },
                onRedo = { redoInk() },
                onClear = { if (current.ink.isNotEmpty()) commitInk(emptyList()) },
                onDone = {
                    inkStroke = null
                    drawMode = false
                },
            )
        } else if (activeText != null && !readOnly) {
            JournalTextToolbar(
                block = activeText,
                onChange = { transform -> updateBlock(activeText.id, transform) },
                onDelete = { removeBlock(activeText.id) },
            )
        }
    }

    if (showInsertSheet && !readOnly) {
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
                        color = 0xFF2B2740,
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
        )
    }

    val mediaBlock = mediaToEditId?.let { id -> current.blocks.firstOrNull { it.id == id } }
    if (mediaBlock != null) {
        MediaEditSheet(
            block = mediaBlock,
            onChange = { updated -> updateBlock(mediaBlock.id) { updated.copy(id = mediaBlock.id) } },
            onDelete = { removeBlock(mediaBlock.id) },
            onDismiss = { mediaToEditId = null },
        )
    }

    if (templateDialog) {
        TemplatePickerDialog(
            current = current.paper,
            onDismiss = { templateDialog = false },
            onPick = { paper ->
                updateCurrent { it.copy(paper = paper) }
                templateDialog = false
            },
        )
    }

    if (backgroundDialog) {
        BackgroundPickerDialog(
            current = current.backgroundColor,
            onDismiss = { backgroundDialog = false },
            onPick = { color ->
                updateCurrent { it.copy(backgroundColor = color) }
                backgroundDialog = false
            },
        )
    }

    if (folderDialog) {
        JournalFolderDialog(
            initial = current.folder,
            folders = allFolders,
            onDismiss = { folderDialog = false },
            onPick = { folder ->
                updateCurrent { it.copy(folder = folder) }
                folderDialog = false
            },
        )
    }

    if (tagsDialog) {
        JournalTagsDialog(
            initial = current.tags,
            onDismiss = { tagsDialog = false },
            onSaveTags = { tags ->
                updateCurrent { it.copy(tags = tags) }
                tagsDialog = false
            },
        )
    }

    if (setPinDialog) {
        JournalSetPinDialog(
            onDismiss = { setPinDialog = false },
            onSet = { pin ->
                scope.launch {
                    container.settingsRepository.setJournalPin(pin)
                    if (lockAfterPin) {
                        updateCurrent { it.copy(locked = true) }
                        JournalUnlockSession.lock(current.id)
                    }
                    setPinDialog = false
                }
            },
        )
    }
}

private fun buildNoteShareText(page: JournalPage): String = buildString {
    val jalali = JalaliDate.fromGregorian(page.date)
    appendLine(page.title.ifBlank { DateFormatters.jalaliWithWeekday(jalali) })
    appendLine(DateFormatters.jalaliWithWeekday(jalali))
    appendLine()
    page.blocks.forEach { block ->
        when (block.kind) {
            JournalBlockKind.TEXT -> if (block.text.isNotBlank()) appendLine(block.text)
            JournalBlockKind.DIVIDER -> appendLine("----------------")
            JournalBlockKind.INK -> appendLine("[نوشتهٔ دستی]")
            JournalBlockKind.PHOTO -> appendLine("[عکس] ${block.caption}".trim())
            JournalBlockKind.VIDEO -> appendLine("[ویدیو] ${block.caption}".trim())
            JournalBlockKind.DRAWING -> appendLine("[نقاشی] ${block.caption}".trim())
        }
    }
    if (page.ink.isNotEmpty()) appendLine("[نوشتهٔ دستی]")
}

@Composable
private fun InkBlockView(
    block: JournalBlock,
    readOnly: Boolean,
    pageBackground: Color,
    onDelete: () -> Unit,
) {
    val inkColor = readableInkColor(0xFF2B2740, pageBackground)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .aspectRatio(INK_ASPECT_RATIO)
            .clip(RoundedCornerShape(18.dp))
            .background(pageBackground)
            .border(1.dp, inkColor.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
    ) {
        if (block.ink.isEmpty()) {
            Text(
                text = stringResource(R.string.journal_ink_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = inkColor.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawInkStrokes(block.ink, pageBackground)
            }
        }
        if (!readOnly) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.journal_remove_block),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun strokeIsNear(stroke: JournalInkStroke, nx: Float, ny: Float): Boolean {
    var i = 0
    while (i + 1 < stroke.points.size) {
        val dx = stroke.points[i] - nx
        val dy = stroke.points[i + 1] - ny
        if (abs(dx) < 0.04f + stroke.width && abs(dy) < 0.05f + stroke.width) return true
        i += 2
    }
    return false
}

private fun DrawScope.drawInkStrokes(strokes: List<JournalInkStroke>, background: Color) {
    strokes.forEach { stroke -> drawInkStroke(stroke, background) }
}

private fun DrawScope.drawInkStroke(stroke: JournalInkStroke, background: Color) {
    if (stroke.points.size < 4) return
    val path = Path()
    var first = true
    var i = 0
    while (i + 1 < stroke.points.size) {
        val x = stroke.points[i] * size.width
        val y = stroke.points[i + 1] * size.height
        if (first) {
            path.moveTo(x, y)
            first = false
        } else {
            path.lineTo(x, y)
        }
        i += 2
    }
    val color = readableInkColor(stroke.color, background).copy(
        alpha = when (stroke.tool) {
            JournalInkTool.HIGHLIGHTER -> stroke.opacity.coerceIn(0.15f, 0.55f)
            JournalInkTool.MARKER -> stroke.opacity.coerceIn(0.25f, 0.9f)
            JournalInkTool.PENCIL -> stroke.opacity.coerceIn(0.35f, 0.9f)
            JournalInkTool.PEN -> stroke.opacity.coerceIn(0.2f, 1f)
        },
    )
    val widthFactor = when (stroke.tool) {
        JournalInkTool.HIGHLIGHTER -> 2.4f
        JournalInkTool.MARKER -> 1.9f
        JournalInkTool.PENCIL -> 0.7f
        JournalInkTool.PEN -> 1f
    }
    val width = max(1.5f, stroke.width * size.width * widthFactor)
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = width,
            cap = if (stroke.tool == JournalInkTool.HIGHLIGHTER || stroke.tool == JournalInkTool.MARKER) {
                StrokeCap.Square
            } else {
                StrokeCap.Round
            },
            join = StrokeJoin.Round,
        ),
    )
}

@Composable
private fun JournalPageInkToolbar(
    tool: JournalInkTool,
    eraser: Boolean,
    color: Long,
    width: Float,
    opacity: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    canClear: Boolean,
    onTool: (JournalInkTool) -> Unit,
    onEraser: () -> Unit,
    onColor: (Long) -> Unit,
    onWidth: (Float) -> Unit,
    onOpacity: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(JOURNAL_DRAW_TOOLBAR_TEST_TAG),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = onDone, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.journal_done), fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(onClick = onClear, enabled = canClear) {
                    Text(stringResource(R.string.journal_erase_all))
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onUndo, enabled = canUndo) {
                    Text(stringResource(R.string.journal_undo))
                }
                TextButton(onClick = onRedo, enabled = canRedo) {
                    Text(stringResource(R.string.journal_redo))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    JournalInkTool.PEN to R.string.journal_ink_pen,
                    JournalInkTool.PENCIL to R.string.journal_ink_pencil,
                    JournalInkTool.MARKER to R.string.journal_ink_marker,
                    JournalInkTool.HIGHLIGHTER to R.string.journal_ink_highlighter,
                ).forEach { (inkTool, label) ->
                    FilterChip(
                        selected = !eraser && tool == inkTool,
                        onClick = { onTool(inkTool) },
                        label = { Text(stringResource(label)) },
                        leadingIcon = if (inkTool == JournalInkTool.PEN) {
                            { Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                    )
                }
                FilterChip(
                    selected = eraser,
                    onClick = onEraser,
                    label = { Text(stringResource(R.string.journal_ink_eraser)) },
                )
                JournalInkColors.forEach { ink ->
                    Swatch(
                        color = ink,
                        selected = !eraser && color == ink,
                        onClick = { onColor(ink) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.journal_ink_thickness),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = width,
                    onValueChange = onWidth,
                    valueRange = 0.004f..0.06f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.journal_ink_opacity),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = opacity,
                    onValueChange = onOpacity,
                    valueRange = 0.2f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LockedNoteGate(
    page: JournalPage,
    expectedPin: String,
    inkColor: Color,
    background: Color,
    date: LocalDate,
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
) {
    var prompt by remember { mutableStateOf(true) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .testTag(JOURNAL_SCREEN_TEST_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier.size(54.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.journal_locked_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = inkColor,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.journal_locked_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = inkColor.copy(alpha = 0.7f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(date)),
                style = MaterialTheme.typography.bodySmall,
                color = inkColor.copy(alpha = 0.55f),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(onClick = { prompt = true }, shape = RoundedCornerShape(16.dp)) {
                Text(stringResource(R.string.journal_locked_unlock_action))
            }
        }
    }
    if (prompt) {
        JournalEnterPinDialog(
            expectedPin = expectedPin,
            onDismiss = onBack,
            onUnlocked = {
                prompt = false
                onUnlocked()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplatePickerDialog(
    current: JournalPaper,
    onDismiss: () -> Unit,
    onPick: (JournalPaper) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_template_title)) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JournalPaper.entries.forEach { paper ->
                    FilterChip(
                        selected = current == paper,
                        onClick = { onPick(paper) },
                        label = { Text(paperLabel(paper)) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun BackgroundPickerDialog(
    current: Long,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_background_title)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JournalBackgrounds.take(4).forEach { bg ->
                        BackgroundSwatch(bg, current == bg) { onPick(bg) }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JournalBackgrounds.drop(4).forEach { bg ->
                        BackgroundSwatch(bg, current == bg) { onPick(bg) }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.journal_background_default),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun BackgroundSwatch(value: Long, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background = if (value == 0L) scheme.background else Color(value)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) scheme.primary else scheme.outline,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (value == 0L) {
            Text("A", style = MaterialTheme.typography.labelMedium, color = scheme.onBackground)
        }
    }
}

@Composable
private fun JournalTagsDialog(
    initial: List<String>,
    onDismiss: () -> Unit,
    onSaveTags: (List<String>) -> Unit,
) {
    var text by remember { mutableStateOf(initial.joinToString("، ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_tags_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.journal_tags_label)) },
                placeholder = { Text(stringResource(R.string.journal_tags_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val tags = text.split('،', ',', ' ')
                    .map { it.trim().trimStart('#') }
                    .filter { it.isNotBlank() }
                    .distinct()
                onSaveTags(tags)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InsertItemSheet(
    onDismiss: () -> Unit,
    onAddText: (JournalBlockStyle) -> Unit,
    onAddDivider: () -> Unit,
    onAddPhoto: () -> Unit,
    onAddVideo: () -> Unit,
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
            }
        }
    }
}

@Composable
private fun TextBlockEditor(
    block: JournalBlock,
    number: Int?,
    active: Boolean,
    readOnly: Boolean,
    pageBackground: Color,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    onChange: ((JournalBlock) -> JournalBlock) -> Unit,
) {
    val focusRequester = remember(block.id) { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus && !readOnly) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    val style = journalTextStyle(block, pageBackground)
    val adaptedInk = readableInkColor(0xFF2B2740, pageBackground)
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
            enabled = !readOnly,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
                            style = style.copy(color = adaptedInk.copy(alpha = 0.45f)),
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
            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
        )
        .padding(
            start = (4 + block.indent.coerceIn(0, 6) * 20).dp,
            end = 4.dp,
            top = 3.dp,
            bottom = 3.dp,
        )

    when (block.style) {
        JournalBlockStyle.QUOTE -> {
            Row(
                modifier = rowModifier
                    .height(IntrinsicSize.Min)
                    .background(adaptedInk.copy(alpha = 0.07f), RoundedCornerShape(12.dp)),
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
        JournalBlockStyle.BULLET -> ListRow(rowModifier, marker = "•", markerColor = adaptedInk, inner)
        JournalBlockStyle.NUMBERED -> ListRow(
            rowModifier,
            marker = PersianDigits.toPersian(number ?: 1) + ".",
            markerColor = adaptedInk,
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
                        .background(if (checked) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (checked) MaterialTheme.colorScheme.primary else adaptedInk.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(7.dp),
                        )
                        .then(
                            if (readOnly) Modifier else Modifier.clickable {
                                onChange { it.copy(checked = !it.checked) }
                            },
                        ),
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
    markerColor: Color,
    inner: @Composable () -> Unit,
) {
    Row(modifier = modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = marker,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = markerColor,
            modifier = Modifier.widthIn(min = 24.dp).padding(top = 1.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier.weight(1f)) { inner() }
    }
}

private data class AutoMediaSlot(val x: Float, val y: Float, val width: Float)

private fun autoMediaSlot(index: Int, count: Int): AutoMediaSlot = when {
    count <= 1 -> AutoMediaSlot(0.5f, 0.5f, 0.82f)
    count == 2 -> AutoMediaSlot(if (index == 0) 0.27f else 0.73f, 0.5f, 0.46f)
    else -> {
        val rows = (count + 1) / 2
        val column = index % 2
        val row = index / 2
        AutoMediaSlot(
            x = if (column == 0) 0.27f else 0.73f,
            y = ((row + 0.5f) / rows).coerceIn(0.18f, 0.82f),
            width = 0.46f,
        )
    }
}

private fun mediaAspect(block: JournalBlock): Float = when (block.kind) {
    JournalBlockKind.VIDEO -> 16f / 9f
    JournalBlockKind.DRAWING -> 1.25f
    else -> 4f / 3f
}

/**
 * Free-placement collage stage for consecutive media blocks. Each picture
 * keeps its caption in a dedicated strip under the image (never overlapping
 * it) and can be moved by long-press dragging or resized with the corner
 * handle or the edit sheet (also opened by tapping the picture / ✎ button).
 */
@Composable
private fun AutoMediaGallery(
    blocks: List<JournalBlock>,
    readOnly: Boolean,
    pageBackground: Color,
    onDelete: (JournalBlock) -> Unit,
    onTransform: (String, Float, Float, Float) -> Unit,
    onEdit: (JournalBlock) -> Unit,
) {
    var playingVideoId by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val inkColor = readableInkColor(0xFF2B2740, pageBackground)
    val rows = if (blocks.size <= 2) 1 else (blocks.size + 1) / 2
    val stageHeight = if (blocks.size <= 2) 310.dp else (rows * 190 + 40).dp

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (pageBackground.luminance() > 0.5f) {
                        Color(0x0A2B2740)
                    } else {
                        Color(0x16FFFFFF)
                    },
                )
                .border(1.dp, inkColor.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                .testTag(JOURNAL_MEDIA_STAGE_TEST_TAG)
                .onSizeChanged { stageSize = it }
                .clickable(enabled = selectedId != null && !readOnly) { selectedId = null },
        ) {
            blocks.forEachIndexed { index, block ->
                key(block.id) {
                    val auto = autoMediaSlot(index, blocks.size)
                    val explicit = block.posX >= 0f || block.posY >= 0f
                    val effectiveX = if (block.posX >= 0f) block.posX else auto.x
                    val effectiveY = if (block.posY >= 0f) block.posY else auto.y
                    val effectiveWidth = if (explicit) block.widthFraction.coerceIn(0.25f, 1f) else auto.width
                    MediaStageItem(
                        block = block,
                        effectiveX = effectiveX,
                        effectiveY = effectiveY,
                        effectiveWidth = effectiveWidth,
                        stageWidthPx = stageSize.width,
                        stageHeightPx = stageSize.height,
                        selected = selectedId == block.id,
                        readOnly = readOnly,
                        pageBackground = pageBackground,
                        onSelect = { selectedId = block.id },
                        onTransform = onTransform,
                        onDelete = { onDelete(block) },
                        onEdit = {
                            onEdit(
                                block.copy(
                                    posX = effectiveX,
                                    posY = effectiveY,
                                    widthFraction = effectiveWidth,
                                ),
                            )
                        },
                        onPlayVideo = { playingVideoId = block.mediaId },
                    )
                }
            }
        }
        if (!readOnly) {
            Text(
                text = stringResource(R.string.journal_media_move_hint),
                style = MaterialTheme.typography.labelSmall,
                color = inkColor.copy(alpha = 0.62f),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
            )
        }
    }

    playingVideoId?.let { id ->
        JournalVideoDialog(videoId = id, onDismiss = { playingVideoId = null })
    }
}

@Composable
private fun MediaStageItem(
    block: JournalBlock,
    effectiveX: Float,
    effectiveY: Float,
    effectiveWidth: Float,
    stageWidthPx: Int,
    stageHeightPx: Int,
    selected: Boolean,
    readOnly: Boolean,
    pageBackground: Color,
    onSelect: () -> Unit,
    onTransform: (String, Float, Float, Float) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onPlayVideo: () -> Unit,
) {
    val density = LocalDensity.current
    val inkColor = readableInkColor(0xFF2B2740, pageBackground)
    val aspect = mediaAspect(block)
    val captionHeight = if (block.caption.isNotBlank()) 34.dp else 0.dp
    val stageWidthDp = if (stageWidthPx > 0) with(density) { stageWidthPx.toDp() } else 320.dp
    val stageHeightDp = if (stageHeightPx > 0) with(density) { stageHeightPx.toDp() } else 310.dp
    val cardWidthDp = stageWidthDp * effectiveWidth.coerceIn(0.25f, 1f)
    val imageHeightDp = cardWidthDp / aspect
    val cardHeightDp = imageHeightDp + captionHeight

    val stageW = stageWidthPx.coerceAtLeast(1).toFloat()
    val stageH = stageHeightPx.coerceAtLeast(1).toFloat()
    val cardW = with(density) { cardWidthDp.toPx() }.coerceAtLeast(1f)
    val cardH = with(density) { cardHeightDp.toPx() }.coerceAtLeast(1f)
    val leftPx = (effectiveX * stageW - cardW / 2f).coerceIn(0f, (stageW - cardW).coerceAtLeast(0f))
    val topPx = (effectiveY * stageH - cardH / 2f).coerceIn(0f, (stageH - cardH).coerceAtLeast(0f))

    val latestX = rememberUpdatedState(effectiveX)
    val latestY = rememberUpdatedState(effectiveY)
    val latestWidth = rememberUpdatedState(effectiveWidth)
    val latestLeft = rememberUpdatedState(leftPx)
    val latestTop = rememberUpdatedState(topPx)

    Column(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .width(cardWidthDp)
            .zIndex(if (selected) 3f else 1f)
            .testTag(journalMediaItemTestTag(block.id))
            .graphicsLayer(rotationZ = block.rotation)
            .pointerInput(block.id, readOnly, stageWidthPx, stageHeightPx, effectiveWidth, block.caption, block.kind) {
                if (!readOnly) {
                    var dragLeft = 0f
                    var dragTop = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            onSelect()
                            dragLeft = latestLeft.value
                            dragTop = latestTop.value
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragLeft += dragAmount.x
                            dragTop += dragAmount.y
                            val maxLeft = (stageW - cardW).coerceAtLeast(0f)
                            val maxTop = (stageH - cardH).coerceAtLeast(0f)
                            val clampedLeft = dragLeft.coerceIn(0f, maxLeft)
                            val clampedTop = dragTop.coerceIn(0f, maxTop)
                            val newX = ((clampedLeft + cardW / 2f) / stageW).coerceIn(0f, 1f)
                            val newY = ((clampedTop + cardH / 2f) / stageH).coerceIn(0f, 1f)
                            onTransform(block.id, newX, newY, latestWidth.value)
                        },
                        onDragEnd = {},
                        onDragCancel = {},
                    )
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeightDp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (block.kind == JournalBlockKind.DRAWING) {
                        if (pageBackground.luminance() > 0.5f) Color(0xFFF7F2EA) else Color(0xFF2C2939)
                    } else {
                        Color(0xFF1D1A2D).copy(alpha = 0.06f)
                    },
                )
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else inkColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable(enabled = !readOnly || block.kind == JournalBlockKind.VIDEO) {
                    if (readOnly) onPlayVideo() else onEdit()
                },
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
            if (!readOnly) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.journal_remove_block),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.journal_media_edit_button),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (selected && !readOnly) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, MaterialTheme.colorScheme.onPrimary, CircleShape)
                        .pointerInput(block.id, readOnly, stageWidthPx, stageHeightPx, block.caption, block.kind) {
                            if (!readOnly) {
                                var resizingWidth = 0f
                                detectDragGestures(
                                    onDragStart = { resizingWidth = latestWidth.value },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        resizingWidth = (resizingWidth + (dragAmount.x + dragAmount.y) / stageW)
                                            .coerceIn(0.25f, 1f)
                                        val newCardW = stageW * resizingWidth
                                        val newCardH = newCardW / aspect + with(density) { captionHeight.toPx() }
                                        val halfWidth = (newCardW / 2f / stageW).coerceAtMost(0.5f)
                                        val newX = latestX.value.coerceIn(halfWidth, (1f - halfWidth).coerceAtLeast(halfWidth))
                                        val halfHeight = (newCardH / 2f / stageH).coerceAtMost(0.5f)
                                        val newY = latestY.value.coerceIn(halfHeight, (1f - halfHeight).coerceAtLeast(halfHeight))
                                        onTransform(block.id, newX, newY, resizingWidth)
                                    },
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = stringResource(R.string.journal_media_resize),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (block.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(captionHeight)
                    .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
            ) {
                Text(
                    text = block.caption,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = Vazirmatn,
                        lineHeight = 14.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaEditSheet(
    block: JournalBlock,
    onChange: (JournalBlock) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var playing by remember(block.id) { mutableStateOf(false) }
    val posX = if (block.posX >= 0f) block.posX.coerceIn(0f, 1f) else 0.5f
    val posY = if (block.posY >= 0f) block.posY.coerceIn(0f, 1f) else 0.5f
    val widthFraction = block.widthFraction.coerceIn(0.25f, 1f)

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.journal_media_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.journal_media_edit_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PhotoImage(
                photoId = if (block.kind == JournalBlockKind.VIDEO) block.thumbId else block.mediaId,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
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
                onValueChange = { onChange(block.copy(caption = it)) },
                label = { Text(stringResource(R.string.journal_caption_label)) },
                placeholder = { Text(stringResource(R.string.journal_caption_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            MediaTransformSlider(
                label = stringResource(R.string.journal_media_size),
                valueText = PersianDigits.toPersian((widthFraction * 100f).roundToInt()) + "٪",
                value = widthFraction,
                range = 0.25f..1f,
                onChange = { onChange(block.copy(widthFraction = it, posX = posX, posY = posY)) },
            )
            MediaTransformSlider(
                label = stringResource(R.string.journal_media_position_x),
                valueText = PersianDigits.toPersian((posX * 100f).roundToInt()) + "٪",
                value = posX,
                range = 0f..1f,
                onChange = { onChange(block.copy(posX = it, posY = posY, widthFraction = widthFraction)) },
            )
            MediaTransformSlider(
                label = stringResource(R.string.journal_media_position_y),
                valueText = PersianDigits.toPersian((posY * 100f).roundToInt()) + "٪",
                value = posY,
                range = 0f..1f,
                onChange = { onChange(block.copy(posX = posX, posY = it, widthFraction = widthFraction)) },
            )
            MediaTransformSlider(
                label = stringResource(R.string.journal_media_rotation),
                valueText = PersianDigits.toPersian(block.rotation.roundToInt()) + "°",
                value = block.rotation.coerceIn(-30f, 30f),
                range = -30f..30f,
                onChange = { onChange(block.copy(rotation = it)) },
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
private fun MediaTransformSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth(),
        )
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
                ToolButton(
                    active = block.align == JournalAlign.JUSTIFY,
                    onClick = { onChange { it.copy(align = JournalAlign.JUSTIFY) } },
                ) {
                    Icon(
                        Icons.Filled.FormatAlignJustify,
                        contentDescription = stringResource(R.string.journal_align_justify),
                    )
                }
                ToolButton(
                    active = block.indent > 0,
                    onClick = { onChange { it.copy(indent = (it.indent + 1).coerceAtMost(6)) } },
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.FormatIndentIncrease,
                        contentDescription = stringResource(R.string.journal_indent_increase),
                    )
                }
                ToolButton(
                    active = false,
                    onClick = { onChange { it.copy(indent = (it.indent - 1).coerceAtLeast(0)) } },
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.FormatIndentDecrease,
                        contentDescription = stringResource(R.string.journal_indent_decrease),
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
        JournalFont.NASTALIQ -> R.string.journal_font_nastaliq
    },
)

@Composable
private fun paperLabel(paper: JournalPaper): String = stringResource(
    when (paper) {
        JournalPaper.PLAIN -> R.string.journal_paper_plain
        JournalPaper.LINED -> R.string.journal_paper_lined
        JournalPaper.DOTTED -> R.string.journal_paper_dotted
        JournalPaper.GRID -> R.string.journal_paper_grid
        JournalPaper.DIARY -> R.string.journal_paper_diary
    },
)
