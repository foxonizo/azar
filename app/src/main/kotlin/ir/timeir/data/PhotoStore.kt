package ir.timeir.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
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
 * Stores user photos as JPEG files in the app's private storage and decodes
 * them into downscaled bitmaps for the UI.
 *
 * Picked photos are copied (and downscaled to at most [MAX_IMPORT_EDGE] px) at
 * import time. This keeps memories working after the picker's temporary read
 * grant expires, needs no storage permission, and lets widgets and
 * notifications read the same files.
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
            root.mkdirs()
            val id = UUID.randomUUID().toString()
            val target = File(root, "$id.jpg")
            val ok = target.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            bitmap.recycle()
            if (ok && target.length() > 0L) id else {
                target.delete()
                null
            }
        }.getOrNull()
    }

    /** A cached bitmap for [photoId], if it has already been decoded. */
    fun cached(photoId: String, maxEdge: Int = PREVIEW_EDGE): Bitmap? = cache.get(cacheKey(photoId, maxEdge))

    /**
     * Loads and downscales the photo on the IO dispatcher. Results are kept in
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

    /** Deletes the photos with the given ids; unknown ids are ignored. */
    fun delete(photoIds: Collection<String>) {
        if (photoIds.isEmpty()) return
        for (id in photoIds) {
            file(id)?.delete()
            val prefix = "$id@"
            cache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
        }
    }

    /** The file of a stored photo, or null when [photoId] is not a safe id. */
    fun file(photoId: String): File? {
        if (!photoId.matches(SAFE_ID)) return null
        return File(root, "$photoId.jpg")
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

        private val SAFE_ID = Regex("[A-Za-z0-9-]{1,64}")
    }
}
