package io.github.hesoyam.battery.feature.lab

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.Measurement
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.missingText

@Composable
fun DeviceInfoScreen(onBack: () -> Unit, vm: LabViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(Unit) {
        vm.onVisible()
        onStopOrDispose { vm.onHidden() }
    }
    val p = AppTheme.palette
    ScreenList(title = stringResource(R.string.dev_title), onBack = onBack) {
        item(key = "device") {
            Section(title = stringResource(R.string.dev_device)) {
                ValueRow(stringResource(R.string.dev_manufacturer), Build.MANUFACTURER)
                ValueRow(stringResource(R.string.dev_model), "${Build.MODEL} (${Build.DEVICE})")
                ValueRow(stringResource(R.string.dev_android), Build.VERSION.RELEASE)
                ValueRow(stringResource(R.string.dev_api), Build.VERSION.SDK_INT.toString())
                ValueRow(stringResource(R.string.lab_oem), state.adapter?.vendor ?: "—")
            }
        }
        val snap = state.reading?.snapshot ?: return@ScreenList
        item(key = "battery") {
            Section(title = stringResource(R.string.dev_battery)) {
                MeasurementRow(stringResource(R.string.dev_level), snap.levelPercent) { "$it %" }
                ValueRow(stringResource(R.string.dev_status), stringResource(snap.status.labelRes()))
                ValueRow(stringResource(R.string.dev_source), stringResource(snap.powerSource.label()))
                ValueRow(stringResource(R.string.dev_health), stringResource(snap.systemHealth.label()))
                MeasurementRow(stringResource(R.string.dev_technology), snap.technology) { it }
                ValueRow(
                    stringResource(R.string.dev_capacity),
                    state.design?.let { "${Fmt.mah(it.mah.toDouble())} ${Fmt.u.mah}" } ?: stringResource(R.string.not_available),
                    detail = state.design?.let { stringResource(it.source.label()) },
                )
                MeasurementRow(stringResource(R.string.dev_voltage), snap.batteryVoltageMv) { "${Fmt.volts(it)} ${Fmt.u.v}" }
                MeasurementRow(stringResource(R.string.dev_current_now), snap.batteryCurrentMa) { "${Fmt.ma(it)} ${Fmt.u.ma}" }
                MeasurementRow(stringResource(R.string.dev_current_avg), snap.batteryCurrentAverageMa) { "${Fmt.ma(it)} ${Fmt.u.ma}" }
                MeasurementRow(stringResource(R.string.dev_temperature), snap.temperatureC) { "${Fmt.temp(it)} ${Fmt.u.c}" }
                MeasurementRow(stringResource(R.string.dev_charge_counter), snap.chargeCounterMah) { "${Fmt.ma(it)} ${Fmt.u.mah}" }
                MeasurementRow(stringResource(R.string.dev_energy), snap.energyCounterWh) { "${Fmt.d(it, 2)} ${Fmt.u.wh}" }
                MeasurementRow(stringResource(R.string.dev_cycles), snap.cycleCount) { it.toString() }
                MeasurementRow(stringResource(R.string.dev_max_charger_current), snap.chargerMaxCurrentMa) { "${Fmt.ma(it)} ${Fmt.u.ma}" }
                MeasurementRow(stringResource(R.string.dev_max_charger_voltage), snap.chargerMaxVoltageMv) { "${Fmt.volts(it)} ${Fmt.u.v}" }
                val ttf = snap.systemChargeTimeRemainingMs
                ValueRow(
                    stringResource(R.string.dev_charge_time),
                    ttf.value?.let { durationText(it) } ?: ttf.missingText(),
                    valueColor = if (ttf.value == null) p.textSecondary else p.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun <T> MeasurementRow(label: String, m: Measurement<T>, format: (T) -> String = { it.toString() }) {
    val p = AppTheme.palette
    val v = m.value
    ValueRow(
        label,
        if (v != null) format(v) else m.missingText(),
        detail = if (v != null) stringResource(m.source.label()) + " · " + stringResource(m.confidence.label()) else null,
        valueColor = if (v == null) p.textSecondary else p.textPrimary,
    )
}

private fun ChargeStatus.labelRes(): Int = when (this) {
    ChargeStatus.CHARGING -> R.string.state_charging
    ChargeStatus.DISCHARGING -> R.string.state_discharging
    ChargeStatus.FULL -> R.string.state_full
    ChargeStatus.NOT_CHARGING -> R.string.state_not_charging
    ChargeStatus.UNKNOWN -> R.string.state_unknown
}
