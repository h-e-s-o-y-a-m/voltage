package io.github.hesoyam.battery.designsystem.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.hesoyam.battery.designsystem.R

/** The only typeface of the app. SIL Open Font License 1.1. */
val Geologica = FontFamily(
    Font(R.font.geologica_light, FontWeight.Light),
    Font(R.font.geologica_regular, FontWeight.Normal),
    Font(R.font.geologica_medium, FontWeight.Medium),
    Font(R.font.geologica_semibold, FontWeight.SemiBold),
)

/** Tabular figures keep constantly changing numbers from jittering horizontally. */
private const val TABULAR = "tnum"

private fun number(size: TextUnit, weight: FontWeight = FontWeight.Medium, spacing: TextUnit = 0.em) =
    TextStyle(fontFamily = Geologica, fontWeight = weight, fontSize = size, letterSpacing = spacing, fontFeatureSettings = TABULAR)

@Immutable
data class NumberStyles(
    val hero: TextStyle,
    val large: TextStyle,
    val medium: TextStyle,
    val small: TextStyle,
    val unit: TextStyle,
    val mono: TextStyle,
    /** Chart axes, scales and numbers inside bars. */
    val axis: TextStyle,
)

val Numbers = NumberStyles(
    hero = number(96.sp, FontWeight.Light, (-0.04).em),
    large = number(26.sp, spacing = (-0.01).em),
    medium = number(20.sp),
    small = number(16.sp),
    unit = TextStyle(fontFamily = Geologica, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 13.sp, fontFeatureSettings = TABULAR),
    axis = number(12.sp, FontWeight.Normal),
)

val LocalNumbers = staticCompositionLocalOf { Numbers }

/**
 * Size for text inside drawings of a fixed height: follows the system font size, but only as far as
 * the drawing has room for.
 */
@Composable
fun boundedSp(size: Float, maxScale: Float = 1.2f): TextUnit = with(LocalDensity.current) { (size * fontScale.coerceAtMost(maxScale)).dp.toSp() }

private fun text(weight: FontWeight, size: Int, line: Int, spacing: TextUnit = 0.em) =
    TextStyle(fontFamily = Geologica, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing)

val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Geologica),
        displayMedium = base.displayMedium.copy(fontFamily = Geologica),
        displaySmall = text(FontWeight.Medium, 32, 38, (-0.015).em),
        headlineLarge = base.headlineLarge.copy(fontFamily = Geologica),
        headlineMedium = text(FontWeight.Medium, 28, 34, (-0.015).em),
        headlineSmall = text(FontWeight.Medium, 23, 29, (-0.01).em),
        titleLarge = text(FontWeight.Medium, 21, 26, (-0.01).em),
        titleMedium = text(FontWeight.Medium, 16, 22),
        titleSmall = text(FontWeight.Medium, 19, 25, (-0.005).em),
        bodyLarge = text(FontWeight.Normal, 16, 23),
        bodyMedium = text(FontWeight.Normal, 15, 22),
        bodySmall = text(FontWeight.Normal, 13, 19),
        labelLarge = text(FontWeight.Medium, 15, 20),
        labelMedium = text(FontWeight.Medium, 14, 18),
        labelSmall = text(FontWeight.Medium, 12, 16),
    )
}
