package io.github.hesoyam.battery.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.data.provider.BatteryReading
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.domain.session.SessionStatsCalculator
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveAnalysis
import io.github.hesoyam.battery.monitor.LiveResult
import io.github.hesoyam.battery.monitor.LiveTelemetry
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LiveRange(val ms: Long?) { M1(60_000), M5(300_000), M15(900_000), H1(3_600_000), SESSION(null) }

data class RangeStats(val maxW: Double?, val avgW: Double?, val minW: Double?, val durationMs: Long, val levelChange: Int?, val tempChange: Double?)

data class LiveUiState(
    val reading: BatteryReading? = null,
    val samples: List<BatterySample> = emptyList(),
    val range: LiveRange = LiveRange.M5,
    val from: Long = 0,
    val to: Long = 0,
    val stats: RangeStats? = null,
    val result: LiveResult? = null,
    val session: ChargingSession? = null,
    val keepScreenOn: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LiveMonitorViewModel @Inject constructor(
    private val telemetry: LiveTelemetry,
    private val history: HistoryRepository,
    private val analytics: AnalyticsRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val range = MutableStateFlow(LiveRange.M5)

    private val open = history.openSession()
    private val stored = open.flatMapLatest { s -> if (s == null) flowOf(emptyList()) else history.samples(s.id) }

    val state: StateFlow<LiveUiState> = combine(telemetry.latest, telemetry.history, stored, combine(open, range, settings.settings) { o, r, s -> Triple(o, r, s) }, analytics.model) { reading, mem, db, (session, r, s), model ->
        val merged = merge(db, mem)
        val now = reading?.snapshot?.timestamp ?: System.currentTimeMillis()
        val plugged = reading?.snapshot?.isPlugged == true
        val sessionStart = if (plugged) session?.startTime ?: merged.lastOrNull { !it.powerSource.isPlugged }?.timestamp ?: merged.firstOrNull()?.timestamp ?: now else merged.firstOrNull()?.timestamp ?: now
        val from = r.ms?.let { now - it } ?: sessionStart
        val windowed = merged.filter { it.timestamp >= from }
        LiveUiState(
            reading = reading,
            samples = windowed,
            range = r,
            from = from,
            to = now,
            stats = stats(windowed),
            result = reading?.let { LiveAnalysis.analyze(it.snapshot, merged, session?.startTime, model, analytics.health.value, analytics.designCapacity.value?.mah, session?.chargerProfileId != null) },
            session = session,
            keepScreenOn = s.keepScreenOnLive,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveUiState())

    private fun merge(db: List<BatterySample>, mem: List<BatterySample>): List<BatterySample> {
        val lastDb = db.lastOrNull()?.timestamp ?: Long.MIN_VALUE
        return db + mem.filter { it.timestamp > lastDb }
    }

    private fun stats(samples: List<BatterySample>): RangeStats? {
        if (samples.size < 2) return null
        val powers = samples.mapNotNull { s -> s.powerW?.let { io.github.hesoyam.battery.domain.power.PowerMath.Point(s.timestamp, it) } }
        val temps = samples.mapNotNull { it.temperatureC }
        return RangeStats(
            maxW = powers.maxOfOrNull { it.value },
            avgW = SessionStatsCalculator.timeWeightedAverage(powers),
            minW = powers.minOfOrNull { it.value },
            durationMs = samples.last().timestamp - samples.first().timestamp,
            levelChange = samples.last().levelPercent - samples.first().levelPercent,
            tempChange = if (temps.size >= 2) temps.last() - temps.first() else null,
        )
    }

    fun setRange(r: LiveRange) { range.value = r }

    fun setKeepScreenOn(on: Boolean) = viewModelScope.launch { settings.update { it.copy(keepScreenOnLive = on) } }

    fun onVisible() = telemetry.acquire(OWNER, 1_000)

    fun onHidden() = telemetry.release(OWNER)

    override fun onCleared() = telemetry.release(OWNER)

    private companion object { const val OWNER = "live-monitor" }
}
