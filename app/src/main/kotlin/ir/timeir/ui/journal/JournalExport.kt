package ir.timeir.ui.journal

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.text.LineBreaker
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import ir.timeir.R
import ir.timeir.data.PhotoStore
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalDirection
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalInkTool
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Formats the journal overflow menu can export a note to. */
enum class JournalExportFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"),
    PDF("pdf", "application/pdf"),
}

/**
 * Renders a journal note to a PNG image or a multi-page A4 PDF without any
 * third-party PDF library. Text, templates, colours, photos, captions and
 * vector ink strokes are drawn from the stored layered model, so exports work
 * offline and stay sharp.
 */
suspend fun exportJournalNote(
    context: Context,
    page: JournalPage,
    photoStore: PhotoStore,
    format: JournalExportFormat,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, EXPORT_DIR).apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val extension = format.extension
        var target = File(dir, "azar-note-$stamp.$extension")
        var suffix = 1
        while (target.exists()) {
            target = File(dir, "azar-note-$stamp-${suffix++}.$extension")
        }
        val bitmap = renderJournalBitmap(context, page, photoStore)
        val written = when (format) {
            JournalExportFormat.PNG -> target.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            JournalExportFormat.PDF -> writePdf(bitmap, target)
        }
        bitmap.recycle()
        if (written && target.length() > 0L) target else {
            target.delete()
            null
        }
    }.getOrNull()
}

/** Opens the Android share sheet for an exported PNG or PDF note. */
fun shareJournalExport(context: Context, file: File, format: JournalExportFormat) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.notes", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = format.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, null)) }
}

private const val EXPORT_DIR = "note_exports"
private const val BITMAP_WIDTH = 1080
private const val INK_ASPECT = 1.35f
private const val PAGE_MARGIN = 72f
private const val BLOCK_GAP = 20f

private data class RenderFonts(
    val regular: Typeface,
    val medium: Typeface,
    val bold: Typeface,
    val lalezar: Typeface,
    val aref: Typeface,
    val nastaliq: Typeface,
)

private fun loadFonts(context: Context): RenderFonts {
    val fallback = Typeface.DEFAULT
    return RenderFonts(
        regular = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_regular) }.getOrNull() ?: fallback,
        medium = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_medium) }.getOrNull() ?: fallback,
        bold = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_bold) }.getOrNull() ?: fallback,
        lalezar = runCatching { ResourcesCompat.getFont(context, R.font.lalezar) }.getOrNull() ?: fallback,
        aref = runCatching { ResourcesCompat.getFont(context, R.font.aref_ruqaa) }.getOrNull() ?: fallback,
        nastaliq = runCatching { ResourcesCompat.getFont(context, R.font.noto_nastaliq_urdu) }.getOrNull() ?: fallback,
    )
}

private fun RenderFonts.forBlock(block: JournalBlock, bold: Boolean): Typeface = when (block.font) {
    JournalFont.VAZIR -> if (bold) this.bold else regular
    JournalFont.LALEZAR -> lalezar
    JournalFont.AREF -> aref
    JournalFont.NASTALIQ -> nastaliq
}

private fun resolveExportBackground(page: JournalPage): Int =
    if (page.backgroundColor != 0L) page.backgroundColor.toInt() else 0xFFFFFCF4.toInt()

private fun readableExportColor(color: Long, background: Int): Int {
    val ink = color.toInt()
    val bgLum = Color.luminance(background)
    val contrast = abs(bgLum - Color.luminance(ink))
    if (contrast >= 0.32f) return ink
    return if (bgLum < 0.45f) {
        blend(ink, Color.WHITE, 0.78f)
    } else {
        blend(ink, 0xFF26243A.toInt(), 0.78f)
    }
}

private fun blend(from: Int, to: Int, fraction: Float): Int {
    val f = fraction.coerceIn(0f, 1f)
    val r = (Color.red(from) * (1f - f) + Color.red(to) * f).roundToInt().coerceIn(0, 255)
    val g = (Color.green(from) * (1f - f) + Color.green(to) * f).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(from) * (1f - f) + Color.blue(to) * f).roundToInt().coerceIn(0, 255)
    return Color.argb(255, r, g, b)
}

private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((alpha.coerceIn(0f, 1f) * 255).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))

internal fun renderJournalBitmap(
    context: Context,
    page: JournalPage,
    photoStore: PhotoStore,
    width: Int = BITMAP_WIDTH,
): Bitmap {
    val fonts = loadFonts(context)
    val background = resolveExportBackground(page)
    val accent = 0xFF4B3FD6.toInt()
    val darkBackground = Color.luminance(background) < 0.45f
    val lineColor = withAlpha(if (darkBackground) Color.WHITE else 0xFFB9C7DE.toInt(), if (darkBackground) 0.12f else 0.55f)
    val contentWidth = width - PAGE_MARGIN * 2
    val jalali = JalaliDate.fromGregorian(page.date)
    val dateText = DateFormatters.jalaliWithWeekday(jalali)
    val titleText = page.title.ifBlank { dateText }
    val inkBase = readableExportColor(0xFF2B2740, background)
    val mutedInk = withAlpha(inkBase, 0.62f)

    val titlePaint = textPaint(fonts.bold, 50f, inkBase)
    val datePaint = textPaint(fonts.regular, 26f, mutedInk)
    val titleLayout = buildLayout(titleText, titlePaint, contentWidth.toInt(), JournalAlign.START, JournalDirection.RTL)
    val dateLayout = buildLayout(dateText, datePaint, contentWidth.toInt(), JournalAlign.START, JournalDirection.RTL)

    data class Numbered(val block: JournalBlock, val marker: String?)

    val items = ArrayList<Numbered>()
    var number = 0
    for (block in page.blocks) {
        if (block.kind == JournalBlockKind.TEXT) {
            when (block.style) {
                JournalBlockStyle.NUMBERED -> {
                    number += 1
                    items += Numbered(block, "${PersianDigits.toPersian(number)}.  ")
                }
                JournalBlockStyle.BULLET -> {
                    number = 0
                    items += Numbered(block, "•  ")
                }
                JournalBlockStyle.CHECKLIST -> {
                    number = 0
                    items += Numbered(block, if (block.checked) "✓  " else "○  ")
                }
                else -> {
                    number = 0
                    items += Numbered(block, null)
                }
            }
        } else {
            number = 0
            items += Numbered(block, null)
        }
    }

    fun textLayoutFor(block: JournalBlock, marker: String?): StaticLayout? {
        if (block.kind != JournalBlockKind.TEXT || block.text.isBlank()) return null
        val bold = block.bold || block.style == JournalBlockStyle.TITLE || block.style == JournalBlockStyle.SUBTITLE
        val italic = block.italic || block.style == JournalBlockStyle.QUOTE
        val size = (block.fontSize * 2.05f).coerceIn(24f, 92f)
        val color = readableExportColor(block.color, background)
            .let { if (block.style == JournalBlockStyle.CHECKLIST && block.checked) withAlpha(it, 0.55f) else it }
        val paint = textPaint(fonts.forBlock(block, bold), size, color).apply {
            isFakeBoldText = bold && block.font == JournalFont.VAZIR
            textSkewX = if (italic) -0.18f else 0f
            isUnderlineText = block.underline
            isStrikeThruText = block.strike || (block.style == JournalBlockStyle.CHECKLIST && block.checked)
        }
        val indent = block.indent.coerceIn(0, 6) * 36f
        val available = (contentWidth - indent).coerceAtLeast(160f)
        val text = (marker ?: "") + block.text
        return buildLayout(text, paint, available.toInt(), block.align, block.direction)
    }

    fun mediaSize(block: JournalBlock): Pair<Float, Float> {
        val fraction = block.widthFraction.coerceIn(0.25f, 1f)
        val w = contentWidth * fraction
        val aspect = when (block.kind) {
            JournalBlockKind.VIDEO -> 16f / 9f
            JournalBlockKind.DRAWING -> 1.25f
            else -> 4f / 3f
        }
        return w to w / aspect
    }

    fun blockHeight(entry: Numbered): Float {
        val block = entry.block
        val layout = textLayoutFor(block, entry.marker)
        if (layout != null) {
            val indent = block.indent.coerceIn(0, 6) * 36f
            val extra = if (block.style == JournalBlockStyle.QUOTE) 32f else 0f
            return layout.height + extra + BLOCK_GAP
        }
        return when (block.kind) {
            JournalBlockKind.INK -> contentWidth / INK_ASPECT + BLOCK_GAP
            JournalBlockKind.DIVIDER -> 40f
            JournalBlockKind.PHOTO, JournalBlockKind.VIDEO, JournalBlockKind.DRAWING -> {
                val (_, h) = mediaSize(block)
                h + (if (block.caption.isBlank()) 0f else 44f) + BLOCK_GAP
            }
            else -> 0f
        }
    }

    val headerHeight = 48f + titleLayout.height + 12f + dateLayout.height + 36f
    val bodyHeight = items.sumOf { blockHeight(it).toDouble() }.toFloat()
    val height = max(720, (PAGE_MARGIN * 2 + headerHeight + bodyHeight).roundToInt())

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Paper background + template.
    canvas.drawColor(background)
    drawTemplate(canvas, page.paper, width, height, lineColor, accent, darkBackground)

    // Title + Shamsi date under it.
    var y = PAGE_MARGIN + 40f
    canvas.save()
    canvas.translate(PAGE_MARGIN, y)
    titleLayout.draw(canvas)
    canvas.restore()
    y += titleLayout.height + 10f
    canvas.drawLine(PAGE_MARGIN, y + dateLayout.height + 12f, width - PAGE_MARGIN, y + dateLayout.height + 12f, Paint().apply {
        color = withAlpha(accent, 0.25f)
        strokeWidth = 2f
    })
    canvas.save()
    canvas.translate(PAGE_MARGIN, y)
    dateLayout.draw(canvas)
    canvas.restore()
    y += dateLayout.height + 36f

    val photoCache = HashMap<String, Bitmap?>()
    fun loadMedia(id: String): Bitmap? {
        if (id.isBlank()) return null
        return photoCache.getOrPut(id) {
            val file = photoStore.file(id)
            if (file == null || !file.exists()) null else runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
    }

    for (entry in items) {
        val block = entry.block
        val layout = textLayoutFor(block, entry.marker)
        if (layout != null) {
            val indent = block.indent.coerceIn(0, 6) * 36f
            val rtl = block.direction == JournalDirection.RTL
            val x = if (rtl) PAGE_MARGIN else PAGE_MARGIN + indent
            val boxWidth = contentWidth - indent
            val extraTop = if (block.style == JournalBlockStyle.QUOTE) 16f else 0f
            if (block.style == JournalBlockStyle.QUOTE) {
                val rect = RectF(x, y, x + boxWidth, y + layout.height + extraTop * 2)
                canvas.drawRoundRect(rect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(inkBase, 0.07f)
                })
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE85C86.toInt() }
                val barX = if (rtl) x + boxWidth - 12f else x + 4f
                canvas.drawRoundRect(RectF(barX, y + 12f, barX + 8f, y + layout.height + extraTop * 2 - 12f), 4f, 4f, bar)
                y += extraTop
            }
            if (block.highlight != 0L) {
                canvas.drawRoundRect(
                    RectF(x, y, x + boxWidth, y + layout.height),
                    10f,
                    10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = block.highlight.toInt() },
                )
            }
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraTop + BLOCK_GAP
            continue
        }
        when (block.kind) {
            JournalBlockKind.DIVIDER -> {
                y += 18f
                canvas.drawLine(PAGE_MARGIN, y, width - PAGE_MARGIN, y, Paint().apply {
                    color = withAlpha(accent, 0.35f)
                    strokeWidth = 3f
                })
                y += 22f
            }
            JournalBlockKind.INK -> {
                val boxHeight = contentWidth / INK_ASPECT
                val rect = RectF(PAGE_MARGIN, y, width - PAGE_MARGIN, y + boxHeight)
                canvas.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(inkBase, 0.025f)
                })
                drawExportInkStrokes(canvas, rect, block.ink, background)
                y += boxHeight + BLOCK_GAP
            }
            JournalBlockKind.PHOTO, JournalBlockKind.VIDEO, JournalBlockKind.DRAWING -> {
                val (w, h) = mediaSize(block)
                val mediaId = if (block.kind == JournalBlockKind.VIDEO) block.thumbId else block.mediaId
                val source = loadMedia(mediaId)
                val rect = RectF(PAGE_MARGIN + (contentWidth - w) / 2f, y, PAGE_MARGIN + (contentWidth + w) / 2f, y + h)
                canvas.save()
                if (block.rotation != 0f) {
                    canvas.rotate(block.rotation, rect.centerX(), rect.centerY())
                }
                if (source != null) {
                    val srcRect = centerCropRect(source.width, source.height, w / h)
                    canvas.drawBitmap(source, srcRect, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                } else {
                    canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(inkBase, 0.08f)
                    })
                }
                canvas.restore()
                y += h
                if (block.caption.isNotBlank()) {
                    val captionPaint = textPaint(fonts.regular, 26f, withAlpha(inkBase, 0.78f))
                    val captionLayout = buildLayout(block.caption, captionPaint, w.toInt(), JournalAlign.CENTER, JournalDirection.RTL)
                    canvas.save()
                    canvas.translate(PAGE_MARGIN + (contentWidth - w) / 2f, y + 10f)
                    captionLayout.draw(canvas)
                    canvas.restore()
                    y += 10f + captionLayout.height
                }
                y += BLOCK_GAP
            }
            else -> Unit
        }
    }
    // Page-level ink layer drawn over the note page.
    if (page.ink.isNotEmpty()) {
        drawExportInkStrokes(canvas, RectF(0f, 0f, width.toFloat(), height.toFloat()), page.ink, background)
    }
    photoCache.values.filterNotNull().forEach { if (!it.isRecycled) it.recycle() }
    return bitmap
}

private fun drawExportInkStrokes(
    canvas: Canvas,
    rect: RectF,
    strokes: List<ir.timeir.domain.planner.JournalInkStroke>,
    background: Int,
) {
    canvas.save()
    canvas.clipRect(rect)
    for (stroke in strokes) {
        if (stroke.points.size < 4) continue
        val path = Path()
        var i = 0
        var first = true
        while (i + 1 < stroke.points.size) {
            val px = rect.left + stroke.points[i].coerceIn(0f, 1f) * rect.width()
            val py = rect.top + stroke.points[i + 1].coerceIn(0f, 1f) * rect.height()
            if (first) {
                path.moveTo(px, py)
                first = false
            } else {
                path.lineTo(px, py)
            }
            i += 2
        }
        val tool = stroke.tool
        val widthFactor = when (tool) {
            JournalInkTool.HIGHLIGHTER -> 2.3f
            JournalInkTool.MARKER -> 1.9f
            JournalInkTool.PENCIL -> 0.7f
            JournalInkTool.PEN -> 1f
        }
        val alpha = when (tool) {
            JournalInkTool.HIGHLIGHTER -> stroke.opacity.coerceIn(0.15f, 0.55f)
            JournalInkTool.MARKER -> stroke.opacity.coerceIn(0.25f, 0.9f)
            JournalInkTool.PENCIL -> stroke.opacity.coerceIn(0.35f, 0.9f)
            JournalInkTool.PEN -> stroke.opacity.coerceIn(0.2f, 1f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = if (tool == JournalInkTool.HIGHLIGHTER || tool == JournalInkTool.MARKER) {
                Paint.Cap.SQUARE
            } else {
                Paint.Cap.ROUND
            }
            strokeJoin = Paint.Join.ROUND
            strokeWidth = max(3f, stroke.width * rect.width() * widthFactor)
            color = withAlpha(readableExportColor(stroke.color, background), alpha)
        }
        canvas.drawPath(path, paint)
    }
    canvas.restore()
}

private fun textPaint(typeface: Typeface, size: Float, color: Int): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = size
        this.color = color
    }

private fun buildLayout(
    text: String,
    paint: TextPaint,
    width: Int,
    align: JournalAlign,
    direction: JournalDirection,
): StaticLayout {
    val alignment = when (align) {
        JournalAlign.START -> if (direction == JournalDirection.RTL) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_NORMAL
        JournalAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
        JournalAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        JournalAlign.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
    }
    val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(alignment)
        .setTextDirection(if (direction == JournalDirection.RTL) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
        .setIncludePad(false)
        .setLineSpacing(0f, 1.14f)
        .setJustificationMode(
            if (align == JournalAlign.JUSTIFY) {
                LineBreaker.JUSTIFICATION_MODE_INTER_WORD
            } else {
                LineBreaker.JUSTIFICATION_MODE_NONE
            },
        )
    return builder.build()
}

private fun centerCropRect(srcW: Int, srcH: Int, targetAspect: Float): Rect {
    val srcAspect = srcW.toFloat() / srcH.coerceAtLeast(1)
    return if (srcAspect > targetAspect) {
        val cropW = (srcH * targetAspect).roundToInt().coerceAtLeast(1)
        val left = ((srcW - cropW) / 2).coerceAtLeast(0)
        Rect(left, 0, (left + cropW).coerceAtMost(srcW), srcH)
    } else {
        val cropH = (srcW / targetAspect).roundToInt().coerceAtLeast(1)
        val top = ((srcH - cropH) / 2).coerceAtLeast(0)
        Rect(0, top, srcW, (top + cropH).coerceAtMost(srcH))
    }
}

private fun drawTemplate(
    canvas: Canvas,
    paper: JournalPaper,
    width: Int,
    height: Int,
    lineColor: Int,
    accent: Int,
    dark: Boolean,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = lineColor
        strokeWidth = 2f
    }
    when (paper) {
        JournalPaper.PLAIN -> Unit
        JournalPaper.LINED -> {
            val step = 60f
            var y = step * 1.5f + 24f
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, paint)
                y += step
            }
        }
        JournalPaper.DOTTED -> {
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(lineColor, if (dark) 0.55f else 0.8f)
            }
            var y = 48f
            while (y < height) {
                var x = 36f
                while (x < width) {
                    canvas.drawCircle(x, y, 2.6f, dot)
                    x += 48f
                }
                y += 48f
            }
        }
        JournalPaper.GRID -> {
            val step = 52f
            var y = step
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, paint)
                y += step
            }
            var x = step
            while (x < width) {
                canvas.drawLine(x, 0f, x, height.toFloat(), paint)
                x += step
            }
        }
        JournalPaper.DIARY -> {
            val band = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accent, if (dark) 0.16f else 0.08f)
            }
            canvas.drawRect(0f, 0f, width.toFloat(), 118f, band)
            val step = 60f
            var y = 118f + step
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, paint)
                y += step
            }
        }
    }
}

private fun writePdf(bitmap: Bitmap, target: File): Boolean {
    val document = PdfDocument()
    return try {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 24f
        val drawableWidth = pageWidth - margin * 2
        val drawableHeight = pageHeight - margin * 2
        val scale = drawableWidth / bitmap.width
        val scaledHeight = bitmap.height * scale
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var offsetY = 0f
        var pageNumber = 1
        while (offsetY < scaledHeight - 0.5f || pageNumber == 1) {
            val pdfPage = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create(),
            )
            val canvas = pdfPage.canvas
            canvas.drawColor(Color.WHITE)
            val srcTop = (offsetY / scale).toInt().coerceIn(0, bitmap.height - 1)
            val srcBottom = min(bitmap.height, ((offsetY + drawableHeight) / scale).toInt().coerceAtLeast(srcTop + 1))
            val sliceHeight = (srcBottom - srcTop) * scale
            val src = Rect(0, srcTop, bitmap.width, srcBottom)
            val dst = RectF(margin, margin, margin + drawableWidth, margin + sliceHeight)
            canvas.drawBitmap(bitmap, src, dst, paint)
            document.finishPage(pdfPage)
            offsetY += drawableHeight
            pageNumber += 1
        }
        FileOutputStream(target).use { out -> document.writeTo(out) }
        true
    } catch (_: Exception) {
        target.delete()
        false
    } finally {
        runCatching { document.close() }
    }
}
