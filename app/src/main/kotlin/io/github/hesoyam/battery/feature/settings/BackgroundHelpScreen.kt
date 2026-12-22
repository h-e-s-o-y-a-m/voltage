package io.github.hesoyam.battery.feature.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.oem.OemAdapter
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.NoteItem
import io.github.hesoyam.battery.ui.ScreenList
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class BackgroundHelpViewModel @Inject constructor(capabilities: CapabilityRepository, settings: SettingsRepository) : ViewModel() {
    val adapter: OemAdapter = capabilities.oemAdapter
    val startBlocked = settings.settings.map { it.recorderStartBlocked }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}

@Composable
fun BackgroundHelpScreen(onBack: () -> Unit, vm: BackgroundHelpViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val p = AppTheme.palette
    val blocked by vm.startBlocked.collectAsStateWithLifecycle()
    fun exempt() = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    var ignoring by remember { mutableStateOf(exempt()) }
    LifecycleResumeEffect(Unit) {
        ignoring = exempt()
        onPauseOrDispose { }
    }
    ScreenList(title = stringResource(R.string.bg_title), onBack = onBack) {
        item(key = "intro") { NoteItem(stringResource(R.string.bg_intro)) }
        if (blocked) {
            item(key = "blocked") { Notice(Icons.Rounded.NotificationsPaused, stringResource(R.string.now_recording_blocked_title), stringResource(R.string.bg_blocked), tint = p.warm) }
        }
        item(key = "opt") {
            Section(title = stringResource(R.string.bg_optimization)) {
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (ignoring) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, null, Modifier.size(22.dp), tint = if (ignoring) p.normal else p.warm)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(if (ignoring) R.string.bg_optimization_off else R.string.bg_optimization_on), style = MaterialTheme.typography.titleMedium)
                }
                if (!ignoring) AppButton(stringResource(R.string.bg_optimization_request), { requestIgnoreOptimizations(context) }, primary = true)
            }
        }
        item(key = "vendor") {
            val intents = vm.adapter.backgroundSettingsIntents()
            Section(title = stringResource(R.string.bg_vendor)) {
                Text(
                    if (intents.isEmpty() && !vm.adapter.aggressiveBackgroundLimits) stringResource(R.string.bg_vendor_none) else stringResource(R.string.bg_vendor_body, vm.adapter.vendor),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 12.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (intents.isNotEmpty()) AppButton(stringResource(R.string.bg_vendor_open), { openFirst(context, intents) })
                    AppButton(stringResource(R.string.bg_app_details), { openAppDetails(context) })
                }
            }
        }
    }
}

@SuppressLint("BatteryLife")
private fun requestIgnoreOptimizations(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    if (!start(context, direct)) start(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}

private fun openFirst(context: Context, intents: List<Intent>) {
    if (intents.none { start(context, it) }) openAppDetails(context)
}

private fun openAppDetails(context: Context) {
    start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
}

private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}
