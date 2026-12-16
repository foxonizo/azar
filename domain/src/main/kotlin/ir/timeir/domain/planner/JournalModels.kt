package ir.timeir.domain.planner

import java.time.LocalDate

/** What a block on a journal page contains. */
enum class JournalBlockKind { TEXT, PHOTO, VIDEO, DRAWING, INK, DIVIDER }

/** Vector-ink stroke tools stored in [JournalBlock.ink]. */
enum class JournalInkTool { PEN, HIGHLIGHTER, PENCIL, MARKER }

/**
 * One vector ink stroke. [points] is a flat list of normalized x,y pairs
 * (0f..1f relative to the canvas width/height) so strokes stay crisp at any
 * zoom/size. [width] is a fraction of the canvas width, [opacity] 0..1.
 */
data class JournalInkStroke(
    val points: List<Float> = emptyList(),
    val color: Long = 0xFF2B2740,
    val width: Float = 0.015f,
    val opacity: Float = 1f,
    val tool: JournalInkTool = JournalInkTool.PEN,
)

/** Word-like visual role of a journal text block (used for automatic layout). */
enum class JournalBlockStyle { BODY, TITLE, SUBTITLE, QUOTE, BULLET, NUMBERED, CHECKLIST }

/** Bundled font families offered for journal text. */
enum class JournalFont(val label: String) {
    VAZIR("وزیر"),
    LALEZAR("لاله‌زار"),
    AREF("عرف"),
    NASTALIQ("نستعلیق"),
}

/** Horizontal alignment of a journal text block ([JUSTIFY] = both edges aligned). */
enum class JournalAlign { START, CENTER, END, JUSTIFY }

/** Writing direction of a journal text block. */
enum class JournalDirection { RTL, LTR }

/** Paper / page template style drawn behind a journal page. */
enum class JournalPaper { PLAIN, LINED, DOTTED, GRID, DIARY }

/**
 * One element of a journal page.
 *
 * Text blocks use [text], [font], [fontSize], [color], [bold], [italic],
 * [underline], [align] and [direction]. Media blocks use [mediaId] (a photo id,
 * a drawing id or a video id) and, for videos, [thumbId]. Photos and videos
 * also use [caption], [widthFraction], [rotation] and [shadow].
 */
data class JournalBlock(
    val id: String = "",
    val kind: JournalBlockKind,
    val text: String = "",
    val font: JournalFont = JournalFont.VAZIR,
    val fontSize: Int = 18,
    val color: Long = 0xFF2B2740,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    /** Whole-block marker/highlight color (0 = no highlight). */
    val highlight: Long = 0L,
    val style: JournalBlockStyle = JournalBlockStyle.BODY,
    /** Checked state of a CHECKLIST block. */
    val checked: Boolean = false,
    val align: JournalAlign = JournalAlign.START,
    val direction: JournalDirection = JournalDirection.RTL,
    /** Nesting level of a text block (0..6); drawn as a start-side indent. */
    val indent: Int = 0,
    val mediaId: String = "",
    val thumbId: String = "",
    val caption: String = "",
    val widthFraction: Float = 0.72f,
    val rotation: Float = 0f,
    val shadow: Boolean = true,
    /**
     * Centre position of a media block inside its collage stage as fractions of
     * the stage width/height. A negative value (-1f) means "auto layout": the
     * collage computes the initial position until the user drags/resizes it.
     */
    val posX: Float = -1f,
    val posY: Float = -1f,
    /** Legacy vector strokes for old [JournalBlockKind.INK] blocks. */
    val ink: List<JournalInkStroke> = emptyList(),
)

/**
 * A single page of the journal.
 *
 * Pages are ordered by [date] and then [createdAt]; the page itself grows as
 * much as its blocks need (it scrolls vertically), so the user is not limited
 * to a fixed number of lines.
 */
data class JournalPage(
    val id: String = "",
    val date: LocalDate,
    val title: String = "",
    val paper: JournalPaper = JournalPaper.LINED,
    val blocks: List<JournalBlock> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** Optional folder name; empty means no folder. */
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val pinned: Boolean = false,
    val locked: Boolean = false,
    /** Epoch millis when moved to the recycle bin, or null when active. */
    val trashedAt: Long? = null,
    /** Custom page background colour (0 = the theme paper default). */
    val backgroundColor: Long = 0L,
    /**
     * Page-level vector ink layer drawn directly over the note page. Points are
     * normalized 0..1 to the visible note sheet, independent of text scrolling.
     */
    val ink: List<JournalInkStroke> = emptyList(),
) {
    /** The first photo/video thumbnail, used for small previews. */
    val previewMediaId: String?
        get() = blocks.firstOrNull { it.kind == JournalBlockKind.PHOTO || it.kind == JournalBlockKind.DRAWING }
            ?.mediaId
            ?.takeIf { it.isNotBlank() }
            ?: blocks.firstOrNull { it.kind == JournalBlockKind.VIDEO }?.thumbId?.takeIf { it.isNotBlank() }

    /** Plain text preview of the page. */
    val textPreview: String
        get() = blocks.asSequence()
            .filter { it.kind == JournalBlockKind.TEXT && it.text.isNotBlank() }
            .joinToString(" ") { it.text.trim() }
            .take(140)
}
