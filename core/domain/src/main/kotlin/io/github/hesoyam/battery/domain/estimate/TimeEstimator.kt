package io.github.hesoyam.battery.domain.estimate

import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.DataSource

/** A time forecast together with how it was obtained. */
data class TimeForecast(val millis: Long, val source: DataSource, val confidence: Confidence, val method: Method) {
    enum class Method {
        /** `BatteryManager.computeChargeTimeRemaining()`. */
        SYSTEM,

        /** Integrates this device's learned power-by-level curve over the remaining range. */
        LEARNED_CURVE,

        /** Remaining capacity ÷ current. */
        CURRENT_AND_CAPACITY,

        /** Extrapolates the observed %/h. */
        LEVEL_TREND,
    }
}

/**
 * Time-to-full and time-to-empty forecasts. Sources are tried from most to least specific; each
 * forecast carries its method so the UI can label it ("system estimate", "based on your history"…).
 */
object TimeEstimator {

    /** Above this level phones switch to constant-voltage charging and current tapers. */
    private const val CV_PHASE_LEVEL = 80
    private const val MAX_FORECAST_MS = 48L * 3_600_000L

    /**
     * @param ratePerLevelBand learned average %/h per 5 % band (index = level / 5), from history.
     */
    fun timeToFull(
        level: Int,
        systemRemainingMs: Long?,
        currentMa: Int?,
        capacityMah: Double?,
        observedRatePctPerHour: Double?,
        ratePerLevelBand: Map<Int, Double> = emptyMap(),
    ): TimeForecast? {
        if (level >= 100) return null
        systemRemainingMs?.takeIf { it in 1..MAX_FORECAST_MS }?.let {
            return TimeForecast(it, DataSource.BATTERY_MANAGER, Confidence.CONFIRMED, TimeForecast.Method.SYSTEM)
        }
        learnedCurve(level, ratePerLevelBand, observedRatePctPerHour)?.let { return it }
        if (currentMa != null && currentMa > 0 && capacityMah != null && capacityMah > 0) {
            val remainingMah = capacityMah * (100 - level) / 100.0
            // Constant current up to ~80 %, then current roughly halves on average during CV phase.
            val ccMah = capacityMah * (CV_PHASE_LEVEL - level).coerceAtLeast(0) / 100.0
            val cvMah = remainingMah - ccMah
            val hours = ccMah / currentMa + cvMah / (currentMa * if (level >= CV_PHASE_LEVEL) 1.0 else 0.5)
            val ms = (hours * 3_600_000).toLong()
            if (ms in 1..MAX_FORECAST_MS) {
                return TimeForecast(ms, DataSource.CALCULATED, Confidence.ESTIMATED, TimeForecast.Method.CURRENT_AND_CAPACITY)
            }
        }
        if (observedRatePctPerHour != null && observedRatePctPerHour > 0.5) {
            val ms = ((100 - level) / observedRatePctPerHour * 3_600_000).toLong()
            if (ms in 1..MAX_FORECAST_MS) {
                return TimeForecast(ms, DataSource.CALCULATED, Confidence.ESTIMATED, TimeForecast.Method.LEVEL_TREND)
            }
        }
        return null
    }

    /**
     * Sums the time to cross each remaining 5 % band using this device's history. The first band
     * is scaled by the ratio of the currently observed rate to the historical rate, so today's
     * conditions (charger, temperature) are respected.
     */
    private fun learnedCurve(level: Int, bands: Map<Int, Double>, observed: Double?): TimeForecast? {
        val needed = (level / 5..19).toList()
        if (needed.any { (bands[it] ?: 0.0) <= 0.0 }) return null
        val currentBand = level / 5
        val factor = if (observed != null && observed > 0) (observed / bands.getValue(currentBand)).coerceIn(0.3, 3.0) else 1.0
        var hours = 0.0
        for (band in needed) {
            val from = maxOf(level, band * 5)
            val to = band * 5 + 5
            hours += (to - from) / (bands.getValue(band) * factor)
        }
        val ms = (hours * 3_600_000).toLong()
        if (ms !in 1..MAX_FORECAST_MS) return null
        return TimeForecast(ms, DataSource.HISTORY, Confidence.ESTIMATED, TimeForecast.Method.LEARNED_CURVE)
    }

    fun timeToEmpty(
        level: Int,
        averageDischargeMa: Int?,
        capacityMah: Double?,
        observedRatePctPerHour: Double?,
    ): TimeForecast? {
        if (level <= 0) return null
        if (averageDischargeMa != null && averageDischargeMa < -5 && capacityMah != null && capacityMah > 0) {
            val hours = capacityMah * level / 100.0 / -averageDischargeMa
            val ms = (hours * 3_600_000).toLong()
            if (ms in 1..MAX_FORECAST_MS * 7) {
                return TimeForecast(ms, DataSource.CALCULATED, Confidence.ESTIMATED, TimeForecast.Method.CURRENT_AND_CAPACITY)
            }
        }
        if (observedRatePctPerHour != null && observedRatePctPerHour < -0.2) {
            val ms = (level / -observedRatePctPerHour * 3_600_000).toLong()
            if (ms in 1..MAX_FORECAST_MS * 7) {
                return TimeForecast(ms, DataSource.CALCULATED, Confidence.ESTIMATED, TimeForecast.Method.LEVEL_TREND)
            }
        }
        return null
    }
}
