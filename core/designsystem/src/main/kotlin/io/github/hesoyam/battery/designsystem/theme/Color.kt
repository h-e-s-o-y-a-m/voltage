package io.github.hesoyam.battery.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Product palette. Dark-first graphite surfaces, one signature accent ("volt", an electric lime)
 * used consistently for the primary metric and live data, and semantic colors for temperature
 * and confidence. Never more than one saturated hue competes with the accent on a screen.
 */
@Immutable
data class Palette(
    val isDark: Boolean,
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val outline: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val charge: Color,
    val discharge: Color,
    val cool: Color,
    val normal: Color,
    val warm: Color,
    val hot: Color,
    val confirmed: Color,
    val estimated: Color,
    val possible: Color,
    val unknown: Color,
    val danger: Color,
    val chartGrid: Color,
)

val DarkPalette = Palette(
    isDark = true,
    background = Color(0xFF0C0D0F),
    surface1 = Color(0xFF141619),
    surface2 = Color(0xFF1B1E22),
    surface3 = Color(0xFF24282D),
    outline = Color(0xFF2E3338),
    divider = Color(0xFF1F2327),
    textPrimary = Color(0xFFF2F4F5),
    textSecondary = Color(0xFFA3AAB1),
    textTertiary = Color(0xFF8A929A),
    accent = Color(0xFFD4FF3A),
    accentDim = Color(0xFF2C3510),
    onAccent = Color(0xFF0C0D0F),
    charge = Color(0xFFD4FF3A),
    discharge = Color(0xFF8FA6FF),
    cool = Color(0xFF6CC7FF),
    normal = Color(0xFF7FE0A0),
    warm = Color(0xFFFFB648),
    hot = Color(0xFFFF5D5D),
    confirmed = Color(0xFFD4FF3A),
    estimated = Color(0xFF8FA6FF),
    possible = Color(0xFFFFB648),
    unknown = Color(0xFF8A929A),
    danger = Color(0xFFFF5D5D),
    chartGrid = Color(0xFF22262A),
)

val LightPalette = Palette(
    isDark = false,
    background = Color(0xFFF4F5F2),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEDEFEA),
    surface3 = Color(0xFFE2E5DE),
    outline = Color(0xFFD3D7CF),
    divider = Color(0xFFE6E8E3),
    textPrimary = Color(0xFF111315),
    textSecondary = Color(0xFF4E555C),
    textTertiary = Color(0xFF666D74),
    accent = Color(0xFF4F6B00),
    accentDim = Color(0xFFE3F2B5),
    onAccent = Color(0xFFFFFFFF),
    charge = Color(0xFF4F6B00),
    discharge = Color(0xFF3C5BD6),
    cool = Color(0xFF096DAE),
    normal = Color(0xFF1A7A42),
    warm = Color(0xFF9A5B00),
    hot = Color(0xFFC9302C),
    confirmed = Color(0xFF4F6B00),
    estimated = Color(0xFF3C5BD6),
    possible = Color(0xFF9A5B00),
    unknown = Color(0xFF666D74),
    danger = Color(0xFFC9302C),
    chartGrid = Color(0xFFE4E7E1),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** Temperature → semantic color. Thresholds follow common Li-ion guidance (see design-system doc). */
fun Palette.temperature(celsius: Double?): Color = when {
    celsius == null -> textTertiary
    celsius < 15 -> cool
    celsius < 38 -> normal
    celsius < 43 -> warm
    else -> hot
}
