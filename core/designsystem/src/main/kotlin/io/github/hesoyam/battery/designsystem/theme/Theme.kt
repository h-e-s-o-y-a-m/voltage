package io.github.hesoyam.battery.designsystem.theme

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** True when the user disabled animations system-wide (Settings → Accessibility → Remove animations). */
val LocalReduceMotion = staticCompositionLocalOf { false }

object AppTheme {
    val palette: Palette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
    val numbers: NumberStyles
        @Composable @ReadOnlyComposable get() = LocalNumbers.current
    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReduceMotion.current
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), reduceMotionOverride: Boolean? = null, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val context = LocalContext.current
    val reduceMotion = reduceMotionOverride ?: remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val scheme = remember(palette) { palette.toColorScheme() }
    CompositionLocalProvider(LocalPalette provides palette, LocalNumbers provides Numbers, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
            // Default text colour without relying on a Surface/Scaffold ancestor.
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides palette.textPrimary, content = content)
        }
    }
}

/** Every role Material components read by default, so none of them falls back to the stock purple. */
private fun Palette.toColorScheme(): ColorScheme = (if (isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = accent, onPrimary = onAccent, primaryContainer = surface3, onPrimaryContainer = textPrimary, inversePrimary = accentDim,
    secondary = estimated, onSecondary = background, secondaryContainer = surface3, onSecondaryContainer = textPrimary,
    tertiary = normal, onTertiary = background, tertiaryContainer = surface3, onTertiaryContainer = textPrimary,
    background = background, onBackground = textPrimary, surface = surface2, onSurface = textPrimary,
    surfaceVariant = surface2, onSurfaceVariant = textSecondary, surfaceTint = Color.Transparent,
    surfaceDim = background, surfaceBright = surface3,
    surfaceContainerLowest = background, surfaceContainerLow = surface1, surfaceContainer = surface1,
    surfaceContainerHigh = surface2, surfaceContainerHighest = surface3,
    inverseSurface = textPrimary, inverseOnSurface = background,
    outline = textTertiary, outlineVariant = outline, error = danger, onError = background,
)
