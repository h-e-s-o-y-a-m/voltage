package io.github.hesoyam.battery.model

import kotlinx.serialization.Serializable

/** Raw charge status as reported by the system (`BatteryManager.BATTERY_STATUS_*`). */
@Serializable
enum class ChargeStatus { CHARGING, DISCHARGING, FULL, NOT_CHARGING, UNKNOWN }

/** Power source as reported by `EXTRA_PLUGGED`. */
@Serializable
enum class PowerSource {
    AC, USB, WIRELESS, DOCK, NONE, UNKNOWN;

    val isPlugged: Boolean get() = this != NONE && this != UNKNOWN
}

/** `BatteryManager.BATTERY_HEALTH_*` as reported by the system. */
@Serializable
enum class SystemBatteryHealth { GOOD, OVERHEAT, DEAD, OVER_VOLTAGE, UNSPECIFIED_FAILURE, COLD, UNKNOWN }

/**
 * User-facing charging state. Unlike [ChargeStatus] this includes derived states (fast / slow),
 * each paired with a [Confidence] in [ChargingClassification].
 */
@Serializable
enum class ChargingState {
    CHARGING,
    FAST_CHARGING,
    SLOW_CHARGING,
    WIRELESS_CHARGING,
    DISCHARGING,
    FULL,
    NOT_CHARGING,
    UNKNOWN,
}

/** Why a [ChargingState] was chosen. Shown to the user next to the state. */
@Serializable
enum class ClassificationReason {
    /** Straight from the system charge status. */
    SYSTEM_STATUS,

    /** The OEM reported a fast-charging flag. */
    OEM_FAST_CHARGE_FLAG,

    /** The charger advertised a voltage above 5 V (USB PD / QC style negotiation). */
    NEGOTIATED_HIGH_VOLTAGE,

    /** Battery-side power above 15 W, the ceiling of non-negotiated USB-C (5 V / 3 A). */
    ABOVE_USB_C_DEFAULT_CEILING,

    /** Battery-side power at most 2.5 W on USB below 80 %, i.e. USB 2.0 default-port level. */
    BELOW_USB_DEFAULT_PORT,

    /** Well below this device's own typical power at the same charge level (from history). */
    BELOW_DEVICE_TYPICAL,

    /** Wireless source from `EXTRA_PLUGGED`. */
    WIRELESS_SOURCE,

    /** Not enough information. */
    INSUFFICIENT_DATA,
}

@Serializable
data class ChargingClassification(
    val state: ChargingState,
    val reason: ClassificationReason,
    val confidence: Confidence,
)
