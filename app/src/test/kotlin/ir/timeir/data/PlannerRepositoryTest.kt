package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    fun `memories and anniversaries survive a round trip through the JSON store`() = runBlocking {
        clock = 5_000L
        val memoryId = repository.saveMemory(
            MemoryItem(date = day, caption = "  روز قشنگ  ", photoIds = listOf("x", "y")),
        )
        val anniversaryId = repository.saveAnniversary(
            Anniversary(title = "  سالگرد ازدواج ", month = 9, day = 12, startYear = 1398, reminder = true),
        )

        // A second repository instance reads the same DataStore, proving the
        // data really went through encoding/decoding rather than memory.
        val reader = PlannerRepository(context, photoStore, now = { clock }, dataStore = dataStore)
        val snapshot = reader.snapshot()

        val memory = snapshot.memories.single()
        assertEquals(memoryId, memory.id)
        assertEquals("روز قشنگ", memory.caption)
        assertEquals(listOf("x", "y"), memory.photoIds)
        assertEquals(5_000L, memory.createdAt)

        val anniversary = snapshot.anniversaries.single()
        assertEquals(anniversaryId, anniversary.id)
        assertEquals("سالگرد ازدواج", anniversary.title)
        assertEquals(9, anniversary.month)
        assertEquals(12, anniversary.day)
        assertEquals(1398, anniversary.startYear)
        assertTrue(anniversary.reminder)

        repository.deleteMemory(memoryId)
        repository.deleteAnniversary(anniversaryId)
        assertTrue(reader.snapshot().memories.isEmpty())
        assertTrue(reader.snapshot().anniversaries.isEmpty())
    }

    @Test
    fun `updating a memory deletes removed photos`() = runBlocking {
        val a = photoFile("a")
        val b = photoFile("b")
        val id = repository.saveMemory(MemoryItem(date = day, photoIds = listOf("a", "b")))
        repository.saveMemory(MemoryItem(id = id, date = day, caption = "فقط یکی", photoIds = listOf("a"), createdAt = 1_000L))
        assertEquals(listOf("a"), repository.snapshot().memories.single().photoIds)
        assertTrue(a.exists())
        assertFalse(b.exists())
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
