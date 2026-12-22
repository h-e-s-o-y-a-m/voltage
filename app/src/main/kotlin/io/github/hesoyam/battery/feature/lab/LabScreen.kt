package io.github.hesoyam.battery.feature.lab

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.GroupPanel
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.KeyValueRow
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.MetricSupport
import io.github.hesoyam.battery.privileged.ShizukuManager
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.NavRow
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.SwitchRow
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.label

@Composable
fun LabScreen(
    onOpenDevice: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenChargers: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenSettings: () -> Unit,
    vm: LabViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    LifecycleStartEffect(Unit) {
        vm.onVisible()
        onStopOrDispose { vm.onHidden() }
    }
    var showExtras by remember { mutableStateOf(false) }
    ScreenList(title = stringResource(R.string.lab_title)) {
        item(key = "intro") { Text(stringResource(R.string.lab_intro), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary) }
        item(key = "tools") {
            GroupPanel {
                NavRow(stringResource(R.string.lab_live), onOpenLive, icon = Icons.AutoMirrored.Rounded.ShowChart)
                NavRow(stringResource(R.string.lab_analyzer), onOpenAnalyzer, icon = Icons.Rounded.BarChart)
                NavRow(stringResource(R.string.lab_chargers), onOpenChargers, icon = Icons.Rounded.ElectricalServices)
                NavRow(stringResource(R.string.lab_diagnostics), onOpenDiagnostics, icon = Icons.Rounded.Troubleshoot)
                NavRow(stringResource(R.string.lab_device), onOpenDevice, icon = Icons.Rounded.PhoneAndroid)
                NavRow(stringResource(R.string.lab_export), onOpenSettings, icon = Icons.Rounded.FileDownload)
            }
        }
        val r = state.reading
        if (r != null) {
            item(key = "raw") {
                val raw = r.raw
                val snap = r.snapshot
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.lab_raw))
                    Text(stringResource(R.string.lab_raw_hint), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                    Spacer(Modifier.height(6.dp))
                    KeyValueRow("BATTERY_PROPERTY_CURRENT_NOW", rawText(raw.currentNow), mono = true, detail = stringResource(R.string.lab_normalized) + ": " + (snap.batteryCurrentMa.value?.let { "${Fmt.ma(it)} ${Fmt.u.ma}" } ?: "—"))
                    Hairline()
                    KeyValueRow("BATTERY_PROPERTY_CURRENT_AVERAGE", rawText(raw.currentAverage), mono = true)
                    Hairline()
                    KeyValueRow("BATTERY_PROPERTY_CHARGE_COUNTER", rawText(raw.chargeCounter.toLong()), mono = true)
                    Hairline()
                    KeyValueRow("BATTERY_PROPERTY_ENERGY_COUNTER", rawText(raw.energyCounter), mono = true)
                    Hairline()
                    KeyValueRow("BATTERY_PROPERTY_CAPACITY", rawText(raw.capacityProperty.toLong()), mono = true)
                    Hairline()
                    KeyValueRow("EXTRA_VOLTAGE", raw.voltageExtra.toString(), mono = true)
                    Hairline()
                    KeyValueRow("EXTRA_TEMPERATURE", raw.temperatureExtra.toString(), mono = true)
                    Hairline()
                    KeyValueRow("EXTRA_LEVEL / SCALE", "${raw.level} / ${raw.scale}", mono = true)
                    Hairline()
                    KeyValueRow("EXTRA_PLUGGED / STATUS", "${raw.plugged} / ${raw.status}", mono = true)
                    Hairline()
                    KeyValueRow("max_charging_current / voltage", "${raw.maxChargingCurrentExtra ?: "—"} / ${raw.maxChargingVoltageExtra ?: "—"}", mono = true)
                    Hairline()
                    KeyValueRow("computeChargeTimeRemaining()", raw.chargeTimeRemainingMs.toString(), mono = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { showExtras = !showExtras }) { Text(stringResource(R.string.lab_extras)) }
                    if (showExtras) {
                        raw.allExtras.forEach { (k, v) -> KeyValueRow(k, v, mono = true) }
                    }
                }
            }
        }
        state.caps?.let { c ->
            item(key = "caps") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.lab_capabilities))
                    KeyValueRow(
                        stringResource(R.string.lab_cap_unit),
                        stringResource(when (c.currentUnit) { CurrentUnit.MICROAMPERE -> R.string.lab_unit_ua; CurrentUnit.MILLIAMPERE -> R.string.lab_unit_ma; CurrentUnit.UNKNOWN -> R.string.lab_unit_unknown }),
                        detail = stringResource(c.currentUnitConfidence.label()),
                    )
                    Hairline()
                    KeyValueRow(
                        stringResource(R.string.lab_cap_sign),
                        stringResource(when (c.currentSign) { CurrentSign.STANDARD -> R.string.lab_sign_standard; CurrentSign.INVERTED -> R.string.lab_sign_inverted; CurrentSign.UNKNOWN -> R.string.lab_sign_unknown }),
                        detail = stringResource(c.currentSignConfidence.label()),
                    )
                    Hairline()
                    listOf(
                        R.string.dev_current_now to c.currentNow, R.string.dev_current_avg to c.currentAverage, R.string.dev_charge_counter to c.chargeCounter,
                        R.string.dev_energy to c.energyCounter, R.string.dev_voltage to c.voltage, R.string.dev_temperature to c.temperature,
                        R.string.dev_cycles to c.cycleCount, R.string.dev_charge_time to c.chargeTimeRemaining, R.string.dev_max_charger_current to c.chargerMaxValues,
                    ).forEach { (label, support) ->
                        KeyValueRow(stringResource(label), stringResource(support.label()), valueColor = if (support == MetricSupport.SUPPORTED) p.normal else p.textTertiary)
                    }
                    Hairline()
                    KeyValueRow(stringResource(R.string.lab_oem), state.adapter?.vendor ?: "—")
                    if (state.adapter?.mayHaveDualCellPacks == true) {
                        Text(stringResource(R.string.lab_dual_cell_hint), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = vm::reprobe) { Text(stringResource(R.string.lab_reprobe)) }
                }
            }
        }
        item(key = "recording") {
            GroupPanel {
                SwitchRow(stringResource(R.string.lab_high_res), stringResource(R.string.lab_high_res_body), state.settings.highResolutionRecording, vm::setHighRes)
                Hairline(Modifier.padding(horizontal = Space.panel))
                SwitchRow(stringResource(R.string.lab_wakelock), stringResource(R.string.lab_wakelock_body), state.settings.wakeLockWhileCharging, vm::setWakeLock)
            }
        }
        item(key = "shizuku") {
            Panel(Modifier.fillMaxWidth()) {
                SectionLabel(stringResource(R.string.lab_privileged))
                Text(stringResource(R.string.lab_shizuku_intro), style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                when (state.shizuku) {
                    ShizukuManager.State.UNAVAILABLE -> Text(stringResource(R.string.lab_shizuku_not_installed), style = MaterialTheme.typography.bodyMedium, color = p.textTertiary)
                    ShizukuManager.State.NO_PERMISSION -> {
                        Text(stringResource(R.string.lab_shizuku_no_permission), style = MaterialTheme.typography.bodyMedium)
                        FilledTonalButton(onClick = vm::requestShizuku) { Text(stringResource(R.string.lab_shizuku_grant)) }
                    }
                    ShizukuManager.State.CONNECTING -> Text(stringResource(R.string.lab_shizuku_connecting), style = MaterialTheme.typography.bodyMedium)
                    ShizukuManager.State.READY -> {
                        TrustTag(stringResource(R.string.lab_shizuku_ready), p.normal)
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = vm::readPrivileged) { Text(stringResource(R.string.lab_shizuku_read)) }
                    }
                }
                if (state.privileged.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    state.privileged.forEach { v -> KeyValueRow("${v.supply}/${v.name}", v.raw, mono = true) }
                    Text(stringResource(R.string.lab_shizuku_note), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                } else if (state.shizuku == ShizukuManager.State.READY) {
                    Text(stringResource(R.string.lab_shizuku_empty), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                }
            }
        }
    }
}

/** Raw values stay raw, except the platform's "not supported" markers, which are unreadable as numbers. */
private fun rawText(v: Long): String = when (v) {
    Long.MIN_VALUE -> "Long.MIN_VALUE"
    Int.MIN_VALUE.toLong() -> "Int.MIN_VALUE"
    else -> v.toString()
}

private fun MetricSupport.label(): Int = when (this) {
    MetricSupport.SUPPORTED -> R.string.lab_cap_supported
    MetricSupport.UNSUPPORTED -> R.string.lab_cap_unsupported
    MetricSupport.STATIC_VALUE -> R.string.lab_cap_static
    MetricSupport.UNTESTED -> R.string.lab_cap_untested
}
