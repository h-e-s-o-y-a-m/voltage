package io.github.hesoyam.battery.feature.sessions

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.domain.analytics.HistoryAnalytics
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.domain.insight.InsightEngine
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.ui.ridge
import io.github.hesoyam.battery.ui.usualRidge
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val loaded: Boolean = false,
    val sessions: List<ChargingSession> = emptyList(),
    /** Power by charge level of each session; arrives after the list. */
    val curves: Map<Long, List<RidgePoint>> = emptyMap(),
    val summary: HistoryAnalytics.Summary? = null,
    val insights: List<Insight> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val selecting: Boolean = false,
    val tempThreshold: Double = 40.0,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(history: HistoryRepository, settings: SettingsRepository) : ViewModel() {
    private val selection = MutableStateFlow<Set<Long>?>(null)

    /** Curve with the state of the session it was made from: a charge continued after a short break changes both. */
    private class Curve(private val endTime: Long?, private val samples: Int, val points: List<RidgePoint>) {
        fun isOf(s: ChargingSession) = !s.isOngoing && endTime == s.endTime && samples == s.stats.sampleCount
    }

    private val cache = ConcurrentHashMap<Long, Curve>()

    private fun known(): Map<Long, List<RidgePoint>> = cache.mapValues { it.value.points }

    /**
     * Newest sessions first, in portions, so that the visible rows do not wait for the whole history.
     * An outdated curve stays until the new one is ready, otherwise the row would blink.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val curves = history.sessions().transformLatest { all ->
        cache.keys.retainAll(all.mapTo(HashSet()) { it.id })
        emit(known())
        all.filter { cache[it.id]?.isOf(it) != true }.chunked(12).forEach { part ->
            part.forEach { s -> cache[s.id] = Curve(s.endTime, s.stats.sampleCount, history.powerByLevel(s.id).ridge()) }
            emit(known())
        }
    }

    val state: StateFlow<HistoryUiState> = combine(history.sessions(), curves, selection, settings.settings) { sessions, curves, sel, s ->
        HistoryUiState(
            loaded = true,
            sessions = sessions,
            curves = curves,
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
    /** Power by charge level: in this session and usually. */
    val curve: List<RidgePoint> = emptyList(),
    val usual: List<RidgePoint> = emptyList(),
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
    analytics: AnalyticsRepository,
) : ViewModel() {
    private val id: Long = saved.get<Long>("id") ?: 0

    /** Set before the session is deleted: the page keeps its contents while it slides away. */
    @Volatile private var deleted = false

    val state: StateFlow<SessionUiState> = combine(
        history.session(id), history.samples(id), history.capacityEstimates(), history.chargers(), combine(settings.settings, analytics.model) { st, m -> st to m },
    ) { s, samples, estimates, chargers, (st, model) ->
        SessionUiState(
            loaded = true, session = s, samples = samples,
            curve = PowerCurveAnalyzer.perLevel(samples).ridge(),
            usual = model.levelCurve.usualRidge(),
            estimate = estimates.firstOrNull { it.sessionId == id }, chargers = chargers, tempThreshold = st.statsTempThresholdC,
        )
    }.filter { !deleted }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUiState())

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        deleted = true
        history.deleteSession(id)
        onDone()
    }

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
            withContext(NonCancellable + Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { export.writeSamplesCsv(it, id) } ?: error("no stream") }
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
