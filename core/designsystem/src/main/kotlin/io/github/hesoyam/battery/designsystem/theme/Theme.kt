package io.github.hesoyam.battery.designsystem.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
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
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), reduceMotionOverride: Boolean? = null, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    val context = LocalContext.current
    val reduceMotion = reduceMotionOverride ?: remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent, primaryContainer = palette.accentDim, onPrimaryContainer = palette.textPrimary,
            secondary = palette.estimated, background = palette.background, onBackground = palette.textPrimary,
            surface = palette.surface1, onSurface = palette.textPrimary, surfaceVariant = palette.surface2, onSurfaceVariant = palette.textSecondary,
            surfaceContainer = palette.surface1, surfaceContainerHigh = palette.surface2, surfaceContainerHighest = palette.surface3,
            surfaceContainerLow = palette.surface1, surfaceContainerLowest = palette.background,
            outline = palette.outline, outlineVariant = palette.divider, error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent, primaryContainer = palette.accentDim, onPrimaryContainer = palette.textPrimary,
            secondary = palette.estimated, background = palette.background, onBackground = palette.textPrimary,
            surface = palette.surface1, onSurface = palette.textPrimary, surfaceVariant = palette.surface2, onSurfaceVariant = palette.textSecondary,
            surfaceContainer = palette.surface1, surfaceContainerHigh = palette.surface2, surfaceContainerHighest = palette.surface3,
            surfaceContainerLow = palette.surface1, surfaceContainerLowest = palette.background,
            outline = palette.outline, outlineVariant = palette.divider, error = palette.danger,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette, LocalNumbers provides Numbers, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
            // Default text colour without relying on a Surface/Scaffold ancestor.
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides palette.textPrimary, content = content)
        }
    }
}
