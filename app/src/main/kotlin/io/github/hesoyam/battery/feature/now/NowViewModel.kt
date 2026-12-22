package io.github.hesoyam.battery.feature.now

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
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveAnalysis
import io.github.hesoyam.battery.monitor.LiveResult
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.service.SessionRecorderService
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NowUiState(
    val loading: Boolean = true,
    val reading: BatteryReading? = null,
    val result: LiveResult? = null,
    val recent: List<BatterySample> = emptyList(),
    val gaugeMaxW: Double = 15.0,
    val openSession: ChargingSession? = null,
    val lastSession: ChargingSession? = null,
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

    private val sessions = combine(history.sessions(), history.openSession()) { all, open -> all to open }

    val state: StateFlow<NowUiState> = combine(
        telemetry.latest,
        telemetry.history,
        sessions,
        combine(analytics.model, analytics.health, analytics.designCapacity) { m, h, d -> Triple(m, h, d) },
        combine(settings.settings, capabilities.capabilities) { s, c -> s to c },
    ) { reading, recent, (all, open), (model, health, design), (s, caps) ->
        val result = reading?.let {
            LiveAnalysis.analyze(it.snapshot, recent, open?.startTime, model, health, design?.mah, open?.chargerProfileId != null)
        }
        val historicMax = all.mapNotNull { it.stats.maxPowerW }.maxOrNull() ?: 0.0
        val livePeak = recent.mapNotNull { it.powerW }.maxOrNull() ?: 0.0
        NowUiState(
            loading = reading == null,
            reading = reading,
            result = result,
            recent = recent,
            gaugeMaxW = gaugeScale(maxOf(historicMax, livePeak)),
            openSession = open,
            lastSession = all.firstOrNull { !it.isOngoing },
            settings = s,
            capabilities = caps,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NowUiState())

    fun onVisible() = telemetry.acquire(OWNER, 1_000)

    fun onHidden() = telemetry.release(OWNER)

    /**
     * Repairs the session state if the system never delivered a power event, and starts the detailed
     * recorder if it is on but not running (allowed from the foreground).
     */
    fun ensureRecorder(context: android.content.Context) {
        viewModelScope.launch {
            val s = settings.current()
            val reading = telemetry.readOnce() ?: return@launch
            reading.toSample()?.let { recorder.reconcile(it) }
            if (s.detailedRecording && reading.snapshot.isPlugged) {
                if (SessionRecorderService.start(context)) settings.update { it.copy(recorderStartBlocked = false) }
            }
        }
    }

    fun enableDetailedRecording(context: android.content.Context) {
        viewModelScope.launch {
            settings.update { it.copy(detailedRecording = true) }
            ensureRecorder(context)
        }
    }

    override fun onCleared() {
        telemetry.release(OWNER)
    }

    companion object {
        private const val OWNER = "now-screen"

        /** Gauge full-scale: next "nice" value above the highest power seen on this device (min 10 W). */
        fun gaugeScale(maxSeen: Double): Double {
            val steps = listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 65.0, 80.0, 100.0, 120.0, 150.0, 200.0, 240.0)
            return steps.firstOrNull { it >= maxSeen * 1.05 } ?: steps.last()
        }
    }
}
