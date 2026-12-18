package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.power.ChargingClassifier
import io.github.hesoyam.battery.model.Availability
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.ChargingState
import io.github.hesoyam.battery.model.ClassificationReason
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.InputPower
import io.github.hesoyam.battery.model.MeasureUnit
import io.github.hesoyam.battery.model.Measurement
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.SystemBatteryHealth
import org.junit.Test

class ClassifierTest {
    private fun <T : Any> m(v: T?, u: MeasureUnit): Measurement<T> =
        if (v == null) Measurement.missing<T>(u, 0, DataSource.BATTERY_MANAGER) else Measurement.available(v, u, 0, DataSource.BATTERY_MANAGER)

    private fun snap(
        status: ChargeStatus = ChargeStatus.CHARGING,
        source: PowerSource = PowerSource.AC,
        level: Int = 50,
        powerW: Double? = 10.0,
        maxV: Int? = null,
        oemFast: Boolean? = null,
    ) = BatterySnapshot(
        timestamp = 0, levelPercent = m(level, MeasureUnit.PERCENT), status = status, powerSource = source,
        systemHealth = SystemBatteryHealth.GOOD, technology = m("Li-ion", MeasureUnit.NONE),
        batteryVoltageMv = m(4000, MeasureUnit.MILLIVOLT), batteryCurrentMa = m(2000, MeasureUnit.MILLIAMPERE),
        batteryCurrentAverageMa = m(null, MeasureUnit.MILLIAMPERE), batteryPowerW = m(powerW, MeasureUnit.WATT),
        temperatureC = m(30.0, MeasureUnit.CELSIUS), chargeCounterMah = m(null, MeasureUnit.MILLIAMPERE_HOUR),
        energyCounterWh = m(null, MeasureUnit.WATT_HOUR), cycleCount = m(null, MeasureUnit.COUNT),
        systemChargeTimeRemainingMs = m(null, MeasureUnit.MILLISECONDS), chargerMaxCurrentMa = m(null, MeasureUnit.MILLIAMPERE),
        chargerMaxVoltageMv = m(maxV, MeasureUnit.MILLIVOLT), oemFastCharge = m(oemFast, MeasureUnit.NONE), input = InputPower.unavailable(0),
    )

    @Test fun `system statuses map directly`() {
        assertThat(ChargingClassifier.classify(snap(status = ChargeStatus.FULL)).state).isEqualTo(ChargingState.FULL)
        assertThat(ChargingClassifier.classify(snap(status = ChargeStatus.DISCHARGING, source = PowerSource.NONE)).state).isEqualTo(ChargingState.DISCHARGING)
        assertThat(ChargingClassifier.classify(snap(status = ChargeStatus.NOT_CHARGING)).state).isEqualTo(ChargingState.NOT_CHARGING)
    }

    @Test fun `moderate power is plain charging, not fast`() {
        val c = ChargingClassifier.classify(snap(powerW = 12.0))
        assertThat(c.state).isEqualTo(ChargingState.CHARGING)
    }

    @Test fun `above usb-c default ceiling is fast and estimated`() {
        val c = ChargingClassifier.classify(snap(powerW = 24.8))
        assertThat(c.state).isEqualTo(ChargingState.FAST_CHARGING)
        assertThat(c.reason).isEqualTo(ClassificationReason.ABOVE_USB_C_DEFAULT_CEILING)
        assertThat(c.confidence).isEqualTo(Confidence.ESTIMATED)
    }

    @Test fun `oem flag is confirmed fast`() {
        val c = ChargingClassifier.classify(snap(powerW = 5.0, oemFast = true))
        assertThat(c.state).isEqualTo(ChargingState.FAST_CHARGING)
        assertThat(c.confidence).isEqualTo(Confidence.CONFIRMED)
    }

    @Test fun `negotiated voltage means fast`() {
        val c = ChargingClassifier.classify(snap(powerW = 8.0, maxV = 9000))
        assertThat(c.reason).isEqualTo(ClassificationReason.NEGOTIATED_HIGH_VOLTAGE)
    }

    @Test fun `weak usb port below 80 percent is slow`() {
        val c = ChargingClassifier.classify(snap(source = PowerSource.USB, powerW = 2.0, level = 40))
        assertThat(c.state).isEqualTo(ChargingState.SLOW_CHARGING)
    }

    @Test fun `taper above 80 percent is never called slow`() {
        val c = ChargingClassifier.classify(snap(source = PowerSource.USB, powerW = 1.0, level = 92), typicalPowerAtLevelW = 20.0)
        assertThat(c.state).isEqualTo(ChargingState.CHARGING)
    }

    @Test fun `far below device typical is possibly slow`() {
        val c = ChargingClassifier.classify(snap(powerW = 6.0, level = 40), typicalPowerAtLevelW = 20.0)
        assertThat(c.state).isEqualTo(ChargingState.SLOW_CHARGING)
        assertThat(c.confidence).isEqualTo(Confidence.POSSIBLE)
    }

    @Test fun `wireless is reported`() {
        assertThat(ChargingClassifier.classify(snap(source = PowerSource.WIRELESS)).state).isEqualTo(ChargingState.WIRELESS_CHARGING)
    }

    @Test fun `power unavailable does not invent fast`() {
        val c = ChargingClassifier.classify(snap(powerW = null))
        assertThat(c.state).isEqualTo(ChargingState.CHARGING)
        assertThat(m<Int>(null, MeasureUnit.WATT).availability).isEqualTo(Availability.NOT_SUPPORTED)
    }
}
