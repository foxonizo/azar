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
 * The status bar draws small icons inside a fixed 24dp box and does not let an
 * app make that box bigger. To make the date look as large as possible the
 * glyph is measured and scaled (up or down) so its real ink box fills almost
 * the whole canvas on both single- and double-digit days, using the regular
 * (non-bold) Vazirmatn Medium face without any synthetic bolding or outline.
 */
object DayNumberIcon {

    private const val BASE_DP = 24f

    /** The glyph is scaled to fill the canvas except for this small safety margin. */
    private const val MARGIN_FRACTION = 0.035f

    /** Starting text size before fitting; the glyph is then scaled to the exact fit. */
    private const val START_SIZE_FRACTION = 0.85f

    fun create(context: Context, day: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizePx = (BASE_DP * density).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Not bold on purpose: the regular medium weight stays crisp at 24dp.
        val font = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_medium) }
            .getOrNull() ?: Typeface.DEFAULT

        val text = PersianDigits.toPersian(day)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
            typeface = font
            style = Paint.Style.FILL
            textSize = sizePx * START_SIZE_FRACTION
        }

        // Measure the real ink box, then scale the text so it fills the icon:
        // single digits grow until the height is filled, two digits until the
        // width is filled (whether that means growing or shrinking).
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val margin = maxOf(1f, sizePx * MARGIN_FRACTION)
        val maxEdge = (sizePx - 2f * margin).coerceAtLeast(1f)
        val widthScale = if (bounds.width() > 0) maxEdge / bounds.width() else 1f
        val heightScale = if (bounds.height() > 0) maxEdge / bounds.height() else 1f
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
