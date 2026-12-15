package ir.timeir.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.ui.planner.PlannerViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.absoluteValue

/** Test tag of the journal book screen (used by the screenshot/UI tests). */
const val JOURNAL_SCREEN_TEST_TAG = "journal-screen"

/** Test tag of the "new page" button of the journal book. */
const val JOURNAL_ADD_PAGE_TEST_TAG = "journal-add-page"

/**
 * The journal book of one day: pages are shown as paper sheets that turn with a
 * 3D fold as you swipe. Pages can be added at the end, and each page opens the
 * editor (text, Polaroid photos, videos, drawings).
 *
 * Only this day's pages are shown, mirroring the old memories strip: the day
 * board opens the book on its own day.
 */
@Composable
fun JournalScreen(
    date: LocalDate,
    onBack: () -> Unit,
    viewModel: PlannerViewModel = appViewModel(),
) {
    val data by viewModel.data.collectAsState()
    val pages = PlannerQueries.journalPagesOn(data, date)
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { pages.size }

    var editorOpen by remember { mutableStateOf(false) }
    var editingPage by remember { mutableStateOf<JournalPage?>(null) }
    var scrollToNewest by remember { mutableStateOf(false) }

    LaunchedEffect(pages.size) {
        if (scrollToNewest && pages.isNotEmpty()) {
            pagerState.animateScrollToPage(pages.lastIndex)
            scrollToNewest = false
        }
    }
    // Deleting the last page of the book leaves the pager on an index that no
    // longer exists; clamp it back to the final page.
    LaunchedEffect(pages.size) {
        if (pages.isNotEmpty() && pagerState.currentPage > pages.lastIndex) {
            pagerState.scrollToPage(pages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(JOURNAL_SCREEN_TEST_TAG)
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.journal_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.journal_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (pages.isNotEmpty()) {
                IconButton(
                    onClick = {
                        editingPage = pages.getOrNull(pagerState.currentPage)
                        editorOpen = editingPage != null
                    },
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.journal_edit_page))
                }
            }
        }

        if (pages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(54.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.journal_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.journal_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ExtendedFloatingActionButton(
                            modifier = Modifier.testTag(JOURNAL_ADD_PAGE_TEST_TAG),
                            onClick = {
                                editingPage = null
                                editorOpen = true
                            },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.journal_new_page)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 0.dp,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val page = pages[pageIndex]
                    val offset = (pagerState.currentPage - pageIndex) +
                        pagerState.currentPageOffsetFraction
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 6.dp)
                            .graphicsLayer {
                                rotationY = offset * 58f
                                transformOrigin = TransformOrigin(1f, 0.5f)
                                cameraDistance = 22f * density
                                alpha = 1f - (offset.absoluteValue * 0.18f).coerceIn(0f, 0.5f)
                            },
                    ) {
                        JournalSheet(
                            paper = page.paper,
                            modifier = Modifier
                                .fillMaxSize()
                                .shadow(14.dp, RoundedCornerShape(18.dp), clip = false),
                        ) {
                            JournalPageContent(
                                page = page,
                                footer = stringResource(
                                    R.string.journal_page_of,
                                    PersianDigits.toPersian(pageIndex + 1),
                                    PersianDigits.toPersian(pages.size),
                                ),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            if (pagerState.currentPage > 0) {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.picker_prev_month),
                    )
                }
                Text(
                    text = stringResource(
                        R.string.journal_page_of,
                        PersianDigits.toPersian(pagerState.currentPage + 1),
                        PersianDigits.toPersian(pages.size),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            if (pagerState.currentPage < pages.lastIndex) {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    enabled = pagerState.currentPage < pages.lastIndex,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.picker_next_month),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                ExtendedFloatingActionButton(
                    modifier = Modifier.testTag(JOURNAL_ADD_PAGE_TEST_TAG),
                    onClick = {
                        editingPage = null
                        scrollToNewest = true
                        editorOpen = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    text = { Text(stringResource(R.string.journal_new_page)) },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }

    if (editorOpen) {
        JournalPageEditorDialog(
            initial = editingPage,
            date = date,
            viewModel = viewModel,
            onDismiss = { editorOpen = false },
        )
    }
}
