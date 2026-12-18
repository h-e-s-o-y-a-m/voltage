package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.health.CapacityEstimator
import io.github.hesoyam.battery.domain.health.HealthCalculator
import io.github.hesoyam.battery.domain.health.ReliabilityLevel
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.CapacityMethod
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.model.SessionStats
import org.junit.Test

class HealthTest {
    private fun session(delta: Int, charge: Double?, quality: RecordingQuality = RecordingQuality.DETAILED, gap: Long = 10_000, temp: Double = 30.0) =
        ChargingSession(
            id = 1, startTime = 0, endTime = 3_600_000, powerSource = PowerSource.AC, quality = quality, chargerProfileId = null,
            stats = SessionStats(3_600_000, 20, 20 + delta, 10.0, 15.0, 5.0, temp, temp + 3, 10.0, charge, delta.toDouble(), 0, 0, 100, gap),
        )

    @Test fun `capacity from charge over level delta`() {
        val e = CapacityEstimator().estimate(session(50, 2400.0), usedChargeCounter = true)!!
        assertThat(e.capacityMah).isWithin(1e-6).of(4800.0)
        assertThat(e.method).isEqualTo(CapacityMethod.CHARGE_COUNTER_DELTA)
    }

    @Test fun `unqualified sessions are rejected`() {
        val est = CapacityEstimator()
        assertThat(est.estimate(session(10, 500.0), true)).isNull()
        assertThat(est.estimate(session(50, 2400.0, RecordingQuality.BASIC), true)).isNull()
        assertThat(est.estimate(session(50, 2400.0, gap = 600_000), true)).isNull()
        assertThat(est.estimate(session(50, null), true)).isNull()
        assertThat(est.estimate(session(50, 2400.0, temp = 48.0), true)).isNull()
    }

    private fun est(mah: Double, t: Long = 0) = CapacityEstimate(t, null, mah, CapacityMethod.CHARGE_COUNTER_DELTA, 50, 30.0, 1.0)

    @Test fun `health needs at least three estimates`() {
        val h = HealthCalculator.assess(listOf(est(4500.0), est(4600.0)), 5000)
        assertThat(h.level).isEqualTo(ReliabilityLevel.INSUFFICIENT)
        assertThat(h.healthPercent).isNull()
    }

    @Test fun `health is median over design`() {
        val h = HealthCalculator.assess(listOf(est(4400.0), est(4500.0), est(4600.0)), 5000)
        assertThat(h.estimatedCapacityMah).isEqualTo(4500.0)
        assertThat(h.healthPercent).isWithin(1e-6).of(90.0)
        assertThat(h.level).isEqualTo(ReliabilityLevel.LOW)
    }

    @Test fun `health without design capacity has no percent`() {
        val h = HealthCalculator.assess(listOf(est(4400.0), est(4500.0), est(4600.0)), null)
        assertThat(h.healthPercent).isNull()
        assertThat(h.estimatedCapacityMah).isEqualTo(4500.0)
    }

    @Test fun `degradation trend over a year`() {
        val day = 86_400_000L
        val list = (0..6).map { est(5000.0 - it * 50.0, it * 60 * day) } // -50 mAh per 60 days
        val rate = HealthCalculator.degradationPerYear(list, 5000)!!
        assertThat(rate).isWithin(0.01).of(-50.0 / 5000 * 100 * 365 / 60)
    }

    @Test fun `degradation needs long span`() {
        assertThat(HealthCalculator.degradationPerYear((0..6).map { est(5000.0, it * 1000L) }, 5000)).isNull()
    }
}
