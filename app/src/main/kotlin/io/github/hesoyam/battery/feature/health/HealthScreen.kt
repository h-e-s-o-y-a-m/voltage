package io.github.hesoyam.battery.feature.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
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
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
                if (a.level == ReliabilityLevel.INSUFFICIENT) {
                    // Nothing to show yet: say how far the estimate is instead of an empty "— %".
                    Text(stringResource(R.string.health_collecting_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(HealthCalculator.MIN_ESTIMATES) { i ->
                            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (i < a.estimateCount) p.accent else p.surface3))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.health_collecting_body, a.estimateCount, HealthCalculator.MIN_ESTIMATES), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    if (!state.detailedRecording) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.health_recording_needed), style = MaterialTheme.typography.bodyMedium, color = p.warm)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f)) {
                            Text(a.healthPercent?.let { Fmt.d(it, 0) } ?: "—", style = AppTheme.numbers.hero, modifier = Modifier.alignByBaseline())
                            Spacer(Modifier.width(6.dp))
                            Text("%", style = AppTheme.numbers.large, color = p.textTertiary, modifier = Modifier.alignByBaseline())
                        }
                        TrustTag(stringResource(Confidence.ESTIMATED.label()), Confidence.ESTIMATED.color(p))
                    }
                    Text(stringResource(R.string.health_of_design), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                }
                Spacer(Modifier.height(16.dp))
                Hairline()
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.health_estimated_capacity), a.estimatedCapacityMah?.let { Fmt.mah(it) }, Fmt.u.mah, Modifier.weight(1f), missingText = stringResource(R.string.collecting))
                    MetricCell(
                        stringResource(R.string.health_design_capacity), state.design?.let { Fmt.mah(it.mah.toDouble()) }, Fmt.u.mah, Modifier.weight(1f), missingText = na,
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
        if (state.design == null) {
            item(key = "design") { InfoState(Icons.Rounded.Straighten, stringResource(R.string.health_design_capacity), stringResource(R.string.health_design_missing), actionLabel = stringResource(R.string.health_design_set), onAction = onOpenSettings) }
        }
        if (state.estimates.size >= 2) {
            item(key = "history") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.health_history))
                    LineChart(
                        listOf(ChartSeries(state.estimates.map { ChartPoint(it.timestamp, it.capacityMah) }, p.accent, fill = false, formatter = { Fmt.mah(it) + " " + Fmt.u.mah }, axisFormatter = { Fmt.mah(it) })),
                        height = 150.dp, yInclude = null, xLabel = { Fmt.date(it) }, description = stringResource(R.string.health_history), maxGapMs = Long.MAX_VALUE,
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
            Panel(Modifier.fillMaxWidth(), tone = 0) {
                SectionLabel(stringResource(R.string.health_method))
                Text(stringResource(R.string.health_method_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.health_privileged), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.health_privileged_body), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
            }
        }
    }
}
