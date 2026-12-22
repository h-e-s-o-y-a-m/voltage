package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer.Bin
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.domain.insight.InsightEngine
import io.github.hesoyam.battery.domain.insight.InsightType
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.model.SessionStats
import org.junit.Test

class InsightTest {
    private val hour = 3_600_000L

    /** 8 W at every level. */
    private val usual = (0..95 step 5).map { Bin(it.toDouble(), it + 5.0, 8.0, 9.0, 50) }

    private fun window(minutes: Int, sample: (Int) -> BatterySample) = LiveWindow((0..minutes * 6).map(sample))

    private fun live(window: LiveWindow, level: Int, peak: Double? = null, charger: Boolean = false) =
        InsightEngine.live(window, level, true, usual, peak, charger)

    private fun List<Insight>.types() = map { it.type }

    private fun session(from: Int, to: Int, minutes: Long, full: Long = 0, hot: Long = 0, quality: RecordingQuality = RecordingQuality.DETAILED) = ChargingSession(
        id = 1, startTime = 0, endTime = minutes * 60_000, powerSource = PowerSource.AC, quality = quality, chargerProfileId = null,
        stats = SessionStats(
            durationMs = minutes * 60_000, startLevel = from, endLevel = to, avgPowerW = 10.0, maxPowerW = 20.0, minPowerW = 1.0, avgTempC = 30.0, maxTempC = 35.0,
            energyWh = 10.0, chargeMah = 2_500.0, avgRatePercentPerHour = (to - from) / (minutes / 60.0),
            timeAboveTempThresholdMs = hot, timeAtFullMs = full, sampleCount = 100, longestGapMs = 5_000,
        ),
    )

    @Test fun `usual power gives no findings`() {
        assertThat(live(window(5) { sample(it * 10_000L, 50) }, 50)).isEmpty()
    }

    @Test fun `power far from usual is reported in both directions`() {
        val slow = live(window(5) { sample(it * 10_000L, 50, ma = 1_000) }, 50).single()
        assertThat(slow.type).isEqualTo(InsightType.SLOWER_THAN_USUAL)
        assertThat(slow.values.getValue("percent")).isWithin(0.1).of(50.0)
        assertThat(live(window(5) { sample(it * 10_000L, 50, ma = 4_000) }, 50).types()).containsExactly(InsightType.FASTER_THAN_USUAL)
    }

    @Test fun `a short window is not compared with history`() {
        assertThat(live(window(2) { sample(it * 10_000L, 50, ma = 500) }, 50)).isEmpty()
    }

    @Test fun `above 80 percent lower power is taper, not a slow charger`() {
        assertThat(live(window(5) { sample(it * 10_000L, 85, ma = 700) }, 85, peak = 20.0).types()).containsExactly(InsightType.HIGH_LEVEL_TAPER)
    }

    @Test fun `draining on a charger is reported except when full`() {
        val drain = window(1) { sample(it * 10_000L, 50, ma = -300) }
        assertThat(live(drain, 50).types()).contains(InsightType.DISCHARGING_WHILE_PLUGGED)
        assertThat(live(drain, 100).types()).doesNotContain(InsightType.DISCHARGING_WHILE_PLUGGED)
    }

    @Test fun `heating is reported with its size`() {
        val rising = live(window(6) { sample(it * 10_000L, 50, temp = 28.0 + it / 6.0) }, 50).single { it.type == InsightType.TEMPERATURE_RISING }
        assertThat(rising.values.getValue("riseC")).isGreaterThan(3.0)
        assertThat(rising.values.getValue("minutes")).isEqualTo(6.0)
    }

    @Test fun `peak is named only for a chosen charger`() {
        val w = window(1) { sample(it * 10_000L, 50) }
        assertThat(live(w, 50, peak = 27.0, charger = true).single().values).containsEntry("watts", 27.0)
        assertThat(live(w, 50, peak = 27.0)).isEmpty()
    }

    @Test fun `long charging in the heat is found in the history`() {
        val sessions = List(3) { session(20, 90, 120, hot = hour / 2) }
        val hot = InsightEngine.history(sessions, 40.0).single()
        assertThat(hot.type).isEqualTo(InsightType.HOT_CHARGING_HISTORY)
        assertThat(hot.values).containsExactly("hours", 1.5, "thresholdC", 40.0)
    }

    @Test fun `ongoing and basic sessions do not count as history`() {
        val sessions = listOf(session(20, 90, 60), session(20, 90, 60), session(20, 90, 60, quality = RecordingQuality.BASIC), session(20, 90, 60).copy(endTime = null))
        val need = InsightEngine.history(sessions, 40.0).single()
        assertThat(need.type).isEqualTo(InsightType.NEED_MORE_HISTORY)
        assertThat(need.values).containsEntry("have", 2.0)
    }

    @Test fun `window statistics ignore missing values`() {
        val w = LiveWindow((0 until 12).map { sample(it * 1_000L, mv = if (it == 5) null else 4_000, temp = it.toDouble()) }.shuffled())
        assertThat(w.spanMs).isEqualTo(11_000)
        assertThat(w.powerMean()).isWithin(1e-9).of(8.0)
        assertThat(w.powerVariation()).isWithin(1e-9).of(0.0)
        assertThat(w.firstVsLast { it.temperatureC }).isEqualTo(1.5 to 9.5)
        assertThat(w.latest()!!.timestamp).isEqualTo(11_000)
    }

    @Test fun `voltage jumps are counted between neighbours`() {
        assertThat(LiveWindow(listOf(4_000, 4_100, 4_300, 4_310, 4_000).mapIndexed { i, mv -> sample(i * 1_000L, mv = mv) }).voltageJumps()).isEqualTo(2)
    }

    @Test fun `empty window has no statistics`() {
        val w = LiveWindow(emptyList())
        assertThat(w.spanMs).isEqualTo(0)
        assertThat(w.powerMean()).isNull()
        assertThat(w.powerVariation()).isNull()
        assertThat(w.latest()).isNull()
    }
}
