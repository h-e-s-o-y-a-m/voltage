package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.graphics.PathEffect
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
import kotlin.math.abs
import kotlinx.coroutines.delay

/** A point; a null [y] breaks the line (recording gap / value unavailable). */
@Immutable
data class ChartPoint(val x: Long, val y: Double?)

enum class SeriesStyle {
    LINE,

    /** Separate estimates: no line suggests what happened between them. */
    DOTS,

    /** Fitted, not measured. Not shown while reading values. */
    TREND,
}

@Immutable
data class ChartSeries(
    val points: List<ChartPoint>,
    val color: Color,
    val fill: Boolean = true,
    val style: SeriesStyle = SeriesStyle.LINE,
    val formatter: (Double) -> String = { "%.1f".format(it) },
    /** Shorter text for axis ticks. */
    val axisFormatter: (Double) -> String = formatter,
)

/** Position being read. Charts that share one show their values for the same moment. */
@Stable
class ScrubState {
    /** Share of the width, 0–1. */
    var at by mutableStateOf<Float?>(null)
    var dragging by mutableStateOf(false)
}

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
 * Time-series chart on one axis. By default it is a bare strip: the caller prints the range next to
 * it. With [grid] it draws its own ticks and names both ends of the x axis. Tap or drag sideways to read values; vertical
 * drags are left to the scrolling parent.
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
    yMax: Double? = null,
    grid: Boolean = false,
    xLabel: (Long) -> String = { "" },
    description: String,
    maxGapMs: Long = 120_000,
    scrub: ScrubState = remember { ScrubState() },
) {
    val p = AppTheme.palette
    val measurer = rememberTextMeasurer()
    val axisStyle = AppTheme.numbers.axis.copy(color = p.textSecondary)
    val tipStyle = AppTheme.numbers.axis.copy(color = p.background, fontSize = AppTheme.numbers.unit.fontSize)
    val reveal = rememberReveal(series.any { it.points.isNotEmpty() })
    LaunchedEffect(scrub.at, scrub.dragging) {
        if (scrub.at != null && !scrub.dragging) {
            delay(SCRUB_HOLD_MS)
            scrub.at = null
        }
    }

    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(scrub) {
                fun read(x: Float) { scrub.at = (x / size.width).coerceIn(0f, 1f) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        scrub.dragging = true
                        read(change.position.x)
                    }
                    if (drag != null) {
                        try {
                            horizontalDrag(drag.id) {
                                it.consume()
                                read(it.position.x)
                            }
                        } finally {
                            scrub.dragging = false
                        }
                    } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
                        read(down.position.x)
                    }
                }
            }
            .drawWithCache {
                val minX = xRange?.first ?: series.minOfOrNull { s -> s.points.minOfOrNull { it.x } ?: Long.MAX_VALUE } ?: 0L
                val maxX = xRange?.last ?: series.maxOfOrNull { s -> s.points.maxOfOrNull { it.x } ?: Long.MIN_VALUE } ?: 0L
                val values = series.flatMap { s -> s.points.mapNotNull(ChartPoint::y) }
                val axis = when {
                    grid -> niceAxis(values, yInclude)
                    values.isEmpty() -> Axis(0.0, 1.0, 1.0)
                    else -> {
                        val lo = minOf(values.min(), yInclude ?: values.min())
                        val hi = maxOf(values.max(), yInclude ?: values.max(), yMax ?: values.max())
                        if (hi - lo < 1e-6) Axis(lo - 1, hi + 1, 1.0) else Axis(lo, hi, hi - lo)
                    }
                }
                val unitSeries = series.firstOrNull()
                val ticks = if (grid) axis.ticks.map { v -> v to unitSeries?.let { measurer.measure(it.axisFormatter(v), axisStyle) } } else emptyList()
                val labelHeight = if (grid) measurer.measure("0", axisStyle).size.height.toFloat() else 0f
                val left = ticks.maxOfOrNull { it.second?.size?.width ?: 0 }?.let { it + 8.dp.toPx() } ?: 0f
                // Room for half of the line at the edges, or for half of a tick label.
                val edge = if (grid) labelHeight / 2 + 1.dp.toPx() else 3.dp.toPx()
                // Dots on the first and last x must not be cut in half.
                val side = if (series.any { it.style == SeriesStyle.DOTS }) 6.dp.toPx() else 0f
                val ends = if (grid) listOf(minX, maxX).map { measurer.measure(xLabel(it), axisStyle) } else emptyList()
                val bottom = if (grid) labelHeight + 3.dp.toPx() else 0f
                val w = size.width - left - side * 2
                val h = size.height - edge * 2 - bottom
                if (w <= 0 || h <= 0 || maxX <= minX) return@drawWithCache onDrawBehind { }

                fun xOf(x: Long) = left + side + (x - minX).toFloat() / (maxX - minX) * w
                fun yOf(v: Double) = edge + h - ((v - axis.min) / (axis.max - axis.min) * h).toFloat()

                // Filled down to zero when it is in range, otherwise to the bottom of the strip.
                val baseline = if (axis.min <= 0 && axis.max >= 0) yOf(0.0).let { if (axis.min == 0.0) size.height - bottom - if (grid) edge else 0f else it } else size.height
                val lines = series.map { s ->
                    val stroke = Path()
                    val area = Path()
                    val dots = mutableListOf<Offset>()
                    for (seg in segments(s.points, maxGapMs)) {
                        val all = seg.map { Offset(xOf(it.x), yOf(it.y!!)) }
                        if (s.style == SeriesStyle.DOTS) { dots += all; continue }
                        val line = decimate(all, 1.dp.toPx())
                        if (line.size == 1) { dots += line[0]; continue }
                        line.forEachIndexed { i, o -> if (i == 0) stroke.moveTo(o.x, o.y) else stroke.lineTo(o.x, o.y) }
                        if (s.fill && s.style == SeriesStyle.LINE) {
                            area.moveTo(line.first().x, baseline)
                            line.forEach { area.lineTo(it.x, it.y) }
                            area.lineTo(line.last().x, baseline)
                            area.close()
                        }
                    }
                    DrawnLine(s, stroke, area, dots)
                }
                val mainStroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val dashed = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                val hair = 1.dp.toPx()

                onDrawBehind {
                    ticks.forEach { (v, label) ->
                        val y = yOf(v)
                        drawLine(p.chartGrid, Offset(left, y), Offset(size.width, y), hair)
                        label?.let { drawText(it, topLeft = Offset(0f, y - it.size.height / 2)) }
                    }
                    ends.forEachIndexed { i, label -> drawText(label, topLeft = Offset(if (i == 0) left else size.width - label.size.width, size.height - label.size.height)) }
                    clipRect(right = if (reveal.value >= 1f) size.width else left + side + w * reveal.value) {
                        lines.forEach { l ->
                            drawPath(l.area, Brush.verticalGradient(listOf(l.series.color.copy(alpha = 0.42f), l.series.color.copy(alpha = 0.04f))))
                            drawPath(l.stroke, l.series.color, style = if (l.series.style == SeriesStyle.TREND) dashed else mainStroke)
                            l.dots.forEach {
                                if (l.series.style == SeriesStyle.DOTS) {
                                    drawCircle(l.series.color, 5.dp.toPx(), it)
                                    drawCircle(p.background, 2.7.dp.toPx(), it)
                                } else {
                                    drawCircle(l.series.color, 2.dp.toPx(), it)
                                }
                            }
                        }
                    }

                    val sx = (scrub.at ?: return@onDrawBehind) * size.width
                    val at = minX + ((sx - left - side).coerceIn(0f, w) / w * (maxX - minX)).toLong()
                    val hits = lines.filter { it.series.style != SeriesStyle.TREND }.mapNotNull { l -> l.series.points.nearest(at)?.let { l to it } }
                    val x = hits.firstOrNull()?.second?.x ?: return@onDrawBehind
                    val px = xOf(x)
                    drawLine(p.textPrimary, Offset(px, 0f), Offset(px, size.height - bottom), hair)
                    hits.forEach { (l, pt) ->
                        val c = Offset(xOf(pt.x), yOf(pt.y!!))
                        drawCircle(p.background, 6.dp.toPx(), c)
                        drawCircle(l.series.color, 4.dp.toPx(), c)
                    }
                    val text = (hits.map { (l, pt) -> l.series.formatter(pt.y!!) } + xLabel(x)).filter { it.isNotEmpty() }.joinToString(" · ")
                    val tip = measurer.measure(text, tipStyle)
                    val padX = 8.dp.toPx()
                    val padY = 3.dp.toPx()
                    val bw = tip.size.width + padX * 2
                    // Beside the line, so it does not cover the point being read.
                    val away = 8.dp.toPx()
                    val bx = (if (px + away + bw <= size.width) px + away else px - away - bw).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
                    drawRoundRect(p.textPrimary, Offset(bx, 0f), Size(bw, tip.size.height + padY * 2), CornerRadius(8.dp.toPx()))
                    drawText(tip, topLeft = Offset(bx + padX, padY))
                }
            },
    )
}

private class DrawnLine(val series: ChartSeries, val stroke: Path, val area: Path, val dots: List<Offset>)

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
