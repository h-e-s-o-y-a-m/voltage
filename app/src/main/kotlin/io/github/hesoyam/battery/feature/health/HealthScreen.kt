package io.github.hesoyam.battery.feature.health

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.provider.BatteryReading
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.KeyValueRow
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.domain.health.HealthAssessment
import io.github.hesoyam.battery.domain.health.HealthCalculator
import io.github.hesoyam.battery.domain.health.ReliabilityLevel
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.DesignCapacity
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HealthUiState(
    val assessment: HealthAssessment = HealthCalculator.assess(emptyList(), null),
    val design: DesignCapacity? = null,
    val estimates: List<CapacityEstimate> = emptyList(),
    val sessions: List<ChargingSession> = emptyList(),
    val reading: BatteryReading? = null,
    val detailedRecording: Boolean = false,
    val tempThreshold: Double = 40.0,
)

@HiltViewModel
class HealthViewModel @Inject constructor(
    analytics: AnalyticsRepository,
    history: HistoryRepository,
    private val telemetry: LiveTelemetry,
    settings: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<HealthUiState> = combine(
        analytics.health, analytics.designCapacity, history.capacityEstimates(), history.sessions(),
        combine(telemetry.latest, settings.settings) { r, s -> r to s },
    ) { a, d, e, sessions, (r, s) ->
        HealthUiState(a, d, e, sessions, r, s.detailedRecording, s.statsTempThresholdC)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HealthUiState())

    init { viewModelScope.launch { telemetry.readOnce() } }
}

@Composable
fun HealthScreen(onOpenSettings: () -> Unit, vm: HealthViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val a = state.assessment
    val na = stringResource(R.string.not_available)
    ScreenList(title = stringResource(R.string.health_title)) {
        item(key = "main") {
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(a.healthPercent?.let { Fmt.d(it, 0) } ?: "—", style = AppTheme.numbers.hero, color = if (a.healthPercent != null) p.textPrimary else p.textTertiary)
                    Text(" %", style = AppTheme.numbers.large, color = p.textTertiary, modifier = Modifier.androidPad())
                }
                Text(stringResource(R.string.health_of_design), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrustTag(stringResource(if (a.level == ReliabilityLevel.INSUFFICIENT) Confidence.UNKNOWN.label() else Confidence.ESTIMATED.label()), (if (a.level == ReliabilityLevel.INSUFFICIENT) Confidence.UNKNOWN else Confidence.ESTIMATED).color(p))
                    Spacer(Modifier.height(0.dp))
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.health_estimated_capacity), a.estimatedCapacityMah?.let { Fmt.mah(it) }, Fmt.u.mah, Modifier.weight(1f), missingText = stringResource(R.string.collecting))
                    MetricCell(
                        stringResource(R.string.health_design_capacity), state.design?.mah?.toString(), Fmt.u.mah, Modifier.weight(1f), missingText = na,
                        footnote = state.design?.let { stringResource(R.string.health_design_source, stringResource(it.source.label())) },
                    )
                }
                Spacer(Modifier.height(14.dp))
                KeyValueRow(
                    stringResource(R.string.health_reliability),
                    stringResource(
                        when (a.level) {
                            ReliabilityLevel.INSUFFICIENT -> R.string.rel_insufficient
                            ReliabilityLevel.LOW -> R.string.rel_low
                            ReliabilityLevel.MEDIUM -> R.string.rel_medium
                            ReliabilityLevel.HIGH -> R.string.rel_high
                        },
                    ),
                    detail = a.spread?.let { stringResource(R.string.health_estimates_count, a.estimateCount, Fmt.d(it * 50, 0)) },
                )
            }
        }
        if (a.level == ReliabilityLevel.INSUFFICIENT) {
            item(key = "collect") {
                InfoState(
                    Icons.Rounded.HourglassTop, stringResource(R.string.health_collecting_title),
                    stringResource(R.string.health_collecting_body, a.estimateCount, HealthCalculator.MIN_ESTIMATES) +
                        if (!state.detailedRecording) "\n\n" + stringResource(R.string.health_recording_needed) else "",
                )
            }
        }
        if (state.design == null) {
            item(key = "design") { InfoState(Icons.Rounded.Straighten, stringResource(R.string.health_design_capacity), stringResource(R.string.health_design_missing), actionLabel = stringResource(R.string.health_design_set), onAction = onOpenSettings) }
        }
        if (state.estimates.size >= 2) {
            item(key = "history") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.health_history))
                    LineChart(
                        listOf(ChartSeries(state.estimates.map { ChartPoint(it.timestamp, it.capacityMah) }, p.accent, fill = false, formatter = { Fmt.mah(it) + " " + Fmt.u.mah })),
                        height = 150.dp, yMinFloor = null, xLabel = { Fmt.date(it) }, description = stringResource(R.string.health_history), maxGapMs = Long.MAX_VALUE,
                    )
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow(stringResource(R.string.health_degradation), a.degradationPercentPerYear?.let { Fmt.signed(it, 1) + " %" } ?: stringResource(R.string.health_degradation_none))
                }
            }
        }
        item(key = "system") {
            val r = state.reading?.snapshot
            Panel(Modifier.fillMaxWidth()) {
                KeyValueRow(stringResource(R.string.health_cycles), r?.cycleCount?.value?.toString() ?: na, detail = if (r?.cycleCount?.isAvailable != true) stringResource(R.string.health_cycles_unavailable) else null)
                Hairline()
                KeyValueRow(stringResource(R.string.health_system_health), r?.let { stringResource(it.systemHealth.label()) } ?: na)
            }
        }
        item(key = "temp") {
            val detailed = state.sessions.filter { !it.isOngoing && it.quality == RecordingQuality.DETAILED }
            val avg = detailed.mapNotNull { it.stats.avgTempC }.takeIf { it.isNotEmpty() }?.average()
            val max = detailed.mapNotNull { it.stats.maxTempC }.maxOrNull()
            val hot = detailed.sumOf { it.stats.timeAboveTempThresholdMs }
            Panel(Modifier.fillMaxWidth()) {
                SectionLabel(stringResource(R.string.health_temperature))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.health_temp_avg), avg?.let { Fmt.temp(it) }, Fmt.u.c, Modifier.weight(1f), missingText = stringResource(R.string.collecting))
                    MetricCell(stringResource(R.string.health_temp_max), max?.let { Fmt.temp(it) }, Fmt.u.c, Modifier.weight(1f), missingText = stringResource(R.string.collecting))
                    MetricCell(stringResource(R.string.health_temp_hot, state.tempThreshold.toInt().toString()), durationText(hot), "", Modifier.weight(1f), missingText = "")
                }
            }
        }
        item(key = "method") {
            Panel(Modifier.fillMaxWidth(), tone = 2) {
                SectionLabel(stringResource(R.string.health_method))
                Text(stringResource(R.string.health_method_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.health_privileged), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.health_privileged_body), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
            }
        }
    }
}

private fun Modifier.androidPad(): Modifier = this.then(Modifier.padding(bottom = 12.dp))
