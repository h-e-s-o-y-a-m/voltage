package io.github.hesoyam.battery.model

import kotlinx.serialization.Serializable

/** Unit in which a device reports `BATTERY_PROPERTY_CURRENT_NOW`. */
@Serializable
enum class CurrentUnit { MICROAMPERE, MILLIAMPERE, UNKNOWN }

/** Whether the device follows the documented sign (positive = charging). */
@Serializable
enum class CurrentSign { STANDARD, INVERTED, UNKNOWN }

/** Support state of one system metric, discovered by probing the device. */
@Serializable
enum class MetricSupport { SUPPORTED, UNSUPPORTED, STATIC_VALUE, UNTESTED }

/**
 * What this particular device exposes. Produced by the capability probe on first launch and
 * refined over time (e.g. the current sign can only be proven once both charging and discharging
 * have been observed). Persisted and used to build the UI.
 */
@Serializable
data class DeviceCapabilities(
    val probedAt: Long,
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
    val currentNow: MetricSupport,
    val currentAverage: MetricSupport,
    val chargeCounter: MetricSupport,
    val energyCounter: MetricSupport,
    val voltage: MetricSupport,
    val temperature: MetricSupport,
    val cycleCount: MetricSupport,
    val chargeTimeRemaining: MetricSupport,
    val chargerMaxValues: MetricSupport,
    val currentUnit: CurrentUnit,
    val currentUnitConfidence: Confidence,
    val currentSign: CurrentSign,
    val currentSignConfidence: Confidence,
    /** Pack-level multiplier applied to reported current for multi-cell batteries (1 = none). */
    val currentScale: Double = 1.0,
    val oemAdapterId: String,
    val designCapacityMah: Int?,
    val designCapacitySource: DataSource?,
) {
    companion object {
        fun unprobed(manufacturer: String, model: String, sdkInt: Int, oemAdapterId: String) = DeviceCapabilities(
            probedAt = 0,
            manufacturer = manufacturer,
            model = model,
            sdkInt = sdkInt,
            currentNow = MetricSupport.UNTESTED,
            currentAverage = MetricSupport.UNTESTED,
            chargeCounter = MetricSupport.UNTESTED,
            energyCounter = MetricSupport.UNTESTED,
            voltage = MetricSupport.UNTESTED,
            temperature = MetricSupport.UNTESTED,
            cycleCount = MetricSupport.UNTESTED,
            chargeTimeRemaining = MetricSupport.UNTESTED,
            chargerMaxValues = MetricSupport.UNTESTED,
            currentUnit = CurrentUnit.UNKNOWN,
            currentUnitConfidence = Confidence.UNKNOWN,
            currentSign = CurrentSign.UNKNOWN,
            currentSignConfidence = Confidence.UNKNOWN,
            oemAdapterId = oemAdapterId,
            designCapacityMah = null,
            designCapacitySource = null,
        )
    }
}
