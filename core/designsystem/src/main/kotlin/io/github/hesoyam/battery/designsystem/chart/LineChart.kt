package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion
import kotlinx.coroutines.delay
import kotlin.math.abs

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
    /** Shorter text for axis ticks. */
    val axisFormatter: (Double) -> String = formatter,
)

private const val SCRUB_HOLD_MS = 2_500L

/** Reveal progress that plays once per chart, not again whenever a lazy list recreates the item. */
@Composable
internal fun rememberReveal(ready: Boolean): Animatable<Float, *> {
    var shown by rememberSaveable { mutableStateOf(false) }
    val reduce = AppTheme.reduceMotion
    val reveal = remember { Animatable(if (shown || reduce) 1f else 0f) }
    LaunchedEffect(ready) {
        if (ready && reveal.value < 1f) {
            shown = true
            reveal.animateTo(1f, Motion.enter(Motion.REVEAL))
        }
    }
    return reveal
}

/**
 * Time-series chart. Series that are not [ChartSeries.secondary] share the left axis; an optional
 * secondary one has its own on the right. Tap or drag sideways to read values; vertical drags are
 * left to the scrolling parent.
 *
 * Geometry is computed only when the data or size changes. The reveal and the scrubber are read
 * while drawing, so they never recompose or re-measure anything.
 *
 * [xLabel] formats the x value of the scrub position; [description] is read by screen readers.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    xRange: LongRange? = null,
    yInclude: Double? = 0.0,
    xLabel: (Long) -> String = { "" },
    description: String,
    maxGapMs: Long = 120_000,
) {
    val p = AppTheme.palette
    val measurer = rememberTextMeasurer()
    val axisStyle = AppTheme.numbers.axis.copy(color = p.textTertiary)
    val tipStyle = AppTheme.numbers.axis.copy(color = p.textPrimary, fontSize = AppTheme.numbers.mono.fontSize)
    val reveal = rememberReveal(series.any { it.points.isNotEmpty() })
    var scrubX by remember { mutableStateOf<Float?>(null) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(scrubX, dragging) {
        if (scrubX != null && !dragging) {
            delay(SCRUB_HOLD_MS)
            scrubX = null
        }
    }

    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        dragging = true
                        scrubX = change.position.x
                    }
                    if (drag != null) {
                        horizontalDrag(drag.id) {
                            it.consume()
                            scrubX = it.position.x
                        }
                        dragging = false
                    } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
                        scrubX = down.position.x
                    }
                }
            }
            .drawWithCache {
                val primaries = series.filter { !it.secondary }
                val secondary = series.firstOrNull { it.secondary && it.points.any { pt -> pt.y != null } }
                val minX = xRange?.first ?: series.minOfOrNull { s -> s.points.minOfOrNull { it.x } ?: Long.MAX_VALUE } ?: 0L
                val maxX = xRange?.last ?: series.maxOfOrNull { s -> s.points.maxOfOrNull { it.x } ?: Long.MIN_VALUE } ?: 0L

                val rightAxis = secondary?.let { niceAxis(it.points.mapNotNull(ChartPoint::y), null) }
                val rightLabels = rightAxis?.ticks?.map { measurer.measure(secondary.axisFormatter(it), axisStyle.copy(color = secondary.color)) }.orEmpty()
                val labelHeight = measurer.measure("0", axisStyle).size.height.toFloat()
                val top = labelHeight + 4.dp.toPx()
                val w = size.width - (rightLabels.maxOfOrNull { it.size.width }?.let { it + 8.dp.toPx() } ?: 0f)
                val h = size.height - top - labelHeight - 6.dp.toPx()
                if (w <= 0 || h <= 0 || maxX <= minX) return@drawWithCache onDrawBehind { }

                val leftAxis = niceAxis(primaries.flatMap { s -> s.points.mapNotNull(ChartPoint::y) }, yInclude)
                fun xOf(x: Long) = (x - minX).toFloat() / (maxX - minX) * w
                fun yOf(v: Double, a: Axis) = top + h - ((v - a.min) / (a.max - a.min) * h).toFloat()

                val unitSeries = primaries.firstOrNull()
                val grid = leftAxis.ticks.map { v -> yOf(v, leftAxis) to unitSeries?.let { measurer.measure(it.axisFormatter(v), axisStyle) } }
                val rightTicks = rightAxis?.ticks?.zip(rightLabels)?.map { (v, l) -> yOf(v, rightAxis) to l }.orEmpty()
                val startText = measurer.measure(xLabel(minX), axisStyle)
                val endText = measurer.measure(xLabel(maxX), axisStyle)

                val baseline = yOf(0.0.coerceIn(leftAxis.min, leftAxis.max), leftAxis)
                val split = ((baseline - top) / h).coerceIn(0f, 1f)
                val lines = series.filter { !it.secondary || it === secondary }.sortedByDescending { it.secondary }.map { s ->
                    val axis = if (s.secondary) rightAxis!! else leftAxis
                    val stroke = Path()
                    val area = Path()
                    val dots = mutableListOf<Offset>()
                    for (seg in segments(s.points, maxGapMs)) {
                        val line = decimate(seg.map { Offset(xOf(it.x), yOf(it.y!!, axis)) }, 1.dp.toPx())
                        if (line.size == 1) {
                            dots += line[0]
                            continue
                        }
                        line.forEachIndexed { i, o -> if (i == 0) stroke.moveTo(o.x, o.y) else stroke.lineTo(o.x, o.y) }
                        if (s.fill && !s.secondary) {
                            area.moveTo(line.first().x, baseline)
                            line.forEach { area.lineTo(it.x, it.y) }
                            area.lineTo(line.last().x, baseline)
                            area.close()
                        }
                    }
                    // Fades towards zero from both sides, so negative power is filled up to the axis.
                    val brush = Brush.verticalGradient(0f to s.color.copy(alpha = 0.26f), split to s.color.copy(alpha = 0.02f), 1f to s.color.copy(alpha = if (split < 1f) 0.26f else 0.02f), startY = top, endY = top + h)
                    DrawnLine(s, axis, stroke, area, brush, dots)
                }
                val mainStroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val thinStroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val hair = 1.dp.toPx()

                onDrawBehind {
                    grid.forEach { (y, label) ->
                        drawLine(p.chartGrid, Offset(0f, y), Offset(w, y), hair)
                        label?.let { drawText(it, topLeft = Offset(0f, y - it.size.height - 1.dp.toPx())) }
                    }
                    rightTicks.forEach { (y, l) -> drawText(l, topLeft = Offset(size.width - l.size.width, y - l.size.height - 1.dp.toPx())) }
                    drawText(startText, topLeft = Offset(0f, size.height - startText.size.height))
                    drawText(endText, topLeft = Offset(w - endText.size.width, size.height - endText.size.height))

                    clipRect(right = w * reveal.value + mainStroke.width) {
                        lines.forEach { l ->
                            drawPath(l.area, l.brush)
                            drawPath(l.stroke, l.series.color, alpha = if (l.series.secondary) 0.8f else 1f, style = if (l.series.secondary) thinStroke else mainStroke)
                            l.dots.forEach { drawCircle(l.series.color, 2.dp.toPx(), it) }
                        }
                    }

                    val sx = scrubX ?: return@onDrawBehind
                    val at = minX + (sx.coerceIn(0f, w) / w * (maxX - minX)).toLong()
                    val hits = lines.sortedBy { it.series.secondary }.mapNotNull { l -> l.series.points.nearest(at)?.let { l to it } }
                    val x = hits.firstOrNull()?.second?.x ?: return@onDrawBehind
                    val px = xOf(x)
                    drawLine(p.textTertiary, Offset(px, top), Offset(px, top + h), hair)
                    hits.forEach { (l, pt) ->
                        val c = Offset(xOf(pt.x), yOf(pt.y!!, l.axis))
                        drawCircle(p.surface1, 6.dp.toPx(), c)
                        drawCircle(l.series.color, 4.dp.toPx(), c)
                    }
                    val text = (hits.map { (l, pt) -> l.series.formatter(pt.y!!) } + xLabel(x)).filter { it.isNotEmpty() }.joinToString("  ·  ")
                    val tip = measurer.measure(text, tipStyle)
                    val padX = 10.dp.toPx()
                    val padY = 5.dp.toPx()
                    val bw = tip.size.width + padX * 2
                    val bx = (px - bw / 2).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
                    drawRoundRect(p.surface3, Offset(bx, 0f), Size(bw, tip.size.height + padY * 2), CornerRadius(8.dp.toPx()))
                    drawText(tip, topLeft = Offset(bx + padX, padY))
                }
            },
    )
}

private class DrawnLine(val series: ChartSeries, val axis: Axis, val stroke: Path, val area: Path, val brush: Brush, val dots: List<Offset>)

/** Nearest point that has a value. Points are sorted by x. */
internal fun List<ChartPoint>.nearest(x: Long): ChartPoint? {
    if (isEmpty()) return null
    val i = binarySearchBy(x) { it.x }.let { if (it < 0) -it - 1 else it }
    var left = (i - 1).coerceAtMost(lastIndex)
    while (left >= 0 && this[left].y == null) left--
    var right = i
    while (right <= lastIndex && this[right].y == null) right++
    val a = getOrNull(left)
    val b = getOrNull(right)
    return if (a == null || (b != null && abs(b.x - x) < abs(a.x - x))) b else a
}
