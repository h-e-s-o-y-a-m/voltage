package io.github.hesoyam.battery.data

import android.os.BatteryManager
import io.github.hesoyam.battery.data.platform.RawBatteryReading
import io.github.hesoyam.battery.data.provider.NormalizationContext
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.MetricSupport
import io.github.hesoyam.battery.model.PowerSource

/** Test-only values. Production code never uses these. */
object Fixtures {
    fun raw(
        ts: Long = 1_000L,
        level: Int = 50,
        status: Int = BatteryManager.BATTERY_STATUS_CHARGING,
        plugged: Int = BatteryManager.BATTERY_PLUGGED_AC,
        voltage: Int = 4_000,
        temperature: Int = 305,
        currentNow: Long = 2_000_000,
        currentAverage: Long = 0,
        chargeCounter: Int = 2_500_000,
        energy: Long = Long.MIN_VALUE,
        timeRemaining: Long = -1,
    ) = RawBatteryReading(
        timestamp = ts, level = level, scale = 100, status = status, plugged = plugged,
        health = BatteryManager.BATTERY_HEALTH_GOOD, voltageExtra = voltage, temperatureExtra = temperature,
        technology = "Li-poly", present = true, cycleCountExtra = null, chargingStatusExtra = null,
        maxChargingCurrentExtra = null, maxChargingVoltageExtra = null, chargeCounterExtra = null,
        allExtras = emptyMap(), currentNow = currentNow, currentAverage = currentAverage,
        chargeCounter = chargeCounter, capacityProperty = level, energyCounter = energy,
        statusProperty = status, chargeTimeRemainingMs = timeRemaining, isInteractive = true,
    )

    fun caps(unit: CurrentUnit = CurrentUnit.MICROAMPERE, sign: CurrentSign = CurrentSign.STANDARD) =
        DeviceCapabilities.unprobed("test", "test", 37, "generic").copy(
            currentNow = MetricSupport.SUPPORTED, currentAverage = MetricSupport.UNSUPPORTED,
            chargeCounter = MetricSupport.SUPPORTED, voltage = MetricSupport.SUPPORTED, temperature = MetricSupport.SUPPORTED,
            currentUnit = unit, currentUnitConfidence = Confidence.CONFIRMED,
            currentSign = sign, currentSignConfidence = Confidence.CONFIRMED,
        )

    fun ctx(unit: CurrentUnit = CurrentUnit.MICROAMPERE, sign: CurrentSign = CurrentSign.STANDARD, scale: Double = 1.0, signConfidence: Confidence = Confidence.CONFIRMED) =
        NormalizationContext(caps(unit, sign), unit, sign, scale, signConfidence)

    fun sample(ts: Long, level: Int, powerW: Double? = 10.0, counter: Int? = null, source: PowerSource = PowerSource.AC, temp: Double = 30.0) = BatterySample(
        timestamp = ts, levelPercent = level,
        status = if (source.isPlugged) ChargeStatus.CHARGING else ChargeStatus.DISCHARGING,
        powerSource = source, voltageMv = 4_000, currentMa = powerW?.let { (it * 250).toInt() },
        powerW = powerW, temperatureC = temp, chargeCounterMah = counter, screenOn = false,
    )
}
