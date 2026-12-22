package io.github.hesoyam.battery.monitor

import androidx.compose.foundation.layout.size
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.Bin
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.health.HealthAssessment
import io.github.hesoyam.battery.domain.health.HealthCalculator
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.RecordingQuality
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/** Design capacity with its provenance (user value wins over the system value). */
data class DesignCapacity(val mah: Int, val source: DataSource)

data class HistoryModel(
    val levelCurve: List<PowerCurveAnalyzer.Bin> = emptyList(),
    val temperatureCurve: List<PowerCurveAnalyzer.Bin> = emptyList(),
    val rateBands: Map<Int, Double> = emptyMap(),
    val chargingSampleCount: Int = 0,
)

/**
 * Derived, history-based knowledge (typical power curve, learned charge rate per level band,
 * capacity / health assessment). Recomputed lazily, only when the session list changes.
 */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
class AnalyticsRepository @Inject constructor(
    private val history: HistoryRepository,
    private val capabilities: CapabilityRepository,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val designCapacity: StateFlow<DesignCapacity?> = combine(capabilities.capabilities, settings.settings) { caps, s ->
        s.designCapacityOverrideMah?.let { DesignCapacity(it, DataSource.USER_INPUT) }
            ?: caps.designCapacityMah?.let { DesignCapacity(it, caps.designCapacitySource ?: DataSource.SYSTEM_RESOURCES) }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    val model: StateFlow<HistoryModel> = history.sessions()
        .map { list -> list.filter { !it.isOngoing && it.quality == RecordingQuality.DETAILED }.map { it.id } }
        .distinctUntilChanged()
        .debounce(500)
        .mapLatest { ids ->
            val perSession = ids.take(20).map { history.samplesOnce(it) }
            HistoryModel(
                levelCurve = PowerCurveAnalyzer.byLevelAcross(perSession),
                temperatureCurve = PowerCurveAnalyzer.byTemperatureAcross(perSession),
                rateBands = PowerCurveAnalyzer.ratePerLevelBand(perSession),
                chargingSampleCount = perSession.sumOf { it.size },
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, HistoryModel())

    val health: StateFlow<HealthAssessment> = combine(history.capacityEstimates(), designCapacity) { estimates, design ->
        HealthCalculator.assess(estimates, design?.mah)
    }.stateIn(scope, SharingStarted.Eagerly, HealthCalculator.assess(emptyList(), null))
}
