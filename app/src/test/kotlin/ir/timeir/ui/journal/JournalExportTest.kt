package ir.timeir.ui.journal

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import ir.timeir.data.PhotoStore
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalInkStroke
import ir.timeir.domain.planner.JournalInkTool
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalExportTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun samplePage() = JournalPage(
        id = "export-test",
        date = LocalDate.of(2026, 12, 15),
        title = "خروجی یادداشت",
        paper = JournalPaper.GRID,
        blocks = listOf(
            JournalBlock(
                kind = JournalBlockKind.TEXT,
                text = "این یک متن آزمایشی برای خروجی گرفتن است.",
                fontSize = 18,
                align = JournalAlign.JUSTIFY,
                indent = 1,
            ),
            JournalBlock(
                kind = JournalBlockKind.INK,
                ink = listOf(
                    JournalInkStroke(
                        points = listOf(0.1f, 0.2f, 0.5f, 0.7f, 0.9f, 0.3f),
                        color = 0xFF6D5DF6,
                        width = 0.02f,
                        opacity = 0.9f,
                        tool = JournalInkTool.MARKER,
                    ),
                ),
            ),
        ),
        ink = listOf(
            JournalInkStroke(
                points = listOf(0.2f, 0.5f, 0.45f, 0.35f, 0.7f, 0.55f),
                color = 0xFFE85C86,
                width = 0.02f,
                opacity = 1f,
                tool = JournalInkTool.PEN,
            ),
        ),
    )

    @Test
    fun `note bitmap render includes the template background title and ink`() {
        val photoStore = PhotoStore(context, File(context.filesDir, "photos-test-render"))
        val bitmap = renderJournalBitmap(context, samplePage(), photoStore)
        assertEquals(1080, bitmap.width)
        assertTrue("page should grow with its blocks", bitmap.height > 720)
        // Default export paper is warm white.
        assertEquals(0xFFFFFCF4.toInt(), bitmap.getPixel(4, 4))
        // Drawing text and ink must change many pixels from the paper colour.
        var changed = 0
        for (y in 0 until bitmap.height step 6) {
            for (x in 0 until bitmap.width step 6) {
                if (bitmap.getPixel(x, y) != 0xFFFFFCF4.toInt()) changed++
            }
        }
        assertTrue("expected rendered content pixels, got $changed", changed > 150)
        bitmap.recycle()
    }

    @Test
    fun `custom dark background is respected and PNG export is written`() = runBlocking {
        val photoStore = PhotoStore(context, File(context.filesDir, "photos-test-export"))
        val page = samplePage().copy(paper = JournalPaper.PLAIN, backgroundColor = 0xFF23212E)
        val dark = renderJournalBitmap(context, page, photoStore)
        assertEquals(0xFF23212E.toInt(), dark.getPixel(4, 4))
        assertTrue(Color.red(dark.getPixel(4, 4)) < 80)
        dark.recycle()

        val png = exportJournalNote(context, page, photoStore, JournalExportFormat.PNG)
        assertNotNull(png)
        assertTrue(png!!.exists() && png.length() > 1_000L)
        assertTrue(png.name.endsWith(".png"))
    }
}
