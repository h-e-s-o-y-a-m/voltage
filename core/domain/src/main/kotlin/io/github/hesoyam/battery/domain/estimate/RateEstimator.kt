package io.github.hesoyam.battery.domain.estimate

import kotlin.math.abs

/** Estimates the rate of change of the charge level (%/h) by least-squares regression. */
object RateEstimator {

    data class LevelPoint(val timestamp: Long, val level: Double)

    /**
     * @return %/h (positive while charging), or null if the window is too short or the level did
     * not move — a 1 % step resolution makes shorter windows meaningless.
     */
    fun percentPerHour(points: List<LevelPoint>, minSpanMs: Long = 3 * 60_000L): Double? {
        if (points.size < 2) return null
        val span = points.last().timestamp - points.first().timestamp
        if (span < minSpanMs) return null
        val levels = points.map { it.level }
        if (levels.max() - levels.min() < 1.0) return null
        val t0 = points.first().timestamp
        val xs = points.map { (it.timestamp - t0) / 3_600_000.0 }
        val xMean = xs.average()
        val yMean = levels.average()
        var num = 0.0
        var den = 0.0
        for (i in xs.indices) {
            num += (xs[i] - xMean) * (levels[i] - yMean)
            den += (xs[i] - xMean) * (xs[i] - xMean)
        }
        if (den == 0.0) return null
        return num / den
    }

    /** %/h implied by a current and a capacity: I / C × 100. */
    fun percentPerHourFromCurrent(currentMa: Int, capacityMah: Double): Double? =
        if (capacityMah <= 0 || abs(currentMa) < 1) null else currentMa / capacityMah * 100.0
}
