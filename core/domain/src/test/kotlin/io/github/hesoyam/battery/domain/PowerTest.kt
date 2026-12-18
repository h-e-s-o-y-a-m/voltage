package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.power.CurrentNormalizer
import io.github.hesoyam.battery.domain.power.CurrentSignDetector
import io.github.hesoyam.battery.domain.power.CurrentUnitDetector
import io.github.hesoyam.battery.domain.power.PowerMath
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import org.junit.Test

class PowerTest {
    @Test fun `power is voltage times current in watts`() {
        assertThat(PowerMath.powerW(8700, 2850)).isWithin(1e-9).of(24.795)
        assertThat(PowerMath.powerW(4000, -500)).isWithin(1e-9).of(-2.0)
    }

    @Test fun `power is null when an input is missing`() {
        assertThat(PowerMath.powerWOrNull(null, 100)).isNull()
        assertThat(PowerMath.powerWOrNull(4000, null)).isNull()
        assertThat(PowerMath.powerWOrNull(0, 100)).isNull()
    }

    @Test fun `unit conversions`() {
        assertThat(PowerMath.tenthsToCelsius(342)).isWithin(1e-9).of(34.2)
        assertThat(PowerMath.microAmpHoursToMah(4_500_000)).isEqualTo(4500)
        assertThat(PowerMath.nanoWattHoursToWh(17_000_000_000)).isWithin(1e-9).of(17.0)
        assertThat(PowerMath.normalizeBroadcastVoltageMv(4321)).isEqualTo(4321)
        assertThat(PowerMath.normalizeBroadcastVoltageMv(4_321_000)).isEqualTo(4321)
        assertThat(PowerMath.normalizeBroadcastVoltageMv(0)).isNull()
        assertThat(PowerMath.normalizeBroadcastVoltageMv(4)).isNull()
    }

    @Test fun `microamps are converted to milliamps`() {
        assertThat(CurrentNormalizer.toMilliamps(2_850_000, CurrentUnit.MICROAMPERE, CurrentSign.STANDARD)).isEqualTo(2850)
        assertThat(CurrentNormalizer.toMilliamps(-450_500, CurrentUnit.MICROAMPERE, CurrentSign.STANDARD)).isEqualTo(-450)
    }

    @Test fun `milliamp devices and inverted sign are normalized`() {
        assertThat(CurrentNormalizer.toMilliamps(2850, CurrentUnit.MILLIAMPERE, CurrentSign.INVERTED)).isEqualTo(-2850)
        assertThat(CurrentNormalizer.toMilliamps(-1200, CurrentUnit.MILLIAMPERE, CurrentSign.INVERTED)).isEqualTo(1200)
    }

    @Test fun `dual cell scale doubles current`() {
        assertThat(CurrentNormalizer.toMilliamps(3_000_000, CurrentUnit.MICROAMPERE, CurrentSign.STANDARD, 2.0)).isEqualTo(6000)
    }

    @Test fun `sentinels and implausible values become null`() {
        assertThat(CurrentNormalizer.toMilliamps(Int.MIN_VALUE.toLong(), CurrentUnit.MICROAMPERE, CurrentSign.STANDARD)).isNull()
        assertThat(CurrentNormalizer.toMilliamps(Long.MIN_VALUE, CurrentUnit.MICROAMPERE, CurrentSign.STANDARD)).isNull()
        assertThat(CurrentNormalizer.toMilliamps(50_000_000, CurrentUnit.MICROAMPERE, CurrentSign.STANDARD)).isNull()
    }

    @Test fun `unit detector recognises microamps`() {
        val r = CurrentUnitDetector.detect(listOf(-350_000L, -420_000, -390_000, 0, -500_000, -310_000))
        assertThat(r.unit).isEqualTo(CurrentUnit.MICROAMPERE)
    }

    @Test fun `unit detector recognises milliamps`() {
        val r = CurrentUnitDetector.detect(listOf(-350L, -420, -390, -500, -310, 2100))
        assertThat(r.unit).isEqualTo(CurrentUnit.MILLIAMPERE)
    }

    @Test fun `unit detector needs enough samples`() {
        assertThat(CurrentUnitDetector.detect(listOf(0L, 0, -300)).unit).isEqualTo(CurrentUnit.UNKNOWN)
    }

    @Test fun `sign detector finds inverted sign from unplugged samples`() {
        assertThat(CurrentSignDetector.detect(List(10) { 400_000L + it }).sign).isEqualTo(CurrentSign.INVERTED)
        assertThat(CurrentSignDetector.detect(List(10) { -400_000L - it }).sign).isEqualTo(CurrentSign.STANDARD)
    }

    @Test fun `sign detector stays unknown on mixed evidence`() {
        assertThat(CurrentSignDetector.detect(listOf(1L, -1, 1, -1, 1, -1, 1, -1)).sign).isEqualTo(CurrentSign.UNKNOWN)
    }

    @Test fun `integration skips gaps`() {
        val pts = listOf(PowerMath.Point(0, 10.0), PowerMath.Point(3_600_000, 10.0))
        assertThat(PowerMath.integrateHours(pts, maxGapMs = Long.MAX_VALUE)).isWithin(1e-9).of(10.0)
        assertThat(PowerMath.integrateHours(pts, maxGapMs = 60_000)).isWithin(1e-9).of(0.0)
    }
}
