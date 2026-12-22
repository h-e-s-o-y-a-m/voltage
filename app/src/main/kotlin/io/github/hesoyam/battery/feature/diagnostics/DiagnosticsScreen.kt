package io.github.hesoyam.battery.feature.diagnostics

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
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
import io.github.hesoyam.battery.feature.live.TEMPERATURE
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.text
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
    val report = state.report?.takeIf { state.loaded && state.plugged }
    ScreenList(
        title = stringResource(R.string.diag_title), onBack = onBack,
        hero = {
            if (report == null) {
                HeroNote(stringResource(R.string.diag_intro))
            } else {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(report.overall.icon(), null, Modifier.size(44.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(
                                when (report.overall) {
                                    CheckStatus.PROBLEM -> R.string.diag_overall_problem
                                    CheckStatus.ATTENTION -> R.string.diag_overall_attention
                                    CheckStatus.NOT_CHECKED -> R.string.diag_overall_unknown
                                    else -> R.string.diag_overall_ok
                                },
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        HeroNote(stringResource(R.string.diag_intro), Modifier.padding(top = 4.dp))
                    }
                }
                if (report.windowMs < DiagnosticsEngine.MIN_WINDOW_MS) {
                    HeroNote(stringResource(R.string.diag_collecting, "${report.windowMs / 1000} " + stringResource(R.string.unit_s)), Modifier.padding(top = 14.dp, bottom = 6.dp))
                    LinearProgressIndicator(
                        progress = { (report.windowMs / DiagnosticsEngine.MIN_WINDOW_MS.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp), color = p.onSky, trackColor = p.onSky.copy(alpha = 0.25f),
                        strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                    )
                }
            }
        },
    ) {
        if (!state.loaded) return@ScreenList
        if (report == null) {
            item { Notice(Icons.Rounded.ElectricalServices, stringResource(R.string.diag_not_plugged_title), stringResource(R.string.diag_not_plugged_body)) }
            return@ScreenList
        }
        if (report.recommendations.isNotEmpty()) {
            item(key = "recs") {
                Section(title = stringResource(R.string.diag_recommendations)) {
                    report.recommendations.forEach { r ->
                        Text(stringResource(r.text()), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                        Hairline()
                    }
                }
            }
        }
        item(key = "checks") {
            // What needs attention comes first; the order within one status stays as the engine gives it.
            val checks = report.checks.sortedBy { ORDER.indexOf(it.status) }
            Section(title = stringResource(R.string.diag_checks)) {
                checks.forEach { CheckRow(context, it, p) }
                Footnote(checks.filter { it.status != CheckStatus.NOT_CHECKED }.map { it.confidence }.toSet())
            }
        }
    }
}

private val ORDER = listOf(CheckStatus.PROBLEM, CheckStatus.ATTENTION, CheckStatus.INFO, CheckStatus.OK, CheckStatus.NOT_CHECKED)

private fun CheckStatus.icon(): ImageVector = when (this) {
    CheckStatus.OK -> Icons.Rounded.CheckCircle
    CheckStatus.ATTENTION -> Icons.Rounded.Warning
    CheckStatus.PROBLEM -> Icons.Rounded.Error
    CheckStatus.INFO -> Icons.Rounded.Info
    CheckStatus.NOT_CHECKED -> Icons.Rounded.HourglassEmpty
}

@Composable
private fun CheckRow(context: Context, c: CheckResult, p: Palette) {
    val color: Color = when (c.status) {
        CheckStatus.OK -> p.normal
        CheckStatus.ATTENTION -> p.warm
        CheckStatus.PROBLEM -> p.hot
        CheckStatus.INFO -> p.discharge
        CheckStatus.NOT_CHECKED -> p.textSecondary
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Icon(c.status.icon(), null, Modifier.size(22.dp), tint = color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(c.id.title()), style = MaterialTheme.typography.titleMedium)
            context.describe(c)?.let { Note(it, Modifier.padding(top = 2.dp)) }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(c.status.label()), style = MaterialTheme.typography.labelMedium)
            if (c.status != CheckStatus.NOT_CHECKED && c.confidence != Confidence.CONFIRMED) TrustTag(stringResource(c.confidence.label()), Modifier.padding(top = 4.dp))
        }
    }
    Hairline()
}

/** Explains the marks used in the list above, and only those. */
@Composable
private fun Footnote(used: Set<Confidence>) {
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (Confidence.ESTIMATED in used) Mark(Confidence.ESTIMATED, R.string.diag_note_estimated)
        if (Confidence.POSSIBLE in used) Mark(Confidence.POSSIBLE, R.string.diag_note_possible)
        if (Confidence.CONFIRMED in used) Note(stringResource(R.string.diag_note_plain))
    }
}

@Composable
private fun Mark(confidence: Confidence, note: Int) {
    Row {
        TrustTag(stringResource(confidence.label()))
        Note(stringResource(note), Modifier.padding(start = 6.dp))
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
