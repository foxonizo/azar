package ir.timeir.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
 * The bitmap is rendered at the display density for crispness on hdpi..xxxhdpi.
 * Single and double digit numbers are both sized to fit within the safe zone.
 */
object DayNumberIcon {

    private const val BASE_DP = 24f

    fun create(context: Context, day: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizePx = (BASE_DP * density).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val typeface = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn_bold) }
            .getOrNull() ?: Typeface.DEFAULT_BOLD

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = typeface
            // Two digits need to be smaller than a single digit to fit.
            textSize = if (day < 10) sizePx * 0.60f else sizePx * 0.46f
        }

        val text = PersianDigits.toPersian(day)
        val baseline = sizePx / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, sizePx / 2f, baseline, paint)
        return bitmap
    }
}
