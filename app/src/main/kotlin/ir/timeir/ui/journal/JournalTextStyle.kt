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
import ir.timeir.domain.planner.JournalDirection

/** The Compose text style of a journal text block, shared by view and editor. */
fun journalTextStyle(block: JournalBlock): TextStyle = TextStyle(
    fontFamily = block.font.family,
    fontSize = block.fontSize.sp,
    lineHeight = (block.fontSize * 1.9f).sp,
    fontWeight = if (block.bold) FontWeight.Bold else FontWeight.Normal,
    fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
    textDecoration = if (block.underline) TextDecoration.Underline else null,
    color = Color(block.color),
    textAlign = when (block.align) {
        JournalAlign.START -> TextAlign.Start
        JournalAlign.CENTER -> TextAlign.Center
        JournalAlign.END -> TextAlign.End
    },
    textDirection = if (block.direction == JournalDirection.RTL) TextDirection.Rtl else TextDirection.Ltr,
)
