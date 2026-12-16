package ir.timeir.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import ir.timeir.R
import ir.timeir.domain.format.PersianDigits
import kotlin.math.roundToInt

/**
 * Renders today's Jalali day number inside a contrasting square tile.
 *
 * For the status bar the bitmap is a solid white rounded square with the
 * number cut out (transparent): Android tints small icons with the status-bar
 * foreground colour, so on a dark status bar it becomes a white square with a
 * dark (background-coloured) number, and on a light status bar a dark square
 * with a light number — always in contrast with the bar.
 *
 * [createFilled] renders the same tile with explicit colours for the custom
 * ongoing date notification, where the app controls the icon itself.
 */
object DayNumberIcon {

    private const val BASE_DP = 24f

    /** Inset of the square from the canvas edge, so the tile never gets clipped. */
    private const val SQUARE_INSET_FRACTION = 0.055f

    /** Corner radius of the tile relative to its side. */
    private const val CORNER_FRACTION = 0.20f

    /** The number's ink box is limited to this fraction of the tile side. */
    private const val TEXT_FILL_FRACTION = 0.68f

    /**
     * The 24dp status-bar small icon: opaque white rounded square with the day
     * number cut out as transparency, ready for the system's alpha tinting.
     */
    fun create(context: Context, day: Int): Bitmap =
        render(context, day, BASE_DP, background = Color.WHITE, foreground = Color.TRANSPARENT, cutout = true)

    /**
     * The coloured tile used inside the custom ongoing date notification.
     * On a dark system theme use a white tile with a black number; on a light
     * theme a dark tile with a white number.
     */
    fun createFilled(
        context: Context,
        day: Int,
        sizeDp: Float,
        background: Int,
        foreground: Int,
    ): Bitmap = render(context, day, sizeDp, background, foreground, cutout = false)

    private fun render(
        context: Context,
        day: Int,
        sizeDp: Float,
        background: Int,
        foreground: Int,
        cutout: Boolean,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = context.resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)

        val inset = sizePx * SQUARE_INSET_FRACTION
        val square = RectF(inset, inset, sizePx - inset, sizePx - inset)
        val side = square.width()
        val corner = side * CORNER_FRACTION
        val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = background
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(square, corner, corner, squarePaint)

        // Not bold on purpose: the regular medium weight stays crisp at 24dp.
        val font = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_medium) }
            .getOrNull() ?: Typeface.DEFAULT
        val text = PersianDigits.toPersian(day)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cutout) Color.WHITE else foreground
            textAlign = Paint.Align.LEFT
            typeface = font
            style = Paint.Style.FILL
            textSize = side * 0.9f
            if (cutout) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }

        // Fit the real ink box inside the tile with breathing room around it.
        val bounds = Rect()
        textPaint.getTextBounds(text, 0, text.length, bounds)
        val maxEdge = side * TEXT_FILL_FRACTION
        val widthScale = if (bounds.width() > 0) maxEdge / bounds.width() else 1f
        val heightScale = if (bounds.height() > 0) maxEdge / bounds.height() else 1f
        val scale = minOf(widthScale, heightScale).coerceIn(0.2f, 6f)
        textPaint.textSize *= scale
        textPaint.getTextBounds(text, 0, text.length, bounds)

        textPaint.textAlign = Paint.Align.CENTER
        val center = sizePx / 2f
        val baseline = center - (bounds.top + bounds.bottom) / 2f
        canvas.drawText(text, center, baseline, textPaint)
        return bitmap
    }
}
