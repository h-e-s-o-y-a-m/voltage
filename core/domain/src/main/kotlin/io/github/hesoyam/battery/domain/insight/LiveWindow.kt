package io.github.hesoyam.battery.domain.insight

import io.github.hesoyam.battery.model.BatterySample
import kotlin.math.sqrt

/** Statistics over a recent window of samples, shared by insights and diagnostics. */
class LiveWindow(samples: List<BatterySample>) {
    val samples: List<BatterySample> = samples.sortedBy { it.timestamp }
    val spanMs: Long = if (this.samples.size < 2) 0 else this.samples.last().timestamp - this.samples.first().timestamp

    private val powers = this.samples.mapNotNull { it.powerW }

    fun powerMean(): Double? = powers.takeIf { it.isNotEmpty() }?.average()

    /** Coefficient of variation of power: stddev / mean. */
    fun powerVariation(): Double? {
        if (powers.size < 10) return null
        val mean = powers.average()
        if (mean <= 0.5) return null
        val sd = sqrt(powers.sumOf { (it - mean) * (it - mean) } / powers.size)
        return sd / mean
    }

    /** Mean of the first and last third — robust "then vs now". */
    fun firstVsLast(selector: (BatterySample) -> Double?): Pair<Double, Double>? {
        val values = samples.mapNotNull { s -> selector(s)?.let { s.timestamp to it } }
        if (values.size < 6) return null
        val third = values.size / 3
        return values.take(third).map { it.second }.average() to values.takeLast(third).map { it.second }.average()
    }

    /** Count of battery-voltage jumps larger than [thresholdMv] between consecutive samples. */
    fun voltageJumps(thresholdMv: Int = 150): Int {
        var n = 0
        for (i in 1 until samples.size) {
            val a = samples[i - 1].voltageMv ?: continue
            val b = samples[i].voltageMv ?: continue
            if (kotlin.math.abs(b - a) > thresholdMv) n++
        }
        return n
    }

    fun latest(): BatterySample? = samples.lastOrNull()
}
