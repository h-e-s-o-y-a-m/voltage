package io.github.hesoyam.battery.feature.onboarding

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.work.SnapshotWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val capabilities: CapabilityRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _caps = MutableStateFlow<DeviceCapabilities?>(null)
    val caps = _caps.asStateFlow()

    init {
        viewModelScope.launch { _caps.value = capabilities.ensureLoaded() }
    }

    fun finish(context: Context, detailed: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        settings.update { it.copy(onboardingDone = true, detailedRecording = detailed) }
        SnapshotWorker.schedule(context, settings.current().backgroundSnapshots)
        if (detailed) SessionRecorderService.start(context)
        onDone()
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val caps by vm.caps.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.finish(context, true, onDone) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(painterResource(R.mipmap.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(96.dp))
        Text(stringResource(R.string.onb_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.onb_body), style = MaterialTheme.typography.bodyLarge, color = p.textSecondary)
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel(stringResource(R.string.onb_battery_side))
            Text(stringResource(R.string.onb_battery_side_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            Spacer(Modifier.height(10.dp))
            val c = caps
            Text(
                if (c == null) stringResource(R.string.onb_probe) else stringResource(
                    R.string.onb_probe_done,
                    stringResource(when (c.currentUnit) { CurrentUnit.MICROAMPERE -> R.string.lab_unit_ua; CurrentUnit.MILLIAMPERE -> R.string.lab_unit_ma; CurrentUnit.UNKNOWN -> R.string.lab_unit_unknown }),
                    stringResource(when (c.currentSign) { CurrentSign.STANDARD -> R.string.lab_sign_standard; CurrentSign.INVERTED -> R.string.lab_sign_inverted; CurrentSign.UNKNOWN -> R.string.lab_sign_unknown }),
                ),
                style = MaterialTheme.typography.bodySmall, color = p.textTertiary,
            )
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel(stringResource(R.string.onb_recording))
            Text(stringResource(R.string.onb_recording_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.finish(context, true, onDone)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.onb_enable)) }
            TextButton(onClick = { vm.finish(context, false, onDone) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_skip)) }
        }
    }
}
