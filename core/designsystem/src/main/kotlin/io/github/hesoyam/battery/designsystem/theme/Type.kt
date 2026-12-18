package io.github.hesoyam.battery.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Tabular figures keep constantly changing numbers from jittering horizontally. */
private const val TABULAR = "tnum"

@Immutable
data class NumberStyles(
    val hero: TextStyle,
    val large: TextStyle,
    val medium: TextStyle,
    val small: TextStyle,
    val unit: TextStyle,
    val mono: TextStyle,
)

val Numbers = NumberStyles(
    hero = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 76.sp, letterSpacing = (-0.04).em, fontFeatureSettings = TABULAR),
    large = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 34.sp, letterSpacing = (-0.02).em, fontFeatureSettings = TABULAR),
    medium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 22.sp, letterSpacing = (-0.01).em, fontFeatureSettings = TABULAR),
    small = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, fontFeatureSettings = TABULAR),
    unit = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.02.em),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, fontSize = 13.sp, fontFeatureSettings = TABULAR),
)

val LocalNumbers = staticCompositionLocalOf { Numbers }

val AppTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 32.sp, letterSpacing = (-0.02).em),
    headlineSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 22.sp, letterSpacing = (-0.01).em),
    titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, letterSpacing = (-0.01).em),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.01.em),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.04.em),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.08.em),
)
