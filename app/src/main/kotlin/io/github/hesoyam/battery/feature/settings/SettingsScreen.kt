package io.github.hesoyam.battery.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.ui.semantics.selected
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
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.ChoiceStrip
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.NavRow
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.SwitchRow
import io.github.hesoyam.battery.ui.label
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenBackgroundHelp: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s = vm.settings.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    val p = AppTheme.palette
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    fun allowed() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    // Known before the first frame: "resumed" comes only after the page has slid in, and a row added then makes it jump.
    var notificationsAllowed by remember { mutableStateOf(allowed()) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = allowed()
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

    Box(Modifier.fillMaxSize()) {
        ScreenList(title = stringResource(R.string.set_title), onBack = onBack) {
            if (s == null) return@ScreenList
            item(key = "recording") {
                Section(title = stringResource(R.string.set_recording)) {
                    SwitchRow(stringResource(R.string.set_detailed), stringResource(R.string.set_detailed_body), s.detailedRecording, vm::setDetailedRecording)
                    SwitchRow(stringResource(R.string.set_snapshots), stringResource(R.string.set_snapshots_body), s.backgroundSnapshots, vm::setSnapshots)
                    NavRow(stringResource(R.string.set_background_help), onOpenBackgroundHelp, body = stringResource(R.string.set_background_help_body))
                }
            }
            item(key = "notifications") {
                Section(title = stringResource(R.string.set_notifications)) {
                    if (!notificationsAllowed && Build.VERSION.SDK_INT >= 33) {
                        Text(stringResource(R.string.set_notif_permission), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
                        AppButton(stringResource(R.string.set_notif_allow), { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, Modifier.padding(bottom = 12.dp), primary = true)
                        Hairline()
                    }
                    if (!s.detailedRecording) {
                        Note(stringResource(R.string.set_alerts_need_recording), Modifier.padding(vertical = 10.dp))
                    }
                    SwitchRow(stringResource(R.string.set_live_notif), stringResource(R.string.set_live_notif_body), s.liveNotification, { v -> vm.update { it.copy(liveNotification = v) } })
                    SwitchRow(stringResource(R.string.set_alert_80), null, s.alert80, { v -> vm.update { it.copy(alert80 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_90), null, s.alert90, { v -> vm.update { it.copy(alert90 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_100), null, s.alert100, { v -> vm.update { it.copy(alert100 = v) } })
                    SwitchRow(stringResource(R.string.set_alert_complete), null, s.chargeCompleteAlert, { v -> vm.update { it.copy(chargeCompleteAlert = v) } })
                    SwitchRow(stringResource(R.string.set_alert_overheat), null, s.overheatAlert, { v -> vm.update { it.copy(overheatAlert = v) } })
                    if (s.overheatAlert) {
                        var t by remember(s.overheatThresholdC) { mutableStateOf(s.overheatThresholdC.toFloat()) }
                        ValueRow(stringResource(R.string.set_overheat_threshold), Fmt.temp(t.toDouble()), unit = Fmt.u.c)
                        Slider(
                            modifier = Modifier.padding(bottom = 10.dp),
                            value = t, onValueChange = { t = it }, valueRange = 35f..50f, steps = 14,
                            onValueChangeFinished = { vm.update { it.copy(overheatThresholdC = t.toDouble()) } },
                        )
                    }
                }
            }
            item(key = "appearance") {
                Section(title = stringResource(R.string.set_appearance)) {
                    val themeLabels = ThemeMode.entries.associateWith { stringResource0(it) }
                    ChoiceRow(
                        title = stringResource(R.string.set_theme),
                        options = ThemeMode.entries.toList(), selected = s.theme,
                        label = { themeLabels.getValue(it) },
                        onSelect = { m -> vm.update { it.copy(theme = m) } },
                    )
                    SwitchRow(stringResource(R.string.set_keep_screen), null, s.keepScreenOnLive, { v -> vm.update { it.copy(keepScreenOnLive = v) } })
                }
            }
            item(key = "calibration") {
                Section(title = stringResource(R.string.set_calibration)) {
                    DesignCapacityField(s.designCapacityOverrideMah) { v -> vm.update { it.copy(designCapacityOverrideMah = v) } }
                    SwitchRow(stringResource(R.string.set_dual_cell), stringResource(R.string.set_dual_cell_body), s.currentScale >= 2.0, { v -> vm.update { it.copy(currentScale = if (v) 2.0 else 1.0) } })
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
                Section(title = stringResource(R.string.set_data)) {
                    NavRow(stringResource(R.string.set_export_sessions), { sessionsCsv.launch("sessions-$stamp.csv") })
                    NavRow(stringResource(R.string.set_export_samples), { samplesCsv.launch("samples-$stamp.csv") })
                    NavRow(stringResource(R.string.set_backup), { backup.launch("battery-history-$stamp.json") })
                    NavRow(stringResource(R.string.set_restore), { restore.launch(arrayOf("application/json", "application/octet-stream", "*/*")) })
                    NavRow(stringResource(R.string.set_delete_all), { confirmDelete = true }, danger = true)
                }
            }
            item(key = "privacy") {
                Section(title = stringResource(R.string.set_privacy)) {
                    Text(stringResource(R.string.set_privacy_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
                    Spacer(Modifier.height(18.dp))
                    ValueRow(stringResource(R.string.set_version), "${BuildConfig.PRODUCT_NAME} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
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
    Column(Modifier.padding(vertical = 12.dp)) {
        Text(stringResource(R.string.set_design_capacity), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.set_design_capacity_body), style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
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
    Hairline()
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
        ChoiceStrip(options, selected, label, onSelect)
    }
    Hairline()
}
