package io.github.hesoyam.battery.model

import kotlinx.serialization.Serializable

/**
 * A single reading with full provenance. Every value shown in the UI is a [Measurement], so the
 * UI can always tell where a number came from and how much it can be trusted.
 *
 * [value] is null whenever [availability] is not [Availability.AVAILABLE]; the UI must render that
 * as "Not available" rather than as zero.
 */
@Serializable
data class Measurement<T>(
    val value: T?,
    val unit: MeasureUnit,
    val timestamp: Long,
    val source: DataSource,
    val confidence: Confidence,
    val availability: Availability,
) {
    val isAvailable: Boolean get() = availability == Availability.AVAILABLE && value != null

    fun <R> map(transform: (T) -> R): Measurement<R> = Measurement(
        value = value?.let(transform),
        unit = unit,
        timestamp = timestamp,
        source = source,
        confidence = confidence,
        availability = availability,
    )

    companion object {
        fun <T> available(
            value: T,
            unit: MeasureUnit,
            timestamp: Long,
            source: DataSource,
            confidence: Confidence = Confidence.CONFIRMED,
        ) = Measurement(value, unit, timestamp, source, confidence, Availability.AVAILABLE)

        fun <T> missing(
            unit: MeasureUnit,
            timestamp: Long,
            source: DataSource,
            availability: Availability = Availability.NOT_SUPPORTED,
        ) = Measurement<T>(null, unit, timestamp, source, Confidence.UNKNOWN, availability)
    }
}

/** Whether a value could be obtained, and if not, why. */
@Serializable
enum class Availability {
    AVAILABLE,

    /** The device / HAL does not expose this value. */
    NOT_SUPPORTED,

    /** Supported, but not enough samples or history yet (e.g. an estimate still warming up). */
    COLLECTING,

    /** Only obtainable with an optional privileged extension (Shizuku / ADB / root). */
    REQUIRES_PRIVILEGE,

    /** Only obtainable from an external USB-C meter, none connected. */
    REQUIRES_EXTERNAL_METER,

    /** Does not apply in the current state (e.g. time-to-full while discharging). */
    NOT_APPLICABLE,

    /** Reading failed (exception, implausible value). */
    ERROR,
}

/** How much a value can be trusted. Shared by measurements, insights and diagnostics. */
@Serializable
enum class Confidence {
    /** Reported directly by the system / hardware. */
    CONFIRMED,

    /** Calculated by the app from confirmed inputs. */
    ESTIMATED,

    /** A plausible explanation, not proven. */
    POSSIBLE,

    /** Not enough data. */
    UNKNOWN,
}

@Serializable
enum class DataSource {
    /** `BatteryManager.getIntProperty/getLongProperty`. */
    BATTERY_MANAGER,

    /** Sticky `ACTION_BATTERY_CHANGED` extras. */
    BATTERY_BROADCAST,

    /** OEM-specific system interface (vendor extras, documented OEM behaviour). */
    OEM_INTERFACE,

    /** Android internal resources such as the power profile. */
    SYSTEM_RESOURCES,

    /** Read with shell privileges through Shizuku / ADB. */
    PRIVILEGED_SHELL,

    /** External USB-C power meter. */
    EXTERNAL_METER,

    /** Entered by the user. */
    USER_INPUT,

    /** Calculated by the app from other measurements. */
    CALCULATED,

    /** Derived from accumulated history (sessions, statistics). */
    HISTORY,

    /** A forecast. */
    PREDICTION,

    /** `android.os.Build`. */
    BUILD_INFO,
}

@Serializable
enum class MeasureUnit(val symbol: String) {
    MILLIAMPERE("mA"),
    MILLIVOLT("mV"),
    VOLT("V"),
    WATT("W"),
    CELSIUS("°C"),
    PERCENT("%"),
    PERCENT_PER_HOUR("%/h"),
    MILLIAMPERE_HOUR("mAh"),
    WATT_HOUR("Wh"),
    MILLISECONDS("ms"),
    COUNT(""),
    NONE(""),
}
