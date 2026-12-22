package io.github.hesoyam.battery.feature.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.RawRow
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.temperature
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.MetricSupport
import io.github.hesoyam.battery.privileged.ShizukuManager
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.NavRow
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.SwitchRow
import io.github.hesoyam.battery.ui.label
import kotlinx.coroutines.flow.first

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
    ScreenList(title = stringResource(R.string.lab_title), hero = { HeroNote(stringResource(R.string.lab_intro)) }) {
        item(key = "tools") {
            Section {
                NavRow(stringResource(R.string.lab_live), onOpenLive, icon = Icons.AutoMirrored.Rounded.ShowChart)
                NavRow(stringResource(R.string.lab_analyzer), onOpenAnalyzer, icon = Icons.Rounded.BarChart)
                NavRow(stringResource(R.string.lab_chargers), onOpenChargers, icon = Icons.Rounded.ElectricalServices)
                NavRow(stringResource(R.string.lab_diagnostics), onOpenDiagnostics, icon = Icons.Rounded.Troubleshoot)
                NavRow(stringResource(R.string.lab_device), onOpenDevice, icon = Icons.Rounded.PhoneAndroid)
                NavRow(stringResource(R.string.lab_export), onOpenSettings, icon = Icons.Rounded.FileDownload)
            }
        }
        state.reading?.let { r ->
            item(key = "raw") {
                val raw = r.raw
                Section(title = stringResource(R.string.lab_raw)) {
                    Note(stringResource(R.string.lab_raw_hint), Modifier.padding(bottom = 10.dp))
                    RawRow("BATTERY_PROPERTY_CURRENT_NOW", rawText(raw.currentNow), stringResource(R.string.lab_normalized) + ": " + (r.snapshot.batteryCurrentMa.value?.let { "${Fmt.ma(it)} ${Fmt.u.ma}" } ?: "—"))
                    RawRow("BATTERY_PROPERTY_CURRENT_AVERAGE", rawText(raw.currentAverage))
                    RawRow("BATTERY_PROPERTY_CHARGE_COUNTER", rawText(raw.chargeCounter.toLong()))
                    RawRow("BATTERY_PROPERTY_ENERGY_COUNTER", rawText(raw.energyCounter))
                    RawRow("BATTERY_PROPERTY_CAPACITY", rawText(raw.capacityProperty.toLong()))
                    RawRow("EXTRA_VOLTAGE", raw.voltageExtra.toString())
                    RawRow("EXTRA_TEMPERATURE", raw.temperatureExtra.toString())
                    RawRow("EXTRA_LEVEL / SCALE", "${raw.level} / ${raw.scale}")
                    RawRow("EXTRA_PLUGGED / STATUS", "${raw.plugged} / ${raw.status}")
                    RawRow("max_charging_current / voltage", "${raw.maxChargingCurrentExtra ?: "—"} / ${raw.maxChargingVoltageExtra ?: "—"}")
                    RawRow("computeChargeTimeRemaining()", raw.chargeTimeRemainingMs.toString())
                    AppButton(stringResource(R.string.lab_extras), { showExtras = !showExtras }, Modifier.padding(vertical = 14.dp))
                    if (showExtras) raw.allExtras.forEach { (k, v) -> RawRow(k, v) }
                }
            }
        }
        state.caps?.let { c ->
            item(key = "caps") {
                Section(title = stringResource(R.string.lab_capabilities)) {
                    ValueRow(
                        stringResource(R.string.lab_cap_unit),
                        stringResource(when (c.currentUnit) { CurrentUnit.MICROAMPERE -> R.string.lab_unit_ua; CurrentUnit.MILLIAMPERE -> R.string.lab_unit_ma; CurrentUnit.UNKNOWN -> R.string.lab_unit_unknown }),
                        detail = stringResource(c.currentUnitConfidence.label()),
                    )
                    ValueRow(
                        stringResource(R.string.lab_cap_sign),
                        stringResource(when (c.currentSign) { CurrentSign.STANDARD -> R.string.lab_sign_standard; CurrentSign.INVERTED -> R.string.lab_sign_inverted; CurrentSign.UNKNOWN -> R.string.lab_sign_unknown }),
                        detail = stringResource(c.currentSignConfidence.label()),
                    )
                    SupportLists(
                        listOf(
                            R.string.dev_current_now to c.currentNow, R.string.dev_current_avg to c.currentAverage, R.string.dev_charge_counter to c.chargeCounter,
                            R.string.dev_energy to c.energyCounter, R.string.dev_voltage to c.voltage, R.string.dev_temperature to c.temperature,
                            R.string.dev_cycles to c.cycleCount, R.string.dev_charge_time to c.chargeTimeRemaining, R.string.dev_max_charger_current to c.chargerMaxValues,
                        ),
                    )
                    ValueRow(stringResource(R.string.lab_oem), state.adapter?.vendor ?: "—")
                    if (state.adapter?.mayHaveDualCellPacks == true) Note(stringResource(R.string.lab_dual_cell_hint), Modifier.padding(top = 10.dp))
                    AppButton(stringResource(R.string.lab_reprobe), { vm.reprobe() }, Modifier.padding(top = 14.dp))
                }
            }
        }
        item(key = "recording") {
            Section {
                SwitchRow(stringResource(R.string.lab_high_res), stringResource(R.string.lab_high_res_body), state.settings.highResolutionRecording) { vm.setHighRes(it) }
                SwitchRow(stringResource(R.string.lab_wakelock), stringResource(R.string.lab_wakelock_body), state.settings.wakeLockWhileCharging) { vm.setWakeLock(it) }
            }
        }
        item(key = "shizuku") {
            Section(title = stringResource(R.string.lab_privileged)) {
                Note(stringResource(R.string.lab_shizuku_intro), Modifier.padding(vertical = 10.dp))
                val status = MaterialTheme.typography.titleMedium
                when (state.shizuku) {
                    ShizukuManager.State.UNAVAILABLE -> Text(stringResource(R.string.lab_shizuku_not_installed), style = status)
                    ShizukuManager.State.NO_PERMISSION -> {
                        Text(stringResource(R.string.lab_shizuku_no_permission), style = status)
                        AppButton(stringResource(R.string.lab_shizuku_grant), { vm.requestShizuku() }, Modifier.padding(top = 10.dp))
                    }
                    ShizukuManager.State.CONNECTING -> Text(stringResource(R.string.lab_shizuku_connecting), style = status)
                    ShizukuManager.State.READY -> {
                        Text(stringResource(R.string.lab_shizuku_ready), style = status)
                        AppButton(stringResource(R.string.lab_shizuku_read), { vm.readPrivileged() }, Modifier.padding(vertical = 10.dp))
                    }
                }
                if (state.privileged.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    state.privileged.forEach { v -> RawRow("${v.supply}/${v.name}", v.raw) }
                    Note(stringResource(R.string.lab_shizuku_note), Modifier.padding(top = 10.dp))
                } else if (state.shizuku == ShizukuManager.State.READY) {
                    Note(stringResource(R.string.lab_shizuku_empty))
                }
            }
        }
    }
}

/** Readings grouped by whether the phone reports them: the supported ones first. */
@Composable
private fun SupportLists(metrics: List<Pair<Int, MetricSupport>>) {
    val groups = metrics.groupBy({ it.second }, { it.first }).toList().sortedBy { it.first != MetricSupport.SUPPORTED }
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), maxItemsInEachRow = 2) {
        groups.forEach { (support, labels) ->
            Column(Modifier.weight(1f)) {
                Text(stringResource(support.label()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
                labels.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = if (support == MetricSupport.SUPPORTED) AppTheme.palette.textPrimary else AppTheme.palette.textSecondary, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        }
    }
    Hairline()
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
