package ir.timeir.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

/**
 * The status-bar icon and the larger notification tile are drawn at runtime, so
 * these tests render real bitmaps and check the square tile + number cut-out.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DayNumberIconTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun isOpaque(bitmap: Bitmap, x: Int, y: Int): Boolean =
        (bitmap.getPixel(x, y) ushr 24) > 32

    private fun opaquePixels(bitmap: Bitmap): List<Pair<Int, Int>> = buildList {
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (isOpaque(bitmap, x, y)) add(x to y)
            }
        }
    }

    @Test
    fun `bitmap matches the 24dp status bar icon size`() {
        val density = context.resources.displayMetrics.density
        val bitmap = DayNumberIcon.create(context, 7)
        val expected = (24f * density).roundToInt()
        assertEquals(expected, bitmap.width)
        assertEquals(expected, bitmap.height)
    }

    @Test
    fun `status icon is a contrasting square tile with the number cut out`() {
        val bitmap = DayNumberIcon.create(context, 22)
        val total = bitmap.width * bitmap.height
        var opaque = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = pixel ushr 24
                if (alpha > 32) {
                    opaque++
                    // Alpha-only silhouette: every visible pixel is white, which
                    // the status bar tints to contrast with its background.
                    assertEquals("pixel at $x,$y must be white", 0xFFFFFF, pixel and 0xFFFFFF)
                }
            }
        }
        // Corners outside the inset tile stay transparent.
        assertFalse(isOpaque(bitmap, 0, 0))
        assertFalse(isOpaque(bitmap, bitmap.width - 1, 0))
        assertFalse(isOpaque(bitmap, 0, bitmap.height - 1))
        assertFalse(isOpaque(bitmap, bitmap.width - 1, bitmap.height - 1))
        // The tile covers most of the canvas, unlike the old thin digit-only icon.
        assertTrue("tile is too small: $opaque/$total", opaque > total * 0.55f)
        // The number is a transparent cut-out inside the opaque tile.
        val inset = (bitmap.width * 0.12f).roundToInt()
        var transparentInside = 0
        for (y in inset until bitmap.height - inset) {
            for (x in inset until bitmap.width - inset) {
                if (!isOpaque(bitmap, x, y)) transparentInside++
            }
        }
        assertTrue("expected a transparent number cut-out in the tile", transparentInside > 0)
        assertTrue("tile should not be a solid block", opaque < total * 0.95f)
    }

    @Test
    fun `single and double digit days both render a visible tile`() {
        for (day in listOf(1, 7, 9, 10, 22, 30, 31)) {
            val bitmap = DayNumberIcon.create(context, day)
            val pixels = opaquePixels(bitmap)
            assertTrue("day $day drew nothing", pixels.isNotEmpty())
            val minX = pixels.minOf { it.first }
            val maxX = pixels.maxOf { it.first }
            val minY = pixels.minOf { it.second }
            val maxY = pixels.maxOf { it.second }
            assertTrue("day $day clipped on the left", minX >= 0)
            assertTrue("day $day clipped on the right", maxX <= bitmap.width - 1)
            assertTrue("day $day clipped on the top", minY >= 0)
            assertTrue("day $day clipped at the bottom", maxY <= bitmap.height - 1)
        }
    }

    @Test
    fun `notification tile renders explicit dark and light colour variants`() {
        val density = context.resources.displayMetrics.density
        val sizeDp = 42f
        val expected = (sizeDp * density).roundToInt()

        // Dark Android theme: white square with a black number.
        val dark = DayNumberIcon.createFilled(context, 15, sizeDp, Color.WHITE, Color.BLACK)
        assertEquals(expected, dark.width)
        assertEquals(expected, dark.height)
        var white = 0
        var black = 0
        for (y in 0 until dark.height) {
            for (x in 0 until dark.width) {
                val pixel = dark.getPixel(x, y)
                if ((pixel ushr 24) < 200) continue
                when (pixel and 0xFFFFFF) {
                    0xFFFFFF -> white++
                    0x000000 -> black++
                }
            }
        }
        assertTrue("white square pixels missing", white > dark.width * dark.height * 0.4f)
        assertTrue("black number pixels missing", black > 0)

        // Light Android theme: dark square with a white number.
        val light = DayNumberIcon.createFilled(context, 15, sizeDp, Color.BLACK, Color.WHITE)
        var darkSquare = 0
        var whiteNumber = 0
        for (y in 0 until light.height) {
            for (x in 0 until light.width) {
                val pixel = light.getPixel(x, y)
                if ((pixel ushr 24) < 200) continue
                when (pixel and 0xFFFFFF) {
                    0x000000 -> darkSquare++
                    0xFFFFFF -> whiteNumber++
                }
            }
        }
        assertTrue("dark square pixels missing", darkSquare > light.width * light.height * 0.4f)
        assertTrue("white number pixels missing", whiteNumber > 0)
    }
}
