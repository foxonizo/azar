package ir.timeir.ui.journal

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.timeir.R
import ir.timeir.data.AppSettings
import ir.timeir.di.appContainer
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.ui.components.PhotoImage
import ir.timeir.ui.planner.PlannerViewModel
import ir.timeir.ui.theme.Vazirmatn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Test tag of the Samsung-Notes-style journal library. */
const val JOURNAL_LIBRARY_TEST_TAG = "journal-library"

/** Test tag of the library "new note" FAB. */
const val JOURNAL_LIBRARY_FAB_TEST_TAG = "journal-library-fab"

private sealed interface NoteScope {
    data object All : NoteScope
    data object Favorites : NoteScope
    data object Locked : NoteScope
    data object Trash : NoteScope
    data class Folder(val name: String) : NoteScope
    data class Tag(val tag: String) : NoteScope
}

private enum class NoteViewMode { GRID, LIST, SIMPLE }

private enum class NoteSortMode { MODIFIED, CREATED, TITLE }

private val FolderPalette = listOf(
    Color(0xFF6D5DF6),
    Color(0xFFE85C86),
    Color(0xFF2DBE9A),
    Color(0xFFE08A2C),
    Color(0xFF3FA9F5),
    Color(0xFF8E5BD9),
)

internal fun folderColor(name: String): Color {
    if (name.isBlank()) return Color(0xFF8F89A8)
    return FolderPalette[(name.hashCode() and 0x7FFF_FFFF) % FolderPalette.size]
}

private fun journalMatchesQuery(page: JournalPage, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    val jalali = JalaliDate.fromGregorian(page.date)
    val haystack = buildString {
        append(page.title).append(' ')
        append(page.folder).append(' ')
        append(DateFormatters.jalaliWithWeekday(jalali)).append(' ')
        append(page.date.toString()).append(' ')
        page.tags.forEach { append(it).append(' ').append('#').append(it).append(' ') }
        page.blocks.forEach { block ->
            append(block.text).append(' ')
            append(block.caption).append(' ')
        }
    }.lowercase()
    return haystack.contains(q)
}

/**
 * Samsung-Notes-inspired library home for the diary:
 * drawer (all / favourites / folders / tags / locked / trash), search, view &
 * sort modes, multi-select actions and a RTL bottom-left new-note FAB.
 */
@Composable
fun JournalLibraryContent(
    onOpenEntry: (JournalPage) -> Unit,
    onNewEntry: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val container = appContainer()
    val data by viewModel.data.collectAsState()
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
    val active = remember(data) { PlannerQueries.activeJournal(data) }
    val trashed = remember(data) { PlannerQueries.trashedJournal(data) }
    val folders = remember(active) {
        active.map { it.folder.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val tags = remember(active) {
        active.flatMap { it.tags }.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val context = LocalContext.current

    var scopeFilter by remember { mutableStateOf<NoteScope>(NoteScope.All) }
    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(NoteViewMode.GRID) }
    var sortMode by remember { mutableStateOf(NoteSortMode.MODIFIED) }
    var showViewMenu by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var moveDialogOpen by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<JournalPage?>(null) }
    var setPinForSelection by remember { mutableStateOf(false) }

    val inTrash = scopeFilter == NoteScope.Trash
    val source = if (inTrash) trashed else active
    val filtered = remember(source, scopeFilter, query, sortMode) {
        val base = source.filter { page ->
            val matchesScope = when (val f = scopeFilter) {
                NoteScope.All, NoteScope.Trash -> true
                NoteScope.Favorites -> page.favorite
                NoteScope.Locked -> page.locked
                is NoteScope.Folder -> page.folder == f.name
                is NoteScope.Tag -> page.tags.contains(f.tag)
            }
            matchesScope && journalMatchesQuery(page, query)
        }
        val comparator: Comparator<JournalPage> = when (sortMode) {
            NoteSortMode.MODIFIED -> compareByDescending<JournalPage> { it.updatedAt }.thenByDescending { it.createdAt }
            NoteSortMode.CREATED -> compareByDescending<JournalPage> { it.createdAt }
            NoteSortMode.TITLE -> compareBy<JournalPage> { it.title.ifBlank { DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(it.date)) } }
        }
        base.sortedWith(compareByDescending<JournalPage> { it.pinned }.then(comparator))
    }
    val selectionMode = selectedIds.isNotEmpty()
    val selectedPages = active.filter { it.id in selectedIds }

    fun closeDrawerAfter(action: () -> Unit) {
        action()
        selectedIds = emptySet()
        scope.launch { drawerState.close() }
    }

    fun toggleSelection(page: JournalPage) {
        selectedIds = if (page.id in selectedIds) selectedIds - page.id else selectedIds + page.id
    }

    fun openOrSelect(page: JournalPage) {
        if (selectionMode) {
            toggleSelection(page)
        } else if (page.locked && !JournalUnlockSession.isUnlocked(page.id)) {
            pinTarget = page
        } else {
            onOpenEntry(page)
        }
    }

    fun setPinned(value: Boolean) {
        selectedPages.forEach { page -> viewModel.saveJournalPage(page.copy(pinned = value)) }
        selectedIds = emptySet()
    }

    fun setLocked(value: Boolean) {
        if (value && settings.journalPin.isEmpty()) {
            // Ask for a PIN the first time anything gets locked.
            setPinForSelection = true
        } else {
            selectedPages.forEach { page ->
                viewModel.saveJournalPage(page.copy(locked = value))
                if (value) JournalUnlockSession.lock(page.id) else JournalUnlockSession.unlock(page.id)
            }
            selectedIds = emptySet()
        }
    }

    fun duplicateSelected() {
        selectedPages.forEach { page ->
            viewModel.saveJournalPage(
                page.copy(
                    id = "",
                    title = if (page.title.isNotBlank()) "${page.title} (${context.getString(R.string.journal_copy_suffix)})" else "",
                    createdAt = 0L,
                    updatedAt = 0L,
                    pinned = false,
                    locked = false,
                    trashedAt = null,
                    folder = page.folder,
                    tags = page.tags,
                    favorite = page.favorite,
                ),
            )
        }
        selectedIds = emptySet()
    }

    fun trashSelected() {
        selectedPages.forEach { page ->
            viewModel.trashJournalPage(page.id)
            JournalUnlockSession.lock(page.id)
        }
        selectedIds = emptySet()
    }

    fun restoreSelected() {
        selectedIds.forEach { id -> viewModel.restoreJournalPage(id) }
        selectedIds = emptySet()
    }

    fun deleteForeverSelected() {
        selectedIds.forEach { id -> viewModel.deleteJournalPage(id) }
        selectedIds = emptySet()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier.testTag(JOURNAL_LIBRARY_TEST_TAG),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.journal_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DrawerItem(
                            label = stringResource(R.string.journal_filter_all),
                            count = active.size,
                            selected = scopeFilter == NoteScope.All,
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            onClick = { closeDrawerAfter { scopeFilter = NoteScope.All } },
                        )
                        DrawerItem(
                            label = stringResource(R.string.journal_filter_favorites),
                            count = active.count { it.favorite },
                            selected = scopeFilter == NoteScope.Favorites,
                            icon = Icons.Filled.Star,
                            onClick = { closeDrawerAfter { scopeFilter = NoteScope.Favorites } },
                        )
                        DrawerItem(
                            label = stringResource(R.string.journal_filter_locked),
                            count = active.count { it.locked },
                            selected = scopeFilter == NoteScope.Locked,
                            icon = Icons.Filled.Lock,
                            onClick = { closeDrawerAfter { scopeFilter = NoteScope.Locked } },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        Text(
                            text = stringResource(R.string.journal_drawer_folders),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                        if (folders.isEmpty()) {
                            Text(
                                text = stringResource(R.string.journal_drawer_no_folders),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        folders.forEach { folder ->
                            val selected = (scopeFilter as? NoteScope.Folder)?.name == folder
                            NavigationDrawerItem(
                                label = { Text(folder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = selected,
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(folderColor(folder)),
                                    )
                                },
                                badge = {
                                    Text(
                                        PersianDigits.toPersian(active.count { it.folder == folder }),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                onClick = { closeDrawerAfter { scopeFilter = NoteScope.Folder(folder) } },
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        Text(
                            text = stringResource(R.string.journal_drawer_tags),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                        if (tags.isEmpty()) {
                            Text(
                                text = stringResource(R.string.journal_drawer_no_tags),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        tags.forEach { tag ->
                            val selected = (scopeFilter as? NoteScope.Tag)?.tag == tag
                            NavigationDrawerItem(
                                label = { Text("#$tag", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = selected,
                                icon = { Icon(Icons.Filled.Label, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                badge = {
                                    Text(
                                        PersianDigits.toPersian(active.count { it.tags.contains(tag) }),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                onClick = { closeDrawerAfter { scopeFilter = NoteScope.Tag(tag) } },
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        DrawerItem(
                            label = stringResource(R.string.journal_filter_trash),
                            count = trashed.size,
                            selected = scopeFilter == NoteScope.Trash,
                            icon = Icons.Filled.Delete,
                            onClick = { closeDrawerAfter { scopeFilter = NoteScope.Trash } },
                        )
                    }
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (selectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                        Text(
                            text = stringResource(
                                R.string.journal_selected_count,
                                PersianDigits.toPersian(selectedIds.size),
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (inTrash) {
                                TextButton(onClick = { restoreSelected() }) {
                                    Text(stringResource(R.string.journal_action_restore))
                                }
                                TextButton(onClick = { deleteForeverSelected() }) {
                                    Text(
                                        stringResource(R.string.journal_action_delete_forever),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else {
                                val allPinned = selectedPages.isNotEmpty() && selectedPages.all { it.pinned }
                                val allLocked = selectedPages.isNotEmpty() && selectedPages.all { it.locked }
                                TextButton(onClick = { setPinned(!allPinned) }) {
                                    Text(stringResource(if (allPinned) R.string.journal_action_unpin else R.string.journal_action_pin))
                                }
                                TextButton(onClick = { setLocked(!allLocked) }) {
                                    Text(stringResource(if (allLocked) R.string.journal_action_unlock else R.string.journal_action_lock))
                                }
                                TextButton(onClick = { moveDialogOpen = true }) {
                                    Text(stringResource(R.string.journal_action_move))
                                }
                                TextButton(onClick = { duplicateSelected() }) {
                                    Text(stringResource(R.string.journal_action_duplicate))
                                }
                                TextButton(onClick = { trashSelected() }) {
                                    Text(
                                        stringResource(R.string.journal_action_delete),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                } else if (searchActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            searchActive = false
                            query = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        Box {
                                            if (query.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.journal_search_hint),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.journal_drawer_open))
                        }
                        Text(
                            text = when (val f = scopeFilter) {
                                NoteScope.Trash -> stringResource(R.string.journal_filter_trash)
                                is NoteScope.Folder -> f.name
                                is NoteScope.Tag -> "#${f.tag}"
                                NoteScope.Favorites -> stringResource(R.string.journal_filter_favorites)
                                NoteScope.Locked -> stringResource(R.string.journal_filter_locked)
                                NoteScope.All -> stringResource(R.string.journal_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { searchActive = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.journal_search))
                        }
                        Box {
                            IconButton(onClick = { showViewMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.journal_view_sort))
                            }
                            DropdownMenu(
                                expanded = showViewMenu,
                                onDismissRequest = { showViewMenu = false },
                            ) {
                                listOf(
                                    NoteViewMode.GRID to R.string.journal_view_grid,
                                    NoteViewMode.LIST to R.string.journal_view_list,
                                    NoteViewMode.SIMPLE to R.string.journal_view_simple,
                                ).forEach { (mode, label) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(label)) },
                                        leadingIcon = {
                                            if (viewMode == mode) {
                                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        onClick = {
                                            viewMode = mode
                                            showViewMenu = false
                                        },
                                    )
                                }
                                HorizontalDivider()
                                listOf(
                                    NoteSortMode.MODIFIED to R.string.journal_sort_modified,
                                    NoteSortMode.CREATED to R.string.journal_sort_created,
                                    NoteSortMode.TITLE to R.string.journal_sort_title,
                                ).forEach { (mode, label) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(label)) },
                                        leadingIcon = {
                                            if (sortMode == mode) {
                                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        onClick = {
                                            sortMode = mode
                                            showViewMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (inTrash) {
                    Text(
                        text = stringResource(R.string.journal_trash_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    )
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (inTrash) Icons.Filled.Delete else Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(54.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when {
                                    query.isNotBlank() -> stringResource(R.string.journal_search_empty)
                                    inTrash -> stringResource(R.string.journal_trash_empty)
                                    else -> stringResource(R.string.journal_empty_title)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (inTrash) stringResource(R.string.journal_trash_empty_hint)
                                else stringResource(R.string.journal_empty_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (viewMode == NoteViewMode.GRID) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.id }) { page ->
                            NoteGridCard(
                                page = page,
                                inTrash = inTrash,
                                selected = page.id in selectedIds,
                                selectionMode = selectionMode,
                                onClick = { openOrSelect(page) },
                                onLongClick = { toggleSelection(page) },
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.id }) { page ->
                            if (viewMode == NoteViewMode.LIST) {
                                NoteListCard(
                                    page = page,
                                    inTrash = inTrash,
                                    selected = page.id in selectedIds,
                                    selectionMode = selectionMode,
                                    onClick = { openOrSelect(page) },
                                    onLongClick = { toggleSelection(page) },
                                )
                            } else {
                                NoteSimpleRow(
                                    page = page,
                                    inTrash = inTrash,
                                    selected = page.id in selectedIds,
                                    selectionMode = selectionMode,
                                    onClick = { openOrSelect(page) },
                                    onLongClick = { toggleSelection(page) },
                                )
                            }
                        }
                    }
                }
            }

            if (!inTrash && !selectionMode) {
                ExtendedFloatingActionButton(
                    onClick = { onNewEntry(LocalDate.now()) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.journal_new_note), fontWeight = FontWeight.Bold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .testTag(JOURNAL_LIBRARY_FAB_TEST_TAG),
                )
            }
        }
    }

    if (moveDialogOpen) {
        JournalFolderDialog(
            initial = selectedPages.firstOrNull()?.folder.orEmpty(),
            folders = folders,
            onDismiss = { moveDialogOpen = false },
            onPick = { folder ->
                selectedPages.forEach { page -> viewModel.saveJournalPage(page.copy(folder = folder)) }
                selectedIds = emptySet()
                moveDialogOpen = false
            },
        )
    }

    if (setPinForSelection) {
        JournalSetPinDialog(
            onDismiss = { setPinForSelection = false },
            onSet = { pin ->
                scope.launch {
                    container.settingsRepository.setJournalPin(pin)
                    selectedPages.forEach { page -> viewModel.saveJournalPage(page.copy(locked = true)) }
                    selectedIds = emptySet()
                    setPinForSelection = false
                }
            },
        )
    }

    val pendingPin = pinTarget
    if (pendingPin != null) {
        JournalEnterPinDialog(
            expectedPin = settings.journalPin,
            onDismiss = { pinTarget = null },
            onUnlocked = {
                JournalUnlockSession.unlock(pendingPin.id)
                pinTarget = null
                onOpenEntry(pendingPin)
            },
        )
    }
}

@Composable
private fun DrawerItem(
    label: String,
    count: Int,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        selected = selected,
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        badge = {
            Text(
                PersianDigits.toPersian(count),
                style = MaterialTheme.typography.labelSmall,
            )
        },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteGridCard(
    page: JournalPage,
    inTrash: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
                else Modifier,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
            ) {
                JournalPaperBackground(
                    paper = page.paper,
                    backgroundColor = page.backgroundColor,
                    modifier = Modifier.fillMaxSize(),
                )
                val previewBg = journalPageBackground(page.backgroundColor)
                val ink = readableInkColor(0xFF2B2740, previewBg)
                val muted = ink.copy(alpha = 0.65f)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val title = page.title.ifBlank {
                        DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(page.date))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = Vazirmatn),
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (page.textPreview.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = page.textPreview,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Vazirmatn, lineHeight = 17.sp),
                            color = muted,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        page.previewMediaId?.let { mediaId ->
                            Surface(shape = RoundedCornerShape(7.dp), color = MaterialTheme.colorScheme.surface) {
                                PhotoImage(
                                    photoId = mediaId,
                                    modifier = Modifier.width(34.dp).height(26.dp),
                                    corner = 6.dp,
                                    contentDescription = stringResource(R.string.journal_photo_of_page),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (page.blocks.any { it.kind == JournalBlockKind.INK } || page.ink.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.Brush,
                                contentDescription = null,
                                tint = muted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = DateFormatters.jalaliDayMonth(JalaliDate.fromGregorian(page.date)),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                        )
                    }
                }
                if (selectionMode) {
                    SelectionBadge(
                        selected = selected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page.folder.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(folderColor(page.folder)),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = page.folder,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else if (page.tags.isNotEmpty()) {
                    Text(
                        text = page.tags.joinToString(" ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (inTrash) {
                    TrashDaysLeft(page.trashedAt)
                } else {
                    if (page.pinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.journal_pinned), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    }
                    if (page.favorite) {
                        Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.journal_favorite), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(15.dp))
                    }
                    if (page.locked) {
                        Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.journal_locked), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashDaysLeft(trashedAt: Long?) {
    if (trashedAt == null) return
    val elapsedDays = ((System.currentTimeMillis() - trashedAt) / (24L * 60 * 60 * 1000)).coerceAtLeast(0L)
    val left = (30L - elapsedDays).coerceAtLeast(0L)
    Text(
        text = stringResource(R.string.journal_trash_days_left, PersianDigits.toPersian(left)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        maxLines = 1,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteListCard(
    page: JournalPage,
    inTrash: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                else Modifier,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(94.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                JournalPaperBackground(
                    paper = page.paper,
                    backgroundColor = page.backgroundColor,
                    modifier = Modifier.fillMaxSize(),
                )
                val previewBg = journalPageBackground(page.backgroundColor)
                val ink = readableInkColor(0xFF2B2740, previewBg)
                Text(
                    text = page.title.ifBlank {
                        DateFormatters.jalaliDayMonth(JalaliDate.fromGregorian(page.date))
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = Vazirmatn),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp),
                )
                if (selectionMode) {
                    SelectionBadge(
                        selected = selected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = page.title.ifBlank {
                    DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(page.date))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (page.textPreview.isNotBlank()) {
                    Text(
                        text = page.textPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (page.folder.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(folderColor(page.folder)),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = page.tags.joinToString(" ") { "#$it" }.ifBlank { page.folder },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (inTrash) {
                        TrashDaysLeft(page.trashedAt)
                    } else {
                        if (page.pinned) Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.journal_pinned), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        if (page.favorite) Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.journal_favorite), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(15.dp))
                        if (page.locked) Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.journal_locked), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteSimpleRow(
    page: JournalPage,
    inTrash: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                else Modifier,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                SelectionBadge(selected = selected)
                Spacer(modifier = Modifier.width(10.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (page.folder.isNotBlank()) folderColor(page.folder) else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                val title = page.title.ifBlank {
                    DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(page.date))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(page.date)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (inTrash) {
                TrashDaysLeft(page.trashedAt)
            } else {
                if (page.pinned) Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.journal_pinned), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                if (page.favorite) Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.journal_favorite), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                if (page.locked) Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.journal_locked), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SelectionBadge(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
internal fun JournalFolderDialog(
    initial: String,
    folders: List<String>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.journal_move_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.journal_folder_label)) },
                    placeholder = { Text(stringResource(R.string.journal_folder_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        folders.forEach { folder ->
                            TextButton(onClick = { text = folder }) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(folderColor(folder)),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(folder)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(text.trim()) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
