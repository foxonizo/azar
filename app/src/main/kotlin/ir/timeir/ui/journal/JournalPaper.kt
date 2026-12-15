package ir.timeir.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import ir.timeir.domain.planner.JournalPaper

/** Warm paper color that stays readable in both light and dark themes. */
internal val PaperColor = Color(0xFFFFFCF4)
internal val PaperLineColor = Color(0xFFB9C7DE)
internal val PaperInkColor = Color(0xFF26243A)

/**
 * Draws the chosen paper style (plain, ruled or dotted) behind a page's
 * content. The paper is deliberately light in dark mode too: the journal is a
 * book, not a themed surface, and the user picks the ink colors themselves.
 */
@Composable
fun JournalPaperBackground(
    paper: JournalPaper,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(PaperColor)
        when (paper) {
            JournalPaper.PLAIN -> Unit
            JournalPaper.LINED -> {
                val step = 30.dp.toPx()
                var y = step * 1.5f
                while (y < size.height) {
                    drawLine(
                        color = PaperLineColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.2f,
                    )
                    y += step
                }
            }

            JournalPaper.DOTTED -> {
                val step = 24.dp.toPx()
                val radius = 1.5.dp.toPx()
                val effect = PathEffect.dashPathEffect(floatArrayOf(radius, step - radius))
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = PaperLineColor.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = radius * 2,
                        pathEffect = effect,
                    )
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
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PaperColor),
    ) {
        JournalPaperBackground(paper = paper)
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
