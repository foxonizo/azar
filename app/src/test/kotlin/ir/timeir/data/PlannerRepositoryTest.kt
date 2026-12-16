package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalInkStroke
import ir.timeir.domain.planner.JournalInkTool
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlannerRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var photosDir: File
    private lateinit var photoStore: PhotoStore
    private lateinit var repository: PlannerRepository
    private var clock = 1_000L

    private val day: LocalDate = LocalDate.of(2026, 12, 15)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) {
            File(tempFolder.root, "planner.preferences_pb")
        }
        photosDir = File(tempFolder.root, "photos")
        photoStore = PhotoStore(context, photosDir)
        repository = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    private fun photoFile(id: String): File {
        photosDir.mkdirs()
        return File(photosDir, "$id.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
    }

    @Test
    fun `saving a task assigns an id, trims text and needs a time for reminders`() = runBlocking {
        val id = repository.saveTask(
            TaskItem(date = day, title = "  خرید نان  ", note = "  از نانوایی  ", reminder = true, time = null),
        )
        assertTrue(id.isNotBlank())

        val saved = repository.snapshot().tasks.single()
        assertEquals(id, saved.id)
        assertEquals("خرید نان", saved.title)
        assertEquals("از نانوایی", saved.note)
        assertFalse("a reminder without a time must be dropped", saved.reminder)
        assertEquals(1_000L, saved.createdAt)
        assertEquals(TaskColor.VIOLET, saved.color)
    }

    @Test
    fun `updating a task keeps its id and removes photos that were dropped`() = runBlocking {
        val keep = photoFile("keep")
        val drop = photoFile("drop")
        val id = repository.saveTask(
            TaskItem(
                date = day,
                title = "کار",
                time = LocalTime.of(17, 30),
                reminder = true,
                color = TaskColor.ROSE,
                photoIds = listOf("keep", "drop"),
            ),
        )
        clock = 2_000L
        val updated = TaskItem(
            id = id,
            date = day.plusDays(1),
            title = "کار ویرایششده",
            done = true,
            photoIds = listOf("keep"),
            createdAt = 1_000L,
        )
        repository.saveTask(updated)

        val tasks = repository.snapshot().tasks
        assertEquals(1, tasks.size)
        val stored = tasks.single()
        assertEquals(id, stored.id)
        assertEquals("کار ویرایششده", stored.title)
        assertEquals(day.plusDays(1), stored.date)
        assertTrue(stored.done)
        assertEquals(listOf("keep"), stored.photoIds)
        assertTrue("the kept photo must remain", keep.exists())
        assertFalse("the removed photo must be deleted from disk", drop.exists())
    }

    @Test
    fun `deleting a task removes it and its photos, unknown ids are ignored`() = runBlocking {
        photoFile("p1")
        val id = repository.saveTask(TaskItem(date = day, title = "کار", photoIds = listOf("p1")))
        repository.deleteTask("does-not-exist")
        repository.deleteTask(id)

        assertTrue(repository.snapshot().tasks.isEmpty())
        assertFalse(File(photosDir, "p1.jpg").exists())
    }

    @Test
    fun `journal pages and anniversaries survive a round trip through the JSON store`() = runBlocking {
        clock = 5_000L
        val pageId = repository.saveJournalPage(
            JournalPage(
                date = day,
                title = "  روز قشنگ  ",
                blocks = listOf(
                    JournalBlock(kind = JournalBlockKind.TEXT, text = "  سلام دنیا  "),
                    JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "x"),
                ),
            ),
        )
        val anniversaryId = repository.saveAnniversary(
            Anniversary(title = "  سالگرد ازدواج ", month = 9, day = 12, startYear = 1398, reminder = true),
        )

        // A second repository instance reads the same DataStore, proving the
        // data really went through encoding/decoding rather than memory.
        val reader = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
        val snapshot = reader.snapshot()

        val page = snapshot.journal.single()
        assertEquals(pageId, page.id)
        assertEquals("روز قشنگ", page.title)
        assertEquals("سلام دنیا", page.blocks.first().text)
        assertEquals("x", page.blocks.last().mediaId)
        assertEquals(5_000L, page.createdAt)

        val anniversary = snapshot.anniversaries.single()
        assertEquals(anniversaryId, anniversary.id)
        assertEquals("سالگرد ازدواج", anniversary.title)
        assertEquals(9, anniversary.month)
        assertEquals(12, anniversary.day)
        assertEquals(1398, anniversary.startYear)
        assertTrue(anniversary.reminder)

        repository.deleteJournalPage(pageId)
        repository.deleteAnniversary(anniversaryId)
        assertTrue(reader.snapshot().journal.isEmpty())
        assertTrue(reader.snapshot().anniversaries.isEmpty())
    }

    @Test
    fun `updating a journal page deletes media that was removed`() = runBlocking {
        val a = photoFile("a")
        val b = photoFile("b")
        val id = repository.saveJournalPage(
            JournalPage(
                date = day,
                blocks = listOf(
                    JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "a"),
                    JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "b"),
                ),
            ),
        )
        repository.saveJournalPage(
            JournalPage(
                id = id,
                date = day,
                blocks = listOf(JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "a")),
                createdAt = 1_000L,
            ),
        )
        assertEquals(
            listOf("a"),
            repository.snapshot().journal.single().blocks.map { it.mediaId },
        )
        assertTrue(a.exists())
        assertFalse(b.exists())
    }

    @Test
    fun `monthly anniversary recurrence survives the JSON store and old items default to yearly`() = runBlocking {
        val monthlyId = repository.saveAnniversary(
            Anniversary(
                title = "  ماهگرد  ",
                month = 4,
                day = 15,
                startYear = 1405,
                reminder = true,
                recurrence = AnniversaryRecurrence.MONTHLY,
            ),
        )
        val reader = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
        val monthly = reader.snapshot().anniversaries.single { it.id == monthlyId }
        assertEquals("ماهگرد", monthly.title)
        assertEquals(AnniversaryRecurrence.MONTHLY, monthly.recurrence)
        assertEquals(4, monthly.month)
        assertEquals(15, monthly.day)

        // An old stored anniversary without a recurrence field decodes as yearly.
        val key = stringPreferencesKey("planner_json")
        dataStore.edit { prefs ->
            prefs[key] = """
                {"version":2,"tasks":[],"journal":[],"anniversaries":[{"id":"old","title":"قدیمی","month":9,"day":12,"startYear":1398,"reminder":true,"createdAt":10}]}
            """.trimIndent()
        }
        val legacy = reader.snapshot().anniversaries.single()
        assertEquals("old", legacy.id)
        assertEquals(AnniversaryRecurrence.YEARLY, legacy.recurrence)
    }

    @Test
    fun `alarm flags and rich journal fields survive the JSON store and old items default off`() = runBlocking {
        val taskId = repository.saveTask(
            TaskItem(
                date = day,
                title = "زنگ‌دار",
                time = LocalTime.of(8, 0),
                reminder = false,
                alarm = true,
            ),
        )
        val noTimeId = repository.saveTask(
            TaskItem(date = day, title = "بدون ساعت", reminder = true, alarm = true),
        )
        val pageId = repository.saveJournalPage(
            JournalPage(
                date = day,
                title = "صفحهٔ آزاد",
                blocks = listOf(
                    JournalBlock(
                        kind = JournalBlockKind.TEXT,
                        text = "تیتر",
                        fontSize = 26,
                        bold = true,
                        strike = true,
                        highlight = 0xFFFFF3B0,
                        style = ir.timeir.domain.planner.JournalBlockStyle.TITLE,
                        checked = true,
                    ),
                    JournalBlock(kind = JournalBlockKind.DIVIDER),
                ),
            ),
        )
        val reader = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
        val snapshot = reader.snapshot()
        val savedTask = snapshot.tasks.single { it.id == taskId }
        assertFalse(savedTask.reminder)
        assertTrue(savedTask.alarm)
        val noTime = snapshot.tasks.single { it.id == noTimeId }
        assertFalse("a reminder/alarm without a time is dropped", noTime.reminder)
        assertFalse("a reminder/alarm without a time is dropped", noTime.alarm)
        val page = snapshot.journal.single { it.id == pageId }
        val text = page.blocks[0]
        assertEquals(ir.timeir.domain.planner.JournalBlockStyle.TITLE, text.style)
        assertTrue(text.strike)
        assertTrue(text.checked)
        assertEquals(0xFFFFF3B0, text.highlight)
        assertEquals(JournalBlockKind.DIVIDER, page.blocks[1].kind)

        // Old stored data without the new fields gets safe defaults.
        val key = stringPreferencesKey("planner_json")
        dataStore.edit { prefs ->
            prefs[key] = """
                {"version":2,"tasks":[{"id":"t","date":"2026-12-15","title":"قدیمی","reminder":true}],"journal":[{"id":"p","date":"2026-12-15","blocks":[{"id":"b","kind":"TEXT","text":"متن قدیمی"}]}],"anniversaries":[{"id":"a","title":"قدیمی","month":9,"day":12,"startYear":1398,"reminder":true}]}
            """.trimIndent()
        }
        val legacy = reader.snapshot()
        assertFalse(legacy.tasks.single().alarm)
        assertFalse(legacy.anniversaries.single().alarm)
        val oldBlock = legacy.journal.single().blocks.single()
        assertEquals(ir.timeir.domain.planner.JournalBlockStyle.BODY, oldBlock.style)
        assertFalse(oldBlock.strike)
        assertFalse(oldBlock.checked)
        assertEquals(0L, oldBlock.highlight)
    }

    @Test
    fun `legacy memories are read as journal pages and dropped by the next save`() = runBlocking {
        val key = stringPreferencesKey("planner_json")
        dataStore.edit { prefs ->
            prefs[key] = """
                {"version":1,"tasks":[],"memories":[{"id":"m1","date":"2026-03-21","caption":"خاطرهٔ قدیمی","photoIds":["p1","p2"],"createdAt":100}],"anniversaries":[]}
            """.trimIndent()
        }

        // Reading the old document exposes the memory as a journal page: the
        // caption becomes a text block and every photo a Polaroid photo block.
        val page = repository.snapshot().journal.single()
        assertEquals("memory-m1", page.id)
        assertEquals(LocalDate.of(2026, 3, 21), page.date)
        assertEquals(100L, page.createdAt)
        assertEquals(3, page.blocks.size)
        assertEquals(JournalBlockKind.TEXT, page.blocks[0].kind)
        assertEquals("خاطرهٔ قدیمی", page.blocks[0].text)
        assertEquals(listOf("p1", "p2"), page.blocks.drop(1).map { it.mediaId })
        assertTrue(page.blocks.drop(1).all { it.kind == JournalBlockKind.PHOTO })

        // The next write persists the migrated page and forgets the old list.
        repository.saveTask(TaskItem(date = day, title = "کار"))
        val raw = dataStore.data.first()[key].orEmpty()
        assertFalse("the legacy list must be dropped", raw.contains("memories"))
        assertEquals("memory-m1", repository.snapshot().journal.single().id)
        assertEquals("خاطرهٔ قدیمی", repository.snapshot().journal.single().blocks.first().text)
    }

    @Test
    fun `the work timer keeps elapsed time on stop and addWorkSession adds to it`() = runBlocking {
        clock = 10_000L
        val id = repository.saveTask(
            TaskItem(date = day, title = "کار مهم", work = true, estimateMinutes = 90),
        )
        repository.toggleWorkTimer(id)
        assertTrue(repository.snapshot().tasks.single().isWorkRunning)

        // 25 minutes later the timer is stopped: the session is folded into loggedMinutes.
        clock = 10_000L + 25 * 60_000L
        repository.toggleWorkTimer(id)
        val stopped = repository.snapshot().tasks.single()
        assertFalse(stopped.isWorkRunning)
        assertEquals(25, stopped.loggedMinutes)
        assertEquals(90, stopped.estimateMinutes)
        assertTrue(stopped.work)

        // A manually logged session adds to the total and keeps the task stored.
        repository.addWorkSession(stopped, 15)
        assertEquals(40, repository.snapshot().tasks.single().loggedMinutes)
        assertEquals(40, repository.snapshot().tasks.single().workedMinutes(clock))
    }

    @Test
    fun `journal library metadata ink strokes and page templates survive the JSON store`() = runBlocking {
        clock = 9_000L
        val pageId = repository.saveJournalPage(
            JournalPage(
                date = day,
                title = "یادداشت قلمی",
                paper = JournalPaper.GRID,
                backgroundColor = 0xFFFFF5E1,
                folder = "خاطرات سفر",
                tags = listOf("سفر", "غروب"),
                favorite = true,
                pinned = true,
                locked = true,
                blocks = listOf(
                    JournalBlock(
                        kind = JournalBlockKind.TEXT,
                        text = "متن تراز شده",
                        font = ir.timeir.domain.planner.JournalFont.NASTALIQ,
                        align = JournalAlign.JUSTIFY,
                        indent = 2,
                        style = ir.timeir.domain.planner.JournalBlockStyle.BODY,
                    ),
                    JournalBlock(
                        kind = JournalBlockKind.INK,
                        ink = listOf(
                            JournalInkStroke(
                                points = listOf(0.1f, 0.2f, 0.5f, 0.6f, 0.9f, 0.3f),
                                color = 0xFF6D5DF6,
                                width = 0.02f,
                                opacity = 0.8f,
                                tool = JournalInkTool.MARKER,
                            ),
                            JournalInkStroke(
                                points = listOf(0.2f, 0.3f, 0.7f, 0.8f),
                                color = 0xFF1B8A63,
                                width = 0.008f,
                                opacity = 0.65f,
                                tool = JournalInkTool.PENCIL,
                            ),
                        ),
                    ),
                    JournalBlock(
                        kind = JournalBlockKind.PHOTO,
                        mediaId = "positioned-photo",
                        widthFraction = 0.6f,
                        rotation = 12f,
                        posX = 0.3f,
                        posY = 0.7f,
                    ),
                ),
                ink = listOf(
                    JournalInkStroke(
                        points = listOf(0.15f, 0.25f, 0.55f, 0.65f),
                        color = 0xFFE85C86,
                        width = 0.025f,
                        opacity = 0.9f,
                        tool = JournalInkTool.HIGHLIGHTER,
                    ),
                ),
            ),
        )
        val reader = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
        val page = reader.snapshot().journal.single { it.id == pageId }
        assertEquals(JournalPaper.GRID, page.paper)
        assertEquals(0xFFFFF5E1, page.backgroundColor)
        assertEquals("خاطرات سفر", page.folder)
        assertEquals(listOf("سفر", "غروب"), page.tags)
        assertTrue(page.favorite)
        assertTrue(page.pinned)
        assertTrue(page.locked)
        assertNull(page.trashedAt)
        val text = page.blocks[0]
        assertEquals(ir.timeir.domain.planner.JournalFont.NASTALIQ, text.font)
        assertEquals(JournalAlign.JUSTIFY, text.align)
        assertEquals(2, text.indent)
        val ink = page.blocks[1]
        assertEquals(JournalBlockKind.INK, ink.kind)
        assertEquals(2, ink.ink.size)
        assertEquals(listOf(0.1f, 0.2f, 0.5f, 0.6f, 0.9f, 0.3f), ink.ink[0].points)
        assertEquals(JournalInkTool.MARKER, ink.ink[0].tool)
        assertEquals(0.02f, ink.ink[0].width, 0.0001f)
        assertEquals(0.8f, ink.ink[0].opacity, 0.0001f)
        assertEquals(JournalInkTool.PENCIL, ink.ink[1].tool)
        assertEquals(0.008f, ink.ink[1].width, 0.0001f)
        val positioned = page.blocks[2]
        assertEquals(0.3f, positioned.posX, 0.0001f)
        assertEquals(0.7f, positioned.posY, 0.0001f)
        assertEquals(0.6f, positioned.widthFraction, 0.0001f)
        assertEquals(12f, positioned.rotation, 0.0001f)
        assertEquals(1, page.ink.size)
        assertEquals(listOf(0.15f, 0.25f, 0.55f, 0.65f), page.ink[0].points)
        assertEquals(JournalInkTool.HIGHLIGHTER, page.ink[0].tool)

        // The daily-log template is stored by name too.
        val diaryId = repository.saveJournalPage(
            JournalPage(date = day, title = "دفتر روزانه", paper = JournalPaper.DIARY),
        )
        assertEquals(JournalPaper.DIARY, reader.snapshot().journal.single { it.id == diaryId }.paper)
    }

    @Test
    fun `trashed journal pages are hidden, restorable and purged after thirty days`() = runBlocking {
        val shared = photoFile("shared-photo")
        val unique = photoFile("unique-photo")
        clock = 10_000L
        val trashedId = repository.saveJournalPage(
            JournalPage(
                date = day,
                title = "یادداشت دورریز",
                blocks = listOf(
                    JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "shared-photo"),
                    JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "unique-photo"),
                ),
            ),
        )
        val activeId = repository.saveJournalPage(
            JournalPage(
                date = day,
                title = "یادداشت فعال",
                blocks = listOf(JournalBlock(kind = JournalBlockKind.PHOTO, mediaId = "shared-photo")),
            ),
        )

        repository.trashJournalPage(trashedId)
        clock = 11_000L
        var snapshot = repository.snapshot()
        val trashed = snapshot.journal.single { it.id == trashedId }
        assertEquals(10_000L, trashed.trashedAt)
        assertEquals(listOf(activeId), PlannerQueries.activeJournal(snapshot).map { it.id })
        assertEquals(listOf(trashedId), PlannerQueries.trashedJournal(snapshot).map { it.id })
        assertEquals(listOf(activeId), PlannerQueries.journalPagesOn(snapshot, day).map { it.id })

        // Restoring brings it back to the active list.
        repository.restoreJournalPage(trashedId)
        snapshot = repository.snapshot()
        assertNull(snapshot.journal.single { it.id == trashedId }.trashedAt)
        assertTrue(PlannerQueries.activeJournal(snapshot).any { it.id == trashedId })
        assertTrue(PlannerQueries.trashedJournal(snapshot).isEmpty())

        // Trash again at 20_000 and purge: just before 30 days nothing goes, after it does.
        clock = 20_000L
        repository.trashJournalPage(trashedId)
        repository.purgeExpiredTrash(nowMillis = 20_000L + PlannerRepository.TRASH_RETENTION_MS)
        assertTrue(PlannerQueries.trashedJournal(repository.snapshot()).any { it.id == trashedId })
        repository.purgeExpiredTrash(nowMillis = 20_000L + PlannerRepository.TRASH_RETENTION_MS + 1)
        snapshot = repository.snapshot()
        assertTrue(snapshot.journal.none { it.id == trashedId })
        assertTrue("active page stays", snapshot.journal.any { it.id == activeId })
        assertTrue("media still used by the active page stays", shared.exists())
        assertFalse("media only used by the purged page is deleted", unique.exists())
    }

    @Test
    fun `legacy journal pages get safe metadata defaults`() = runBlocking {
        val key = stringPreferencesKey("planner_json")
        dataStore.edit { prefs ->
            prefs[key] = """
                {"version":2,"tasks":[],"journal":[{"id":"old-page","date":"2026-12-15","paper":"UNKNOWN","blocks":[{"id":"b","kind":"TEXT","text":"متن"}]}],"anniversaries":[]}
            """.trimIndent()
        }
        val page = repository.snapshot().journal.single()
        assertEquals(JournalPaper.LINED, page.paper)
        assertEquals("", page.folder)
        assertTrue(page.tags.isEmpty())
        assertFalse(page.favorite)
        assertFalse(page.pinned)
        assertFalse(page.locked)
        assertNull(page.trashedAt)
        assertEquals(0L, page.backgroundColor)
        assertTrue(page.ink.isEmpty())
        assertEquals(0, page.blocks.single().indent)
        assertEquals(-1f, page.blocks.single().posX, 0.0001f)
        assertEquals(-1f, page.blocks.single().posY, 0.0001f)
    }

    @Test
    fun `photo store rejects unsafe ids and deletes files`() = runBlocking {
        assertNull(photoStore.file("../secret"))
        assertNull(photoStore.file("a/b"))
        assertNull(photoStore.file(""))
        assertTrue(photoStore.load("missing") == null)

        val file = photoFile("safe-id-123")
        assertEquals(file, photoStore.file("safe-id-123"))
        photoStore.delete(listOf("safe-id-123", "../secret"))
        assertFalse(file.exists())
    }
}
