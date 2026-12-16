package ir.timeir.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ir.timeir.R

/**
 * Vazirmatn, the bundled Persian font family. The font files are in res/font;
 * if a weight is missing the platform falls back to the system Persian font.
 */
val Vazirmatn: FontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/** Noto Nastaliq Urdu (SIL OFL) for the calligraphic «آذر» brand and journal text. */
val Nastaliq: FontFamily = FontFamily(Font(R.font.noto_nastaliq_urdu))

private val base = Typography()

/**
 * App typography. Sizes are deliberately larger than the Material defaults so
 * Persian text stays comfortable on small screens. All numbers shown to the
 * user are already converted to Persian digits by the domain formatters.
 */
val AppTypography: Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Vazirmatn, fontSize = 56.sp, lineHeight = 66.sp),
    displayMedium = base.displayMedium.copy(fontFamily = Vazirmatn, fontSize = 44.sp, lineHeight = 54.sp),
    displaySmall = base.displaySmall.copy(fontFamily = Vazirmatn, fontSize = 36.sp, lineHeight = 46.sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Vazirmatn, fontSize = 32.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Vazirmatn, fontSize = 28.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Vazirmatn, fontSize = 24.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = Vazirmatn, fontSize = 21.sp, lineHeight = 31.sp),
    titleMedium = base.titleMedium.copy(fontFamily = Vazirmatn, fontSize = 17.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontFamily = Vazirmatn, fontSize = 15.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge.copy(fontFamily = Vazirmatn, fontSize = 17.sp, lineHeight = 27.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = Vazirmatn, fontSize = 15.sp, lineHeight = 25.sp),
    bodySmall = base.bodySmall.copy(fontFamily = Vazirmatn, fontSize = 13.sp, lineHeight = 21.sp),
    labelLarge = base.labelLarge.copy(fontFamily = Vazirmatn, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    labelMedium = base.labelMedium.copy(fontFamily = Vazirmatn, fontSize = 13.sp, lineHeight = 19.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Vazirmatn, fontSize = 11.sp, lineHeight = 16.sp),
)

/** A TextStyle helper for free-standing text that still uses the app font. */
internal fun appTextStyle(
    size: Int,
    lineHeight: Int = (size * 1.5f).toInt(),
    weight: FontWeight = FontWeight.Normal,
): TextStyle = TextStyle(
    fontFamily = Vazirmatn,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
)
