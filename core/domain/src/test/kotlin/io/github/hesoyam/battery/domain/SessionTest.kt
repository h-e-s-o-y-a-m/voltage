package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.session.SessionBoundaryPolicy
import io.github.hesoyam.battery.domain.session.SessionStatsCalculator
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.PowerSource
import org.junit.Test

class SessionTest {
    private val policy = SessionBoundaryPolicy()

    @Test fun `first plug starts a session`() {
        assertThat(policy.onPlugged(1000, PowerSource.AC, null)).isEqualTo(SessionBoundaryPolicy.Decision.StartNew)
    }

    @Test fun `brief unplug of same source resumes`() {
        val last = SessionBoundaryPolicy.LastSession(7, endTime = 10_000, source = PowerSource.AC)
        assertThat(policy.onPlugged(25_000, PowerSource.AC, last)).isEqualTo(SessionBoundaryPolicy.Decision.Resume(7))
    }

    @Test fun `long unplug or other source starts new`() {
        val last = SessionBoundaryPolicy.LastSession(7, endTime = 10_000, source = PowerSource.AC)
        assertThat(policy.onPlugged(100_000, PowerSource.AC, last)).isEqualTo(SessionBoundaryPolicy.Decision.StartNew)
        assertThat(policy.onPlugged(15_000, PowerSource.WIRELESS, last)).isEqualTo(SessionBoundaryPolicy.Decision.StartNew)
    }

    @Test fun `open session is resumed after process restart`() {
        val last = SessionBoundaryPolicy.LastSession(3, endTime = null, source = PowerSource.USB)
        assertThat(policy.onPlugged(999_999, PowerSource.AC, last)).isEqualTo(SessionBoundaryPolicy.Decision.Resume(3))
    }

    @Test fun `stats from a constant one hour session`() {
        val samples = (0..360).map { i -> sample(t = i * 10_000L, level = 20 + i / 6, mv = 4000, ma = 2500, temp = if (i < 180) 30.0 else 41.0) }
        val s = SessionStatsCalculator.calculate(samples, 0, 3_600_000, 20, 80, tempThresholdC = 40.0)
        assertThat(s.avgPowerW).isWithin(1e-6).of(10.0)
        assertThat(s.maxPowerW).isWithin(1e-6).of(10.0)
        assertThat(s.energyWh).isWithin(1e-6).of(10.0)
        assertThat(s.chargeMah).isWithin(1e-6).of(2500.0)
        assertThat(s.avgRatePercentPerHour).isWithin(1e-6).of(60.0)
        assertThat(s.maxTempC).isEqualTo(41.0)
        assertThat(s.timeAboveTempThresholdMs).isEqualTo(1_800_000)
        assertThat(s.longestGapMs).isEqualTo(10_000)
    }

    @Test fun `charge counter delta is preferred over current integration`() {
        val samples = listOf(sample(0, counter = 1000), sample(60_000, counter = 1100))
        val s = SessionStatsCalculator.calculate(samples, 0, 60_000, 50, 52)
        assertThat(s.chargeMah).isEqualTo(100.0)
    }

    @Test fun `negative power is excluded from charging stats`() {
        val samples = listOf(sample(0, ma = -500), sample(10_000, ma = 1000), sample(20_000, ma = 1000))
        val s = SessionStatsCalculator.calculate(samples, 0, 20_000, 50, 50)
        assertThat(s.minPowerW).isWithin(1e-9).of(4.0)
    }

    @Test fun `time at full is counted`() {
        val samples = (0..10).map { sample(it * 60_000L, level = 100, status = ChargeStatus.FULL) }
        val s = SessionStatsCalculator.calculate(samples, 0, 600_000, 100, 100)
        assertThat(s.timeAtFullMs).isEqualTo(600_000)
    }

    @Test fun `no samples yields null averages`() {
        val s = SessionStatsCalculator.calculate(emptyList(), 0, 600_000, 30, 40)
        assertThat(s.avgPowerW).isNull()
        assertThat(s.energyWh).isNull()
        assertThat(s.longestGapMs).isEqualTo(600_000)
    }
}
