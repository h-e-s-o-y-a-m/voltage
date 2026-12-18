package io.github.hesoyam.battery.domain.session

import io.github.hesoyam.battery.domain.power.PowerMath
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.SessionStats

/** Computes [SessionStats] from the samples of one session. Pure and deterministic. */
object SessionStatsCalculator {

    /** Samples further apart than this are treated as a recording gap. */
    const val MAX_GAP_MS = 120_000L

    fun calculate(
        samples: List<BatterySample>,
        startTime: Long,
        endTime: Long,
        startLevel: Int,
        endLevel: Int,
        tempThresholdC: Double = 40.0,
    ): SessionStats {
        val sorted = samples.sortedBy { it.timestamp }
        val durationMs = (endTime - startTime).coerceAtLeast(0)

        // Only positive (charging) power counts towards charging statistics.
        val powers = sorted.mapNotNull { s -> s.powerW?.takeIf { it > 0 }?.let { PowerMath.Point(s.timestamp, it) } }
        val temps = sorted.mapNotNull { s -> s.temperatureC?.let { PowerMath.Point(s.timestamp, it) } }
        val currents = sorted.mapNotNull { s -> s.currentMa?.takeIf { it > 0 }?.let { PowerMath.Point(s.timestamp, it.toDouble()) } }

        val energyWh = if (powers.size >= 2) PowerMath.integrateHours(powers, MAX_GAP_MS) else null
        val chargeMah = chargeFromCounter(sorted) ?: if (currents.size >= 2) PowerMath.integrateHours(currents, MAX_GAP_MS) else null

        val hours = durationMs / 3_600_000.0
        val rate = if (hours > 0.0 && durationMs >= 60_000) (endLevel - startLevel) / hours else null

        return SessionStats(
            durationMs = durationMs,
            startLevel = startLevel,
            endLevel = endLevel,
            avgPowerW = timeWeightedAverage(powers),
            maxPowerW = powers.maxOfOrNull { it.value },
            minPowerW = powers.minOfOrNull { it.value },
            avgTempC = timeWeightedAverage(temps),
            maxTempC = temps.maxOfOrNull { it.value },
            energyWh = energyWh,
            chargeMah = chargeMah,
            avgRatePercentPerHour = rate,
            timeAboveTempThresholdMs = durationWhere(sorted) { (it.temperatureC ?: Double.NEGATIVE_INFINITY) >= tempThresholdC },
            timeAtFullMs = durationWhere(sorted) { it.levelPercent >= 100 || it.status == ChargeStatus.FULL },
            sampleCount = sorted.size,
            longestGapMs = longestGap(sorted, startTime, endTime),
        )
    }

    /** Charge delivered according to the fuel gauge counter, if it moved plausibly. */
    private fun chargeFromCounter(sorted: List<BatterySample>): Double? {
        val first = sorted.firstOrNull { it.chargeCounterMah != null } ?: return null
        val last = sorted.lastOrNull { it.chargeCounterMah != null } ?: return null
        if (first === last) return null
        val delta = (last.chargeCounterMah!! - first.chargeCounterMah!!).toDouble()
        return delta.takeIf { it > 0 }
    }

    /** Time-weighted mean; falls back to arithmetic mean for a single point. */
    fun timeWeightedAverage(points: List<PowerMath.Point>): Double? {
        if (points.isEmpty()) return null
        if (points.size == 1) return points.first().value
        var weighted = 0.0
        var total = 0L
        for (i in 1 until points.size) {
            val dt = points[i].timestamp - points[i - 1].timestamp
            if (dt <= 0 || dt > MAX_GAP_MS) continue
            weighted += (points[i].value + points[i - 1].value) / 2.0 * dt
            total += dt
        }
        return if (total == 0L) points.map { it.value }.average() else weighted / total
    }

    private fun durationWhere(sorted: List<BatterySample>, predicate: (BatterySample) -> Boolean): Long {
        var total = 0L
        for (i in 1 until sorted.size) {
            val dt = sorted[i].timestamp - sorted[i - 1].timestamp
            if (dt <= 0 || dt > MAX_GAP_MS) continue
            if (predicate(sorted[i - 1])) total += dt
        }
        return total
    }

    private fun longestGap(sorted: List<BatterySample>, start: Long, end: Long): Long {
        if (sorted.isEmpty()) return (end - start).coerceAtLeast(0)
        var gap = (sorted.first().timestamp - start).coerceAtLeast(0)
        for (i in 1 until sorted.size) gap = maxOf(gap, sorted[i].timestamp - sorted[i - 1].timestamp)
        return maxOf(gap, (end - sorted.last().timestamp).coerceAtLeast(0))
    }
}
