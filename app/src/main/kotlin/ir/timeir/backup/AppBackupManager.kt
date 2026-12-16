package ir.timeir.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import ir.timeir.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A short summary returned after an export or import so the UI can report success. */
data class BackupSummary(
    val datastoreFiles: Int,
    val mediaFiles: Int,
    val exportedAt: Long,
)

/**
 * Portable, fully offline backup of everything Azar keeps on the device:
 *
 * - the three Preferences DataStore files (`planner`, `settings`, `health`),
 * - the private `photos/` folder (journal photos, drawings, video thumbs and clips),
 *
 * exported as a single ZIP chosen by the user through the Storage Access
 * Framework. No storage permission or network access is needed. Import validates
 * every entry against a strict allow-list, writes to a staging folder first and
 * then replaces the app data; the caller restarts the process so the fresh
 * DataStore files are read from disk.
 */
class AppBackupManager(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun exportTo(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val output = appContext.contentResolver.openOutputStream(uri, "w")
                ?: error("cannot open backup output")
            output.use { exportToStream(it) }
        }
    }

    suspend fun importFrom(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: error("cannot open backup input")
            input.use { importFromStream(it) }
        }
    }

    internal fun exportToStream(output: OutputStream): BackupSummary {
        val datastoreDir = File(appContext.filesDir, "datastore")
        val photosDir = File(appContext.filesDir, "photos")
        val datastores = DATASTORE_FILES
            .mapNotNull { name -> File(datastoreDir, name).takeIf { it.isFile && it.canRead() } }
        val media = photosDir.listFiles()
            ?.filter { it.isFile && SAFE_MEDIA.matches(it.name) }
            ?.sortedBy { it.name }
            .orEmpty()
        val meta = BackupMeta(
            version = BACKUP_VERSION,
            exportedAt = System.currentTimeMillis(),
            datastores = datastores.map { it.name },
            mediaCount = media.size,
        )

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.putNextEntry(ZipEntry(META_ENTRY))
            zip.write(json.encodeToString(meta).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (file in datastores) {
                zip.putNextEntry(ZipEntry("datastore/${file.name}"))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
            for (file in media) {
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return BackupSummary(datastores.size, media.size, meta.exportedAt)
    }

    internal fun importFromStream(input: InputStream): BackupSummary {
        val tempDir = File(appContext.cacheDir, "backup_import_${System.currentTimeMillis()}")
        tempDir.mkdirs()
        try {
            var meta: BackupMeta? = null
            val datastores = LinkedHashMap<String, File>()
            val media = LinkedHashMap<String, File>()
            var entries = 0
            var totalBytes = 0L

            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    entries++
                    if (entries > MAX_ENTRIES) error("too many entries")
                    val name = entry.name.replace('\\', '/')
                    if (name.startsWith("/") || name.contains("..")) error("unsafe path")
                    when {
                        name == META_ENTRY -> {
                            val raw = readLimited(zip, MAX_META_BYTES)
                            meta = runCatching {
                                json.decodeFromString<BackupMeta>(raw.toString(Charsets.UTF_8))
                            }.getOrNull()
                        }
                        name.startsWith("datastore/") -> {
                            val base = name.removePrefix("datastore/")
                            if (base !in DATASTORE_FILES) error("unknown datastore")
                            val target = File(tempDir, "datastore/$base")
                            target.parentFile?.mkdirs()
                            totalBytes += copyLimited(zip, target, MAX_FILE_BYTES, MAX_TOTAL_BYTES - totalBytes)
                            datastores[base] = target
                        }
                        name.startsWith("photos/") -> {
                            val base = name.removePrefix("photos/")
                            if (!SAFE_MEDIA.matches(base)) error("unsafe media")
                            val target = File(tempDir, "photos/$base")
                            target.parentFile?.mkdirs()
                            totalBytes += copyLimited(zip, target, MAX_FILE_BYTES, MAX_TOTAL_BYTES - totalBytes)
                            media[base] = target
                        }
                        else -> error("unknown entry")
                    }
                    zip.closeEntry()
                }
            }

            val parsed = meta ?: error("missing backup metadata")
            if (parsed.version != BACKUP_VERSION) error("unsupported backup version")
            if (datastores.isEmpty() && media.isEmpty()) error("empty backup")

            val datastoreDir = File(appContext.filesDir, "datastore")
            if (!datastoreDir.exists()) datastoreDir.mkdirs()
            DATASTORE_FILES.forEach { File(datastoreDir, it).delete() }
            datastores.forEach { (name, source) ->
                source.copyTo(File(datastoreDir, name), overwrite = true)
            }

            val photosDir = File(appContext.filesDir, "photos")
            if (!photosDir.exists()) photosDir.mkdirs()
            photosDir.listFiles()?.forEach { it.delete() }
            media.forEach { (name, source) ->
                source.copyTo(File(photosDir, name), overwrite = true)
            }
            return BackupSummary(datastores.size, media.size, parsed.exportedAt)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    /**
     * Opens a fresh task with the imported data and exits this process shortly
     * after, so DataStore reloads the replaced files from disk.
     */
    fun restartApp() {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        runCatching { appContext.startActivity(intent) }
        Handler(Looper.getMainLooper()).postDelayed({
            Runtime.getRuntime().exit(0)
        }, 700)
    }

    private fun readLimited(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > max) error("entry too large")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyLimited(input: InputStream, target: File, maxFile: Long, remainingTotal: Long): Long {
        val limit = minOf(maxFile, remainingTotal)
        if (limit <= 0L) error("backup too large")
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        target.outputStream().use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) error("backup too large")
                out.write(buffer, 0, read)
            }
        }
        return total
    }

    @Serializable
    private data class BackupMeta(
        val version: Int = BACKUP_VERSION,
        val exportedAt: Long = 0L,
        val datastores: List<String> = emptyList(),
        val mediaCount: Int = 0,
    )

    companion object {
        const val BACKUP_VERSION = 1
        private const val META_ENTRY = "backup_meta.json"
        private const val MAX_ENTRIES = 5000
        private const val MAX_META_BYTES = 128 * 1024
        private const val MAX_FILE_BYTES = 200L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 1024L * 1024 * 1024

        /** Preferences DataStore files that make up the app's local state. */
        val DATASTORE_FILES = listOf(
            "planner.preferences_pb",
            "settings.preferences_pb",
            "health.preferences_pb",
        )

        /** Only plain media file names produced by PhotoStore are accepted. */
        private val SAFE_MEDIA = Regex("[A-Za-z0-9@_-]{1,120}\\.(jpg|jpeg|png|mp4)")
    }
}
