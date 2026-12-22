package io.github.hesoyam.battery.feature.diagnostics

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.StatusPill
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Palette
import io.github.hesoyam.battery.domain.diagnostics.CheckId
import io.github.hesoyam.battery.domain.diagnostics.CheckResult
import io.github.hesoyam.battery.domain.diagnostics.CheckStatus
import io.github.hesoyam.battery.domain.diagnostics.DiagnosticsEngine
import io.github.hesoyam.battery.domain.diagnostics.DiagnosticsReport
import io.github.hesoyam.battery.domain.diagnostics.Recommendation
import io.github.hesoyam.battery.domain.insight.LiveWindow
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.description
import io.github.hesoyam.battery.ui.label
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class DiagUiState(val plugged: Boolean = false, val report: DiagnosticsReport? = null, val loaded: Boolean = false)

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val telemetry: LiveTelemetry,
    analytics: AnalyticsRepository,
    capabilities: CapabilityRepository,
) : ViewModel() {
    val state: StateFlow<DiagUiState> = combine(telemetry.latest, telemetry.history, analytics.model, capabilities.capabilities) { r, h, m, c ->
        val snap = r?.snapshot ?: return@combine DiagUiState()
        val window = h.filter { it.timestamp >= snap.timestamp - 5 * 60_000 && it.powerSource.isPlugged == snap.isPlugged }
        DiagUiState(
            plugged = snap.isPlugged,
            report = DiagnosticsEngine.run(LiveWindow(window), snap.status, snap.powerSource, snap.levelPercent.value, r.raw.isInteractive, m.levelCurve, c),
            loaded = true,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiagUiState())

    fun onVisible() = telemetry.acquire(OWNER, 1_000)
    fun onHidden() = telemetry.release(OWNER)
    override fun onCleared() = telemetry.release(OWNER)
    private companion object { const val OWNER = "diagnostics" }
}

@Composable
fun DiagnosticsScreen(onBack: () -> Unit, vm: DiagnosticsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val context = LocalContext.current
    LifecycleStartEffect(Unit) {
        vm.onVisible()
        onStopOrDispose { vm.onHidden() }
    }
    ScreenList(title = stringResource(R.string.diag_title), onBack = onBack) {
        item(key = "intro") { Text(stringResource(R.string.diag_intro), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary) }
        if (!state.loaded) return@ScreenList
        if (!state.plugged) {
            item { InfoState(Icons.Rounded.ElectricalServices, stringResource(R.string.diag_not_plugged_title), stringResource(R.string.diag_not_plugged_body)) }
            return@ScreenList
        }
        val report = state.report ?: return@ScreenList
        item(key = "overall") {
            Panel(Modifier.fillMaxWidth()) {
                val (text, color) = when (report.overall) {
                    CheckStatus.PROBLEM -> R.string.diag_overall_problem to p.hot
                    CheckStatus.ATTENTION -> R.string.diag_overall_attention to p.warm
                    CheckStatus.NOT_CHECKED -> R.string.diag_overall_unknown to p.textTertiary
                    else -> R.string.diag_overall_ok to p.normal
                }
                StatusPill(stringResource(text), color, live = false)
                if (report.windowMs < DiagnosticsEngine.MIN_WINDOW_MS) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.diag_collecting, "${report.windowMs / 1000} " + stringResource(R.string.unit_s)), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { (report.windowMs / DiagnosticsEngine.MIN_WINDOW_MS.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = p.accent, trackColor = p.surface3)
                }
            }
        }
        if (report.recommendations.isNotEmpty()) {
            item(key = "recs") {
                Panel(Modifier.fillMaxWidth(), tone = 2) {
                    SectionLabel(stringResource(R.string.diag_recommendations))
                    report.recommendations.forEach { r ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = p.accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(r.text()), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        items(report.checks, key = { it.id }) { c -> CheckRow(context, c, p) }
    }
}

@Composable
private fun CheckRow(context: Context, c: CheckResult, p: Palette) {
    val color: Color = when (c.status) {
        CheckStatus.OK -> p.normal
        CheckStatus.ATTENTION -> p.warm
        CheckStatus.PROBLEM -> p.hot
        CheckStatus.INFO -> p.estimated
        CheckStatus.NOT_CHECKED -> p.textTertiary
    }
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(c.id.title()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            TrustTag(stringResource(c.status.label()), color)
        }
        val body = context.describe(c)
        if (body != null) {
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
        }
        if (c.status != CheckStatus.NOT_CHECKED) {
            Spacer(Modifier.height(8.dp))
            Note(stringResource(c.confidence.label()) + ". " + stringResource(c.confidence.description()))
        }
    }
}

private fun CheckId.title(): Int = when (this) {
    CheckId.CHARGING_SPEED -> R.string.chk_speed
    CheckId.TEMPERATURE -> R.string.chk_temp
    CheckId.VOLTAGE_STABILITY -> R.string.chk_voltage
    CheckId.POWER_STABILITY -> R.string.chk_power
    CheckId.LEVEL_TAPER -> R.string.chk_taper
    CheckId.MANUFACTURER_LIMIT -> R.string.chk_oem
    CheckId.DEVICE_LOAD -> R.string.chk_load
    CheckId.POWER_SOURCE -> R.string.chk_source
    CheckId.DATA_QUALITY -> R.string.chk_data
}

private fun CheckStatus.label(): Int = when (this) {
    CheckStatus.OK -> R.string.st_ok
    CheckStatus.ATTENTION -> R.string.st_attention
    CheckStatus.PROBLEM -> R.string.st_problem
    CheckStatus.INFO -> R.string.st_info
    CheckStatus.NOT_CHECKED -> R.string.st_not_checked
}

private fun Recommendation.text(): Int = when (this) {
    Recommendation.LET_DEVICE_COOL -> R.string.rec_cool
    Recommendation.CLOSE_HEAVY_APPS -> R.string.rec_close_apps
    Recommendation.USE_WALL_CHARGER -> R.string.rec_wall
    Recommendation.CHECK_CABLE_SEATING -> R.string.rec_seating
    Recommendation.TRY_OTHER_CHARGER_OR_CABLE -> R.string.rec_other
    Recommendation.REMOVE_CASE -> R.string.rec_case
    Recommendation.EXPECTED_BEHAVIOUR -> R.string.rec_expected
    Recommendation.CHECK_CHARGING_PROTECTION_SETTING -> R.string.rec_protection
    Recommendation.KEEP_MONITORING -> R.string.rec_monitor
}

private fun Context.describe(c: CheckResult): String? {
    fun v(k: String) = c.values[k] ?: 0.0
    if (c.status == CheckStatus.NOT_CHECKED) return null
    return when (c.id) {
        CheckId.CHARGING_SPEED -> when {
            c.values["typicalW"] == null -> getString(R.string.chk_speed_nohistory, Fmt.watts(v("powerW")))
            c.status == CheckStatus.ATTENTION -> getString(R.string.chk_speed_low, Fmt.watts(v("powerW")), Fmt.watts(v("typicalW")), v("percent").roundToInt().toString())
            else -> getString(R.string.chk_speed_ok, Fmt.watts(v("powerW")), Fmt.watts(v("typicalW")))
        }
        CheckId.TEMPERATURE -> getString(
            when (c.status) { CheckStatus.PROBLEM -> R.string.chk_temp_hot; CheckStatus.ATTENTION -> R.string.chk_temp_warm; else -> R.string.chk_temp_ok },
            Fmt.temp(v("tempC")),
        )
        CheckId.VOLTAGE_STABILITY -> if (c.status == CheckStatus.ATTENTION) getString(R.string.chk_voltage_bad, v("jumps").roundToInt().toString()) else getString(R.string.chk_voltage_ok)
        CheckId.POWER_STABILITY -> getString(if (c.status == CheckStatus.ATTENTION) R.string.chk_power_bad else R.string.chk_power_ok, v("variationPercent").roundToInt().toString())
        CheckId.LEVEL_TAPER -> if (c.status == CheckStatus.INFO) getString(R.string.chk_taper_info, v("level").roundToInt().toString()) else getString(R.string.chk_taper_ok)
        CheckId.MANUFACTURER_LIMIT -> if (c.status == CheckStatus.INFO) getString(R.string.chk_oem_info, v("level").roundToInt().toString()) else getString(R.string.chk_oem_ok)
        CheckId.DEVICE_LOAD -> when (c.status) {
            CheckStatus.PROBLEM -> getString(R.string.chk_load_problem, Fmt.ma(abs(v("currentMa")).roundToInt()))
            CheckStatus.INFO -> getString(R.string.chk_load_screen)
            else -> getString(R.string.chk_load_ok)
        }
        CheckId.POWER_SOURCE -> getString(if (c.status == CheckStatus.INFO) R.string.chk_source_usb else R.string.chk_source_ok)
        CheckId.DATA_QUALITY -> getString(if (c.status == CheckStatus.OK) R.string.chk_data_ok else R.string.chk_data_info)
    }
}
