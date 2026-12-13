package ir.timeir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// Persian turquoise brand.
private val Brand = Color(0xFF0E7490)
private val BrandDark = Color(0xFF155E75)
private val Holiday = Color(0xFFD32F2F)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC6EAF3),
    onPrimaryContainer = Color(0xFF06222B),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    tertiary = Color(0xFF7C3AED),
    background = Color(0xFFFAFBFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFF3F5),
    onSurface = Color(0xFF1A1C1D),
    onSurfaceVariant = Color(0xFF5A6266),
    error = Holiday,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF63C5DB),
    onPrimary = Color(0xFF03303C),
    primaryContainer = Color(0xFF10485A),
    onPrimaryContainer = Color(0xFFC6EAF3),
    secondary = Color(0xFF5FD4C7),
    onSecondary = Color(0xFF00332E),
    tertiary = Color(0xFFC4B5FD),
    background = Color(0xFF101315),
    surface = Color(0xFF171A1D),
    surfaceVariant = Color(0xFF262A2D),
    onSurface = Color(0xFFE4E6E8),
    onSurfaceVariant = Color(0xFFB6BEC2),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
)

/** Whether the UI should currently use the dark palette. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun TimeIrTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            content = content,
        )
    }
}
