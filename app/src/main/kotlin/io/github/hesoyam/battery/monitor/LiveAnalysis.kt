package io.github.hesoyam.battery.monitor

import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.estimate.RateEstimator
import io.github.hesoyam.battery.domain.estimate.TimeEstimator
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.domain.health.HealthAssessment
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.domain.insight.InsightEngine
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.domain.power.ChargingClassifier
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.model.ChargingClassification

data class LiveResult(
    val classification: ChargingClassification,
    val timeToFull: TimeForecast?,
    val timeToEmpty: TimeForecast?,
    val ratePctPerHour: Double?,
    val insights: List<Insight>,
    val sessionSamples: List<BatterySample>,
    val sessionPeakW: Double?,
)

/** Pure combination of live data and history into what the dashboard needs. */
object LiveAnalysis {

    fun analyze(
        snapshot: BatterySnapshot,
        recent: List<BatterySample>,
        sessionStart: Long?,
        model: HistoryModel,
        health: HealthAssessment,
        designMah: Int?,
        hasChargerProfile: Boolean,
    ): LiveResult {
        val level = snapshot.levelPercent.value
        val typical = level?.let { PowerCurveAnalyzer.typicalAt(it, model.levelCurve) }
        val classification = ChargingClassifier.classify(snapshot, typical)
        val plugged = snapshot.isPlugged
        val inSession = if (plugged && sessionStart != null) recent.filter { it.timestamp >= sessionStart } else if (plugged) recent.filter { it.powerSource.isPlugged } else emptyList()
        val windowFrom = snapshot.timestamp - 10 * 60_000
        val window = recent.filter { it.timestamp >= windowFrom && it.powerSource.isPlugged == plugged }
        val ratePoints = recent.filter { it.timestamp >= snapshot.timestamp - 20 * 60_000 && it.powerSource.isPlugged == plugged }
            .map { RateEstimator.LevelPoint(it.timestamp, it.levelPercent.toDouble()) }
        val rate = RateEstimator.percentPerHour(ratePoints)
        val capacity = health.estimatedCapacityMah ?: designMah?.toDouble()
        val current = snapshot.batteryCurrentMa.value
        val peak = inSession.mapNotNull { it.powerW }.maxOrNull()
        val ttf = if (plugged && level != null) TimeEstimator.timeToFull(level, snapshot.systemChargeTimeRemainingMs.value, current, capacity, rate, model.rateBands) else null
        val avgDischarge = snapshot.batteryCurrentAverageMa.value ?: window.mapNotNull { it.currentMa }.takeIf { it.size >= 5 }?.average()?.toInt()
        val tte = if (!plugged && level != null) TimeEstimator.timeToEmpty(level, avgDischarge, capacity, rate) else null
        val insights = if (plugged) InsightEngine.live(LiveWindow(window), level, true, model.levelCurve, peak, hasChargerProfile) else emptyList()
        return LiveResult(classification, ttf, tte, rate, insights, inSession, peak)
    }
}
