package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Sky
import io.github.hesoyam.battery.designsystem.theme.boundedSp
import kotlin.random.Random
import kotlin.math.abs
import kotlin.math.sqrt

/** A point of a crest: [x] is the share of the width, [y] the value in the units of the scene. */
@Immutable
data class RidgePoint(val x: Float, val y: Double)

/** Sun or moon at the current position. Without [y] it hangs above the ridge and only marks [x]. */
@Immutable
data class Orb(val x: Float, val y: Double?, val label: String)

/** Dashed line across the whole scene. */
@Immutable
data class Reference(val y: Double, val label: String)

/** Slopes that keep a curve between its points: a crest must not rise above the highest reading. */
internal fun monotoneSlopes(p: List<Offset>): FloatArray {
    val m = FloatArray(p.size)
    for (i in 1 until p.lastIndex) {
        val a = (p[i].y - p[i - 1].y) / (p[i].x - p[i - 1].x)
        val b = (p[i + 1].y - p[i].y) / (p[i + 1].x - p[i].x)
        m[i] = if (a * b <= 0f) 0f else 2 * a * b / (a + b)
    }
    return m
}

/** Smooth line through [p]; x must grow. Continues the current contour when [move] is off. */
internal fun Path.crest(p: List<Offset>, move: Boolean = true) {
    if (p.isEmpty()) return
    if (move) moveTo(p[0].x, p[0].y) else lineTo(p[0].x, p[0].y)
    val m = monotoneSlopes(p)
    for (i in 0 until p.lastIndex) {
        val d = (p[i + 1].x - p[i].x) / 3
        cubicTo(p[i].x + d, p[i].y + m[i] * d, p[i + 1].x - d, p[i + 1].y - m[i + 1] * d, p[i + 1].x, p[i + 1].y)
    }
}

/** Points in ascending x without repeats, which would make a slope infinite. */
internal fun List<RidgePoint>.ordered(): List<RidgePoint> = sortedBy { it.x }.distinctBy { it.x }

/** [x] is a share of the width, [y] of [STARS_DEPTH], [radius] is in dp. */
internal class Star(val x: Float, val y: Float, val radius: Float, val alpha: Float, val color: Color)

private const val STARS_DEPTH = 260

/**
 * The same sky on every screen: the seed is fixed, so stars do not jump when a header changes height.
 * As in a real sky, places are random, faint stars are many and bright ones few.
 */
internal val starField: List<Star> = Random(41).run {
    List(70) {
        val bright = nextFloat().let { it * it * it }
        Star(
            x = nextFloat(), y = nextFloat(),
            radius = 0.5f + 0.9f * bright, alpha = 0.4f + 0.6f * bright,
            color = when (nextInt(6)) { 0 -> Color(0xFFFFE6C4); 1, 2 -> Color(0xFFCFDCFF); else -> Color.White },
        )
    }
}

/** Sky of a landscape. With [scene] it ends at the horizon, without it fades straight into the page. */
fun Modifier.sky(sky: Sky, background: Color, scene: Boolean, stars: Boolean): Modifier = drawWithCache {
    val brush = if (scene) {
        Brush.verticalGradient(0f to sky.top, 0.42f to sky.middle, 0.7f to sky.low, 0.9f to sky.horizon)
    } else {
        Brush.verticalGradient(0f to sky.top, 0.55f to lerp(sky.top, sky.middle, 0.7f), 1f to background)
    }
    val field = if (stars) starField else emptyList()
    onDrawBehind {
        drawRect(brush)
        val reach = minOf(size.height * 0.62f, STARS_DEPTH.dp.toPx())
        field.forEach { star ->
            val y = star.y * STARS_DEPTH.dp.toPx()
            // The glow above the horizon drowns the lower stars.
            if (y < reach) drawCircle(star.color, star.radius.dp.toPx(), Offset(star.x * size.width, y), alpha = star.alpha * sqrt(1f - y / reach))
        }
    }
}

/**
 * Landscape made of data, drawn over [sky]. [far] is the distant ridge (what is usual), [near] the
 * close one (what is measured now). The scene fades into the page at its foot.
 *
 * [bottom]..[top] is the range of values; with an [orb] the close ridge ends under it.
 */
@Composable
fun RidgeScene(
    sky: Sky,
    far: List<RidgePoint>,
    near: List<RidgePoint>,
    top: Double,
    description: String,
    modifier: Modifier = Modifier,
    bottom: Double = 0.0,
    height: Dp = 250.dp,
    orb: Orb? = null,
    reference: Reference? = null,
    /** Labels under the scene, spread from the left edge to the right one. */
    ticks: List<String> = emptyList(),
    /** Marks every point of the close ridge: separate estimates rather than a continuous reading. */
    dots: Boolean = false,
) {
    val p = AppTheme.palette
    val measurer = rememberTextMeasurer()
    val tickStyle = AppTheme.numbers.axis.copy(color = p.textSecondary, fontSize = boundedSp(12f, 1.4f))
    val labelStyle = AppTheme.numbers.medium.copy(color = p.onSky, fontSize = boundedSp(20f, 1.3f))
    val referenceStyle = AppTheme.numbers.axis.copy(color = p.onSky, fontSize = boundedSp(13f, 1.4f))
    val reveal = rememberReveal(far.isNotEmpty() || near.isNotEmpty())
    Spacer(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = description }.drawWithCache {
            val w = size.width
            val tickTexts = ticks.map { measurer.measure(it, tickStyle) }
            val base = size.height - (tickTexts.maxOfOrNull { it.size.height } ?: 0) - 8.dp.toPx()
            val summit = 44.dp.toPx()
            fun place(q: RidgePoint) = Offset(q.x * w, base - ((q.y - bottom) / (top - bottom).coerceAtLeast(1e-6)).toFloat().coerceIn(0f, 1f) * (base - summit))
            val foot = 0.07f * w

            fun ridge(points: List<RidgePoint>, cliff: Boolean): Pair<Path, Path> {
                val crest = points.ordered().map(::place)
                val line = Path()
                val area = Path()
                if (crest.isEmpty()) return line to area
                val first = crest.first()
                val last = crest.last()
                // A ridge that starts near the edge continues behind it; otherwise it rises from the ground.
                // A charge that has just begun is a couple of points wide: a gentler slope keeps it a hill, not a needle.
                val slope = maxOf(foot, 0.2f * w - (last.x - first.x))
                val start = Offset(first.x - slope, if (first.x < foot) (first.y + base) / 2 else base)
                val end = if (last.x > w * 0.94f) Offset(maxOf(w, last.x) + 1f, last.y) else Offset(last.x + foot, base)
                val all = if (cliff) listOf(start) + crest else listOf(start) + crest + end
                line.crest(crest)
                area.moveTo(all.first().x, size.height)
                area.crest(all, move = false)
                area.lineTo(all.last().x, size.height)
                area.close()
                return line to area
            }

            val (_, farArea) = ridge(far, cliff = false)
            val (nearLine, nearArea) = ridge(near, cliff = orb?.y != null)
            val marks = if (dots) near.ordered().map(::place) else emptyList()
            val orbAt = orb?.let { o ->
                if (o.y != null) place(RidgePoint(o.x, o.y)) else {
                    val crest = far.ordered().map(::place).minByOrNull { kotlin.math.abs(it.x - o.x * w) }?.y ?: (base * 0.6f)
                    Offset(o.x * w, (crest - 46.dp.toPx()).coerceAtLeast(26.dp.toPx()))
                }
            }
            val orbText = orb?.let { measurer.measure(it.label, labelStyle) }
            val refY = reference?.let { place(RidgePoint(0f, it.y)).y }
            val refText = reference?.let { measurer.measure(it.label, referenceStyle) }
            val farBrush = Brush.verticalGradient(listOf(sky.far, sky.farLow), startY = summit, endY = base)
            val nearBrush = Brush.verticalGradient(0f to sky.near, 0.35f to sky.near, 1f to p.background, startY = summit, endY = base)
            val mist = Brush.verticalGradient(0f to p.background.copy(alpha = 0f), 0.7f to p.background.copy(alpha = 0.75f), 1f to p.background, startY = base * 0.74f, endY = base)
            val radius = 30.dp.toPx()
            val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))

            onDrawBehind {
                if (orbAt != null && orb.y != null) {
                    drawCircle(Brush.radialGradient(listOf(sky.orb.copy(alpha = 0.45f), Color.Transparent), orbAt, radius * 2.6f), radius * 2.6f, orbAt)
                    drawCircle(sky.orb, radius, orbAt)
                }
                translate(top = (1f - reveal.value) * 24.dp.toPx()) {
                    drawPath(farArea, farBrush, alpha = 0.86f * reveal.value)
                    clipRect(right = if (reveal.value >= 1f) w else w * reveal.value, bottom = size.height * 2) {
                        drawPath(nearArea, nearBrush)
                        drawPath(nearLine, sky.line, style = stroke)
                        marks.forEach { drawCircle(sky.line, 4.dp.toPx(), it) }
                    }
                }
                if (refY != null && refText != null) {
                    drawLine(p.onSky, Offset(0f, refY), Offset(w, refY), 1.5.dp.toPx(), pathEffect = dash, alpha = 0.8f)
                    drawText(refText, topLeft = Offset(w - refText.size.width - 16.dp.toPx(), refY - refText.size.height - 4.dp.toPx()))
                }
                drawRect(mist)
                if (orbAt != null && orbText != null) {
                    if (orb.y == null) {
                        drawLine(p.onSky, orbAt, Offset(orbAt.x, base), 1.5.dp.toPx(), pathEffect = dash, alpha = 0.7f)
                        drawCircle(sky.orb, 17.dp.toPx(), orbAt)
                        if (!p.isDark) drawCircle(sky.line, 17.dp.toPx(), orbAt, style = Stroke(1.5.dp.toPx()))
                    } else {
                        drawCircle(p.background, 7.dp.toPx(), orbAt)
                        drawCircle(if (p.isDark) Color.White else sky.line, 5.dp.toPx(), orbAt)
                    }
                    val gap = if (orb.y == null) 24.dp.toPx() else 18.dp.toPx()
                    val right = orbAt.x + gap + orbText.size.width <= w - 8.dp.toPx()
                    val y = if (orb.y == null) orbAt.y - orbText.size.height / 2f else orbAt.y - radius - orbText.size.height * 0.75f
                    drawText(orbText, topLeft = Offset(if (right) orbAt.x + gap else (orbAt.x - gap - orbText.size.width).coerceAtLeast(8.dp.toPx()), y.coerceAtLeast(0f)))
                }
                val inset = 16.dp.toPx()
                tickTexts.forEachIndexed { i, t ->
                    val share = if (tickTexts.size == 1) 0f else i / (tickTexts.size - 1f)
                    drawText(t, topLeft = Offset((share * w - t.size.width / 2f).coerceIn(inset, w - inset - t.size.width), size.height - t.size.height))
                }
            }
        },
    )
}

/**
 * One charge in a list: its power along a common 0–100 % scale, so rows can be compared by place
 * and height. Without a recorded curve only the span of levels is drawn, as a low bank.
 */
@Composable
fun RidgeRow(points: List<RidgePoint>, from: Float, to: Float, top: Double, color: Color, modifier: Modifier = Modifier, height: Dp = 60.dp) {
    Spacer(
        modifier.fillMaxWidth().height(height).drawWithCache {
            val w = size.width
            val base = size.height
            val area = Path()
            val foot = 0.045f * w
            val crest = if (points.size >= 2) {
                points.ordered().map { Offset(it.x * w, base - (it.y / top.coerceAtLeast(1e-6)).toFloat().coerceIn(0f, 1f) * (base - 2.dp.toPx())) }
            } else {
                val y = base - 7.dp.toPx()
                listOf(Offset(from * w, y), Offset(maxOf(to, from + 0.01f) * w, y))
            }
            area.moveTo(crest.first().x - foot, base)
            area.crest(listOf(Offset(crest.first().x - foot, base)) + crest + Offset(crest.last().x + foot, base), move = false)
            area.close()
            onDrawBehind {
                clipRect {
                    drawPath(area, color)
                    drawLine(color, Offset(0f, base), Offset(w, base), 1.5.dp.toPx(), alpha = 0.55f)
                }
            }
        },
    )
}
