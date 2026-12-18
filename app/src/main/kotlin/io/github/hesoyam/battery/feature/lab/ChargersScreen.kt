package io.github.hesoyam.battery.feature.lab

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.KeyValueRow
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList

private sealed interface ChargerDialog {
    data object Add : ChargerDialog
    data class Rename(val profile: ChargerProfile) : ChargerDialog
    data class Delete(val profile: ChargerProfile) : ChargerDialog
}

@Composable
fun ChargersScreen(onBack: () -> Unit, vm: ChargersViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    var dialog by remember { mutableStateOf<ChargerDialog?>(null) }
    val missing = stringResource(R.string.not_available)
    ScreenList(
        title = stringResource(R.string.ch_title),
        onBack = onBack,
        actions = { IconButton(onClick = { dialog = ChargerDialog.Add }) { Icon(Icons.Rounded.Add, stringResource(R.string.ch_add)) } },
    ) {
        item(key = "intro") { Text(stringResource(R.string.ch_intro), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary) }
        if (state.loaded && state.stats.isEmpty()) {
            item(key = "empty") {
                Panel(Modifier.fillMaxWidth()) {
                    InfoState(Icons.Rounded.ElectricalServices, stringResource(R.string.ch_empty_title), stringResource(R.string.ch_empty_body))
                }
            }
        }
        state.stats.forEach { st ->
            item(key = "c${st.profile.id}") {
                Panel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                            Text(st.profile.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.ch_sessions, st.sessions), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                        }
                        IconButton(onClick = { dialog = ChargerDialog.Rename(st.profile) }) { Icon(Icons.Rounded.Edit, stringResource(R.string.ch_rename)) }
                        IconButton(onClick = { dialog = ChargerDialog.Delete(st.profile) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
                    }
                    Spacer(Modifier.height(6.dp))
                    KeyValueRow(stringResource(R.string.ch_peak), st.medianMaxPowerW?.let { Fmt.watts(it) + " " + Fmt.u.w } ?: missing)
                    Hairline()
                    KeyValueRow(stringResource(R.string.ch_avg), st.medianAvgPowerW?.let { Fmt.watts(it) + " " + Fmt.u.w } ?: missing)
                    Hairline()
                    KeyValueRow(stringResource(R.string.ch_rate), st.medianRate20to80?.let { Fmt.d(it, 0) + " " + Fmt.u.pctH } ?: missing)
                    Hairline()
                    KeyValueRow(stringResource(R.string.ch_temp), st.medianMaxTempC?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: missing)
                }
            }
        }
        if (state.stats.isNotEmpty()) {
            item(key = "note") { Text(stringResource(R.string.ch_battery_side_note), style = MaterialTheme.typography.bodySmall, color = p.textTertiary) }
        }
    }

    when (val d = dialog) {
        null -> Unit
        is ChargerDialog.Delete -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.ch_delete_title, d.profile.name)) },
            text = { Text(stringResource(R.string.ch_delete_body)) },
            confirmButton = { TextButton(onClick = { vm.delete(d.profile); dialog = null }) { Text(stringResource(R.string.delete), color = p.danger) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
        else -> {
            val initial = (d as? ChargerDialog.Rename)?.profile?.name ?: ""
            var name by remember(d) { mutableStateOf(initial) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(if (d is ChargerDialog.Rename) R.string.ch_rename else R.string.ch_add)) },
                text = { OutlinedTextField(name, { name = it }, placeholder = { Text(stringResource(R.string.session_charger_name)) }, singleLine = true) },
                confirmButton = {
                    TextButton(enabled = name.isNotBlank(), onClick = {
                        if (d is ChargerDialog.Rename) vm.rename(d.profile, name) else vm.add(name)
                        dialog = null
                    }) { Text(stringResource(R.string.save)) }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
}
