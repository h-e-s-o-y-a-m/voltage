package io.github.hesoyam.battery.feature.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import io.github.hesoyam.battery.designsystem.chart.Reference
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.designsystem.chart.RidgeScene
import io.github.hesoyam.battery.designsystem.chart.SeriesStyle
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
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
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.HeroRow
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.NoteItem
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.Tagged
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    val ready = a.level != ReliabilityLevel.INSUFFICIENT
    val reliability = stringResource(
        when (a.level) {
            ReliabilityLevel.INSUFFICIENT -> R.string.rel_insufficient
            ReliabilityLevel.LOW -> R.string.rel_low
            ReliabilityLevel.MEDIUM -> R.string.rel_medium
            ReliabilityLevel.HIGH -> R.string.rel_high
        },
    )
    val estimated = stringResource(Confidence.ESTIMATED.label())
    ScreenList(
        title = stringResource(R.string.health_title),
        sky = p.skyHealth,
        hero = {
            val percent = a.healthPercent
            val capacity = a.estimatedCapacityMah
            if (!ready) {
                // Nothing to show yet: say how far the estimate is instead of an empty "— %".
                HeroRow(a.estimateCount.toString(), "\u00A0" + stringResource(R.string.health_collecting_of, HealthCalculator.MIN_ESTIMATES)) {
                    Text(stringResource(R.string.health_collecting_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.health_collecting_sessions), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                // Without the design capacity there is nothing to compare with, so the capacity itself is shown.
                HeroRow(if (percent != null) Fmt.d(percent, 0) else capacity?.let { Fmt.mah(it) } ?: "—", if (percent != null) "%" else "\u00A0" + Fmt.u.mah) {
                    Tagged(estimated) { Text(stringResource(if (percent != null) R.string.health_of_design else R.string.health_estimated_capacity), style = MaterialTheme.typography.titleMedium) }
                    Text(stringResource(R.string.health_reliability_line, reliability.replaceFirstChar { it.lowercase() }), style = MaterialTheme.typography.bodyMedium)
                }
                a.spread?.let { HeroNote(stringResource(R.string.health_estimates_count, a.estimateCount, Fmt.d(it * 50, 0)), Modifier.padding(top = 10.dp)) }
            }
        },
        scene = if (ready && state.estimates.size >= 2) { { CapacityLandscape(state.estimates, state.design) } } else null,
    ) {
        if (!ready) {
            item(key = "progress") {
                Section {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(HealthCalculator.MIN_ESTIMATES) { i ->
                            Box(Modifier.weight(1f).height(10.dp).background(if (i < a.estimateCount) p.accent else p.surface3, CircleShape))
                        }
                    }
                    Text(stringResource(R.string.health_collecting_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
        if (!state.detailedRecording) item(key = "recording") { NoteItem(stringResource(R.string.health_recording_needed)) }
        val design = state.design
        if (design == null) {
            item(key = "design") { Notice(Icons.Rounded.Straighten, stringResource(R.string.health_design_capacity), stringResource(R.string.health_design_missing), actionLabel = stringResource(R.string.health_design_set), onAction = onOpenSettings) }
        } else {
            item(key = "capacity") {
                Section {
                    ValueRow(stringResource(R.string.health_estimated_capacity), a.estimatedCapacityMah?.takeIf { ready }?.let { Fmt.mah(it) } ?: stringResource(R.string.collecting), unit = if (ready) Fmt.u.mah else "", tag = if (ready) estimated else null)
                    ValueRow(stringResource(R.string.health_design_capacity), Fmt.mah(design.mah.toDouble()), unit = Fmt.u.mah, detail = stringResource(design.source.label()))
                    HealthRows(state, ready, reliability, estimated)
                }
            }
        }
        if (design == null) item(key = "system") { Section { HealthRows(state, ready, reliability, estimated) } }
        item(key = "temp") {
            val detailed = state.sessions.filter { !it.isOngoing && it.quality == RecordingQuality.DETAILED }
            val avg = detailed.mapNotNull { it.stats.avgTempC }.takeIf { it.isNotEmpty() }?.average()
            val max = detailed.mapNotNull { it.stats.maxTempC }.maxOrNull()
            val collecting = stringResource(R.string.collecting)
            Section(title = stringResource(R.string.health_temperature)) {
                ValueRow(stringResource(R.string.health_temp_avg), avg?.let { Fmt.temp(it) } ?: collecting, unit = if (avg != null) Fmt.u.c else "")
                ValueRow(stringResource(R.string.health_temp_max), max?.let { Fmt.temp(it) } ?: collecting, unit = if (max != null) Fmt.u.c else "")
                ValueRow(stringResource(R.string.health_temp_hot, state.tempThreshold.toInt().toString()), durationText(detailed.sumOf { it.stats.timeAboveTempThresholdMs }))
            }
        }
        if (state.estimates.size >= 2) {
            item(key = "history") {
                val change = a.degradationPercentPerYear
                val points = remember(state.estimates) { state.estimates.sortedBy { it.timestamp }.map { ChartPoint(it.timestamp, it.capacityMah) } }
                Section(title = stringResource(R.string.health_history)) {
                    val format: (Double) -> String = { Fmt.mah(it) + " " + Fmt.u.mah }
                    LineChart(
                        listOfNotNull(
                            // A trend line is drawn only when there is enough data to name the trend.
                            if (change != null) ChartSeries(trend(points, change / 100 * (design?.mah?.toDouble() ?: points.first().y!!)), p.textSecondary, style = SeriesStyle.TREND, formatter = format, axisFormatter = { Fmt.mah(it) }) else null,
                            ChartSeries(points, p.accent, style = SeriesStyle.DOTS, formatter = format, axisFormatter = { Fmt.mah(it) }),
                        ),
                        height = 170.dp, yInclude = null, grid = true, xLabel = { Fmt.date(it) }, description = stringResource(R.string.health_history), maxGapMs = Long.MAX_VALUE,
                    )
                }
            }
        }
        item(key = "method") {
            Section(title = stringResource(R.string.health_method)) {
                Text(stringResource(R.string.health_method_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
                Text(stringResource(R.string.health_privileged), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                Note(stringResource(R.string.health_privileged_body))
            }
        }
    }
}

@Composable
private fun HealthRows(state: HealthUiState, ready: Boolean, reliability: String, estimated: String) {
    val a = state.assessment
    val r = state.reading?.snapshot
    val na = stringResource(R.string.not_available)
    if (state.estimates.size >= 2) {
        val change = a.degradationPercentPerYear
        ValueRow(stringResource(R.string.health_degradation), change?.let { Fmt.signed(it, 1) } ?: "—", unit = if (change != null) "%" else "", detail = if (change == null) stringResource(R.string.health_degradation_none) else null, tag = if (change != null) estimated else null)
    }
    if (!ready) ValueRow(stringResource(R.string.health_reliability), reliability)
    ValueRow(stringResource(R.string.health_cycles), r?.cycleCount?.value?.toString() ?: na, detail = if (r?.cycleCount?.isAvailable != true) stringResource(R.string.health_cycles_unavailable) else null)
    ValueRow(stringResource(R.string.health_system_health), r?.let { stringResource(it.systemHealth.label()) } ?: na)
}

/** Capacity estimates as the crest of a ridge, with the capacity of a new battery above them. */
@Composable
private fun CapacityLandscape(estimates: List<CapacityEstimate>, design: DesignCapacity?) {
    val sorted = remember(estimates) { estimates.sortedBy { it.timestamp } }
    val from = sorted.first().timestamp
    val span = (sorted.last().timestamp - from).coerceAtLeast(1)
    val low = sorted.minOf { it.capacityMah }
    val high = maxOf(sorted.maxOf { it.capacityMah }, design?.mah?.toDouble() ?: 0.0)
    val spread = maxOf(high - low, high * 0.02)
    RidgeScene(
        sky = AppTheme.palette.skyHealth, far = emptyList(),
        near = sorted.map { RidgePoint((it.timestamp - from).toFloat() / span, it.capacityMah) },
        // Differences of a few percent would be invisible from zero, so the scene shows the upper part of the scale.
        bottom = low - spread * 1.6, top = high,
        description = stringResource(R.string.health_history), height = 220.dp, dots = true,
        reference = design?.let { Reference(it.mah.toDouble(), stringResource(R.string.health_new_battery, Fmt.mah(it.mah.toDouble()), Fmt.u.mah)) },
        ticks = listOf(Fmt.date(from), Fmt.date(sorted.last().timestamp)),
    )
}

/** Ends of the fitted line: it passes through the average point with the yearly change as its slope. */
private fun trend(points: List<ChartPoint>, mahPerYear: Double): List<ChartPoint> {
    val x = points.map { it.x }.average()
    val y = points.mapNotNull { it.y }.average()
    return listOf(points.first().x, points.last().x).map { ChartPoint(it, y + (it - x) / (365.0 * 86_400_000) * mahPerYear) }
}
