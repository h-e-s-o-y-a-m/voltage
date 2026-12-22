package io.github.hesoyam.battery.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.BuildConfig
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.settings.SignOverride
import io.github.hesoyam.battery.data.settings.ThemeMode
import io.github.hesoyam.battery.designsystem.component.ChoiceChips
import io.github.hesoyam.battery.designsystem.component.GroupPanel
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.KeyValueRow
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.NavRow
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.SwitchRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenBackgroundHelp: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s = vm.settings.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    val p = AppTheme.palette
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    var notificationsAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notificationsAllowed = it }

    val stamp = remember { SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) }
    val sessionsCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportSessions) }
    val samplesCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportSamples) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::backup) }
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingRestore = it }
    var confirmDelete by remember { mutableStateOf(false) }

    val inset = Modifier.padding(horizontal = Space.panel)
    Box(Modifier.fillMaxSize()) {
        ScreenList(title = stringResource(R.string.set_title), onBack = onBack) {
            if (s == null) return@ScreenList
            item(key = "recording") {
                GroupPanel(title = stringResource(R.string.set_recording)) {
                    SwitchRow(stringResource(R.string.set_detailed), stringResource(R.string.set_detailed_body), s.detailedRecording, vm::setDetailedRecording)
                    Hairline(inset)
                    SwitchRow(stringResource(R.string.set_snapshots), stringResource(R.string.set_snapshots_body), s.backgroundSnapshots, vm::setSnapshots)
                    Hairline(inset)
                    NavRow(stringResource(R.string.set_background_help), onOpenBackgroundHelp, body = stringResource(R.string.set_background_help_body))
                }
            }
            item(key = "notifications") {
                GroupPanel(title = stringResource(R.string.set_notifications)) {
                    if (!notificationsAllowed && Build.VERSION.SDK_INT >= 33) {
                        Text(stringResource(R.string.set_notif_permission), inset, style = MaterialTheme.typography.bodyMedium, color = p.warm)
                        FilledTonalButton(modifier = inset, onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.set_notif_allow)) }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (!s.detailedRecording) {
                        Note(stringResource(R.string.set_alerts_need_recording), inset.padding(bottom = 6.dp))
                    }
                    SwitchRow(stringResource(R.string.set_live_notif), stringResource(R.string.set_live_notif_body), s.liveNotification, { v -> vm.update { it.copy(liveNotification = v) } })
                    Hairline(inset)
                    SwitchRow(stringResource(R.string.set_alert_80), null, s.alert80, { v -> vm.update { it.copy(alert80 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_90), null, s.alert90, { v -> vm.update { it.copy(alert90 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_100), null, s.alert100, { v -> vm.update { it.copy(alert100 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_complete), null, s.chargeCompleteAlert, { v -> vm.update { it.copy(chargeCompleteAlert = v) } })
                    Hairline(inset)
                    SwitchRow(stringResource(R.string.set_alert_overheat), null, s.overheatAlert, { v -> vm.update { it.copy(overheatAlert = v) } })
                    if (s.overheatAlert) {
                        var t by remember(s.overheatThresholdC) { mutableStateOf(s.overheatThresholdC.toFloat()) }
                        KeyValueRow(stringResource(R.string.set_overheat_threshold), "${Fmt.temp(t.toDouble())} ${Fmt.u.c}", inset)
                        Slider(
                            modifier = inset.padding(bottom = 10.dp),
                            value = t, onValueChange = { t = it }, valueRange = 35f..50f, steps = 14,
                            onValueChangeFinished = { vm.update { it.copy(overheatThresholdC = t.toDouble()) } },
                        )
                    }
                }
            }
            item(key = "appearance") {
                GroupPanel(title = stringResource(R.string.set_appearance)) {
                    val themeLabels = ThemeMode.entries.associateWith { stringResource0(it) }
                    ChoiceRow(
                        title = stringResource(R.string.set_theme),
                        options = ThemeMode.entries.toList(), selected = s.theme,
                        label = { themeLabels.getValue(it) },
                        onSelect = { m -> vm.update { it.copy(theme = m) } },
                    )
                    Hairline(inset)
                    SwitchRow(stringResource(R.string.set_keep_screen), null, s.keepScreenOnLive, { v -> vm.update { it.copy(keepScreenOnLive = v) } })
                }
            }
            item(key = "calibration") {
                GroupPanel(title = stringResource(R.string.set_calibration)) {
                    DesignCapacityField(s.designCapacityOverrideMah) { v -> vm.update { it.copy(designCapacityOverrideMah = v) } }
                    Hairline(inset)
                    SwitchRow(stringResource(R.string.set_dual_cell), stringResource(R.string.set_dual_cell_body), s.currentScale >= 2.0, { v -> vm.update { it.copy(currentScale = if (v) 2.0 else 1.0) } })
                    Hairline(inset)
                    val signLabels = SignOverride.entries.associateWith { signLabel(it) }
                    ChoiceRow(
                        title = stringResource(R.string.set_sign),
                        options = SignOverride.entries.toList(), selected = s.signOverride,
                        label = { signLabels.getValue(it) },
                        onSelect = { o -> vm.update { it.copy(signOverride = o) } },
                    )
                }
            }
            item(key = "data") {
                GroupPanel(title = stringResource(R.string.set_data)) {
                    NavRow(stringResource(R.string.set_export_sessions), { sessionsCsv.launch("sessions-$stamp.csv") })
                    NavRow(stringResource(R.string.set_export_samples), { samplesCsv.launch("samples-$stamp.csv") })
                    NavRow(stringResource(R.string.set_backup), { backup.launch("battery-history-$stamp.json") })
                    NavRow(stringResource(R.string.set_restore), { restore.launch(arrayOf("application/json", "application/octet-stream", "*/*")) })
                    NavRow(stringResource(R.string.set_delete_all), { confirmDelete = true }, danger = true)
                }
            }
            item(key = "privacy") {
                Panel(Modifier.fillMaxWidth(), tone = 0) {
                    SectionLabel(stringResource(R.string.set_privacy))
                    Text(stringResource(R.string.set_privacy_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    KeyValueRow(stringResource(R.string.set_version), "${BuildConfig.PRODUCT_NAME} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.set_restore_title)) },
            text = { Text(stringResource(R.string.set_restore_body)) },
            confirmButton = { TextButton(onClick = { vm.restore(uri); pendingRestore = null }) { Text(stringResource(R.string.set_restore)) } },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.set_delete_all_title)) },
            text = { Text(stringResource(R.string.set_delete_all_body)) },
            confirmButton = { TextButton(onClick = { vm.deleteAll(); confirmDelete = false }) { Text(stringResource(R.string.delete), color = p.danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun stringResource0(m: ThemeMode): String = stringResource(
    when (m) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.DARK -> R.string.theme_dark; ThemeMode.LIGHT -> R.string.theme_light },
)

@Composable
private fun signLabel(o: SignOverride): String = stringResource(
    when (o) { SignOverride.AUTO -> R.string.sign_auto; SignOverride.STANDARD -> R.string.sign_standard; SignOverride.INVERTED -> R.string.sign_inverted },
)

@Composable
private fun DesignCapacityField(current: Int?, onChange: (Int?) -> Unit) {
    val p = AppTheme.palette
    // Not keyed by the stored value: a save that finishes late would overwrite what is being typed.
    var text by rememberSaveable { mutableStateOf(current?.toString() ?: "") }
    val parsed = text.trim().toIntOrNull()
    val invalid = text.isNotBlank() && (parsed == null || parsed !in 1000..20000)
    Column(Modifier.padding(horizontal = Space.panel).padding(bottom = 14.dp)) {
        Text(stringResource(R.string.set_design_capacity), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.set_design_capacity_body), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v.filter(Char::isDigit).take(5)
                val n = text.toIntOrNull()
                if (text.isBlank()) onChange(null) else if (n != null && n in 1000..20000) onChange(n)
            },
            singleLine = true,
            isError = invalid,
            suffix = { Text(stringResource(R.string.set_design_capacity_hint)) },
            supportingText = if (invalid) { { Text(stringResource(R.string.set_design_capacity_invalid)) } } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.panel, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        ChoiceChips(options, selected, label, onSelect)
    }
}
