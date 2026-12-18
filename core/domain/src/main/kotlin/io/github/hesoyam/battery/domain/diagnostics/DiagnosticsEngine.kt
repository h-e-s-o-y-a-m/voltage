package io.github.hesoyam.battery.domain.diagnostics

import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.PowerSource

enum class CheckId { CHARGING_SPEED, TEMPERATURE, VOLTAGE_STABILITY, POWER_STABILITY, LEVEL_TAPER, MANUFACTURER_LIMIT, DEVICE_LOAD, POWER_SOURCE, DATA_QUALITY }

enum class CheckStatus { OK, ATTENTION, PROBLEM, INFO, NOT_CHECKED }

enum class Recommendation {
    LET_DEVICE_COOL,
    CLOSE_HEAVY_APPS,
    USE_WALL_CHARGER,
    CHECK_CABLE_SEATING,
    TRY_OTHER_CHARGER_OR_CABLE,
    REMOVE_CASE,
    EXPECTED_BEHAVIOUR,
    CHECK_CHARGING_PROTECTION_SETTING,
    KEEP_MONITORING,
}

data class CheckResult(
    val id: CheckId,
    val status: CheckStatus,
    val confidence: Confidence,
    val values: Map<String, Double> = emptyMap(),
    val recommendations: List<Recommendation> = emptyList(),
)

data class DiagnosticsReport(val checks: List<CheckResult>, val windowMs: Long) {
    val overall: CheckStatus = when {
        checks.any { it.status == CheckStatus.PROBLEM } -> CheckStatus.PROBLEM
        checks.any { it.status == CheckStatus.ATTENTION } -> CheckStatus.ATTENTION
        checks.all { it.status == CheckStatus.NOT_CHECKED } -> CheckStatus.NOT_CHECKED
        else -> CheckStatus.OK
    }
    val recommendations: List<Recommendation> = checks.flatMap { it.recommendations }.distinct()
}

/**
 * "Why is my phone charging slowly?" Each check states what it saw and how sure it is. Cable or
 * adapter faults are never asserted; at most "try another charger or cable" is suggested when the
 * evidence (unstable power with no other explanation) points that way.
 */
object DiagnosticsEngine {

    const val MIN_WINDOW_MS = 60_000L

    fun run(
        window: LiveWindow,
        status: ChargeStatus,
        source: PowerSource,
        level: Int?,
        screenOn: Boolean?,
        typicalCurve: List<PowerCurveAnalyzer.Bin>,
        capabilities: DeviceCapabilities?,
    ): DiagnosticsReport {
        val plugged = source.isPlugged
        val enough = window.spanMs >= MIN_WINDOW_MS && window.samples.size >= 10
        val checks = mutableListOf<CheckResult>()
        val latest = window.latest()
        val temp = latest?.temperatureC
        val power = window.powerMean()

        checks += dataQuality(capabilities)

        if (!plugged) {
            CheckId.entries.filter { it != CheckId.DATA_QUALITY }.forEach { checks += CheckResult(it, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN) }
            return DiagnosticsReport(checks, window.spanMs)
        }

        // Temperature
        checks += when {
            temp == null -> CheckResult(CheckId.TEMPERATURE, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
            temp >= 45 -> CheckResult(CheckId.TEMPERATURE, CheckStatus.PROBLEM, Confidence.CONFIRMED, mapOf("tempC" to temp), listOf(Recommendation.LET_DEVICE_COOL, Recommendation.REMOVE_CASE, Recommendation.CLOSE_HEAVY_APPS))
            temp >= 40 -> CheckResult(CheckId.TEMPERATURE, CheckStatus.ATTENTION, Confidence.CONFIRMED, mapOf("tempC" to temp), listOf(Recommendation.LET_DEVICE_COOL, Recommendation.REMOVE_CASE))
            else -> CheckResult(CheckId.TEMPERATURE, CheckStatus.OK, Confidence.CONFIRMED, mapOf("tempC" to temp))
        }

        // Speed vs this device's own history
        val typical = level?.let { PowerCurveAnalyzer.typicalAt(it, typicalCurve) }
        checks += when {
            !enough || power == null -> CheckResult(CheckId.CHARGING_SPEED, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
            typical == null -> CheckResult(CheckId.CHARGING_SPEED, CheckStatus.INFO, Confidence.UNKNOWN, mapOf("powerW" to power))
            power < typical * 0.6 -> {
                val recs = buildList {
                    if (temp != null && temp >= 38) add(Recommendation.LET_DEVICE_COOL)
                    if (screenOn == true) add(Recommendation.CLOSE_HEAVY_APPS)
                    if (source == PowerSource.USB) add(Recommendation.USE_WALL_CHARGER)
                    if (isEmpty()) add(Recommendation.TRY_OTHER_CHARGER_OR_CABLE)
                }
                CheckResult(CheckId.CHARGING_SPEED, CheckStatus.ATTENTION, Confidence.ESTIMATED, mapOf("powerW" to power, "typicalW" to typical, "percent" to (1 - power / typical) * 100), recs)
            }
            else -> CheckResult(CheckId.CHARGING_SPEED, CheckStatus.OK, Confidence.ESTIMATED, mapOf("powerW" to power, "typicalW" to typical))
        }

        // Battery-voltage stability (battery side; charger input voltage is not visible to apps)
        val jumps = window.voltageJumps()
        checks += when {
            !enough -> CheckResult(CheckId.VOLTAGE_STABILITY, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
            jumps >= 3 -> CheckResult(CheckId.VOLTAGE_STABILITY, CheckStatus.ATTENTION, Confidence.POSSIBLE, mapOf("jumps" to jumps.toDouble()), listOf(Recommendation.CHECK_CABLE_SEATING))
            else -> CheckResult(CheckId.VOLTAGE_STABILITY, CheckStatus.OK, Confidence.ESTIMATED, mapOf("jumps" to jumps.toDouble()))
        }

        // Power fluctuation
        val cv = window.powerVariation()
        checks += when {
            cv == null -> CheckResult(CheckId.POWER_STABILITY, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
            cv > 0.35 -> CheckResult(
                CheckId.POWER_STABILITY, CheckStatus.ATTENTION, Confidence.POSSIBLE, mapOf("variationPercent" to cv * 100),
                if (screenOn == true) listOf(Recommendation.CLOSE_HEAVY_APPS, Recommendation.CHECK_CABLE_SEATING) else listOf(Recommendation.CHECK_CABLE_SEATING, Recommendation.TRY_OTHER_CHARGER_OR_CABLE),
            )
            else -> CheckResult(CheckId.POWER_STABILITY, CheckStatus.OK, Confidence.ESTIMATED, mapOf("variationPercent" to cv * 100))
        }

        // Taper above 80 %
        checks += if (level != null && level >= 80) {
            CheckResult(CheckId.LEVEL_TAPER, CheckStatus.INFO, Confidence.ESTIMATED, mapOf("level" to level.toDouble()), listOf(Recommendation.EXPECTED_BEHAVIOUR))
        } else {
            CheckResult(CheckId.LEVEL_TAPER, CheckStatus.OK, Confidence.ESTIMATED, mapOf("level" to (level ?: 0).toDouble()))
        }

        // Manufacturer limit: plugged, not charging, below full
        checks += if (status == ChargeStatus.NOT_CHARGING && level != null && level < 100) {
            CheckResult(CheckId.MANUFACTURER_LIMIT, CheckStatus.INFO, Confidence.POSSIBLE, mapOf("level" to level.toDouble()), listOf(Recommendation.CHECK_CHARGING_PROTECTION_SETTING))
        } else {
            CheckResult(CheckId.MANUFACTURER_LIMIT, CheckStatus.OK, Confidence.ESTIMATED)
        }

        // Load: battery current negative while plugged
        val current = latest?.currentMa
        checks += when {
            current == null -> CheckResult(CheckId.DEVICE_LOAD, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
            current < -50 -> CheckResult(CheckId.DEVICE_LOAD, CheckStatus.PROBLEM, Confidence.CONFIRMED, mapOf("currentMa" to current.toDouble()), listOf(Recommendation.CLOSE_HEAVY_APPS, Recommendation.USE_WALL_CHARGER))
            screenOn == true -> CheckResult(CheckId.DEVICE_LOAD, CheckStatus.INFO, Confidence.POSSIBLE, emptyMap(), listOf(Recommendation.CLOSE_HEAVY_APPS))
            else -> CheckResult(CheckId.DEVICE_LOAD, CheckStatus.OK, Confidence.ESTIMATED)
        }

        checks += when (source) {
            PowerSource.USB -> CheckResult(CheckId.POWER_SOURCE, CheckStatus.INFO, Confidence.CONFIRMED, emptyMap(), listOf(Recommendation.USE_WALL_CHARGER))
            else -> CheckResult(CheckId.POWER_SOURCE, CheckStatus.OK, Confidence.CONFIRMED)
        }
        return DiagnosticsReport(checks, window.spanMs)
    }

    private fun dataQuality(c: DeviceCapabilities?): CheckResult {
        if (c == null) return CheckResult(CheckId.DATA_QUALITY, CheckStatus.NOT_CHECKED, Confidence.UNKNOWN)
        val unitKnown = c.currentUnit != CurrentUnit.UNKNOWN
        val signKnown = c.currentSign != CurrentSign.UNKNOWN
        return if (unitKnown && signKnown) {
            CheckResult(CheckId.DATA_QUALITY, CheckStatus.OK, Confidence.CONFIRMED)
        } else {
            CheckResult(CheckId.DATA_QUALITY, CheckStatus.INFO, Confidence.ESTIMATED, mapOf("unitKnown" to if (unitKnown) 1.0 else 0.0, "signKnown" to if (signKnown) 1.0 else 0.0), listOf(Recommendation.KEEP_MONITORING))
        }
    }
}
