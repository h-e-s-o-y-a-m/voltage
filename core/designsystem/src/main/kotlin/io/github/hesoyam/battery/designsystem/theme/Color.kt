package io.github.hesoyam.battery.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colours of one landscape: sky from [top] to [horizon], the distant and the close ridge, the crest
 * [line] and the [orb] — sun or moon. The close ridge fades into the background of the screen.
 */
@Immutable
data class Sky(
    val top: Color,
    val middle: Color,
    val low: Color,
    val horizon: Color,
    val far: Color,
    val farLow: Color,
    val near: Color,
    val line: Color,
    val orb: Color,
)

/**
 * Product palette: a mountain landscape at dusk (dark theme) and in the morning mist (light theme).
 * Pages lie at the foot of the mountains, so they take the colour the ridges fade into.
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
    val onSky: Color,
    val onSkyDim: Color,
    val accent: Color,
    val accentDim: Color,
    val onAccent: Color,
    val charge: Color,
    val discharge: Color,
    val cool: Color,
    val normal: Color,
    val warm: Color,
    val hot: Color,
    val estimated: Color,
    val danger: Color,
    val chartGrid: Color,
    /** Ridges of a list, newest first. */
    val ridges: List<Color>,
    /** The battery is charging. */
    val skyCharge: Sky,
    /** The phone runs on battery. */
    val skyRest: Sky,
    val skyHealth: Sky,
)

val DarkPalette = Palette(
    isDark = true,
    background = Color(0xFF17153A),
    surface1 = Color(0xFF17153A),
    surface2 = Color(0xFF231F4D),
    surface3 = Color(0xFF342D66),
    outline = Color(0xFF3F3873),
    divider = Color(0xFF2E2959),
    textPrimary = Color(0xFFFBF7FF),
    textSecondary = Color(0xFFCDC4E6),
    textTertiary = Color(0xFFCDC4E6),
    onSky = Color(0xFFFFFFFF),
    onSkyDim = Color(0xFFEADFF5),
    accent = Color(0xFFFFE1A3),
    accentDim = Color(0xFF342D66),
    onAccent = Color(0xFF1D1840),
    charge = Color(0xFFFFB27A),
    discharge = Color(0xFF8FBCEB),
    cool = Color(0xFF8FBCEB),
    normal = Color(0xFF8FD9B0),
    warm = Color(0xFFFFC95C),
    hot = Color(0xFFFF9A9A),
    estimated = Color(0xFF8FBCEB),
    danger = Color(0xFFFF9A9A),
    chartGrid = Color(0xFF342F62),
    ridges = listOf(Color(0xFFFFD9A0), Color(0xFFFFB27A), Color(0xFFF58A76), Color(0xFFD9657A), Color(0xFFB8568A), Color(0xFF94509A), Color(0xFF7652A8)),
    skyCharge = Sky(top = Color(0xFF191A43), middle = Color(0xFF5B3A7C), low = Color(0xFFD9657A), horizon = Color(0xFFFFB27A), far = Color(0xFFA34D7D), farLow = Color(0xFFD9727C), near = Color(0xFF4B2A66), line = Color(0xFFFFE9B8), orb = Color(0xFFFFE9B8)),
    skyRest = Sky(top = Color(0xFF0F1435), middle = Color(0xFF22306A), low = Color(0xFF4A6599), horizon = Color(0xFF93A9C9), far = Color(0xFF33508A), farLow = Color(0xFF5273A8), near = Color(0xFF22305F), line = Color(0xFFC9DAF7), orb = Color(0xFFE8EFFF)),
    skyHealth = Sky(top = Color(0xFF1B3357), middle = Color(0xFF35608A), low = Color(0xFF86A9BC), horizon = Color(0xFFF6D9B0), far = Color(0xFF4B7C92), farLow = Color(0xFF6E9BA8), near = Color(0xFF2E4F6E), line = Color(0xFFFFFFFF), orb = Color(0xFFFFE9B8)),
)

val LightPalette = Palette(
    isDark = false,
    background = Color(0xFFFAF7FC),
    surface1 = Color(0xFFFAF7FC),
    surface2 = Color(0xFFF0EAF6),
    surface3 = Color(0xFFE4DAF0),
    outline = Color(0xFFCFC3DF),
    divider = Color(0xFFE5DDEE),
    textPrimary = Color(0xFF231A45),
    textSecondary = Color(0xFF5A5078),
    textTertiary = Color(0xFF5A5078),
    onSky = Color(0xFF231A45),
    onSkyDim = Color(0xFF443A66),
    accent = Color(0xFF5B3A8C),
    accentDim = Color(0xFFE4DAF0),
    onAccent = Color(0xFFFFFFFF),
    charge = Color(0xFFB9475F),
    discharge = Color(0xFF2F66B0),
    cool = Color(0xFF2F66B0),
    normal = Color(0xFF1F7A4F),
    warm = Color(0xFF935600),
    hot = Color(0xFFB3262B),
    estimated = Color(0xFF2F66B0),
    danger = Color(0xFFB3262B),
    chartGrid = Color(0xFFDDD3E8),
    ridges = listOf(Color(0xFFF2A65A), Color(0xFFEE8A5F), Color(0xFFE0706E), Color(0xFFC95A80), Color(0xFFA8558F), Color(0xFF84559E), Color(0xFF6858A2)),
    skyCharge = Sky(top = Color(0xFFA9C6F2), middle = Color(0xFFD3CCF2), low = Color(0xFFFBD0CD), horizon = Color(0xFFFFE1B4), far = Color(0xFFE79AA6), farLow = Color(0xFFF3BFC0), near = Color(0xFF7A4E93), line = Color(0xFF5A2F7A), orb = Color(0xFFFFB547)),
    skyRest = Sky(top = Color(0xFFBFD0EC), middle = Color(0xFFD5DEF3), low = Color(0xFFE3E3F5), horizon = Color(0xFFF3EAF2), far = Color(0xFFA9B9DD), farLow = Color(0xFFC6D1EA), near = Color(0xFF7586BC), line = Color(0xFF3F5492), orb = Color(0xFFFFFFFF)),
    skyHealth = Sky(top = Color(0xFFA6CCE6), middle = Color(0xFFC6E0EA), low = Color(0xFFEFEBDC), horizon = Color(0xFFFFE0B4), far = Color(0xFF8DB6C4), farLow = Color(0xFFB4D0D8), near = Color(0xFF5A8DA3), line = Color(0xFF23566C), orb = Color(0xFFFFB547)),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** Temperature → semantic color. Thresholds follow common Li-ion guidance (see docs). */
fun Palette.temperature(celsius: Double?): Color = when {
    celsius == null -> textTertiary
    celsius < 15 -> cool
    celsius < 38 -> normal
    celsius < 43 -> warm
    else -> hot
}
