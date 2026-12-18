package io.github.hesoyam.battery.data

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.platform.BatteryReader
import io.github.hesoyam.battery.data.platform.DesignCapacityReader
import io.github.hesoyam.battery.data.provider.NormalizationContext
import io.github.hesoyam.battery.data.provider.SystemProviders
import io.github.hesoyam.battery.model.CurrentUnit
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a physical phone and checks that what the platform reports is read and normalized
 * into physically plausible values. Values are logged under the tag "RealTelemetry".
 */
@RunWith(AndroidJUnit4::class)
class RealDeviceTelemetryTest {
    @get:org.junit.Rule val timeout: org.junit.rules.Timeout = org.junit.rules.Timeout.builder()
        .withTimeout(20, java.util.concurrent.TimeUnit.SECONDS).withLookingForStuckThread(true).build()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val reader = BatteryReader(context)

    @Test fun stickyBroadcastIsReadable() {
        val raw = reader.read()
        assertThat(raw).isNotNull()
        raw!!
        Log.i(TAG, "raw: level=${raw.level}/${raw.scale} V=${raw.voltageExtra} T=${raw.temperatureExtra} I_now=${raw.currentNow} I_avg=${raw.currentAverage} counter=${raw.chargeCounter} energy=${raw.energyCounter} plugged=${raw.plugged} status=${raw.status}")
        assertThat(raw.present).isTrue()
        assertThat(SystemProviders.level(raw).value).isIn(0..100)
        assertThat(SystemProviders.batteryVoltage(raw).value).isIn(2_800..5_000)
        assertThat(SystemProviders.temperature(raw).value).isIn(com.google.common.collect.Range.closed(-10.0, 70.0))
    }

    @Test fun probedCurrentIsPlausible() = runBlocking {
        val caps = CapabilityRepository(context, reader, DesignCapacityReader(context)).reprobe()
        Log.i(TAG, "caps: unit=${caps.currentUnit}/${caps.currentUnitConfidence} sign=${caps.currentSign}/${caps.currentSignConfidence} now=${caps.currentNow} avg=${caps.currentAverage} counter=${caps.chargeCounter} energy=${caps.energyCounter} cycles=${caps.cycleCount} design=${caps.designCapacityMah} (${caps.designCapacitySource})")
        val raw = reader.read()!!
        // Never conclude "unsupported" from a full battery resting on a charger.
        assertThat(caps.currentNow).isNotEqualTo(io.github.hesoyam.battery.model.MetricSupport.UNSUPPORTED)
        val idle = raw.plugged > 0 && (raw.status == android.os.BatteryManager.BATTERY_STATUS_FULL || raw.level >= 99)
        if (raw.currentNow != 0L && !idle) assertThat(caps.currentUnit).isNotEqualTo(CurrentUnit.UNKNOWN)
        val ma = SystemProviders.currentNow(raw, NormalizationContext(caps, caps.currentUnit, caps.currentSign, 1.0, caps.currentSignConfidence)).value
        Log.i(TAG, "normalized current: $ma mA")
        assertThat(ma).isNotNull()
        // A phone battery never sustains more than ~15 A at pack level.
        assertThat(kotlin.math.abs(ma!!)).isLessThan(15_000)
    }

    @Test fun designCapacityIsPlausibleWhenReported() {
        val design = DesignCapacityReader(context).read()
        Log.i(TAG, "design capacity: $design")
        design?.let { assertThat(it.mah).isIn(1_000..20_000) }
    }

    @Test fun currentSeriesIsLogged() {
        val values = (0 until 30).map { Thread.sleep(300); reader.read()!! }
        values.forEach { Log.i(TAG, "series: I_now=${it.currentNow} I_avg=${it.currentAverage} status=${it.status} plugged=${it.plugged} level=${it.level}") }
        assertThat(values).hasSize(30)
    }

    private companion object { const val TAG = "RealTelemetry" }
}
