package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.analytics.HistoryAnalytics
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.diagnostics.CheckId
import io.github.hesoyam.battery.domain.diagnostics.CheckStatus
import io.github.hesoyam.battery.domain.diagnostics.DiagnosticsEngine
import io.github.hesoyam.battery.domain.diagnostics.Recommendation
import io.github.hesoyam.battery.domain.estimate.TimeEstimator
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.domain.insight.InsightEngine
import io.github.hesoyam.battery.domain.insight.InsightType
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.model.SessionStats
import org.junit.Test

class AnalyticsTest {
    private fun session(id: Long, rate: Double, avgP: Double, maxP: Double, charger: Long? = null, full: Long = 0, start: Int = 20, end: Int = 80) =
        ChargingSession(id, 0, 3_600_000, PowerSource.AC, RecordingQuality.DETAILED, charger,
            SessionStats(3_600_000, start, end, avgP, maxP, 1.0, 30.0, 35.0, 10.0, 2000.0, rate, 0, full, 100, 10_000))

    @Test fun `summary finds fastest and slowest`() {
        val s = HistoryAnalytics.summarize(listOf(session(1, 30.0, 8.0, 12.0), session(2, 60.0, 15.0, 25.0), session(3, 45.0, 10.0, 18.0)))
        assertThat(s.fastest!!.id).isEqualTo(2)
        assertThat(s.slowest!!.id).isEqualTo(1)
        assertThat(s.maxPowerW).isEqualTo(25.0)
        assertThat(s.averagePowerW).isWithin(1e-9).of(11.0)
    }

    @Test fun `comparison computes relative differences`() {
        val c = HistoryAnalytics.compare(session(1, 30.0, 10.0, 20.0), session(2, 45.0, 15.0, 20.0))
        assertThat(c.rateDiffPercent).isWithin(1e-9).of(50.0)
        assertThat(c.avgPowerDiffPercent).isWithin(1e-9).of(50.0)
        assertThat(c.maxPowerDiffPercent).isWithin(1e-9).of(0.0)
    }

    @Test fun `charger comparison groups by profile`() {
        val p1 = ChargerProfile(1, "65W GaN", 0)
        val p2 = ChargerProfile(2, "Laptop USB", 0)
        val r = HistoryAnalytics.byCharger(listOf(session(1, 60.0, 20.0, 30.0, 1), session(2, 20.0, 4.0, 5.0, 2), session(3, 55.0, 18.0, 28.0, 1)), listOf(p1, p2))
        assertThat(r.first().profile).isEqualTo(p1)
        assertThat(r.first().sessions).isEqualTo(2)
    }

    @Test fun `power curve bins by level`() {
        val samples = (0..99).map { sample(it * 1000L, level = it, ma = if (it < 80) 5000 else 1000) }
        val curve = PowerCurveAnalyzer.byLevel(samples)
        assertThat(curve).hasSize(20)
        assertThat(PowerCurveAnalyzer.typicalAt(10, curve)).isWithin(1e-9).of(20.0)
        assertThat(PowerCurveAnalyzer.typicalAt(90, curve)).isWithin(1e-9).of(4.0)
    }

    @Test fun `one long slow charge does not outweigh fast ones`() {
        fun session(seconds: Int, ma: Int) = (0 until seconds).map { sample(it * 1000L, level = 50 + it * 5 / seconds, ma = ma) }
        val fast = List(3) { session(60, 10_000) }
        val slow = session(3_000, 1_500)
        assertThat(PowerCurveAnalyzer.typicalAt(52, PowerCurveAnalyzer.byLevelAcross(fast + listOf(slow)))).isWithin(1e-9).of(40.0)
    }

    @Test fun `power per level averages charging samples only`() {
        val samples = listOf(sample(0, level = 41, ma = 5000), sample(1000, level = 40, ma = 5000), sample(2000, level = 40, ma = 2500), sample(3000, level = 40, ma = -500))
        val curve = PowerCurveAnalyzer.perLevel(samples)
        assertThat(curve.map { it.level }).containsExactly(40, 41).inOrder()
        assertThat(curve[0].powerW).isWithin(1e-9).of(15.0)
    }

    @Test fun `rate per level band from sessions`() {
        val session = (0..120).map { sample(it * 60_000L, level = 20 + it / 2) } // 30 %/h
        val bands = PowerCurveAnalyzer.ratePerLevelBand(listOf(session, session))
        assertThat(bands[5]).isWithin(1e-6).of(30.0)
    }

    @Test fun `full charges teach every band up to 100 percent`() {
        val session = (0..160).map { sample(it * 60_000L, level = 20 + it / 2) } // 30 %/h, reaches 100 %
        val bands = PowerCurveAnalyzer.ratePerLevelBand(listOf(session, session))
        assertThat(bands[19]).isWithin(1e-6).of(30.0)
        val forecast = TimeEstimator.timeToFull(50, null, null, null, null, bands)
        assertThat(forecast!!.method).isEqualTo(TimeForecast.Method.LEARNED_CURVE)
    }

    @Test fun `thermal slowdown insight`() {
        val samples = (0..60).map { i -> sample(i * 10_000L, level = 40, ma = 5000 - i * 50, temp = 35.0 + i * 0.1) }
        val insights = InsightEngine.live(LiveWindow(samples), 40, true, emptyList(), 20.0, false)
        assertThat(insights.map { it.type }).contains(InsightType.THERMAL_SLOWDOWN)
        assertThat(insights.map { it.type }).contains(InsightType.TEMPERATURE_RISING)
    }

    @Test fun `no live insights when unplugged`() {
        val samples = (0..60).map { i -> sample(i * 10_000L, source = PowerSource.NONE, status = ChargeStatus.DISCHARGING) }
        assertThat(InsightEngine.live(LiveWindow(samples), 40, false, emptyList(), null, false)).isEmpty()
    }

    @Test fun `history insights need enough sessions`() {
        val r = InsightEngine.history(listOf(session(1, 30.0, 8.0, 12.0)), 40.0)
        assertThat(r.single().type).isEqualTo(InsightType.NEED_MORE_HISTORY)
    }

    @Test fun `long full hold is detected`() {
        val r = InsightEngine.history((1L..3L).map { session(it, 30.0, 8.0, 12.0, full = 3 * 3_600_000L) }, 40.0)
        assertThat(r.map { it.type }).contains(InsightType.LONG_FULL_HOLD)
    }

    @Test fun `diagnostics flag heat and never blame cable without evidence`() {
        val samples = (0..30).map { i -> sample(i * 5_000L, level = 40, ma = 1000, temp = 46.0) }
        val r = DiagnosticsEngine.run(LiveWindow(samples), ChargeStatus.CHARGING, PowerSource.AC, 40, false, emptyList(), null)
        assertThat(r.checks.first { it.id == CheckId.TEMPERATURE }.status).isEqualTo(CheckStatus.PROBLEM)
        assertThat(r.recommendations).contains(Recommendation.LET_DEVICE_COOL)
        assertThat(r.recommendations).doesNotContain(Recommendation.TRY_OTHER_CHARGER_OR_CABLE)
    }

    @Test fun `diagnostics detect discharge while plugged`() {
        val samples = (0..30).map { i -> sample(i * 5_000L, level = 40, ma = -400) }
        val r = DiagnosticsEngine.run(LiveWindow(samples), ChargeStatus.CHARGING, PowerSource.USB, 40, true, emptyList(), null)
        assertThat(r.checks.first { it.id == CheckId.DEVICE_LOAD }.status).isEqualTo(CheckStatus.PROBLEM)
    }

    @Test fun `diagnostics not checked while unplugged`() {
        val r = DiagnosticsEngine.run(LiveWindow(emptyList()), ChargeStatus.DISCHARGING, PowerSource.NONE, 40, true, emptyList(), null)
        assertThat(r.checks.filter { it.id != CheckId.DATA_QUALITY }.all { it.status == CheckStatus.NOT_CHECKED }).isTrue()
    }
}
