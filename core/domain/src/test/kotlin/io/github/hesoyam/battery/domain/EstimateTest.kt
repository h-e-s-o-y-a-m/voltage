package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.estimate.RateEstimator
import io.github.hesoyam.battery.domain.estimate.TimeEstimator
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.model.Confidence
import org.junit.Test

class EstimateTest {
    @Test fun `rate by regression`() {
        val pts = (0..10).map { RateEstimator.LevelPoint(it * 60_000L, 50.0 + it) }
        assertThat(RateEstimator.percentPerHour(pts)).isWithin(1e-6).of(60.0)
    }

    @Test fun `rate needs time span and level change`() {
        assertThat(RateEstimator.percentPerHour(listOf(RateEstimator.LevelPoint(0, 50.0), RateEstimator.LevelPoint(60_000, 51.0)))).isNull()
        assertThat(RateEstimator.percentPerHour((0..10).map { RateEstimator.LevelPoint(it * 60_000L, 50.0) })).isNull()
    }

    @Test fun `system estimate wins and is confirmed`() {
        val f = TimeEstimator.timeToFull(50, 1_800_000, 3000, 5000.0, 60.0)!!
        assertThat(f.method).isEqualTo(TimeForecast.Method.SYSTEM)
        assertThat(f.confidence).isEqualTo(Confidence.CONFIRMED)
    }

    @Test fun `current and capacity model accounts for taper`() {
        // 5000 mAh, 2500 mA, from 80 %: 1000 mAh / 2500 mA = 0.4 h
        val f = TimeEstimator.timeToFull(80, null, 2500, 5000.0, null)!!
        assertThat(f.method).isEqualTo(TimeForecast.Method.CURRENT_AND_CAPACITY)
        assertThat(f.millis).isEqualTo(1_440_000)
        // from 60 %: 1000 mAh CC at 2500 (0.4 h) + 1000 mAh CV at 1250 (0.8 h) = 1.2 h
        assertThat(TimeEstimator.timeToFull(60, null, 2500, 5000.0, null)!!.millis).isEqualTo(4_320_000)
    }

    @Test fun `level trend fallback`() {
        val f = TimeEstimator.timeToFull(50, null, null, null, 50.0)!!
        assertThat(f.method).isEqualTo(TimeForecast.Method.LEVEL_TREND)
        assertThat(f.millis).isEqualTo(3_600_000)
    }

    @Test fun `learned curve is used when every band is known`() {
        val bands = (0..19).associateWith { 40.0 }
        val f = TimeEstimator.timeToFull(80, null, null, null, null, bands)!!
        assertThat(f.method).isEqualTo(TimeForecast.Method.LEARNED_CURVE)
        assertThat(f.millis).isEqualTo(1_800_000)
    }

    @Test fun `no data gives no forecast`() {
        assertThat(TimeEstimator.timeToFull(50, null, null, null, null)).isNull()
        assertThat(TimeEstimator.timeToFull(100, 1000, 1000, 1000.0, 10.0)).isNull()
    }

    @Test fun `time to empty from discharge current`() {
        val f = TimeEstimator.timeToEmpty(50, -500, 5000.0, null)!!
        assertThat(f.millis).isEqualTo(5L * 3_600_000)
    }
}
