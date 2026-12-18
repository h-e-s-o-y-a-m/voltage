package io.github.hesoyam.battery.data.platform

/**
 * Unprocessed values exactly as the platform returned them. Kept separate from the normalized
 * [io.github.hesoyam.battery.model.BatterySnapshot] so Charging Lab can show raw numbers and the
 * capability probe can reason about units and signs.
 */
data class RawBatteryReading(
    val timestamp: Long,
    // ACTION_BATTERY_CHANGED extras
    val level: Int,
    val scale: Int,
    val status: Int,
    val plugged: Int,
    val health: Int,
    val voltageExtra: Int,
    val temperatureExtra: Int,
    val technology: String?,
    val present: Boolean,
    val cycleCountExtra: Int?,
    val chargingStatusExtra: Int?,
    val maxChargingCurrentExtra: Int?,
    val maxChargingVoltageExtra: Int?,
    val chargeCounterExtra: Int?,
    /** Every extra in the broadcast, stringified; for Charging Lab and OEM adapters. */
    val allExtras: Map<String, String>,
    // BatteryManager properties (Int.MIN_VALUE / Long.MIN_VALUE / 0 when unsupported)
    val currentNow: Long,
    val currentAverage: Long,
    val chargeCounter: Int,
    val capacityProperty: Int,
    val energyCounter: Long,
    val statusProperty: Int,
    val chargeTimeRemainingMs: Long,
    val isInteractive: Boolean?,
)
