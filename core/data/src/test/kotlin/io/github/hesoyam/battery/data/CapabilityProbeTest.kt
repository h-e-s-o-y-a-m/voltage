package io.github.hesoyam.battery.data

import android.content.Context
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.platform.BatteryReader
import io.github.hesoyam.battery.data.platform.DesignCapacityReader
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.MetricSupport
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CapabilityProbeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repo = CapabilityRepository(context, BatteryReader(context), DesignCapacityReader(context))
    private val base = DeviceCapabilities.unprobed("t", "t", 35, "generic")

    @Test fun fullOnChargerZerosAreUntestedNotUnsupported() {
        // Seen on Xiaomi 15/17 and Motorola edge 50 fusion at 100 % on a charger.
        val readings = (0 until 8).map {
            Fixtures.raw(ts = it * 500L, level = 100, status = BatteryManager.BATTERY_STATUS_FULL, currentNow = 0, chargeCounter = 5_058_000)
        }
        val caps = repo.analyze(readings, base)
        assertThat(caps.currentNow).isEqualTo(MetricSupport.UNTESTED)
        assertThat(caps.chargeCounter).isEqualTo(MetricSupport.UNTESTED)
        assertThat(caps.currentUnit).isEqualTo(CurrentUnit.UNKNOWN)
    }

    @Test fun zerosWhileDischargingMeanUnsupported() {
        val readings = (0 until 8).map {
            Fixtures.raw(ts = it * 500L, level = 60, status = BatteryManager.BATTERY_STATUS_DISCHARGING, plugged = 0, currentNow = 0)
        }
        assertThat(repo.analyze(readings, base).currentNow).isEqualTo(MetricSupport.UNSUPPORTED)
    }

    @Test fun dischargingMicroampsDetectedWithStandardSign() {
        val readings = (0 until 8).map {
            Fixtures.raw(ts = it * 500L, level = 60, status = BatteryManager.BATTERY_STATUS_DISCHARGING, plugged = 0, currentNow = -350_000L - it * 1_000)
        }
        val caps = repo.analyze(readings, base)
        assertThat(caps.currentNow).isEqualTo(MetricSupport.SUPPORTED)
        assertThat(caps.currentUnit).isEqualTo(CurrentUnit.MICROAMPERE)
        assertThat(caps.currentSign).isEqualTo(CurrentSign.STANDARD)
        assertThat(caps.currentSignConfidence).isEqualTo(Confidence.CONFIRMED)
    }

    @Test fun honorStyleMilliampsDetected() {
        // Honor BVL-N49 reports CURRENT_NOW in mA (e.g. -357) and the charge counter in mAh.
        val readings = (0 until 8).map {
            Fixtures.raw(ts = it * 500L, level = 95, status = BatteryManager.BATTERY_STATUS_DISCHARGING, plugged = 0, currentNow = -357L + it, chargeCounter = 5_121)
        }
        val caps = repo.analyze(readings, base)
        assertThat(caps.currentUnit).isEqualTo(CurrentUnit.MILLIAMPERE)
        assertThat(caps.currentSign).isEqualTo(CurrentSign.STANDARD)
    }

    @Test fun currentThatLooksStaticDuringProbeRecoversOnceItChanges() = runTest {
        // Some gauges refresh slower than the 4 s probe, so all eight probe readings are equal.
        val learner = CapabilityRepository(context, BatteryReader(context), DesignCapacityReader(context))
        val probed = learner.analyze((0 until 8).map { Fixtures.raw(ts = it * 500L, plugged = 0, status = BatteryManager.BATTERY_STATUS_DISCHARGING, currentNow = -350_000) }, base)
        assertThat(probed.currentNow).isEqualTo(MetricSupport.STATIC_VALUE)
        learner.replaceForTest(probed)
        listOf(-350_000L, -420_000L).forEach {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(11))
            learner.learn(Fixtures.raw(plugged = 0, status = BatteryManager.BATTERY_STATUS_DISCHARGING, currentNow = it))
        }
        assertThat(learner.capabilities.value.currentNow).isEqualTo(MetricSupport.SUPPORTED)
    }
}

@RunWith(RobolectricTestRunner::class)
class CapabilityProbeXiaomiTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repo = CapabilityRepository(context, BatteryReader(context), DesignCapacityReader(context))

    @Test fun trickleMicroampsAtFullAreNotMistakenForMilliamps() {
        // Real Xiaomi 15 series at 100 % on a charger: 0, 7000, 8000, 248000 µA.
        val raw = listOf(0L, 7_000, 8_000, 7_000, 248_000, 7_000, 0, 8_000)
        val readings = raw.mapIndexed { i, v -> Fixtures.raw(ts = i * 500L, level = 100, status = BatteryManager.BATTERY_STATUS_FULL, currentNow = v) }
        val caps = repo.analyze(readings, DeviceCapabilities.unprobed("Xiaomi", "24129PN74G", 36, "xiaomi"))
        assertThat(caps.currentUnit).isEqualTo(CurrentUnit.UNKNOWN)
        assertThat(caps.currentNow).isEqualTo(MetricSupport.SUPPORTED)
    }
}
