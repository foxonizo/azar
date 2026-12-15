package ir.timeir.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Stores user media (photos, drawings, videos) in the app's private storage and
 * decodes images into downscaled bitmaps for the UI.
 *
 * Picked photos are copied and downscaled to at most [MAX_IMPORT_EDGE] px at
 * import time; drawings are saved as transparent PNGs; videos are copied up to
 * [MAX_VIDEO_BYTES] with a JPEG thumbnail extracted from the first second. This
 * keeps the journal working after the picker's temporary read grant expires,
 * needs no storage permission, and lets widgets and notifications read the same
 * files. No Media3/ExoPlayer dependency is used: playback goes through the
 * platform `VideoView`.
 */
class PhotoStore(
    context: Context,
    private val root: File = File(context.applicationContext.filesDir, "photos"),
) {
    private val appContext = context.applicationContext

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Copies the image behind [uri] into private storage. Returns the new photo
     * id, or null when the image cannot be read or decoded. Runs on the IO
     * dispatcher.
     */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeUri(uri) ?: return@runCatching null
            val id = saveJpeg(bitmap)
            bitmap.recycle()
            id
        }.getOrNull()
    }

    /**
     * Copies the video behind [uri] (up to [MAX_VIDEO_BYTES]) into private
     * storage and extracts a thumbnail. Returns the video id, or null on
     * failure. The thumbnail is stored under the id returned by
     * [thumbnailId] for the same video id.
     */
    suspend fun importVideo(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            root.mkdirs()
            val id = UUID.randomUUID().toString()
            val target = File(root, "$id.mp4")
            val copied = appContext.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_VIDEO_BYTES) return@use false
                        output.write(buffer, 0, read)
                    }
                    true
                }
            } ?: false
            if (!copied) {
                target.delete()
                return@runCatching null
            }
            runCatching { writeVideoThumbnail(target, thumbnailId(id)) }
            id
        }.getOrNull()
    }

    /**
     * Saves [bitmap] as a transparent PNG and returns its id. The bitmap is
     * recycled by this call. Used by the journal drawing canvas.
     */
    suspend fun saveDrawing(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            root.mkdirs()
            val id = UUID.randomUUID().toString()
            val target = File(root, "$id.png")
            val ok = target.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            if (ok && target.length() > 0L) id else {
                target.delete()
                null
            }
        }.getOrNull()
    }

    /** The id of the thumbnail belonging to a video id. */
    fun thumbnailId(videoId: String): String = "$videoId-thumb"

    /** A cached bitmap for [photoId], if it has already been decoded. */
    fun cached(photoId: String, maxEdge: Int = PREVIEW_EDGE): Bitmap? = cache.get(cacheKey(photoId, maxEdge))

    /**
     * Loads and downscales the image on the IO dispatcher. Results are kept in
     * an in-memory LRU cache so scrolling does not decode again.
     */
    suspend fun load(photoId: String, maxEdge: Int = PREVIEW_EDGE): Bitmap? {
        cached(photoId, maxEdge)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = file(photoId) ?: return@withContext null
            if (!file.exists()) return@withContext null
            val bitmap = runCatching { decodeFile(file, maxEdge) }.getOrNull() ?: return@withContext null
            cache.put(cacheKey(photoId, maxEdge), bitmap)
            bitmap
        }
    }

    /** The playable video file of [videoId], or null when it is missing. */
    fun videoFile(videoId: String): File? {
        if (!videoId.matches(SAFE_ID)) return null
        val file = File(root, "$videoId.mp4")
        return if (file.exists()) file else null
    }

    /** Deletes every stored file (image, drawing or video) with the given ids. */
    fun delete(photoIds: Collection<String>) {
        if (photoIds.isEmpty()) return
        for (id in photoIds) {
            if (!id.matches(SAFE_ID)) continue
            for (extension in EXTENSIONS) File(root, "$id.$extension").delete()
            // Videos keep a JPEG thumbnail next to the MP4.
            File(root, "$id-thumb.jpg").delete()
            val prefix = "$id@"
            cache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
        }
    }

    /** The image file of a stored photo/drawing, or null when [photoId] is not a safe id. */
    fun file(photoId: String): File? {
        if (!photoId.matches(SAFE_ID)) return null
        for (extension in IMAGE_EXTENSIONS) {
            val candidate = File(root, "$photoId.$extension")
            if (candidate.exists()) return candidate
        }
        return File(root, "$photoId.jpg")
    }

    private fun saveJpeg(bitmap: Bitmap): String? {
        root.mkdirs()
        val id = UUID.randomUUID().toString()
        val target = File(root, "$id.jpg")
        val ok = target.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (ok && target.length() > 0L) return id
        target.delete()
        return null
    }

    private fun writeVideoThumbnail(video: File, thumbId: String) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L) ?: retriever.frameAtTime ?: return
            val edge = max(frame.width, frame.height)
            val scaled = if (edge > PREVIEW_EDGE && edge > 0) {
                val scale = PREVIEW_EDGE.toFloat() / edge
                Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * scale).roundToInt().coerceAtLeast(1),
                    (frame.height * scale).roundToInt().coerceAtLeast(1),
                    true,
                )
            } else {
                frame
            }
            val target = File(root, "$thumbId.jpg")
            target.outputStream().use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 82, out) }
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
        } catch (_: Exception) {
            // A missing thumbnail is not fatal: the journal shows a video icon.
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun cacheKey(photoId: String, maxEdge: Int) = "$photoId@$maxEdge"

    private fun decodeUri(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val edge = max(w, h)
                if (edge > MAX_IMPORT_EDGE && edge > 0) {
                    val scale = MAX_IMPORT_EDGE.toFloat() / edge
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }
        // API 26-27: sample down while decoding.
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_IMPORT_EDGE)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun decodeFile(file: File, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val edge = max(decoded.width, decoded.height)
        if (edge <= maxEdge) return decoded
        val scale = maxEdge.toFloat() / edge
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var edge = max(width, height)
        while (edge / 2 >= maxEdge) {
            edge /= 2
            sample *= 2
        }
        return sample
    }

    private fun cacheSizeKb(): Int =
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    companion object {
        /** Longest edge of a stored photo. */
        const val MAX_IMPORT_EDGE = 1600

        /** Longest edge of a bitmap decoded for cards and boards. */
        const val PREVIEW_EDGE = 720

        /** Cap for imported journal videos (30 MB) to keep storage bounded. */
        const val MAX_VIDEO_BYTES = 30L * 1024 * 1024

        private val SAFE_ID = Regex("[A-Za-z0-9-]{1,72}")

        private val IMAGE_EXTENSIONS = listOf("jpg", "png")
        private val EXTENSIONS = listOf("jpg", "png", "mp4")
    }
}
