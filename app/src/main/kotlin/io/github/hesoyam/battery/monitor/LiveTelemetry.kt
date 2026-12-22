package io.github.hesoyam.battery.monitor

import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.provider.BatteryReading
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.model.BatterySample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared live telemetry. Several consumers (visible screens, the session recorder service) can
 * request readings at different intervals; one sampler runs at the fastest requested interval and
 * stops completely when nobody needs it. Recent samples are kept in memory so the live charts
 * survive rotation and backgrounding.
 */
@Singleton
class LiveTelemetry @Inject constructor(private val provider: BatteryDataProvider) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val owners = LinkedHashMap<Any, Long>()
    private var job: Job? = null
    private var runningInterval = 0L

    private val _latest = MutableStateFlow<BatteryReading?>(null)
    val latest: StateFlow<BatteryReading?> = _latest.asStateFlow()

    private val _history = MutableStateFlow<List<BatterySample>>(emptyList())

    /** Recent samples (at most [HISTORY_LIMIT], ~2 h at 1 s). */
    val history: StateFlow<List<BatterySample>> = _history.asStateFlow()

    /** [owner] is the consumer itself: the same screen can be open twice while one copy slides away. */
    @Synchronized
    fun acquire(owner: Any, intervalMs: Long) {
        owners[owner] = intervalMs
        restartIfNeeded()
    }

    @Synchronized
    fun release(owner: Any) {
        owners.remove(owner)
        restartIfNeeded()
    }

    fun isActive(): Boolean = job?.isActive == true

    /** One-shot read, without starting the sampler. */
    suspend fun readOnce(): BatteryReading? = provider.read()?.also { _latest.value = it }

    private fun restartIfNeeded() {
        val wanted = owners.values.minOrNull()
        if (wanted == null) {
            job?.cancel()
            job = null
            runningInterval = 0
            return
        }
        if (job?.isActive == true && wanted == runningInterval) return
        job?.cancel()
        runningInterval = wanted
        job = scope.launch {
            provider.readings(wanted).collect { reading ->
                _latest.value = reading
                reading.toSample()?.let { s ->
                    val list = _history.value
                    // Battery broadcasts can arrive between ticks; keep samples at least 500 ms apart.
                    if (list.isEmpty() || s.timestamp - list.last().timestamp >= 500) {
                        _history.value = if (list.size >= HISTORY_LIMIT) list.drop(list.size - HISTORY_LIMIT + 1) + s else list + s
                    }
                }
            }
        }
    }

    companion object {
        const val HISTORY_LIMIT = 7_200
    }
}
