package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import kotlin.math.ceil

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
    val axisStyle = AppTheme.numbers.axis.copy(color = p.textTertiary)
    val grow = rememberReveal(bins.isNotEmpty())
    Spacer(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = description }.drawWithCache {
            if (bins.isEmpty()) return@drawWithCache onDrawBehind { }
            val axis = niceAxis(bins.map { it.upper ?: it.value }, 0.0)
            val ticks = axis.ticks.map { it to measurer.measure(valueFormatter(it), axisStyle) }
            val labels = bins.map { measurer.measure(it.label, axisStyle) }
            val lineHeight = labels.maxOf { it.size.height }.toFloat()
            val top = lineHeight + 4.dp.toPx()
            val h = (size.height - top - lineHeight - 6.dp.toPx()).coerceAtLeast(1f)
            val base = top + h
            fun yOf(v: Double) = base - ((v - axis.min) / (axis.max - axis.min) * h).toFloat()

            // Bars start after the tick labels so the two never overlap.
            val left = ticks.maxOf { it.second.size.width } + 8.dp.toPx()
            val slot = (size.width - left) / bins.size
            val barW = (slot * 0.68f).coerceAtMost(28.dp.toPx())
            val round = CornerRadius(barW / 2.5f)
            fun cap(cx: Float, v: Double) = RoundRect(Rect(cx - barW / 2, yOf(v), cx + barW / 2, base), topLeft = round, topRight = round)
            val medians = Path()
            val uppers = Path()
            bins.forEachIndexed { i, b ->
                val cx = left + slot * (i + 0.5f)
                b.upper?.let { uppers.addRoundRect(cap(cx, it)) }
                medians.addRoundRect(cap(cx, b.value))
            }
            val every = ceil((labels.maxOf { it.size.width } + 6.dp.toPx()) / slot).toInt().coerceAtLeast(1)

            onDrawBehind {
                ticks.forEach { (v, l) ->
                    val y = yOf(v)
                    drawLine(p.chartGrid, Offset(left, y), Offset(size.width, y), 1.dp.toPx())
                    drawText(l, topLeft = Offset(0f, y - l.size.height / 2))
                }
                scale(1f, grow.value, Offset(0f, base)) {
                    drawPath(uppers, color, alpha = 0.25f)
                    drawPath(medians, color)
                }
                labels.forEachIndexed { i, l ->
                    if (i % every == 0) drawText(l, topLeft = Offset(left + slot * (i + 0.5f) - l.size.width / 2, size.height - l.size.height))
                }
            }
        },
    )
}
