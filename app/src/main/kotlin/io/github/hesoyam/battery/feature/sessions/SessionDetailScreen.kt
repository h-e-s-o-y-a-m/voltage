package io.github.hesoyam.battery.feature.sessions

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.Bin
import io.github.hesoyam.battery.designsystem.chart.BinChart
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.ChartLegend
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.KeyValueRow
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label

@Composable
fun SessionDetailScreen(id: Long, onBack: () -> Unit, vm: SessionDetailViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val na = stringResource(R.string.not_available)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { target -> vm.exportSamples(context, target) { ok -> Toast.makeText(context, if (ok) R.string.set_export_done else R.string.set_export_failed, Toast.LENGTH_SHORT).show() } } }

    ScreenList(
        title = stringResource(R.string.session_title),
        onBack = onBack,
        actions = { if (state.session != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete)) } },
    ) {
        if (!state.loaded) return@ScreenList
        val s = state.session
        if (s == null) {
            item { InfoState(Icons.Rounded.SearchOff, stringResource(R.string.session_not_found), "") }
            return@ScreenList
        }
        val st = s.stats
        item(key = "head") {
            Panel(Modifier.fillMaxWidth()) {
                Text("${st.startLevel}% → ${st.endLevel}%", style = AppTheme.numbers.large)
                Text(Fmt.dateTime(s.startTime) + (s.endTime?.let { " – " + Fmt.time(it) } ?: ""), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row {
                    TrustTag(stringResource(if (s.quality == RecordingQuality.DETAILED) R.string.history_detailed else R.string.history_basic), if (s.quality == RecordingQuality.DETAILED) p.accent else p.textTertiary)
                }
            }
        }
        if (s.quality == RecordingQuality.BASIC) {
            item(key = "basic") { InfoState(Icons.Rounded.Info, stringResource(R.string.history_basic), stringResource(R.string.session_basic_note)) }
        }
        if (st.longestGapMs > 5 * 60_000 && s.quality == RecordingQuality.DETAILED) {
            item(key = "gap") { Text(stringResource(R.string.session_gap_note, durationText(st.longestGapMs)), style = MaterialTheme.typography.bodySmall, color = p.warm) }
        }
        val samples = state.samples
        if (samples.size >= 3) {
            item(key = "power") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.session_power_chart))
                    ChartLegend(listOf(stringResource(R.string.live_power) to p.charge, stringResource(R.string.live_temperature) to p.warm))
                    LineChart(
                        listOf(
                            ChartSeries(samples.map { ChartPoint(it.timestamp, it.powerW?.takeIf { w -> w > 0 }) }, p.charge, formatter = { Fmt.watts(it) + " " + Fmt.u.w }, axisFormatter = { Fmt.tick(it) + " " + Fmt.u.w }),
                            ChartSeries(samples.map { ChartPoint(it.timestamp, it.temperatureC) }, p.warm, fill = false, secondary = true, formatter = { Fmt.temp(it) + "°" }, axisFormatter = { Fmt.tick(it) + "°" }),
                        ),
                        xLabel = { Fmt.time(it) }, description = stringResource(R.string.session_power_chart),
                    )
                }
            }
            item(key = "level") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.session_level_chart))
                    LineChart(listOf(ChartSeries(samples.map { ChartPoint(it.timestamp, it.levelPercent.toDouble()) }, p.normal, formatter = { Fmt.d(it, 0) + "%" })), height = 140.dp, yInclude = null, xLabel = { Fmt.time(it) }, description = stringResource(R.string.session_level_chart))
                }
            }
            if (state.curve.size >= 3) {
                item(key = "curve") {
                    Panel(Modifier.fillMaxWidth()) {
                        SectionLabel(stringResource(R.string.session_curve))
                        BinChart(state.curve.map { Bin("${it.from.toInt()}%", it.medianPowerW, it.p90PowerW) }, p.charge, valueFormatter = { Fmt.tick(it) + " " + Fmt.u.w }, description = stringResource(R.string.session_curve))
                    }
                }
            }
        }
        item(key = "stats") {
            Panel(Modifier.fillMaxWidth()) {
                KeyValueRow(stringResource(R.string.session_duration), durationText(st.durationMs)); Hairline()
                KeyValueRow(stringResource(R.string.session_rate), st.avgRatePercentPerHour?.let { Fmt.d(it, 1) + " " + Fmt.u.pctH } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_avg_power), st.avgPowerW?.let { Fmt.watts(it) + " " + Fmt.u.w } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_max_power), st.maxPowerW?.let { Fmt.watts(it) + " " + Fmt.u.w } ?: na, valueColor = p.accent); Hairline()
                KeyValueRow(stringResource(R.string.session_min_power), st.minPowerW?.let { Fmt.watts(it) + " " + Fmt.u.w } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_avg_temp), st.avgTempC?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_max_temp), st.maxTempC?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_time_hot, state.tempThreshold.toInt().toString()), durationText(st.timeAboveTempThresholdMs)); Hairline()
                KeyValueRow(stringResource(R.string.session_time_full), durationText(st.timeAtFullMs)); Hairline()
                KeyValueRow(stringResource(R.string.session_energy), st.energyWh?.let { Fmt.d(it, 2) + " " + Fmt.u.wh } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_charge), st.chargeMah?.let { Fmt.mah(it) + " " + Fmt.u.mah } ?: na); Hairline()
                KeyValueRow(stringResource(R.string.session_source), stringResource(s.powerSource.label()))
            }
        }
        item(key = "capacity") {
            Panel(Modifier.fillMaxWidth(), tone = 2) {
                SectionLabel(stringResource(R.string.session_capacity))
                val e = state.estimate
                if (e != null) {
                    Text("${Fmt.mah(e.capacityMah)} ${Fmt.u.mah}", style = AppTheme.numbers.medium)
                    Spacer(Modifier.height(6.dp))
                    TrustTag(stringResource(Confidence.ESTIMATED.label()), Confidence.ESTIMATED.color(p))
                } else {
                    Text(stringResource(R.string.session_capacity_none), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                }
            }
        }
        item(key = "charger") { ChargerPicker(state, vm) }
        item(key = "note") {
            var note by rememberSaveable(s.id) { mutableStateOf(s.note ?: "") }
            OutlinedTextField(
                value = note, onValueChange = { note = it; vm.setNote(it) },
                label = { Text(stringResource(R.string.session_note)) }, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (samples.isNotEmpty()) {
            item(key = "export") {
                OutlinedButton(onClick = { exportLauncher.launch("session-${s.id}-samples.csv") }) { Text(stringResource(R.string.session_export_raw)) }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.session_delete_title)) },
            text = { Text(stringResource(R.string.session_delete_body)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text(stringResource(R.string.delete), color = p.danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ChargerPicker(state: SessionUiState, vm: SessionDetailViewModel) {
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val current = state.chargers.firstOrNull { it.id == state.session?.chargerProfileId }
    Panel(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.session_charger))
        FilledTonalButton(onClick = { open = true }) {
            Text(current?.name ?: stringResource(R.string.session_charger_none))
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.session_charger_none)) }, onClick = { open = false; vm.setCharger(null) })
            state.chargers.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { open = false; vm.setCharger(c.id) }) }
            DropdownMenuItem(text = { Text(stringResource(R.string.session_charger_add)) }, onClick = { open = false; adding = true })
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.session_charger_add)) },
            text = { OutlinedTextField(name, { name = it }, placeholder = { Text(stringResource(R.string.session_charger_name)) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.addChargerAndAssign(name); name = ""; adding = false }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
