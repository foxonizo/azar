package ir.timeir.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import ir.timeir.domain.planner.JournalPaper

/** Warm paper colour used in light theme when no custom background is set. */
internal val PaperColor = Color(0xFFFFFCF4)
internal val PaperLineColor = Color(0xFFB9C7DE)
internal val PaperInkColor = Color(0xFF26243A)

/** Dark-theme charcoal paper so dark mode never glares. */
internal val DarkPaperColor = Color(0xFF211E2C)

/** Resolves the actual page background for a stored colour (0 = theme default). */
@Composable
fun journalPageBackground(backgroundColor: Long): Color {
    if (backgroundColor != 0L) return Color(backgroundColor)
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return if (darkTheme) DarkPaperColor else PaperColor
}

/** Adapts an ink/text colour so it stays legible on [background]. */
fun readableInkColor(color: Long, background: Color): Color {
    val ink = Color(color)
    val bgLum = background.luminance()
    val inkLum = ink.luminance()
    val contrast = kotlin.math.abs(bgLum - inkLum)
    if (contrast >= 0.32f) return ink
    return if (bgLum < 0.45f) {
        androidx.compose.ui.graphics.lerp(ink, Color.White, 0.78f)
    } else {
        androidx.compose.ui.graphics.lerp(ink, PaperInkColor, 0.78f)
    }
}

/**
 * Draws the chosen template (plain, ruled, dotted, grid or daily-log diary)
 * behind a page's content. Light colours are used on light paper and subtle
 * white lines on dark paper/custom backgrounds.
 */
@Composable
fun JournalPaperBackground(
    paper: JournalPaper,
    modifier: Modifier = Modifier,
    backgroundColor: Long = 0L,
) {
    val bg = journalPageBackground(backgroundColor)
    val dark = bg.luminance() < 0.45f
    val lineBase = if (dark) Color.White else PaperLineColor
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(bg)
        val step = 30.dp.toPx()
        val lineColor = lineBase.copy(alpha = if (dark) 0.10f else 0.55f)
        when (paper) {
            JournalPaper.PLAIN -> Unit
            JournalPaper.LINED -> {
                var y = step * 1.5f
                while (y < size.height) {
                    drawLine(lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.2f)
                    y += step
                }
            }
            JournalPaper.DOTTED -> {
                val dotStep = 24.dp.toPx()
                val radius = 1.5.dp.toPx()
                val effect = PathEffect.dashPathEffect(floatArrayOf(radius, dotStep - radius))
                var y = dotStep
                while (y < size.height) {
                    drawLine(
                        lineColor.copy(alpha = if (dark) 0.14f else 0.5f),
                        androidx.compose.ui.geometry.Offset(0f, y),
                        androidx.compose.ui.geometry.Offset(size.width, y),
                        radius * 2,
                        pathEffect = effect,
                    )
                    y += dotStep
                }
            }
            JournalPaper.GRID -> {
                val gridStep = 26.dp.toPx()
                var y = gridStep
                while (y < size.height) {
                    drawLine(lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f)
                    y += gridStep
                }
                var x = gridStep
                while (x < size.width) {
                    drawLine(lineColor, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1f)
                    x += gridStep
                }
            }
            JournalPaper.DIARY -> {
                // Daily-log template: a soft header band followed by ruled lines.
                val header = 64.dp.toPx()
                drawRect(
                    color = primary.copy(alpha = if (dark) 0.14f else 0.07f),
                    size = androidx.compose.ui.geometry.Size(size.width, header),
                )
                var y = header + step
                while (y < size.height) {
                    drawLine(lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.2f)
                    y += step
                }
            }
        }
    }
}

/**
 * The paper sheet of a single journal page. Content scrolls vertically inside
 * the sheet, so a page grows as long as its blocks need.
 */
@Composable
fun JournalSheet(
    paper: JournalPaper,
    modifier: Modifier = Modifier,
    backgroundColor: Long = 0L,
    content: @Composable () -> Unit,
) {
    val bg = journalPageBackground(backgroundColor)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg),
    ) {
        JournalPaperBackground(paper = paper, backgroundColor = backgroundColor)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            content()
        }
    }
}
