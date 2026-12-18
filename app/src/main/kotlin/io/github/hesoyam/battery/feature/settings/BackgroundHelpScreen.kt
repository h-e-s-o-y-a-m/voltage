package io.github.hesoyam.battery.feature.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.ScreenList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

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
    var ignoring by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        ignoring = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        onPauseOrDispose { }
    }
    ScreenList(title = stringResource(R.string.bg_title), onBack = onBack) {
        item(key = "intro") { Text(stringResource(R.string.bg_intro), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary) }
        if (blocked) {
            item(key = "blocked") {
                Panel(Modifier.fillMaxWidth(), tone = 2) { Text(stringResource(R.string.bg_blocked), style = MaterialTheme.typography.bodyMedium, color = p.warm) }
            }
        }
        item(key = "opt") {
            Panel(Modifier.fillMaxWidth()) {
                SectionLabel(stringResource(R.string.bg_optimization))
                TrustTag(
                    stringResource(if (ignoring) R.string.bg_optimization_off else R.string.bg_optimization_on),
                    if (ignoring) p.normal else p.warm,
                )
                if (!ignoring) {
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = { requestIgnoreOptimizations(context) }) { Text(stringResource(R.string.bg_optimization_request)) }
                }
            }
        }
        item(key = "vendor") {
            val intents = vm.adapter.backgroundSettingsIntents()
            Panel(Modifier.fillMaxWidth()) {
                SectionLabel(stringResource(R.string.bg_vendor))
                if (intents.isEmpty() && !vm.adapter.aggressiveBackgroundLimits) {
                    Text(stringResource(R.string.bg_vendor_none), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                } else {
                    Text(stringResource(R.string.bg_vendor_body, vm.adapter.vendor), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    if (intents.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(onClick = { openFirst(context, intents) }) { Text(stringResource(R.string.bg_vendor_open)) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { openAppDetails(context) }) { Text(stringResource(R.string.bg_app_details)) }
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
