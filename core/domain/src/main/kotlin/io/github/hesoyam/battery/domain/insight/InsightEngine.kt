package io.github.hesoyam.battery.domain.insight

import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.RecordingQuality
import kotlin.math.roundToInt

/**
 * A finding explained to the user. Text is produced by the UI from [type] and [values] so it can
 * be localized; the engine only decides what is true and how sure it is.
 */
data class Insight(val type: InsightType, val confidence: Confidence, val values: Map<String, Double> = emptyMap())

enum class InsightType {
    /** Power fell while the battery heated up. values: dropPercent, tempRiseC, tempC */
    THERMAL_SLOWDOWN,

    /** Above 80 % the phone limits power (normal CV phase). values: level */
    HIGH_LEVEL_TAPER,

    /** Today slower than usual at this level. values: percent */
    SLOWER_THAN_USUAL,

    /** Faster than usual. values: percent */
    FASTER_THAN_USUAL,

    /** Peak power with the selected charger. values: watts */
    CHARGER_PEAK,

    /** Temperature rose noticeably recently. values: riseC, minutes */
    TEMPERATURE_RISING,

    /** Battery discharges although plugged in. values: currentMa */
    DISCHARGING_WHILE_PLUGGED,

    /** 80→100 % takes disproportionally long. values: shareTopPercent (share of time spent above 80 %) */
    SLOW_TOP_OFF,

    /** A lot of time at 100 % while plugged in (typical overnight). values: hoursPerSession */
    LONG_FULL_HOLD,

    /** Much time charging above the temperature threshold. values: hours, thresholdC */
    HOT_CHARGING_HISTORY,

    /** Not enough history for comparisons yet. values: have, need */
    NEED_MORE_HISTORY,
}

object InsightEngine {

    const val MIN_SESSIONS_FOR_HISTORY = 3

    /** Live insights for an ongoing charging session. */
    fun live(
        window: LiveWindow,
        level: Int?,
        plugged: Boolean,
        typicalCurve: List<PowerCurveAnalyzer.Bin>,
        sessionPeakW: Double?,
        chargerName: Boolean,
    ): List<Insight> {
        val out = mutableListOf<Insight>()
        val latest = window.latest() ?: return out
        if (!plugged) return out

        val current = latest.currentMa
        if (current != null && current < -50 && level != null && level < 100) {
            out += Insight(InsightType.DISCHARGING_WHILE_PLUGGED, Confidence.CONFIRMED, mapOf("currentMa" to current.toDouble()))
        }

        val temp = window.firstVsLast { it.temperatureC }
        val power = window.firstVsLast { it.powerW }
        if (temp != null && power != null && window.spanMs >= 5 * 60_000 && level != null && level < 80) {
            val rise = temp.second - temp.first
            val drop = if (power.first > 0) (power.first - power.second) / power.first * 100 else 0.0
            if (rise >= 2.0 && drop >= 25.0 && temp.second >= 37.0) {
                out += Insight(InsightType.THERMAL_SLOWDOWN, Confidence.POSSIBLE, mapOf("dropPercent" to drop, "tempRiseC" to rise, "tempC" to temp.second))
            }
        }
        if (temp != null && window.spanMs >= 5 * 60_000) {
            val rise = temp.second - temp.first
            if (rise >= 3.0) {
                out += Insight(InsightType.TEMPERATURE_RISING, Confidence.CONFIRMED, mapOf("riseC" to rise, "minutes" to (window.spanMs / 60_000.0).roundToInt().toDouble()))
            }
        }
        if (level != null && level >= 80 && level < 100 && sessionPeakW != null) {
            val now = window.powerMean()
            if (now != null && now < sessionPeakW * 0.7) {
                out += Insight(InsightType.HIGH_LEVEL_TAPER, Confidence.ESTIMATED, mapOf("level" to level.toDouble()))
            }
        }
        if (level != null && level < 80 && typicalCurve.isNotEmpty() && window.spanMs >= 3 * 60_000) {
            val typical = PowerCurveAnalyzer.typicalAt(level, typicalCurve)
            val now = window.powerMean()
            if (typical != null && now != null && typical > 0) {
                val diff = (now - typical) / typical * 100
                if (diff <= -15) out += Insight(InsightType.SLOWER_THAN_USUAL, Confidence.ESTIMATED, mapOf("percent" to -diff))
                if (diff >= 15) out += Insight(InsightType.FASTER_THAN_USUAL, Confidence.ESTIMATED, mapOf("percent" to diff))
            }
        }
        if (chargerName && sessionPeakW != null && sessionPeakW > 0) {
            out += Insight(InsightType.CHARGER_PEAK, Confidence.ESTIMATED, mapOf("watts" to sessionPeakW))
        }
        return out
    }

    /** Insights from the stored history. */
    fun history(sessions: List<ChargingSession>, tempThresholdC: Double): List<Insight> {
        val done = sessions.filter { !it.isOngoing && it.quality == RecordingQuality.DETAILED }
        if (done.size < MIN_SESSIONS_FOR_HISTORY) {
            return listOf(Insight(InsightType.NEED_MORE_HISTORY, Confidence.UNKNOWN, mapOf("have" to done.size.toDouble(), "need" to MIN_SESSIONS_FOR_HISTORY.toDouble())))
        }
        val out = mutableListOf<Insight>()

        val fullHold = done.map { it.stats.timeAtFullMs }
        val avgHoldH = fullHold.average() / 3_600_000.0
        if (avgHoldH >= 1.5) out += Insight(InsightType.LONG_FULL_HOLD, Confidence.CONFIRMED, mapOf("hoursPerSession" to avgHoldH))

        val hotH = done.sumOf { it.stats.timeAboveTempThresholdMs } / 3_600_000.0
        if (hotH >= 1.0) out += Insight(InsightType.HOT_CHARGING_HISTORY, Confidence.CONFIRMED, mapOf("hours" to hotH, "thresholdC" to tempThresholdC))

        // Sessions that span both ranges tell how long 80→100 takes compared to the rest.
        val spanning = done.filter { it.stats.startLevel <= 50 && it.stats.endLevel >= 100 && it.stats.avgRatePercentPerHour != null }
        if (spanning.size >= 2) {
            val share = spanning.map { estimateTopShare(it) }.average()
            if (share >= 0.40) out += Insight(InsightType.SLOW_TOP_OFF, Confidence.ESTIMATED, mapOf("shareTopPercent" to share * 100))
        }
        return out
    }

    /**
     * Share of charging time spent from 80 % to 100 %, approximated from session rate and duration
     * minus full-hold time. Uses stats only; good enough for a qualitative finding.
     */
    private fun estimateTopShare(s: ChargingSession): Double {
        val chargeTime = (s.stats.durationMs - s.stats.timeAtFullMs).coerceAtLeast(1)
        val rate = s.stats.avgRatePercentPerHour ?: return 0.0
        val linearTop = 20.0 / rate * 3_600_000.0
        val linearBottom = (80 - s.stats.startLevel) / rate * 3_600_000.0
        // Excess time beyond a linear model is attributed to the top-off phase.
        val excess = (chargeTime - linearTop - linearBottom).coerceAtLeast(0.0)
        return ((linearTop + excess) / chargeTime).coerceIn(0.0, 1.0)
    }
}
