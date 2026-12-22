package io.github.hesoyam.battery.feature.now

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.provider.BatteryReading
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveAnalysis
import io.github.hesoyam.battery.monitor.LiveResult
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.ui.ridge
import io.github.hesoyam.battery.ui.usualRidge
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NowUiState(
    val loading: Boolean = true,
    val reading: BatteryReading? = null,
    val result: LiveResult? = null,
    val recent: List<BatterySample> = emptyList(),
    /** Usual power by charge level, from history. */
    val usual: List<RidgePoint> = emptyList(),
    /** The same for the charge in progress. */
    val current: List<RidgePoint> = emptyList(),
    val openSession: ChargingSession? = null,
    val lastSession: ChargingSession? = null,
    val lastCurve: List<RidgePoint> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val capabilities: DeviceCapabilities? = null,
)

@HiltViewModel
class NowViewModel @Inject constructor(
    private val telemetry: LiveTelemetry,
    history: HistoryRepository,
    private val analytics: AnalyticsRepository,
    capabilities: CapabilityRepository,
    private val settings: SettingsRepository,
    private val recorder: SessionRecorder,
) : ViewModel() {

    /** Stored samples of the open session: the ridge covers it from the start, not only since the app was opened. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val stored = history.openSession().map { it?.id }.distinctUntilChanged().flatMapLatest { id -> if (id == null) flowOf(emptyList()) else history.samples(id) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val last = history.sessions().map { all -> all.firstOrNull { !it.isOngoing } }.distinctUntilChanged()
        .mapLatest { s -> s to (s?.let { history.powerByLevel(it.id).ridge() } ?: emptyList()) }

    private val sessions = combine(history.openSession(), stored, last) { open, samples, last -> Triple(open, samples, last) }

    val state: StateFlow<NowUiState> = combine(
        telemetry.latest,
        telemetry.history,
        sessions,
        combine(analytics.model, analytics.health, analytics.designCapacity) { m, h, d -> Triple(m, h, d) },
        combine(settings.settings, capabilities.capabilities) { s, c -> s to c },
    ) { reading, recent, (open, stored, last), (model, health, design), (s, caps) ->
        val result = reading?.let {
            LiveAnalysis.analyze(it.snapshot, recent, open?.startTime, model, health, design?.mah, open?.chargerProfileId != null)
        }
        val charge = if (reading?.snapshot?.isPlugged == true) stored + recent.filter { it.timestamp > (stored.lastOrNull()?.timestamp ?: ((open?.startTime ?: 0) - 1)) && it.powerSource.isPlugged } else emptyList()
        NowUiState(
            loading = reading == null,
            reading = reading,
            result = result,
            recent = recent,
            usual = model.levelCurve.usualRidge(),
            current = PowerCurveAnalyzer.perLevel(charge).ridge(),
            openSession = open,
            lastSession = last.first,
            lastCurve = last.second,
            settings = s,
            capabilities = caps,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowUiState())

    fun onVisible() = telemetry.acquire(this, 1_000)

    fun onHidden() = telemetry.release(this)

    private var repair: Job? = null

    /**
     * Repairs the session state if the system never delivered a power event, and starts the detailed
     * recorder if it is on but not running (allowed from the foreground).
     */
    fun ensureRecorder(context: android.content.Context) {
        if (repair?.isActive == true) return
        repair = viewModelScope.launch {
            val s = settings.current()
            val reading = telemetry.readOnce() ?: return@launch
            reading.toSample()?.let { recorder.reconcile(it) }
            if (s.detailedRecording && reading.snapshot.isPlugged) {
                if (SessionRecorderService.start(context)) settings.update { it.copy(recorderStartBlocked = false) }
            }
        }
    }

    /** The screen is back, perhaps from the background settings: tries again what Android refused before. */
    fun retryRecorder(context: android.content.Context) {
        viewModelScope.launch { if (settings.current().recorderStartBlocked) ensureRecorder(context) }
    }

    fun enableDetailedRecording(context: android.content.Context) {
        viewModelScope.launch {
            settings.update { it.copy(detailedRecording = true) }
            ensureRecorder(context)
        }
    }

    override fun onCleared() {
        telemetry.release(this)
    }

    companion object {
        /** Top of the power chart: next "nice" value above the highest power shown (min 10 W). */
        fun gaugeScale(maxSeen: Double): Double {
            val steps = listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 65.0, 80.0, 100.0, 120.0, 150.0, 200.0, 240.0)
            return steps.firstOrNull { it >= maxSeen * 1.05 } ?: steps.last()
        }
    }
}
