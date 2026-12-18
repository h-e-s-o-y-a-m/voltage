package io.github.hesoyam.battery.domain.power

import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Converts the raw `BATTERY_PROPERTY_CURRENT_NOW` / `CURRENT_AVERAGE` value into milliamperes with
 * the documented sign convention (positive = into the battery).
 *
 * The Android documentation specifies microamperes and "positive values indicate net current
 * entering the battery", but some HAL implementations report milliamperes and/or the opposite
 * sign. Both are detected at runtime ([CurrentUnitDetector], [CurrentSignDetector]).
 */
object CurrentNormalizer {

    /** Raw values equal to these mean "not supported" on many devices. */
    fun isUnsupportedSentinel(raw: Long): Boolean =
        raw == Int.MIN_VALUE.toLong() || raw == Long.MIN_VALUE || raw == Int.MAX_VALUE.toLong()

    fun toMilliamps(raw: Long, unit: CurrentUnit, sign: CurrentSign, scale: Double = 1.0): Int? {
        if (isUnsupportedSentinel(raw)) return null
        val ma = when (unit) {
            CurrentUnit.MICROAMPERE, CurrentUnit.UNKNOWN -> raw / 1000.0
            CurrentUnit.MILLIAMPERE -> raw.toDouble()
        }
        val signed = if (sign == CurrentSign.INVERTED) -ma else ma
        val scaled = signed * scale
        // Phones do not draw or accept more than ~30 A at the cell. Anything beyond is garbage.
        if (abs(scaled) > MAX_PLAUSIBLE_MA) return null
        return scaled.roundToInt()
    }

    const val MAX_PLAUSIBLE_MA = 30_000
}

/**
 * Detects whether a device reports current in µA (documented) or mA.
 *
 * A running phone with the screen on draws or accepts at least tens of milliamperes. Expressed in
 * µA that is ≥ 10 000; expressed in mA it is < 10 000 (a phone never reaches 10 A at the cell
 * except during the fastest charging, where µA reports would be ≥ 10 000 000). So if the median
 * absolute non-zero raw value stays below [MA_THRESHOLD] across enough samples, the unit is mA.
 */
object CurrentUnitDetector {
    const val MA_THRESHOLD = 10_000L
    const val MIN_SAMPLES = 5

    data class Result(val unit: CurrentUnit, val sampleCount: Int)

    fun detect(rawSamples: List<Long>): Result {
        val usable = rawSamples.filter { it != 0L && !CurrentNormalizer.isUnsupportedSentinel(it) }.map { abs(it) }
        if (usable.size < MIN_SAMPLES) return Result(CurrentUnit.UNKNOWN, usable.size)
        val median = usable.sorted()[usable.size / 2]
        val unit = if (median < MA_THRESHOLD) CurrentUnit.MILLIAMPERE else CurrentUnit.MICROAMPERE
        return Result(unit, usable.size)
    }
}

/**
 * Detects an inverted current sign. While the device runs on battery (unplugged, discharging) the
 * net battery current must be negative under the documented convention. If, while unplugged, a
 * clear majority of samples are positive, the device reports the opposite sign.
 *
 * Unplugged samples are used rather than charging ones because while plugged in the battery can
 * legitimately discharge (charger weaker than load), but unplugged it can never charge.
 */
object CurrentSignDetector {
    const val MIN_SAMPLES = 6
    const val MAJORITY = 0.8

    data class Result(val sign: CurrentSign, val evidenceSamples: Int)

    /** @param unpluggedRaw raw current samples taken while no power source was connected. */
    fun detect(unpluggedRaw: List<Long>): Result {
        val usable = unpluggedRaw.filter { it != 0L && !CurrentNormalizer.isUnsupportedSentinel(it) }
        if (usable.size < MIN_SAMPLES) return Result(CurrentSign.UNKNOWN, usable.size)
        val positiveShare = usable.count { it > 0 }.toDouble() / usable.size
        val sign = when {
            positiveShare >= MAJORITY -> CurrentSign.INVERTED
            positiveShare <= 1 - MAJORITY -> CurrentSign.STANDARD
            else -> CurrentSign.UNKNOWN
        }
        return Result(sign, usable.size)
    }
}
