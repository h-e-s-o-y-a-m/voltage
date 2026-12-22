package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Axis whose limits are multiples of a round [step]. */
internal data class Axis(val min: Double, val max: Double, val step: Double) {
    val ticks: List<Double> get() = (0..((max - min) / step).roundToInt()).map { min + it * step }
}

/** Rounded axis covering [ys], and [include] if given (usually zero). */
internal fun niceAxis(ys: List<Double>, include: Double?): Axis {
    if (ys.isEmpty()) return Axis(0.0, 1.0, 0.5)
    var lo = ys.min()
    var hi = ys.max()
    if (include != null) {
        lo = minOf(lo, include)
        hi = maxOf(hi, include)
    }
    if (hi - lo < 1e-6) {
        hi += 1.0
        if (include == null) lo -= 1.0
    }
    val step = niceStep((hi - lo) / 3)
    val min = floor(lo / step + 1e-9) * step
    val max = ceil(hi / step - 1e-9) * step
    return Axis(min + 0.0, max + 0.0, step) // + 0.0 turns -0.0 into 0.0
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

/** Splits points at missing values and at gaps longer than [maxGap]. */
internal fun segments(points: List<ChartPoint>, maxGap: Long): List<List<ChartPoint>> {
    val out = mutableListOf<List<ChartPoint>>()
    var current = mutableListOf<ChartPoint>()
    for (pt in points) {
        val gap = current.isNotEmpty() && pt.x - current.last().x > maxGap
        if ((pt.y == null || gap) && current.isNotEmpty()) {
            out += current
            current = mutableListOf()
        }
        if (pt.y != null) current += pt
    }
    if (current.isNotEmpty()) out += current
    return out
}

/**
 * Keeps at most four points (first, lowest, highest, last) per column of [columnPx], so a session
 * with tens of thousands of samples costs no more to draw than the chart is wide. Peaks survive.
 */
internal fun decimate(line: List<Offset>, columnPx: Float): List<Offset> {
    if (line.size < 3 || columnPx <= 0f) return line
    val out = ArrayList<Offset>()
    var i = 0
    while (i < line.size) {
        val column = floor(line[i].x / columnPx)
        var lo = i
        var hi = i
        var last = i
        while (last + 1 < line.size && floor(line[last + 1].x / columnPx) == column) {
            last++
            if (line[last].y < line[lo].y) lo = last
            if (line[last].y > line[hi].y) hi = last
        }
        sortedSetOf(i, lo, hi, last).forEach { out += line[it] }
        i = last + 1
    }
    return out
}
