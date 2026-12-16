package ir.timeir.ui.journal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalDirection

/** The Compose text style of a journal text block, shared by view and editor. */
fun journalTextStyle(block: JournalBlock, pageBackground: Color = PaperColor): TextStyle {
    val bold = block.bold || block.style == JournalBlockStyle.TITLE || block.style == JournalBlockStyle.SUBTITLE
    val italic = block.italic || block.style == JournalBlockStyle.QUOTE
    val checked = block.style == JournalBlockStyle.CHECKLIST && block.checked
    val baseColor = readableInkColor(block.color, pageBackground)
    val decorations = buildList {
        if (block.underline) add(TextDecoration.Underline)
        if (block.strike || checked) add(TextDecoration.LineThrough)
    }
    return TextStyle(
        fontFamily = block.font.family,
        fontSize = block.fontSize.sp,
        lineHeight = (block.fontSize * if (block.font == ir.timeir.domain.planner.JournalFont.NASTALIQ) 2.35f else 1.9f).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
        color = if (checked) baseColor.copy(alpha = 0.55f) else baseColor,
        background = if (block.highlight != 0L) Color(block.highlight) else Color.Unspecified,
        textAlign = when (block.align) {
            JournalAlign.START -> TextAlign.Start
            JournalAlign.CENTER -> TextAlign.Center
            JournalAlign.END -> TextAlign.End
            JournalAlign.JUSTIFY -> TextAlign.Justify
        },
        textDirection = if (block.direction == JournalDirection.RTL) TextDirection.Rtl else TextDirection.Ltr,
    )
}
