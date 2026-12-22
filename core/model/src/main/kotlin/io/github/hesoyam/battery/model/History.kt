package io.github.hesoyam.battery.model

import kotlinx.serialization.Serializable

/** One persisted telemetry point. Nullable fields were not available on this device / moment. */
@Serializable
data class BatterySample(
    val timestamp: Long,
    val levelPercent: Int,
    val status: ChargeStatus,
    val powerSource: PowerSource,
    val voltageMv: Int?,
    val currentMa: Int?,
    val powerW: Double?,
    val temperatureC: Double?,
    val chargeCounterMah: Int?,
    val screenOn: Boolean?,
    val inputVoltageMv: Int? = null,
    val inputCurrentMa: Int? = null,
    val inputPowerW: Double? = null,
)

/** How detailed a session recording is. */
@Serializable
enum class RecordingQuality {
    /** Start/end only, plus sparse periodic snapshots (no foreground service). */
    BASIC,

    /** Continuous sampling by the session recorder. */
    DETAILED,
}

@Serializable
data class SessionStats(
    val durationMs: Long,
    val startLevel: Int,
    val endLevel: Int,
    val avgPowerW: Double?,
    val maxPowerW: Double?,
    val minPowerW: Double?,
    val avgTempC: Double?,
    val maxTempC: Double?,
    val energyWh: Double?,
    val chargeMah: Double?,
    val avgRatePercentPerHour: Double?,
    val timeAboveTempThresholdMs: Long,
    val timeAtFullMs: Long,
    val sampleCount: Int,
    val longestGapMs: Long,
) {
    val levelDelta: Int get() = endLevel - startLevel
}

@Serializable
data class ChargingSession(
    val id: Long,
    val startTime: Long,
    val endTime: Long?,
    val powerSource: PowerSource,
    val quality: RecordingQuality,
    val chargerProfileId: Long?,
    val stats: SessionStats,
    val note: String? = null,
) {
    val isOngoing: Boolean get() = endTime == null
}

/** A user-named charger / cable combination, used for charger comparison. */
@Serializable
data class ChargerProfile(val id: Long, val name: String, val createdAt: Long)

@Serializable
enum class CapacityMethod {
    /** Delta of the fuel gauge's charge counter over a session. */
    CHARGE_COUNTER_DELTA,

    /** Integral of measured battery current over a session. */
    CURRENT_INTEGRATION,

    /** Full-charge capacity read via privileged shell (`charge_full`). */
    PRIVILEGED_FULL_CHARGE,
}

@Serializable
data class CapacityEstimate(
    val timestamp: Long,
    val sessionId: Long?,
    val capacityMah: Double,
    val method: CapacityMethod,
    val levelDelta: Int,
    val avgTempC: Double?,
    /** 0..1, higher = more trustworthy (larger level delta, fewer gaps, moderate temperature). */
    val weight: Double,
)

/** Battery power at one charge level. */
data class LevelPower(val level: Int, val powerW: Double)
