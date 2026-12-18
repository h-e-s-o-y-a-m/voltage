package io.github.hesoyam.battery.data

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.provider.SystemProviders
import io.github.hesoyam.battery.model.Availability
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.PowerSource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemProvidersTest {
    private val p = SystemProviders

    @Test fun microampsAreConvertedToMilliamps() {
        val m = p.currentNow(Fixtures.raw(currentNow = 2_345_000), Fixtures.ctx())
        assertThat(m.value).isEqualTo(2_345)
        assertThat(m.confidence).isEqualTo(Confidence.CONFIRMED)
    }

    @Test fun milliampDevicesAreNotDividedAgain() {
        assertThat(p.currentNow(Fixtures.raw(currentNow = 2_345), Fixtures.ctx(unit = CurrentUnit.MILLIAMPERE)).value).isEqualTo(2_345)
    }

    @Test fun invertedSignIsFlipped() {
        assertThat(p.currentNow(Fixtures.raw(currentNow = -1_000_000), Fixtures.ctx(sign = CurrentSign.INVERTED)).value).isEqualTo(1_000)
    }

    @Test fun dualCellScaleDoublesCurrent() {
        assertThat(p.currentNow(Fixtures.raw(currentNow = 1_000_000), Fixtures.ctx(scale = 2.0)).value).isEqualTo(2_000)
    }

    @Test fun unprovenSignIsOnlyEstimated() {
        val m = p.currentNow(Fixtures.raw(), Fixtures.ctx(signConfidence = Confidence.POSSIBLE))
        assertThat(m.confidence).isEqualTo(Confidence.ESTIMATED)
    }

    @Test fun sentinelCurrentIsNotSupportedNotZero() {
        val m = p.currentNow(Fixtures.raw(currentNow = Long.MIN_VALUE), Fixtures.ctx())
        assertThat(m.value).isNull()
        assertThat(m.availability).isEqualTo(Availability.NOT_SUPPORTED)
    }

    @Test fun zeroAverageCurrentMeansUnsupported() {
        assertThat(p.currentAverage(Fixtures.raw(currentAverage = 0), Fixtures.ctx()).value).isNull()
    }

    @Test fun voltageAndTemperatureAreParsed() {
        assertThat(p.batteryVoltage(Fixtures.raw(voltage = 4_123)).value).isEqualTo(4_123)
        assertThat(p.temperature(Fixtures.raw(temperature = 312)).value).isWithin(1e-9).of(31.2)
    }

    @Test fun missingTemperatureIsNotReportedAsZero() {
        assertThat(p.temperature(Fixtures.raw(temperature = 0)).value).isNull()
    }

    @Test fun chargeCounterInMicroampHours() {
        assertThat(p.chargeCounter(Fixtures.raw(chargeCounter = 3_000_000), Fixtures.ctx()).value).isEqualTo(3_000)
    }

    @Test fun statusAndSourceMapping() {
        assertThat(p.status(Fixtures.raw(status = android.os.BatteryManager.BATTERY_STATUS_FULL))).isEqualTo(ChargeStatus.FULL)
        assertThat(p.source(Fixtures.raw(plugged = 0))).isEqualTo(PowerSource.NONE)
        assertThat(p.source(Fixtures.raw(plugged = android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS))).isEqualTo(PowerSource.WIRELESS)
    }

    @Test fun levelUsesScale() {
        assertThat(p.level(Fixtures.raw(level = 73)).value).isEqualTo(73)
    }
}
