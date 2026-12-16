package ir.timeir.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AppBackupManagerTest {

    private lateinit var context: Context
    private lateinit var manager: AppBackupManager
    private lateinit var datastoreDir: File
    private lateinit var photosDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        manager = AppBackupManager(context)
        datastoreDir = File(context.filesDir, "datastore").apply { deleteRecursively(); mkdirs() }
        photosDir = File(context.filesDir, "photos").apply { deleteRecursively(); mkdirs() }
    }

    @After
    fun tearDown() {
        datastoreDir.deleteRecursively()
        photosDir.deleteRecursively()
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `export and import round trip restores all datastores and media`() {
        File(datastoreDir, "planner.preferences_pb").writeBytes(bytes(1, 2, 3, 4))
        File(datastoreDir, "settings.preferences_pb").writeBytes(bytes(5, 6))
        File(datastoreDir, "health.preferences_pb").writeBytes(bytes(7, 8, 9))
        File(photosDir, "photo-1.jpg").writeBytes(bytes(10, 11, 12))
        File(photosDir, "video-1.mp4").writeBytes(bytes(13, 14, 15, 16))
        File(photosDir, "video-1-thumb.jpg").writeBytes(bytes(17, 18))
        // Files outside the media allow-list are not exported.
        File(photosDir, "notes.txt").writeText("not media")

        val exported = ByteArrayOutputStream()
        val exportSummary = manager.exportToStream(exported)
        assertEquals(3, exportSummary.datastoreFiles)
        assertEquals(3, exportSummary.mediaFiles)
        assertTrue(exported.size() > 20)

        // Wipe local state and add an old photo that must disappear after import.
        datastoreDir.deleteRecursively()
        photosDir.deleteRecursively()
        photosDir.mkdirs()
        File(photosDir, "old-photo.jpg").writeBytes(bytes(99))

        val importSummary = manager.importFromStream(ByteArrayInputStream(exported.toByteArray()))
        assertEquals(3, importSummary.datastoreFiles)
        assertEquals(3, importSummary.mediaFiles)
        assertArrayEquals(bytes(1, 2, 3, 4), File(datastoreDir, "planner.preferences_pb").readBytes())
        assertArrayEquals(bytes(5, 6), File(datastoreDir, "settings.preferences_pb").readBytes())
        assertArrayEquals(bytes(7, 8, 9), File(datastoreDir, "health.preferences_pb").readBytes())
        assertArrayEquals(bytes(10, 11, 12), File(photosDir, "photo-1.jpg").readBytes())
        assertArrayEquals(bytes(13, 14, 15, 16), File(photosDir, "video-1.mp4").readBytes())
        assertArrayEquals(bytes(17, 18), File(photosDir, "video-1-thumb.jpg").readBytes())
        assertFalse(File(photosDir, "old-photo.jpg").exists())
        assertFalse(File(photosDir, "notes.txt").exists())
    }

    @Test
    fun `import rejects zips without azar metadata or with path traversal`() {
        val invalid = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("../evil.txt"))
                zip.write("bad".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        var failed = false
        runCatching { manager.importFromStream(ByteArrayInputStream(invalid)) }.onFailure { failed = true }
        assertTrue("a zip with traversal and no metadata must be rejected", failed)
        assertFalse(File(context.filesDir.parentFile, "evil.txt").exists())

        val noMeta = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("datastore/planner.preferences_pb"))
                zip.write(bytes(1, 2))
                zip.closeEntry()
            }
        }.toByteArray()
        failed = false
        runCatching { manager.importFromStream(ByteArrayInputStream(noMeta)) }.onFailure { failed = true }
        assertTrue("a zip without backup_meta.json must be rejected", failed)
    }
}
