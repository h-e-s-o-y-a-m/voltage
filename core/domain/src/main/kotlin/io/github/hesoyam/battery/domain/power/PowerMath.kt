package io.github.hesoyam.battery.domain.power

/** Electrical arithmetic with explicit units. */
object PowerMath {

    /** P = U × I. Millivolts × milliamperes → watts. Sign follows the current. */
    fun powerW(voltageMv: Int, currentMa: Int): Double = voltageMv.toDouble() * currentMa.toDouble() / 1_000_000.0

    fun powerWOrNull(voltageMv: Int?, currentMa: Int?): Double? =
        if (voltageMv == null || currentMa == null || voltageMv <= 0) null else powerW(voltageMv, currentMa)

    /** Raw `EXTRA_TEMPERATURE` is in tenths of a degree Celsius. */
    fun tenthsToCelsius(raw: Int): Double = raw / 10.0

    /** Raw `BATTERY_PROPERTY_CHARGE_COUNTER` is in µAh. */
    fun microAmpHoursToMah(raw: Int): Int = raw / 1000

    /** Raw `BATTERY_PROPERTY_ENERGY_COUNTER` is in nWh. */
    fun nanoWattHoursToWh(raw: Long): Double = raw / 1_000_000_000.0

    /** `BATTERY_PROPERTY_CURRENT_NOW` is documented in µA. */
    fun microVoltsToMillivolts(raw: Int): Int = raw / 1000

    /**
     * Some kernels put µV into `EXTRA_VOLTAGE` (documented as mV). A Li-ion pack is roughly
     * 2.5–5 V per cell, up to ~10 V for two cells in series, so values above 100 000 are µV.
     */
    fun normalizeBroadcastVoltageMv(raw: Int): Int? = when {
        raw <= 0 -> null
        raw > 100_000 -> raw / 1000
        raw < 100 -> null // V reported as integer volts would lose all precision; treat as invalid.
        else -> raw
    }

    data class Point(val timestamp: Long, val value: Double)

    /**
     * Trapezoidal integral of [points] over time in hours, skipping gaps longer than [maxGapMs]
     * (a gap means the recorder was not running, so the integral would be fiction).
     * Watts → watt-hours, milliamperes → milliampere-hours.
     */
    fun integrateHours(points: List<Point>, maxGapMs: Long = 120_000): Double {
        var sum = 0.0
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val dt = b.timestamp - a.timestamp
            if (dt <= 0 || dt > maxGapMs) continue
            sum += (a.value + b.value) / 2.0 * dt / 3_600_000.0
        }
        return sum
    }
}
