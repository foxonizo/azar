package ir.timeir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Soft, "cute" pastel palette: violet brand, rose accent, warm cream background.
private val LightColors = lightColorScheme(
    primary = Color(0xFF6D5DF6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE6FF),
    onPrimaryContainer = Color(0xFF1E1760),
    secondary = Color(0xFFE85C86),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1EA),
    onSecondaryContainer = Color(0xFF4A1024),
    tertiary = Color(0xFFE08A2C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8CC),
    onTertiaryContainer = Color(0xFF4A2600),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF26243A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF26243A),
    surfaceVariant = Color(0xFFF4EFFB),
    onSurfaceVariant = Color(0xFF625D7C),
    surfaceTint = Color(0xFF6D5DF6),
    inverseSurface = Color(0xFF2F2C44),
    inverseOnSurface = Color(0xFFF5F0FF),
    inversePrimary = Color(0xFFC9C1FF),
    outline = Color(0xFF8F89A8),
    outlineVariant = Color(0xFFDDD6EE),
    error = Color(0xFFE5484D),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E1),
    onErrorContainer = Color(0xFF5A0F12),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFAF8),
    surfaceDim = Color(0xFFEFE6EE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF6F2),
    surfaceContainer = Color(0xFFFBF1F8),
    surfaceContainerHigh = Color(0xFFF6ECF9),
    surfaceContainerHighest = Color(0xFFF0E7F6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9AEFF),
    onPrimary = Color(0xFF2A1D7A),
    primaryContainer = Color(0xFF45389C),
    onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = Color(0xFFFF9DB8),
    onSecondary = Color(0xFF5C1130),
    secondaryContainer = Color(0xFF7C2949),
    onSecondaryContainer = Color(0xFFFFD9E3),
    tertiary = Color(0xFFFFC285),
    onTertiary = Color(0xFF57300A),
    tertiaryContainer = Color(0xFF7A4A1B),
    onTertiaryContainer = Color(0xFFFFE1C2),
    background = Color(0xFF141220),
    onBackground = Color(0xFFEAE6F5),
    surface = Color(0xFF1B1829),
    onSurface = Color(0xFFEAE6F5),
    surfaceVariant = Color(0xFF2A2640),
    onSurfaceVariant = Color(0xFFC6C0DA),
    surfaceTint = Color(0xFFB9AEFF),
    inverseSurface = Color(0xFFEAE6F5),
    inverseOnSurface = Color(0xFF312E44),
    inversePrimary = Color(0xFF6D5DF6),
    outline = Color(0xFF8E88A8),
    outlineVariant = Color(0xFF3A3552),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3B3650),
    surfaceDim = Color(0xFF141220),
    surfaceContainerLowest = Color(0xFF0F0D18),
    surfaceContainerLow = Color(0xFF1B1829),
    surfaceContainer = Color(0xFF211D31),
    surfaceContainerHigh = Color(0xFF2A253C),
    surfaceContainerHighest = Color(0xFF332D46),
)

// Higher-contrast variants for older / low-vision users.
private val HighContrastLightColors = LightColors.copy(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F6FC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    onSurface = Color(0xFF000000),
    onSurfaceVariant = Color(0xFF302B45),
    outline = Color(0xFF39334F),
    outlineVariant = Color(0xFF7D7697),
    primary = Color(0xFF4E3EDB),
)

private val HighContrastDarkColors = DarkColors.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0F0D17),
    surfaceContainerLow = Color(0xFF14111F),
    surfaceContainerLowest = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFEDE8FA),
    outline = Color(0xFFDAD4EC),
    outlineVariant = Color(0xFF8C85A6),
    primary = Color(0xFFD8D0FF),
)

// Large, soft corner radii throughout the app.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Whether the UI should currently use the dark palette. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun AzarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colors = when {
        highContrast && darkTheme -> HighContrastDarkColors
        highContrast -> HighContrastLightColors
        darkTheme -> DarkColors
        else -> LightColors
    }
    val density = LocalDensity.current
    val scaledDensity = remember(density.density, density.fontScale, fontScale) {
        Density(
            density = density.density,
            fontScale = density.fontScale * fontScale.coerceIn(0.85f, 1.4f),
        )
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
