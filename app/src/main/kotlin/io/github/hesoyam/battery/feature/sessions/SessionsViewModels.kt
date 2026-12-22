package io.github.hesoyam.battery.feature.sessions

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.domain.analytics.HistoryAnalytics
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.domain.insight.InsightEngine
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val loaded: Boolean = false,
    val sessions: List<ChargingSession> = emptyList(),
    val summary: HistoryAnalytics.Summary? = null,
    val insights: List<Insight> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val selecting: Boolean = false,
    val tempThreshold: Double = 40.0,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(history: HistoryRepository, settings: SettingsRepository) : ViewModel() {
    private val selection = MutableStateFlow<Set<Long>?>(null)

    val state: StateFlow<HistoryUiState> = combine(history.sessions(), selection, settings.settings) { sessions, sel, s ->
        HistoryUiState(
            loaded = true,
            sessions = sessions,
            summary = HistoryAnalytics.summarize(sessions),
            insights = InsightEngine.history(sessions, s.statsTempThresholdC),
            selected = sel ?: emptySet(),
            selecting = sel != null,
            tempThreshold = s.statsTempThresholdC,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun toggleSelecting() { selection.value = if (selection.value == null) emptySet() else null }

    fun toggle(id: Long) {
        val cur = selection.value ?: return
        selection.value = when {
            id in cur -> cur - id
            cur.size >= 2 -> setOf(cur.last(), id)
            else -> cur + id
        }
    }
}

data class SessionUiState(
    val loaded: Boolean = false,
    val session: ChargingSession? = null,
    val samples: List<BatterySample> = emptyList(),
    val curve: List<PowerCurveAnalyzer.Bin> = emptyList(),
    val estimate: CapacityEstimate? = null,
    val chargers: List<ChargerProfile> = emptyList(),
    val tempThreshold: Double = 40.0,
)

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val history: HistoryRepository,
    private val export: ExportService,
    settings: SettingsRepository,
) : ViewModel() {
    private val id: Long = saved.get<Long>("id") ?: 0

    val state: StateFlow<SessionUiState> = combine(
        history.session(id), history.samples(id), history.capacityEstimates(), history.chargers(), settings.settings,
    ) { s, samples, estimates, chargers, st ->
        SessionUiState(true, s, samples, PowerCurveAnalyzer.byLevel(samples), estimates.firstOrNull { it.sessionId == id }, chargers, st.statsTempThresholdC)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUiState())

    fun delete(onDone: () -> Unit) = viewModelScope.launch { history.deleteSession(id); onDone() }

    fun setCharger(profileId: Long?) = viewModelScope.launch { history.setCharger(id, profileId) }

    fun addChargerAndAssign(name: String) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        val pid = history.addCharger(name)
        history.setCharger(id, pid)
    }

    /** Latest typed text; a single collector writes it, so quick edits are saved in order. */
    private val note = MutableStateFlow<String?>(null)

    init { viewModelScope.launch { note.filterNotNull().collect { history.setNote(id, it) } } }

    fun setNote(text: String) { note.value = text }

    fun exportSamples(context: android.content.Context, uri: Uri, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = try {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { export.writeSamplesCsv(it, id) } ?: error("no stream") }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        onResult(ok)
    }
}

data class CompareUiState(val comparison: HistoryAnalytics.Comparison? = null, val a: List<BatterySample> = emptyList(), val b: List<BatterySample> = emptyList(), val loaded: Boolean = false)

@HiltViewModel
class CompareViewModel @Inject constructor(saved: SavedStateHandle, history: HistoryRepository) : ViewModel() {
    private val a: Long = saved.get<Long>("a") ?: 0
    private val b: Long = saved.get<Long>("b") ?: 0
    val state: StateFlow<CompareUiState> = combine(history.session(a), history.session(b), history.samples(a), history.samples(b)) { sa, sb, la, lb ->
        CompareUiState(if (sa != null && sb != null) HistoryAnalytics.compare(sa, sb) else null, la, lb, true)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompareUiState())
}
