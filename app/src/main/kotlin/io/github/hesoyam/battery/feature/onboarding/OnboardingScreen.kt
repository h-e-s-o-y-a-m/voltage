package io.github.hesoyam.battery.feature.onboarding

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.Orb
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.designsystem.chart.RidgeScene
import io.github.hesoyam.battery.designsystem.chart.sky
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.work.SnapshotWorker
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

    fun finish(context: Context, detailed: Boolean) = viewModelScope.launch {
        settings.update { it.copy(detailedRecording = detailed) }
        SnapshotWorker.schedule(context, settings.current().backgroundSnapshots)
        if (detailed) SessionRecorderService.start(context)
        // Last: this replaces the onboarding screen with the app.
        settings.update { it.copy(onboardingDone = true) }
    }
}

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val caps by vm.caps.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.finish(context, true) }

    Column(Modifier.fillMaxSize().background(p.background).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        CompositionLocalProvider(LocalContentColor provides p.onSky) {
            Column(Modifier.fillMaxWidth().sky(p.skyCharge, p.background, scene = true, stars = p.isDark)) {
                Column(Modifier.statusBarsPadding().padding(start = Space.screen, end = Space.screen, top = 28.dp)) {
                    Text(stringResource(R.string.onb_title), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.onb_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
                }
                // A picture, not data: it has no numbers and is silent for screen readers.
                RidgeScene(p.skyCharge, PICTURE_FAR, PICTURE_NEAR, 44.0, "", Modifier.clearAndSetSemantics { }, height = 210.dp, orb = Orb(PICTURE_NEAR.last().x, PICTURE_NEAR.last().y, ""))
            }
        }
        Section(title = stringResource(R.string.onb_battery_side)) {
            Text(stringResource(R.string.onb_battery_side_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
            val c = caps
            Note(
                if (c == null) stringResource(R.string.onb_probe) else stringResource(
                    R.string.onb_probe_done,
                    stringResource(when (c.currentUnit) { CurrentUnit.MICROAMPERE -> R.string.lab_unit_ua; CurrentUnit.MILLIAMPERE -> R.string.lab_unit_ma; CurrentUnit.UNKNOWN -> R.string.lab_unit_unknown }),
                    stringResource(when (c.currentSign) { CurrentSign.STANDARD -> R.string.lab_sign_standard; CurrentSign.INVERTED -> R.string.lab_sign_inverted; CurrentSign.UNKNOWN -> R.string.lab_sign_unknown }),
                ),
            )
        }
        Section(title = stringResource(R.string.onb_recording)) {
            Text(stringResource(R.string.onb_recording_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 18.dp))
            AppButton(
                stringResource(R.string.onb_enable),
                { if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.finish(context, true) },
                Modifier.fillMaxWidth(), primary = true,
            )
            AppButton(stringResource(R.string.onb_skip), { vm.finish(context, false) }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp))
        }
    }
}

private val PICTURE_FAR = listOf(0.04f to 24.0, 0.12f to 42.0, 0.3f to 37.0, 0.5f to 30.0, 0.7f to 21.0, 0.85f to 11.0, 0.98f to 4.0).map { (x, y) -> RidgePoint(x, y) }
private val PICTURE_NEAR = listOf(0.22f to 39.0, 0.28f to 40.0, 0.4f to 37.0, 0.52f to 33.0, 0.64f to 27.0).map { (x, y) -> RidgePoint(x, y) }
