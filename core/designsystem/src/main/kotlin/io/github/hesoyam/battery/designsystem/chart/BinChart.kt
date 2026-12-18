package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hesoyam.battery.designsystem.theme.AppTheme

@Immutable
data class Bin(val label: String, val value: Double, val upper: Double? = null)

/**
 * Binned distribution (e.g. median power per 5 % charge level). The bar is the median; an optional
 * faint cap shows the 90th percentile so the user sees spread, not just a single number.
 */
@Composable
fun BinChart(
    bins: List<Bin>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    valueFormatter: (Double) -> String = { "%.0f".format(it) },
    description: String,
) {
    val p = AppTheme.palette
    val measurer = rememberTextMeasurer()
    val reduce = AppTheme.reduceMotion
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(bins) { if (!reduce) { grow.snapTo(0f); grow.animateTo(1f, tween(500)) } }
    val labelStyle = TextStyle(color = p.textTertiary, fontSize = 10.sp, fontFeatureSettings = "tnum")
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        if (bins.isEmpty()) return@Canvas
        val bottom = 16.dp.toPx()
        val top = 14.dp.toPx()
        val h = size.height - bottom - top
        val max = bins.maxOf { it.upper ?: it.value }.takeIf { it > 0 } ?: 1.0
        val slot = size.width / bins.size
        val barW = (slot * 0.62f).coerceAtMost(28.dp.toPx())
        bins.forEachIndexed { i, b ->
            val cx = slot * i + slot / 2
            b.upper?.let { u ->
                val uh = (u / max * h * grow.value).toFloat()
                drawRoundRect(color.copy(alpha = 0.14f), Offset(cx - barW / 2, top + h - uh), Size(barW, uh), CornerRadius(4.dp.toPx()))
            }
            val bh = (b.value / max * h * grow.value).toFloat()
            drawRoundRect(color, Offset(cx - barW / 2, top + h - bh), Size(barW, bh), CornerRadius(4.dp.toPx()))
            val step = when {
                bins.size > 14 -> 4
                bins.size > 8 -> 2
                else -> 1
            }
            if (i % step == 0) {
                val l = measurer.measure(b.label, labelStyle)
                drawText(l, topLeft = Offset(cx - l.size.width / 2, size.height - l.size.height))
            }
        }
        val maxText = valueFormatter(max)
        drawText(measurer, maxText, Offset(0f, 0f), labelStyle)
        drawLine(p.chartGrid, Offset(0f, top + h), Offset(size.width, top + h), 1f)
    }
}
