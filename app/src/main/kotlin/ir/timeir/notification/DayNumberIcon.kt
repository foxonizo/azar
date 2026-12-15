package ir.timeir.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import ir.timeir.R
import ir.timeir.domain.format.PersianDigits
import kotlin.math.roundToInt

/**
 * Renders a monochrome white-on-transparent bitmap showing today's Jalali day
 * number in Persian digits, for use as a notification's small icon (which must
 * be a solid-white silhouette on a transparent background).
 *
 * The status bar draws small icons inside a 24dp box and does not let an app
 * make that box bigger, so the number itself is what has to grow: the glyph is
 * measured and scaled to fill almost the whole 24dp canvas (both single and
 * double digit days) and drawn extra-bold (fake bold + stroke) so it stays
 * readable at status-bar size. The bitmap is rendered at the display density.
 */
object DayNumberIcon {

    private const val BASE_DP = 24f

    /** Largest share of the canvas the glyph's visible box may use (stroke included below). */
    private const val MAX_WIDTH_FRACTION = 0.80f
    private const val MAX_HEIGHT_FRACTION = 0.78f

    /** Starting text size before fitting; the glyph is then scaled up or down to fit. */
    private const val START_SIZE_FRACTION = 0.80f

    /** Extra weight added as an outline around the bold glyph. */
    private const val STROKE_FRACTION = 0.05f

    fun create(context: Context, day: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizePx = (BASE_DP * density).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val font = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_bold) }
            .getOrNull() ?: Typeface.DEFAULT_BOLD

        val text = PersianDigits.toPersian(day)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
            typeface = font
            isFakeBoldText = true
            style = Paint.Style.FILL_AND_STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            textSize = sizePx * START_SIZE_FRACTION
            strokeWidth = sizePx * STROKE_FRACTION
        }

        // Measure the real ink box, then scale the text so the glyph fills the
        // safe zone: single digits grow until the height is filled, two digits
        // until the width is filled (whether that means growing or shrinking).
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val maxWidth = sizePx * MAX_WIDTH_FRACTION
        val maxHeight = sizePx * MAX_HEIGHT_FRACTION
        val widthScale = if (bounds.width() > 0) maxWidth / bounds.width() else 1f
        val heightScale = if (bounds.height() > 0) maxHeight / bounds.height() else 1f
        val scale = minOf(widthScale, heightScale).coerceIn(0.2f, 4f)
        paint.textSize *= scale
        paint.getTextBounds(text, 0, text.length, bounds)

        // Center horizontally with CENTER alignment (reliable for RTL digits)
        // and vertically on the ink box rather than the font's line box.
        paint.textAlign = Paint.Align.CENTER
        val baseline = sizePx / 2f - (bounds.top + bounds.bottom) / 2f
        canvas.drawText(text, sizePx / 2f, baseline, paint)
        return bitmap
    }
}
