package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** A point; a null [y] breaks the line (recording gap / value unavailable). */
@Immutable
data class ChartPoint(val x: Long, val y: Double?)

@Immutable
data class ChartSeries(
    val points: List<ChartPoint>,
    val color: Color,
    val fill: Boolean = true,
    /** Secondary series are scaled to their own range and labelled on the right. */
    val secondary: Boolean = false,
    val formatter: (Double) -> String = { "%.1f".format(it) },
)

/**
 * Time-series chart drawn on Canvas. Supports a primary and an optional secondary series,
 * gap-aware lines, drag-to-scrub with a value readout, and a quick draw-in animation that is
 * skipped when the system "remove animations" setting is on.
 *
 * [xLabel] formats the x value of the scrub position; [description] is read by screen readers.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    xRange: LongRange? = null,
    yMinFloor: Double? = 0.0,
    xLabel: (Long) -> String = { "" },
    description: String,
    maxGapMs: Long = 120_000,
    onScrub: ((Long?) -> Unit)? = null,
) {
    val p = AppTheme.palette
    val measurer = rememberTextMeasurer()
    val reduce = AppTheme.reduceMotion
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) reveal.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
    var scrubX by remember { mutableStateOf<Float?>(null) }

    val primary = series.firstOrNull { !it.secondary }
    val secondary = series.firstOrNull { it.secondary }
    val allX = series.flatMap { s -> s.points.map { it.x } }
    val minX = xRange?.first ?: allX.minOrNull() ?: 0L
    val maxX = xRange?.last ?: allX.maxOrNull() ?: 1L
    val labelStyle = TextStyle(color = p.textTertiary, fontSize = 10.sp, fontFeatureSettings = "tnum")

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(series) {
                detectDragGestures(
                    onDragStart = { scrubX = it.x },
                    onDragEnd = { scrubX = null; onScrub?.invoke(null) },
                    onDragCancel = { scrubX = null; onScrub?.invoke(null) },
                ) { change, _ -> scrubX = change.position.x }
            }
            .pointerInput(series) { detectTapGestures(onPress = { scrubX = it.x; tryAwaitRelease(); scrubX = null; onScrub?.invoke(null) }) },
    ) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val leftPad = 0f
            val rightPad = if (secondary != null) 34.dp.toPx() else 0f
            val bottomPad = 16.dp.toPx()
            val topPad = 8.dp.toPx()
            val w = size.width - leftPad - rightPad
            val h = size.height - bottomPad - topPad
            if (w <= 0 || h <= 0 || maxX <= minX) return@Canvas

            fun xOf(x: Long) = leftPad + (x - minX).toFloat() / (maxX - minX).toFloat() * w

            val pRange = primary?.let { niceRange(it.points, yMinFloor) }
            val sRange = secondary?.let { niceRange(it.points, null) }

            // Grid + primary labels
            pRange?.let { r ->
                for (i in 0..3) {
                    val v = r.first + (r.second - r.first) * i / 3
                    val y = topPad + h - (h * i / 3f)
                    drawLine(p.chartGrid, Offset(leftPad, y), Offset(leftPad + w, y), 1f, pathEffect = if (i == 0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    if (i > 0) drawLabel(measurer, primary.formatter(v), Offset(leftPad + 2f, y - 13.dp.toPx()), labelStyle)
                }
            }
            sRange?.let { r ->
                for (i in 1..3) {
                    val v = r.first + (r.second - r.first) * i / 3
                    val y = topPad + h - (h * i / 3f)
                    drawLabel(measurer, secondary.formatter(v), Offset(leftPad + w + 4.dp.toPx(), y - 6.dp.toPx()), labelStyle.copy(color = secondary.color.copy(alpha = 0.8f)))
                }
            }
            // x labels: start and end
            drawLabel(measurer, xLabel(minX), Offset(leftPad, size.height - 13.dp.toPx()), labelStyle)
            val endText = xLabel(maxX)
            val endW = measurer.measure(endText, labelStyle).size.width
            drawLabel(measurer, endText, Offset(leftPad + w - endW, size.height - 13.dp.toPx()), labelStyle)

            clipRect(left = 0f, top = 0f, right = leftPad + w * reveal.value, bottom = size.height) {
                secondary?.let { drawSeries(it, sRange!!, ::xOf, topPad, h, maxGapMs, dashed = true) }
                primary?.let { drawSeries(it, pRange!!, ::xOf, topPad, h, maxGapMs, dashed = false) }
            }

            // Scrubber
            val sx = scrubX
            if (sx != null && primary != null) {
                val xValue = minX + ((sx - leftPad) / w * (maxX - minX)).toLong()
                onScrub?.invoke(xValue)
                val nearest = primary.points.filter { it.y != null }.minByOrNull { abs(it.x - xValue) }
                if (nearest != null) {
                    val px = xOf(nearest.x)
                    drawLine(p.textTertiary, Offset(px, topPad), Offset(px, topPad + h), 1.dp.toPx())
                    val py = topPad + h - ((nearest.y!! - pRange!!.first) / (pRange.second - pRange.first) * h).toFloat()
                    drawCircle(primary.color, 4.dp.toPx(), Offset(px, py))
                    val nearestS = secondary?.points?.filter { it.y != null }?.minByOrNull { abs(it.x - xValue) }
                    val text = buildString {
                        append(primary.formatter(nearest.y))
                        if (nearestS != null) append("  ·  ").append(secondary.formatter(nearestS.y!!))
                        val xl = xLabel(nearest.x)
                        if (xl.isNotEmpty()) append("  ·  ").append(xl)
                    }
                    val layout = measurer.measure(text, labelStyle.copy(color = p.textPrimary, fontSize = 12.sp))
                    val bx = (px - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                    drawRoundRect(p.surface3, Offset(bx - 6.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(layout.size.width + 12.dp.toPx(), layout.size.height + 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                    drawText(layout, topLeft = Offset(bx, 3.dp.toPx()))
                }
            }
        }
    }
}

private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, at: Offset, style: TextStyle) {
    if (text.isEmpty()) return
    drawText(measurer, text, at, style)
}

private fun DrawScope.drawSeries(
    s: ChartSeries,
    range: Pair<Double, Double>,
    xOf: (Long) -> Float,
    top: Float,
    h: Float,
    maxGapMs: Long,
    dashed: Boolean,
) {
    val span = (range.second - range.first).takeIf { it > 0 } ?: 1.0
    fun yOf(v: Double) = top + h - ((v - range.first) / span * h).toFloat()
    val segments = mutableListOf<MutableList<Offset>>()
    var current = mutableListOf<Offset>()
    var lastX: Long? = null
    for (pt in s.points) {
        val y = pt.y
        if (y == null || (lastX != null && pt.x - lastX > maxGapMs)) {
            if (current.isNotEmpty()) segments += current
            current = mutableListOf()
        }
        if (y != null) {
            current += Offset(xOf(pt.x), yOf(y))
            lastX = pt.x
        }
    }
    if (current.isNotEmpty()) segments += current
    for (seg in segments) {
        if (seg.size == 1) {
            drawCircle(s.color, 2.dp.toPx(), seg[0])
            continue
        }
        val path = Path().apply {
            moveTo(seg[0].x, seg[0].y)
            for (i in 1 until seg.size) lineTo(seg[i].x, seg[i].y)
        }
        if (s.fill && !dashed) {
            val fill = Path().apply {
                addPath(path)
                lineTo(seg.last().x, top + h)
                lineTo(seg.first().x, top + h)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.28f), s.color.copy(alpha = 0f)), top, top + h))
        }
        drawPath(
            path, s.color,
            style = Stroke(
                width = if (dashed) 1.5.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round, join = StrokeJoin.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
            ),
        )
    }
}

/** Rounded axis range with some headroom. */
internal fun niceRange(points: List<ChartPoint>, floor: Double?): Pair<Double, Double> {
    val ys = points.mapNotNull { it.y }
    if (ys.isEmpty()) return 0.0 to 1.0
    var lo = ys.min()
    var hi = ys.max()
    if (floor != null) lo = minOf(lo, floor)
    if (hi - lo < 1e-6) { hi += 1.0; lo -= if (floor != null && lo - 1 < floor) 0.0 else 1.0 }
    val step = niceStep((hi - lo) / 3)
    return floor(lo / step) * step to ceil(hi / step) * step
}

private fun niceStep(raw: Double): Double {
    if (raw <= 0) return 1.0
    val mag = 10.0.pow(floor(log10(raw)))
    val n = raw / mag
    return mag * when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 2.5 -> 2.5
        n <= 5 -> 5.0
        else -> 10.0
    }
}
