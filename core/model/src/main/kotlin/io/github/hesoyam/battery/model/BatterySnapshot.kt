package io.github.hesoyam.battery.model

import kotlinx.serialization.Serializable

/**
 * Unified, normalized view of the battery at one moment, independent of the device vendor.
 *
 * Sign convention after normalization: [batteryCurrentMa] > 0 means net current flowing INTO the
 * battery (charging), < 0 means flowing out. Battery-side values ([batteryVoltageMv],
 * [batteryCurrentMa], [batteryPowerW]) are never presented as charger input values; input values
 * live in [input] and are only filled by sources that really measure the input side.
 */
@Serializable
data class BatterySnapshot(
    val timestamp: Long,
    val levelPercent: Measurement<Int>,
    val status: ChargeStatus,
    val powerSource: PowerSource,
    val systemHealth: SystemBatteryHealth,
    val technology: Measurement<String>,
    val batteryVoltageMv: Measurement<Int>,
    val batteryCurrentMa: Measurement<Int>,
    val batteryCurrentAverageMa: Measurement<Int>,
    val batteryPowerW: Measurement<Double>,
    val temperatureC: Measurement<Double>,
    val chargeCounterMah: Measurement<Int>,
    val energyCounterWh: Measurement<Double>,
    val cycleCount: Measurement<Int>,
    val systemChargeTimeRemainingMs: Measurement<Long>,
    val chargerMaxCurrentMa: Measurement<Int>,
    val chargerMaxVoltageMv: Measurement<Int>,
    val oemFastCharge: Measurement<Boolean>,
    val input: InputPower,
) {
    val isPlugged: Boolean get() = powerSource.isPlugged
}

/**
 * Charger-input side values (before the phone's charging circuit). Android does not expose these
 * publicly; they come from an external USB-C meter, a privileged shell or an OEM interface.
 */
@Serializable
data class InputPower(
    val voltageMv: Measurement<Int>,
    val currentMa: Measurement<Int>,
    val powerW: Measurement<Double>,
) {
    companion object {
        fun unavailable(timestamp: Long) = InputPower(
            voltageMv = Measurement.missing(MeasureUnit.MILLIVOLT, timestamp, DataSource.EXTERNAL_METER, Availability.REQUIRES_EXTERNAL_METER),
            currentMa = Measurement.missing(MeasureUnit.MILLIAMPERE, timestamp, DataSource.EXTERNAL_METER, Availability.REQUIRES_EXTERNAL_METER),
            powerW = Measurement.missing(MeasureUnit.WATT, timestamp, DataSource.EXTERNAL_METER, Availability.REQUIRES_EXTERNAL_METER),
        )
    }
}
