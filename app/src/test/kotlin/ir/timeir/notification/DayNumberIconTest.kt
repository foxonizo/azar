package ir.timeir.notification

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

/**
 * The status-bar icon is drawn at runtime, so these tests render the real bitmap
 * and check that the Persian digits are actually visible and never clipped.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DayNumberIconTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun isOpaque(bitmap: Bitmap, x: Int, y: Int): Boolean =
        (bitmap.getPixel(x, y) ushr 24) > 0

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
    fun `single and double digit days both draw visible glyphs`() {
        for (day in listOf(1, 7, 9, 10, 22, 30, 31)) {
            val bitmap = DayNumberIcon.create(context, day)
            val pixels = opaquePixels(bitmap)
            assertTrue("day $day drew nothing", pixels.isNotEmpty())
        }
    }

    @Test
    fun `two digit numbers do not touch the icon edges`() {
        for (day in listOf(10, 22, 29, 30, 31)) {
            val bitmap = DayNumberIcon.create(context, day)
            val pixels = opaquePixels(bitmap)
            assertTrue("day $day drew nothing", pixels.isNotEmpty())

            val minX = pixels.minOf { it.first }
            val maxX = pixels.maxOf { it.first }
            val minY = pixels.minOf { it.second }
            val maxY = pixels.maxOf { it.second }

            assertTrue("day $day clipped on the left", minX >= 1)
            assertTrue("day $day clipped on the right", maxX <= bitmap.width - 2)
            assertTrue("day $day clipped on the top", minY >= 1)
            assertTrue("day $day clipped at the bottom", maxY <= bitmap.height - 2)
        }
    }

    @Test
    fun `glyphs fill almost the whole 24dp icon without synthetic bolding`() {
        // Single digit: limited by the icon height, so the glyph must be tall.
        val single = DayNumberIcon.create(context, 9)
        val singlePixels = opaquePixels(single)
        assertTrue("day 9 drew nothing", singlePixels.isNotEmpty())
        val singleHeight = singlePixels.maxOf { it.second } - singlePixels.minOf { it.second } + 1
        assertTrue(
            "single digit is too small: $singleHeight in ${single.height}",
            singleHeight >= single.height * 0.80f,
        )

        // Two digits are wider than tall: they span almost the full width, while
        // their height is proportionally smaller because the width is the limit.
        for (day in listOf(10, 22, 29, 30, 31)) {
            val bitmap = DayNumberIcon.create(context, day)
            val pixels = opaquePixels(bitmap)
            val width = pixels.maxOf { it.first } - pixels.minOf { it.first } + 1
            val height = pixels.maxOf { it.second } - pixels.minOf { it.second } + 1
            assertTrue(
                "day $day is too small: ${width}x$height in ${bitmap.width}",
                width >= bitmap.width * 0.85f && height >= bitmap.height * 0.55f,
            )
            // No pixel touches the edge of the canvas (never clipped).
            assertTrue(pixels.none { (x, y) -> x == 0 || y == 0 || x == bitmap.width - 1 || y == bitmap.height - 1 })
        }
    }

    @Test
    fun `icon is a transparent silhouette rather than a filled square`() {
        val bitmap = DayNumberIcon.create(context, 22)
        val total = bitmap.width * bitmap.height
        var opaqueCount = 0
        var fullyOpaque = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = pixel ushr 24
                if (alpha == 0) continue
                opaqueCount++
                // Glyphs are white; anti-aliased edges are white with lower alpha.
                assertEquals("non-white glyph pixel at $x,$y", 0xFFFFFF, pixel and 0xFFFFFF)
                if (alpha == 255) fullyOpaque++
            }
        }
        assertTrue("icon drew nothing", opaqueCount > 0)
        assertTrue("no solid glyph pixels", fullyOpaque > 0)
        // A filled square would cover every pixel.
        assertTrue("unexpectedly many painted pixels: $opaqueCount/$total", opaqueCount < total / 2)
    }
}
