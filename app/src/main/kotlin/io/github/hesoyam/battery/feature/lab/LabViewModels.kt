package io.github.hesoyam.battery.feature.lab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.oem.OemAdapter
import io.github.hesoyam.battery.data.provider.BatteryReading
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.domain.analytics.HistoryAnalytics
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.DesignCapacity
import io.github.hesoyam.battery.monitor.HistoryModel
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.privileged.PrivilegedValue
import io.github.hesoyam.battery.privileged.ShizukuManager
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LabUiState(
    val reading: BatteryReading? = null,
    val caps: DeviceCapabilities? = null,
    val adapter: OemAdapter? = null,
    val shizuku: ShizukuManager.State = ShizukuManager.State.UNAVAILABLE,
    val privileged: List<PrivilegedValue> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val design: DesignCapacity? = null,
)

@HiltViewModel
class LabViewModel @Inject constructor(
    private val telemetry: LiveTelemetry,
    private val capabilities: CapabilityRepository,
    private val shizuku: ShizukuManager,
    private val settings: SettingsRepository,
    analytics: AnalyticsRepository,
) : ViewModel() {
    val state: StateFlow<LabUiState> = combine(
        telemetry.latest, capabilities.capabilities, combine(shizuku.state, shizuku.values) { s, v -> s to v }, settings.settings, analytics.designCapacity,
    ) { r, c, (ss, values), s, d ->
        LabUiState(r, c, capabilities.oemAdapter, ss, values, s, d)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LabUiState())

    init { shizuku.refreshState() }

    fun onVisible() = telemetry.acquire(OWNER, 1_000)
    fun onHidden() = telemetry.release(OWNER)
    override fun onCleared() = telemetry.release(OWNER)

    fun reprobe() = viewModelScope.launch { capabilities.reprobe() }
    fun requestShizuku() = shizuku.requestPermission()
    fun readPrivileged() = viewModelScope.launch { shizuku.readPowerSupply() }
    fun setHighRes(on: Boolean) = viewModelScope.launch { settings.update { it.copy(highResolutionRecording = on) } }
    fun setWakeLock(on: Boolean) = viewModelScope.launch { settings.update { it.copy(wakeLockWhileCharging = on) } }

    private companion object { const val OWNER = "lab" }
}

@HiltViewModel
class AnalyzerViewModel @Inject constructor(analytics: AnalyticsRepository) : ViewModel() {
    val model: StateFlow<HistoryModel> = analytics.model
}

data class ChargersUiState(val stats: List<HistoryAnalytics.ChargerStats> = emptyList(), val loaded: Boolean = false)

@HiltViewModel
class ChargersViewModel @Inject constructor(private val history: HistoryRepository) : ViewModel() {
    val state: StateFlow<ChargersUiState> = combine(history.sessions(), history.chargers()) { s, c ->
        ChargersUiState(HistoryAnalytics.byCharger(s, c), true)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChargersUiState())

    fun add(name: String) = viewModelScope.launch { if (name.isNotBlank()) history.addCharger(name) }
    fun rename(p: ChargerProfile, name: String) = viewModelScope.launch { if (name.isNotBlank()) history.renameCharger(p.id, name) }
    fun delete(p: ChargerProfile) = viewModelScope.launch {
        history.allSessions().filter { it.chargerProfileId == p.id }.forEach { history.setCharger(it.id, null) }
        history.deleteCharger(p.id)
    }
}
