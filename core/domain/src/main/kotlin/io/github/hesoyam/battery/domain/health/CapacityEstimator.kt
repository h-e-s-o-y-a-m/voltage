package io.github.hesoyam.battery.domain.health

import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.CapacityMethod
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.RecordingQuality
import kotlin.math.abs

/**
 * Estimates full-charge capacity from charging sessions: capacity ≈ charge delivered ÷ level delta.
 *
 * Android has no universal API for the real remaining capacity, so this is an estimate and is
 * always labelled as such. A session only qualifies when the measurement is meaningful:
 * - detailed recording (continuous samples),
 * - level rose by at least [minLevelDelta] percentage points (a 1 % step size makes small deltas
 *   very noisy: ±1 % on a 10 % delta is ±10 % error),
 * - no recording gap longer than [maxGapMs],
 * - average temperature in a normal range (cold/hot cells skew the fuel gauge).
 */
class CapacityEstimator(
    private val minLevelDelta: Int = 20,
    private val maxGapMs: Long = 5 * 60_000L,
) {
    fun estimate(session: ChargingSession, usedChargeCounter: Boolean): CapacityEstimate? {
        val s = session.stats
        if (session.quality != RecordingQuality.DETAILED) return null
        if (s.levelDelta < minLevelDelta) return null
        if (s.longestGapMs > maxGapMs) return null
        val charge = s.chargeMah ?: return null
        if (charge <= 0) return null
        val temp = s.avgTempC
        if (temp != null && (temp < 10.0 || temp > 45.0)) return null
        val capacity = charge * 100.0 / s.levelDelta
        if (capacity < 500 || capacity > 30_000) return null
        return CapacityEstimate(
            timestamp = session.endTime ?: session.startTime,
            sessionId = session.id,
            capacityMah = capacity,
            method = if (usedChargeCounter) CapacityMethod.CHARGE_COUNTER_DELTA else CapacityMethod.CURRENT_INTEGRATION,
            levelDelta = s.levelDelta,
            avgTempC = temp,
            weight = weight(s.levelDelta, usedChargeCounter, temp),
        )
    }

    /** Larger deltas, counter-based measurement and ~25 °C get more weight. */
    fun weight(levelDelta: Int, counter: Boolean, temp: Double?): Double {
        val deltaW = (levelDelta / 80.0).coerceIn(0.0, 1.0)
        val methodW = if (counter) 1.0 else 0.7
        val tempW = if (temp == null) 0.8 else (1.0 - abs(temp - 25.0) / 40.0).coerceIn(0.4, 1.0)
        return deltaW * methodW * tempW
    }
}

/** Aggregated health picture. */
data class HealthAssessment(
    val estimatedCapacityMah: Double?,
    val designCapacityMah: Int?,
    val healthPercent: Double?,
    val estimateCount: Int,
    /** Relative spread (interquartile range / median) of the estimates used; lower = more consistent. */
    val spread: Double?,
    val level: ReliabilityLevel,
    val degradationPercentPerYear: Double?,
)

enum class ReliabilityLevel {
    /** Not enough qualifying sessions. */
    INSUFFICIENT,

    /** A few estimates; indicative only. */
    LOW,

    /** Several consistent estimates. */
    MEDIUM,

    /** Many consistent estimates. */
    HIGH,
}

object HealthCalculator {
    const val MIN_ESTIMATES = 3
    const val WINDOW = 10

    fun assess(estimates: List<CapacityEstimate>, designCapacityMah: Int?): HealthAssessment {
        val recent = estimates.sortedByDescending { it.timestamp }.take(WINDOW)
        if (recent.size < MIN_ESTIMATES) {
            return HealthAssessment(null, designCapacityMah, null, recent.size, null, ReliabilityLevel.INSUFFICIENT, null)
        }
        val median = weightedMedian(recent.map { it.capacityMah to it.weight })
        val sorted = recent.map { it.capacityMah }.sorted()
        val iqr = sorted[(sorted.size * 3) / 4] - sorted[sorted.size / 4]
        val spread = iqr / median
        val level = when {
            recent.size >= 8 && spread < 0.08 -> ReliabilityLevel.HIGH
            recent.size >= 5 && spread < 0.15 -> ReliabilityLevel.MEDIUM
            else -> ReliabilityLevel.LOW
        }
        val health = designCapacityMah?.takeIf { it > 0 }?.let { median / it * 100.0 }
        return HealthAssessment(median, designCapacityMah, health, recent.size, spread, level, degradationPerYear(estimates, designCapacityMah))
    }

    fun weightedMedian(values: List<Pair<Double, Double>>): Double {
        val sorted = values.filter { it.second > 0 }.sortedBy { it.first }
        if (sorted.isEmpty()) return values.map { it.first }.sorted()[values.size / 2]
        val half = sorted.sumOf { it.second } / 2.0
        var acc = 0.0
        for ((v, w) in sorted) {
            acc += w
            if (acc >= half) return v
        }
        return sorted.last().first
    }

    /**
     * Linear trend of estimates over time, in percent of design (or of the first estimate) per
     * year. Requires at least 60 days and 6 estimates, otherwise noise dominates.
     */
    fun degradationPerYear(estimates: List<CapacityEstimate>, design: Int?): Double? {
        if (estimates.size < 6) return null
        val sorted = estimates.sortedBy { it.timestamp }
        val spanDays = (sorted.last().timestamp - sorted.first().timestamp) / 86_400_000.0
        if (spanDays < 60) return null
        val ref = design?.toDouble() ?: sorted.first().capacityMah
        val xs = sorted.map { (it.timestamp - sorted.first().timestamp) / (365.0 * 86_400_000.0) }
        val ys = sorted.map { it.capacityMah / ref * 100.0 }
        val xm = xs.average()
        val ym = ys.average()
        var num = 0.0
        var den = 0.0
        for (i in xs.indices) {
            num += (xs[i] - xm) * (ys[i] - ym)
            den += (xs[i] - xm) * (xs[i] - xm)
        }
        return if (den == 0.0) null else num / den
    }
}
