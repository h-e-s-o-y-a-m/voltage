package io.github.hesoyam.battery.data.provider

import android.os.BatteryManager
import io.github.hesoyam.battery.data.platform.RawBatteryReading
import io.github.hesoyam.battery.domain.power.CurrentNormalizer
import io.github.hesoyam.battery.domain.power.PowerMath
import io.github.hesoyam.battery.model.Availability
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.MeasureUnit
import io.github.hesoyam.battery.model.Measurement
import io.github.hesoyam.battery.model.MetricSupport
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.SystemBatteryHealth

/** Normalization context: device capabilities plus user overrides. */
data class NormalizationContext(val caps: DeviceCapabilities, val unit: CurrentUnit, val sign: CurrentSign, val scale: Double, val signConfidence: Confidence)

interface BatteryStatusProvider {
    fun level(raw: RawBatteryReading): Measurement<Int>
    fun status(raw: RawBatteryReading): ChargeStatus
}

interface BatteryCurrentProvider {
    fun currentNow(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int>
    fun currentAverage(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int>
}

interface BatteryVoltageProvider {
    fun batteryVoltage(raw: RawBatteryReading): Measurement<Int>
}

interface BatteryTemperatureProvider {
    fun temperature(raw: RawBatteryReading): Measurement<Double>
}

interface BatteryCapacityProvider {
    fun chargeCounter(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int>
    fun energyCounter(raw: RawBatteryReading): Measurement<Double>
}

interface ChargingSourceProvider {
    fun source(raw: RawBatteryReading): PowerSource
    fun chargerMaxCurrent(raw: RawBatteryReading): Measurement<Int>
    fun chargerMaxVoltage(raw: RawBatteryReading): Measurement<Int>
}

interface BatteryHealthProvider {
    fun systemHealth(raw: RawBatteryReading): SystemBatteryHealth
    fun cycleCount(raw: RawBatteryReading): Measurement<Int>
    fun technology(raw: RawBatteryReading): Measurement<String>
}

/** Implementations backed by the public Android battery APIs. */
object SystemProviders :
    BatteryStatusProvider, BatteryCurrentProvider, BatteryVoltageProvider, BatteryTemperatureProvider,
    BatteryCapacityProvider, ChargingSourceProvider, BatteryHealthProvider {

    override fun level(raw: RawBatteryReading): Measurement<Int> {
        if (raw.level < 0 || raw.scale <= 0) {
            val prop = raw.capacityProperty
            return if (prop in 0..100) Measurement.available(prop, MeasureUnit.PERCENT, raw.timestamp, DataSource.BATTERY_MANAGER)
            else Measurement.missing(MeasureUnit.PERCENT, raw.timestamp, DataSource.BATTERY_BROADCAST, Availability.ERROR)
        }
        val pct = (raw.level * 100f / raw.scale).let { kotlin.math.round(it).toInt() }.coerceIn(0, 100)
        return Measurement.available(pct, MeasureUnit.PERCENT, raw.timestamp, DataSource.BATTERY_BROADCAST)
    }

    override fun status(raw: RawBatteryReading): ChargeStatus = when (raw.status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> ChargeStatus.CHARGING
        BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeStatus.DISCHARGING
        BatteryManager.BATTERY_STATUS_FULL -> ChargeStatus.FULL
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> ChargeStatus.NOT_CHARGING
        else -> ChargeStatus.UNKNOWN
    }

    override fun currentNow(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int> =
        current(raw.currentNow, raw.timestamp, ctx, ctx.caps.currentNow)

    override fun currentAverage(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int> {
        // HAL contract: 0 from CURRENT_AVERAGE means "not supported".
        if (raw.currentAverage == 0L) return Measurement.missing(MeasureUnit.MILLIAMPERE, raw.timestamp, DataSource.BATTERY_MANAGER)
        return current(raw.currentAverage, raw.timestamp, ctx, ctx.caps.currentAverage)
    }

    private fun current(rawValue: Long, ts: Long, ctx: NormalizationContext, support: MetricSupport): Measurement<Int> {
        if (support == MetricSupport.UNSUPPORTED || support == MetricSupport.STATIC_VALUE) {
            return Measurement.missing(MeasureUnit.MILLIAMPERE, ts, DataSource.BATTERY_MANAGER)
        }
        val ma = CurrentNormalizer.toMilliamps(rawValue, ctx.unit, ctx.sign, ctx.scale)
            ?: return Measurement.missing(MeasureUnit.MILLIAMPERE, ts, DataSource.BATTERY_MANAGER,
                if (CurrentNormalizer.isUnsupportedSentinel(rawValue)) Availability.NOT_SUPPORTED else Availability.ERROR)
        // The value itself is confirmed by the HAL; if unit or sign are not yet proven, say so.
        val confidence = if (ctx.unit != CurrentUnit.UNKNOWN && ctx.signConfidence == Confidence.CONFIRMED) Confidence.CONFIRMED else Confidence.ESTIMATED
        return Measurement.available(ma, MeasureUnit.MILLIAMPERE, ts, DataSource.BATTERY_MANAGER, confidence)
    }

    override fun batteryVoltage(raw: RawBatteryReading): Measurement<Int> {
        val mv = PowerMath.normalizeBroadcastVoltageMv(raw.voltageExtra)
            ?: return Measurement.missing(MeasureUnit.MILLIVOLT, raw.timestamp, DataSource.BATTERY_BROADCAST)
        return Measurement.available(mv, MeasureUnit.MILLIVOLT, raw.timestamp, DataSource.BATTERY_BROADCAST)
    }

    override fun temperature(raw: RawBatteryReading): Measurement<Double> {
        val t = raw.temperatureExtra
        if (t == Int.MIN_VALUE || t == 0 || t < -400 || t > 1000) {
            return Measurement.missing(MeasureUnit.CELSIUS, raw.timestamp, DataSource.BATTERY_BROADCAST)
        }
        return Measurement.available(PowerMath.tenthsToCelsius(t), MeasureUnit.CELSIUS, raw.timestamp, DataSource.BATTERY_BROADCAST)
    }

    override fun chargeCounter(raw: RawBatteryReading, ctx: NormalizationContext): Measurement<Int> {
        val v = raw.chargeCounter
        if (v == Int.MIN_VALUE || v <= 0 || ctx.caps.chargeCounter == MetricSupport.UNSUPPORTED) {
            return Measurement.missing(MeasureUnit.MILLIAMPERE_HOUR, raw.timestamp, DataSource.BATTERY_MANAGER)
        }
        // Devices that report current in mA usually report the counter in mAh as well.
        val mah = if (ctx.unit == CurrentUnit.MILLIAMPERE && v < 100_000) v else PowerMath.microAmpHoursToMah(v)
        return Measurement.available((mah * ctx.scale).toInt(), MeasureUnit.MILLIAMPERE_HOUR, raw.timestamp, DataSource.BATTERY_MANAGER)
    }

    override fun energyCounter(raw: RawBatteryReading): Measurement<Double> {
        val v = raw.energyCounter
        if (v == Long.MIN_VALUE || v <= 0) return Measurement.missing(MeasureUnit.WATT_HOUR, raw.timestamp, DataSource.BATTERY_MANAGER)
        return Measurement.available(PowerMath.nanoWattHoursToWh(v), MeasureUnit.WATT_HOUR, raw.timestamp, DataSource.BATTERY_MANAGER)
    }

    override fun source(raw: RawBatteryReading): PowerSource = when (raw.plugged) {
        0 -> PowerSource.NONE
        BatteryManager.BATTERY_PLUGGED_AC -> PowerSource.AC
        BatteryManager.BATTERY_PLUGGED_USB -> PowerSource.USB
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> PowerSource.WIRELESS
        8 -> PowerSource.DOCK // BATTERY_PLUGGED_DOCK, API 33
        -1 -> PowerSource.UNKNOWN
        else -> PowerSource.UNKNOWN
    }

    override fun chargerMaxCurrent(raw: RawBatteryReading): Measurement<Int> {
        val v = raw.maxChargingCurrentExtra
        return if (v != null && v > 0) Measurement.available(v / 1000, MeasureUnit.MILLIAMPERE, raw.timestamp, DataSource.BATTERY_BROADCAST)
        else Measurement.missing(MeasureUnit.MILLIAMPERE, raw.timestamp, DataSource.BATTERY_BROADCAST, if (raw.plugged > 0) Availability.NOT_SUPPORTED else Availability.NOT_APPLICABLE)
    }

    override fun chargerMaxVoltage(raw: RawBatteryReading): Measurement<Int> {
        val v = raw.maxChargingVoltageExtra
        return if (v != null && v > 0) Measurement.available(v / 1000, MeasureUnit.MILLIVOLT, raw.timestamp, DataSource.BATTERY_BROADCAST)
        else Measurement.missing(MeasureUnit.MILLIVOLT, raw.timestamp, DataSource.BATTERY_BROADCAST, if (raw.plugged > 0) Availability.NOT_SUPPORTED else Availability.NOT_APPLICABLE)
    }

    override fun systemHealth(raw: RawBatteryReading): SystemBatteryHealth = when (raw.health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> SystemBatteryHealth.GOOD
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> SystemBatteryHealth.OVERHEAT
        BatteryManager.BATTERY_HEALTH_DEAD -> SystemBatteryHealth.DEAD
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> SystemBatteryHealth.OVER_VOLTAGE
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> SystemBatteryHealth.UNSPECIFIED_FAILURE
        BatteryManager.BATTERY_HEALTH_COLD -> SystemBatteryHealth.COLD
        else -> SystemBatteryHealth.UNKNOWN
    }

    override fun cycleCount(raw: RawBatteryReading): Measurement<Int> {
        val c = raw.cycleCountExtra
        return if (c != null && c >= 0) Measurement.available(c, MeasureUnit.COUNT, raw.timestamp, DataSource.BATTERY_BROADCAST)
        else Measurement.missing(MeasureUnit.COUNT, raw.timestamp, DataSource.BATTERY_BROADCAST)
    }

    override fun technology(raw: RawBatteryReading): Measurement<String> {
        val t = raw.technology?.takeIf { it.isNotBlank() }
        return if (t != null) Measurement.available(t, MeasureUnit.NONE, raw.timestamp, DataSource.BATTERY_BROADCAST)
        else Measurement.missing(MeasureUnit.NONE, raw.timestamp, DataSource.BATTERY_BROADCAST)
    }
}
