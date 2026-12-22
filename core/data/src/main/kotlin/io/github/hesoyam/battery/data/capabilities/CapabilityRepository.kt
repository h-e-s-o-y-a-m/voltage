package io.github.hesoyam.battery.data.capabilities

import android.content.Context
import androidx.annotation.VisibleForTesting
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.data.oem.OemAdapters
import io.github.hesoyam.battery.data.platform.BatteryReader
import io.github.hesoyam.battery.data.platform.DesignCapacityReader
import io.github.hesoyam.battery.data.platform.RawBatteryReading
import io.github.hesoyam.battery.domain.power.CurrentNormalizer
import io.github.hesoyam.battery.domain.power.CurrentSignDetector
import io.github.hesoyam.battery.domain.power.CurrentUnitDetector
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.CurrentSign
import io.github.hesoyam.battery.model.CurrentUnit
import io.github.hesoyam.battery.model.DeviceCapabilities
import io.github.hesoyam.battery.model.MetricSupport
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Device Capabilities: discovers which battery metrics this device really provides, in which units
 * and with which sign. Runs a short probe on first launch, then keeps learning from live readings
 * (the current sign can only be proven from readings taken while running on battery).
 */
@Singleton
class CapabilityRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reader: BatteryReader,
    private val designCapacityReader: DesignCapacityReader,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val adapter = OemAdapters.forDevice(Build.MANUFACTURER, Build.BRAND)
    private val _capabilities = MutableStateFlow(DeviceCapabilities.unprobed(Build.MANUFACTURER, Build.MODEL, Build.VERSION.SDK_INT, adapter.id))
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities
    private val mutex = Mutex()
    private var loaded = false

    private val unpluggedRaw = ArrayDeque<Long>()
    private val anyRaw = ArrayDeque<Long>()
    private val averageRaw = ArrayDeque<Long>()
    private var lastLearnElapsed = 0L

    val oemAdapter get() = adapter

    /** Loads stored capabilities, probing the device if they were never determined. */
    suspend fun ensureLoaded(): DeviceCapabilities = mutex.withLock {
        if (!loaded) {
            val stored = context.capabilityStore.data.first()[KEY]?.let { runCatching { json.decodeFromString<DeviceCapabilities>(it) }.getOrNull() }
            loaded = true
            if (stored != null && stored.sdkInt == Build.VERSION.SDK_INT && stored.model == Build.MODEL) {
                _capabilities.value = stored
                return@withLock stored
            }
        }
        if (_capabilities.value.probedAt == 0L) probeLocked()
        _capabilities.value
    }

    /** Forces a fresh probe (Charging Lab → "Re-run device check"). */
    suspend fun reprobe(): DeviceCapabilities = mutex.withLock {
        unpluggedRaw.clear()
        anyRaw.clear()
        averageRaw.clear()
        probeLocked()
        _capabilities.value
    }

    private suspend fun probeLocked() {
        val readings = mutableListOf<RawBatteryReading>()
        repeat(PROBE_SAMPLES) { i ->
            reader.read()?.let(readings::add)
            if (i < PROBE_SAMPLES - 1) delay(PROBE_INTERVAL_MS)
        }
        val caps = analyze(readings, _capabilities.value)
        save(caps)
    }

    internal fun analyze(readings: List<RawBatteryReading>, previous: DeviceCapabilities): DeviceCapabilities {
        val currents = readings.map { it.currentNow }
        // Unit detection only on an active battery: a full battery on a charger trickles a few
        // mA, which in µA (e.g. 7 000) looks exactly like amperes reported in mA.
        val unit = CurrentUnitDetector.detect(readings.filterNot { isIdle(it) }.map { it.currentNow })
        val unplugged = readings.filter { it.plugged <= 0 }.map { it.currentNow }
        val sign = CurrentSignDetector.detect(unplugged)
        // Provisional sign from charging readings if we could not observe discharging yet.
        val provisional = if (sign.sign == CurrentSign.UNKNOWN) provisionalSign(readings) else null
        val design = designCapacityReader.read()
        // A full battery on a charger legitimately reports ~0 A and a frozen charge counter;
        // that proves nothing about support, so leave those metrics UNTESTED and learn later.
        val idle = readings.isNotEmpty() && readings.all { isIdle(it) }
        return previous.copy(
            probedAt = System.currentTimeMillis(),
            currentNow = support(currents, idle = idle),
            currentAverage = support(readings.map { it.currentAverage }, zeroIsUnsupported = true, idle = idle),
            chargeCounter = support(readings.map { it.chargeCounter.toLong() }, idle = idle),
            energyCounter = support(readings.map { it.energyCounter }),
            voltage = if (readings.any { it.voltageExtra > 0 }) MetricSupport.SUPPORTED else MetricSupport.UNSUPPORTED,
            temperature = if (readings.any { it.temperatureExtra != Int.MIN_VALUE && it.temperatureExtra != 0 }) MetricSupport.SUPPORTED else MetricSupport.UNSUPPORTED,
            cycleCount = if (readings.any { (it.cycleCountExtra ?: -1) >= 0 }) MetricSupport.SUPPORTED else MetricSupport.UNSUPPORTED,
            chargeTimeRemaining = if (Build.VERSION.SDK_INT >= 28) MetricSupport.SUPPORTED else MetricSupport.UNSUPPORTED,
            chargerMaxValues = if (readings.any { (it.maxChargingCurrentExtra ?: 0) > 0 }) MetricSupport.SUPPORTED else MetricSupport.UNTESTED,
            currentUnit = unit.unit,
            currentUnitConfidence = if (unit.unit == CurrentUnit.UNKNOWN) Confidence.UNKNOWN else Confidence.ESTIMATED,
            currentSign = provisional ?: sign.sign,
            currentSignConfidence = when {
                sign.sign != CurrentSign.UNKNOWN -> Confidence.CONFIRMED
                provisional != null -> Confidence.POSSIBLE
                else -> Confidence.UNKNOWN
            },
            designCapacityMah = design?.mah,
            designCapacitySource = design?.source,
        )
    }

    /** While charging below 95 % the battery current is normally positive. Weak evidence only. */
    private fun provisionalSign(readings: List<RawBatteryReading>): CurrentSign? {
        val charging = readings.filter { it.plugged > 0 && it.status == 2 && it.level in 0..94 }
            .map { it.currentNow }.filter { it != 0L && !CurrentNormalizer.isUnsupportedSentinel(it) }
        if (charging.size < 4) return null
        val positive = charging.count { it > 0 }.toDouble() / charging.size
        return when {
            positive >= 0.8 -> CurrentSign.STANDARD
            positive <= 0.2 -> CurrentSign.INVERTED
            else -> null
        }
    }

    /**
     * Called with live readings. Refines unit and sign over time; cheap (in-memory, persisted only
     * when a conclusion changes). Samples are thinned to one per 10 s so a burst of UI samples does
     * not count as independent evidence.
     */
    suspend fun learn(raw: RawBatteryReading) {
        // Readings arrive from several coroutines. While a probe holds the lock there is nothing to add.
        if (!mutex.tryLock()) return
        try {
            learnLocked(raw)
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun learnLocked(raw: RawBatteryReading) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLearnElapsed < LEARN_SPACING_MS) return
        lastLearnElapsed = now
        if (CurrentNormalizer.isUnsupportedSentinel(raw.currentNow) || raw.currentNow == 0L) return
        if (!isIdle(raw)) {
            anyRaw.addLast(raw.currentNow)
            if (anyRaw.size > 60) anyRaw.removeFirst()
        }
        if (raw.plugged <= 0) {
            unpluggedRaw.addLast(raw.currentNow)
            if (unpluggedRaw.size > 60) unpluggedRaw.removeFirst()
        }
        if (!CurrentNormalizer.isUnsupportedSentinel(raw.currentAverage) && raw.currentAverage != 0L) {
            averageRaw.addLast(raw.currentAverage)
            if (averageRaw.size > 60) averageRaw.removeFirst()
        }
        val caps = _capabilities.value
        var updated = caps
        // Gauges that refresh slower than the probe look static in it. A change proves they are live.
        if (caps.currentNow == MetricSupport.STATIC_VALUE && anyRaw.distinct().size > 1) {
            updated = updated.copy(currentNow = MetricSupport.SUPPORTED)
        }
        if (caps.currentAverage == MetricSupport.STATIC_VALUE && averageRaw.distinct().size > 1) {
            updated = updated.copy(currentAverage = MetricSupport.SUPPORTED)
        }
        // A non-zero current proves the property works even if the first probe saw only zeros.
        if (caps.currentNow == MetricSupport.UNTESTED || caps.currentNow == MetricSupport.UNSUPPORTED) {
            updated = updated.copy(currentNow = MetricSupport.SUPPORTED)
        }
        if (unpluggedRaw.size >= LEARN_MIN && caps.currentSignConfidence != Confidence.CONFIRMED) {
            val sign = CurrentSignDetector.detect(unpluggedRaw.toList())
            if (sign.sign != CurrentSign.UNKNOWN) updated = updated.copy(currentSign = sign.sign, currentSignConfidence = Confidence.CONFIRMED)
        }
        if (anyRaw.size >= LEARN_MIN && caps.currentUnitConfidence != Confidence.CONFIRMED) {
            val unit = CurrentUnitDetector.detect(anyRaw.toList())
            if (unit.unit != CurrentUnit.UNKNOWN) {
                // 30+ spaced samples spanning several minutes: treat as settled.
                updated = updated.copy(currentUnit = unit.unit, currentUnitConfidence = if (anyRaw.size >= 30) Confidence.CONFIRMED else Confidence.ESTIMATED)
            }
        }
        if (updated != caps) save(updated)
    }

    private suspend fun save(caps: DeviceCapabilities) {
        _capabilities.value = caps
        context.capabilityStore.edit { it[KEY] = json.encodeToString(DeviceCapabilities.serializer(), caps) }
    }

    @VisibleForTesting
    internal suspend fun replaceForTest(caps: DeviceCapabilities) = save(caps)

    private fun isIdle(r: RawBatteryReading): Boolean =
        r.plugged > 0 && (r.status == BatteryManager.BATTERY_STATUS_FULL || r.status == BatteryManager.BATTERY_STATUS_NOT_CHARGING || r.level >= 99)

    internal fun support(values: List<Long>, zeroIsUnsupported: Boolean = false, idle: Boolean = false): MetricSupport {
        val valid = values.filter { !CurrentNormalizer.isUnsupportedSentinel(it) && !(zeroIsUnsupported && it == 0L) }
        return when {
            valid.isEmpty() -> if (idle && !zeroIsUnsupported) MetricSupport.UNTESTED else MetricSupport.UNSUPPORTED
            valid.all { it == 0L } -> if (idle) MetricSupport.UNTESTED else MetricSupport.UNSUPPORTED
            valid.distinct().size == 1 && values.size >= 4 -> if (idle) MetricSupport.UNTESTED else MetricSupport.STATIC_VALUE
            else -> MetricSupport.SUPPORTED
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("capabilities_v2") // v2: unit detection ignores idle-full readings
        const val PROBE_SAMPLES = 8
        const val PROBE_INTERVAL_MS = 500L
        const val LEARN_SPACING_MS = 10_000L
        const val LEARN_MIN = 12
    }
}

private val Context.capabilityStore: DataStore<Preferences> by preferencesDataStore(name = "capabilities")
