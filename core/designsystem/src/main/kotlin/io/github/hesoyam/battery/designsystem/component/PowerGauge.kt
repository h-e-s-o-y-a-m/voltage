package io.github.hesoyam.battery.designsystem.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * The hero visualization: a 270° arc whose sweep follows battery-side power on a scale that adapts
 * to the device's observed maximum. A secondary thin inner arc shows the charge level. When
 * [active] is false (not charging) the arc rests in a muted state.
 */
@Composable
fun PowerGauge(
    fraction: Float,
    levelFraction: Float?,
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = AppTheme.palette
    val spec = if (AppTheme.reduceMotion) spring<Float>(stiffness = Spring.StiffnessHigh, dampingRatio = 1f) else spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f)
    val sweep by animateFloatAsState(fraction.coerceIn(0f, 1f), spec, label = "powerSweep")
    val level by animateFloatAsState((levelFraction ?: 0f).coerceIn(0f, 1f), spec, label = "levelSweep")

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inner = 3.dp.toPx()
            val gap = 14.dp.toPx()
            val start = 135f
            val total = 270f
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(p.surface3, start, total, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (active && sweep > 0.002f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(color.copy(alpha = 0.35f), color, color), center),
                    startAngle = start,
                    sweepAngle = total * sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                // Soft glow at the tip.
                val angle = Math.toRadians((start + total * sweep).toDouble())
                val r = d / 2
                val tip = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.45f), Color.Transparent), tip, stroke * 1.8f), stroke * 1.8f, tip)
            }
            if (levelFraction != null) {
                val d2 = d - stroke - gap * 2
                val tl2 = Offset((size.width - d2) / 2, (size.height - d2) / 2)
                drawArc(p.divider, start, total, false, tl2, Size(d2, d2), style = Stroke(inner, cap = StrokeCap.Round))
                drawArc(p.textSecondary, start, total * level, false, tl2, Size(d2, d2), style = Stroke(inner, cap = StrokeCap.Round))
            }
        }
        content()
    }
}
