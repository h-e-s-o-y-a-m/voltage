package io.github.hesoyam.battery.domain

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer.Bin
import io.github.hesoyam.battery.domain.diagnostics.CheckId
import io.github.hesoyam.battery.domain.diagnostics.CheckStatus
import io.github.hesoyam.battery.domain.diagnostics.DiagnosticsEngine
import io.github.hesoyam.battery.domain.diagnostics.DiagnosticsReport
import io.github.hesoyam.battery.domain.diagnostics.Recommendation
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.PowerSource
import org.junit.Test

class DiagnosticsTest {
    private val usual = listOf(Bin(50.0, 55.0, 8.0, 9.0, 50))
    private val known = DeviceCapabilities.unprobed("t", "t", 35, "generic").copy(currentUnit = CurrentUnit.MICROAMPERE, currentSign = CurrentSign.STANDARD)

    private fun run(
        seconds: Int = 90, level: Int = 50, source: PowerSource = PowerSource.AC, status: ChargeStatus = ChargeStatus.CHARGING,
        screenOn: Boolean? = false, caps: DeviceCapabilities? = known, sample: (Int) -> BatterySample = { sample(it * 1_000L, level) },
    ) = DiagnosticsEngine.run(LiveWindow((0..seconds).map(sample)), status, source, level, screenOn, usual, caps)

    private operator fun DiagnosticsReport.get(id: CheckId) = checks.single { it.id == id }

    @Test fun `normal charging passes every check once`() {
        val r = run()
        assertThat(r.checks.map { it.id }).containsExactlyElementsIn(CheckId.entries)
        assertThat(r.checks.map { it.status }.toSet()).containsExactly(CheckStatus.OK)
        assertThat(r.overall).isEqualTo(CheckStatus.OK)
        assertThat(r.recommendations).isEmpty()
    }

    @Test fun `speed is not judged before a minute of data`() {
        val r = run(seconds = 30)
        assertThat(r[CheckId.CHARGING_SPEED].status).isEqualTo(CheckStatus.NOT_CHECKED)
        assertThat(r[CheckId.VOLTAGE_STABILITY].status).isEqualTo(CheckStatus.NOT_CHECKED)
    }

    @Test fun `slow charging names the likely reasons first`() {
        val fromUsb = run(source = PowerSource.USB, screenOn = true) { sample(it * 1_000L, ma = 900) }
        assertThat(fromUsb[CheckId.CHARGING_SPEED].status).isEqualTo(CheckStatus.ATTENTION)
        assertThat(fromUsb[CheckId.CHARGING_SPEED].recommendations).containsExactly(Recommendation.CLOSE_HEAVY_APPS, Recommendation.USE_WALL_CHARGER)
        // Nothing else explains it, so another charger is worth a try.
        assertThat(run { sample(it * 1_000L, ma = 900) }[CheckId.CHARGING_SPEED].recommendations).containsExactly(Recommendation.TRY_OTHER_CHARGER_OR_CABLE)
    }

    @Test fun `without history the speed is only stated`() {
        assertThat(run(level = 20)[CheckId.CHARGING_SPEED].status).isEqualTo(CheckStatus.INFO)
    }

    @Test fun `unstable power and voltage ask to check the contact`() {
        val r = run { sample(it * 1_000L, mv = if (it % 20 == 0) 3_700 else 4_000, ma = if (it % 2 == 0) 500 else 3_500) }
        assertThat(r[CheckId.POWER_STABILITY].status).isEqualTo(CheckStatus.ATTENTION)
        assertThat(r[CheckId.VOLTAGE_STABILITY].status).isEqualTo(CheckStatus.ATTENTION)
        assertThat(r.recommendations).contains(Recommendation.CHECK_CABLE_SEATING)
        assertThat(r.recommendations).containsNoDuplicates()
    }

    @Test fun `charging paused by the phone below full is a protection limit`() {
        val r = run(level = 80, status = ChargeStatus.NOT_CHARGING) { sample(it * 1_000L, 80, ma = 0, status = ChargeStatus.NOT_CHARGING) }
        assertThat(r[CheckId.MANUFACTURER_LIMIT].status).isEqualTo(CheckStatus.INFO)
        assertThat(r[CheckId.MANUFACTURER_LIMIT].recommendations).containsExactly(Recommendation.CHECK_CHARGING_PROTECTION_SETTING)
    }

    @Test fun `unknown units are named as a data limitation`() {
        val caps = DeviceCapabilities.unprobed("t", "t", 35, "generic")
        assertThat(run(caps = caps)[CheckId.DATA_QUALITY].status).isEqualTo(CheckStatus.INFO)
        assertThat(run(caps = null)[CheckId.DATA_QUALITY].status).isEqualTo(CheckStatus.NOT_CHECKED)
    }
}
