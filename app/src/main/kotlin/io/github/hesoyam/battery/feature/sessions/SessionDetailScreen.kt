package io.github.hesoyam.battery.feature.sessions

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.RidgeScene
import io.github.hesoyam.battery.designsystem.chart.ScrubState
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.ChartLegend
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.feature.live.LEVEL
import io.github.hesoyam.battery.feature.live.TEMPERATURE
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.ui.AxisRow
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.HeroRow
import io.github.hesoyam.battery.ui.LevelTicks
import io.github.hesoyam.battery.ui.NoteItem
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.Strip
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.ridgeDescription
import io.github.hesoyam.battery.ui.ridgeTop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SessionDetailScreen(id: Long, onBack: () -> Unit, vm: SessionDetailViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val na = stringResource(R.string.not_available)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { target -> vm.exportSamples(context, target) { ok -> Toast.makeText(context, if (ok) R.string.set_export_done else R.string.set_export_failed, Toast.LENGTH_SHORT).show() } } }

    val scrub = remember { ScrubState() }

    ScreenList(
        title = stringResource(R.string.session_title),
        onBack = onBack,
        actions = { if (state.session != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete)) } },
        hero = state.session?.let { s ->
            {
                HeroRow("${s.stats.startLevel}→${s.stats.endLevel}", "%") {
                    Text(stringResource(if (s.quality == RecordingQuality.DETAILED) R.string.history_detailed else R.string.history_basic), style = MaterialTheme.typography.titleMedium)
                    Text(Fmt.dateTime(s.startTime) + (s.endTime?.let { "–" + Fmt.time(it) } ?: ""), style = MaterialTheme.typography.bodyMedium)
                    if (s.isOngoing) HeroNote(stringResource(R.string.history_ongoing))
                }
            }
        },
        scene = if (state.curve.size >= 2) {
            {
                RidgeScene(
                    p.skyCharge, state.usual, state.curve, ridgeTop(state.usual, state.curve),
                    ridgeDescription(stringResource(R.string.ridge_title), state.curve), ticks = LevelTicks,
                )
            }
        } else null,
    ) {
        if (!state.loaded) return@ScreenList
        val s = state.session
        if (s == null) {
            item { Notice(Icons.Rounded.SearchOff, stringResource(R.string.session_not_found), "") }
            return@ScreenList
        }
        val st = s.stats
        val samples = state.samples
        if (s.quality == RecordingQuality.BASIC) {
            item(key = "basic") { Notice(Icons.Rounded.Info, stringResource(R.string.history_basic), stringResource(R.string.session_basic_note)) }
        }
        if (st.longestGapMs > 5 * 60_000 && s.quality == RecordingQuality.DETAILED) {
            item(key = "gap") { NoteItem(stringResource(R.string.session_gap_note, durationText(st.longestGapMs))) }
        }
        if (state.curve.isNotEmpty()) {
            item(key = "legend") {
                Section {
                    Text(stringResource(R.string.ridge_title), style = MaterialTheme.typography.bodyMedium)
                    ChartLegend(listOfNotNull(stringResource(R.string.ridge_this) to p.skyCharge.line, if (state.usual.isNotEmpty()) stringResource(R.string.ridge_usual) to p.skyCharge.farLow else null))
                }
            }
        }
        if (samples.size >= 3) {
            item(key = "strips") {
                val range = samples.first().timestamp..samples.last().timestamp
                Section(title = stringResource(R.string.session_by_time), sub = stringResource(R.string.session_by_time_sub)) {
                    Strip(stringResource(R.string.live_power), samples, range, p.charge, Fmt.u.w, Fmt::watts, scrub, 110.dp, fromZero = true, peak = true, selector = CHARGE_POWER)
                    Strip(stringResource(R.string.live_temperature), samples, range, p.warm, Fmt.u.c, Fmt::temp, scrub, peak = true, selector = TEMPERATURE)
                    Strip(stringResource(R.string.live_level), samples, range, p.charge, "%", { Fmt.d(it, 0) }, scrub, peak = true, selector = LEVEL)
                    AxisRow(Fmt.time(range.first), Fmt.time(range.last))
                }
            }
        }
        item(key = "stats") {
            @Composable
            fun value(label: Int, v: Double?, unit: String, format: (Double) -> String) = ValueRow(stringResource(label), v?.let(format) ?: na, unit = if (v != null) unit else "")
            Section {
                ValueRow(stringResource(R.string.session_duration), durationText(st.durationMs))
                value(R.string.session_rate, st.avgRatePercentPerHour, Fmt.u.pctH) { Fmt.d(it, 1) }
                value(R.string.session_avg_power, st.avgPowerW, Fmt.u.w, Fmt::watts)
                value(R.string.session_max_power, st.maxPowerW, Fmt.u.w, Fmt::watts)
                value(R.string.session_min_power, st.minPowerW, Fmt.u.w, Fmt::watts)
                value(R.string.session_energy, st.energyWh, Fmt.u.wh) { Fmt.d(it, 2) }
                value(R.string.session_charge, st.chargeMah, Fmt.u.mah, Fmt::mah)
                Spacer(Modifier.height(18.dp))
                value(R.string.session_avg_temp, st.avgTempC, Fmt.u.c, Fmt::temp)
                value(R.string.session_max_temp, st.maxTempC, Fmt.u.c, Fmt::temp)
                ValueRow(stringResource(R.string.session_time_hot, state.tempThreshold.toInt().toString()), durationText(st.timeAboveTempThresholdMs))
                ValueRow(stringResource(R.string.session_time_full), durationText(st.timeAtFullMs))
                ValueRow(stringResource(R.string.session_source), stringResource(s.powerSource.label()))
                Spacer(Modifier.height(18.dp))
                val e = state.estimate
                ValueRow(
                    stringResource(R.string.session_capacity), e?.let { Fmt.mah(it.capacityMah) } ?: "—", unit = if (e != null) Fmt.u.mah else "",
                    detail = if (e == null) stringResource(R.string.session_capacity_none) else null,
                    tag = if (e != null) stringResource(Confidence.ESTIMATED.label()) else null,
                )
                ChargerPicker(state, vm)
            }
        }
        item(key = "note") {
            var note by rememberSaveable(s.id) { mutableStateOf(s.note ?: "") }
            Section {
                OutlinedTextField(
                    value = note, onValueChange = { note = it; vm.setNote(it) },
                    label = { Text(stringResource(R.string.session_note)) }, modifier = Modifier.fillMaxWidth(),
                )
                if (samples.isNotEmpty()) AppButton(stringResource(R.string.session_export_raw), { exportLauncher.launch("session-${s.id}-samples.csv") }, Modifier.padding(top = 16.dp), icon = Icons.Rounded.FileDownload)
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

/** Discharge between charging phases is not part of charging power. */
private val CHARGE_POWER: (BatterySample) -> Double? = { s -> s.powerW?.takeIf { it > 0 } }

@Composable
private fun ChargerPicker(state: SessionUiState, vm: SessionDetailViewModel) {
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val current = state.chargers.firstOrNull { it.id == state.session?.chargerProfileId }
    Box {
        ValueRow(
            stringResource(R.string.session_charger), current?.name ?: stringResource(R.string.session_charger_none), Modifier.clickable(role = Role.DropdownList) { open = true },
            trailing = { Icon(Icons.Rounded.ArrowDropDown, null) },
        )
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
