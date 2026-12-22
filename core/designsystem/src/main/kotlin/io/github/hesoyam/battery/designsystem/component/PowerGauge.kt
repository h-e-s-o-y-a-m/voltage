package io.github.hesoyam.battery.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val START = 135f
private const val TOTAL = 270f

/** Smallest change of the arc worth animating, as a share of the scale. */
private const val MIN_STEP = 0.01f

/** Width / height: a 270° arc leaves the lowest part of its circle empty, so the box ends there. */
private const val ASPECT = 1.12f

/** Centre of the arc's circle, not of the (shorter) box. */
private val ArcCenter = Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, (space.width - size.height) / 2) }

/**
 * Keeps the last value until the new one differs visibly. Power readings flicker every second;
 * without this each flicker would play a full animation nobody can see.
 */
private class Held {
    private var value = Float.NaN

    fun update(target: Float): Float {
        if (value.isNaN() || target == 0f || abs(target - value) >= MIN_STEP) value = target
        return value
    }
}

/**
 * The hero visualization: a 270° arc whose sweep follows battery-side power on a scale that adapts
 * to the device's observed maximum. A secondary thin inner arc shows the charge level. When
 * [active] is false the arc rests in a muted state.
 *
 * [content] sits in the centre of the arc, [bottom] in the opening between its ends, which are
 * labelled [startLabel] and [endLabel]. Animated values are only read while drawing.
 */
@Composable
fun PowerGauge(
    fraction: Float,
    levelFraction: Float?,
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    startLabel: String = "",
    endLabel: String = "",
    bottom: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val p = AppTheme.palette
    val shown = remember { Held() }.update(if (active) fraction.coerceIn(0f, 1f) else 0f)
    val sweep = animateFloatAsState(shown, Motion.enter(Motion.LONG), visibilityThreshold = 0.001f, label = "powerSweep")
    val level = animateFloatAsState((levelFraction ?: 0f).coerceIn(0f, 1f), Motion.enter(Motion.LONG), visibilityThreshold = 0.001f, label = "levelSweep")
    val measurer = rememberTextMeasurer()
    val labelStyle = AppTheme.numbers.axis.copy(color = p.textTertiary)

    Box(modifier.aspectRatio(ASPECT)) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val stroke = 14.dp.toPx()
                val inner = 3.dp.toPx()
                val d = size.width - stroke
                val center = Offset(size.width / 2, size.width / 2)
                val topLeft = Offset(stroke / 2, stroke / 2)
                val arcSize = Size(d, d)
                val d2 = d - stroke - 20.dp.toPx()
                val topLeft2 = Offset((size.width - d2) / 2, (size.width - d2) / 2)
                val arcSize2 = Size(d2, d2)
                val track = Stroke(stroke, cap = StrokeCap.Round)
                val thin = Stroke(inner, cap = StrokeCap.Round)
                // The canvas is rotated so that the arc starts at 0°, where a sweep gradient starts too;
                // the last stops cover the round cap that reaches behind the start.
                val dim = color.copy(alpha = 0.7f)
                val brush = Brush.sweepGradient(0f to dim, 0.6f to color, 0.8f to color, 0.81f to dim, 1f to dim, center = center)

                val start = measurer.measure(startLabel, labelStyle)
                val end = measurer.measure(endLabel, labelStyle)
                val endAngle = Math.toRadians((START + TOTAL).toDouble())
                val tipX = (d / 2 * cos(endAngle)).toFloat()
                val labelY = center.y + (d / 2 * sin(endAngle)).toFloat() + stroke / 2 + 6.dp.toPx()

                onDrawBehind {
                    drawArc(p.surface3, START, TOTAL, false, topLeft, arcSize, style = track)
                    if (sweep.value > 0.002f) {
                        rotate(START, center) { drawArc(brush, 0f, TOTAL * sweep.value, false, topLeft, arcSize, style = track) }
                    }
                    if (levelFraction != null) {
                        drawArc(p.surface3, START, TOTAL, false, topLeft2, arcSize2, style = thin)
                        drawArc(p.textSecondary, START, TOTAL * level.value, false, topLeft2, arcSize2, style = thin)
                    }
                    drawText(start, topLeft = Offset(center.x - tipX - start.size.width / 2, labelY))
                    drawText(end, topLeft = Offset(center.x + tipX - end.size.width / 2, labelY))
                }
            },
        )
        Box(Modifier.align(ArcCenter), contentAlignment = Alignment.Center, content = content)
        Box(Modifier.align(Alignment.BottomCenter), content = bottom)
    }
}
