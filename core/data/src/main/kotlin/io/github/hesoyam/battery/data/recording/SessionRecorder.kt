package io.github.hesoyam.battery.data.recording

import androidx.room.withTransaction
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.db.SessionEntity
import io.github.hesoyam.battery.data.db.toEntity
import io.github.hesoyam.battery.data.db.toModel
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.domain.health.CapacityEstimator
import io.github.hesoyam.battery.domain.session.SessionBoundaryPolicy
import io.github.hesoyam.battery.domain.session.SessionStatsCalculator
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes charging sessions. Used by the power-connection receivers (basic recording), the
 * foreground session recorder (detailed recording) and the periodic snapshot worker. Samples are
 * buffered and written in batches to keep disk wake-ups rare.
 */
@Singleton
class SessionRecorder @Inject constructor(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) {
    private val mutex = Mutex()
    private val buffer = ArrayList<BatterySample>()
    private var bufferSessionId: Long? = null
    private var lastFlush = 0L
    private val policy = SessionBoundaryPolicy()
    private val capacityEstimator = CapacityEstimator()

    /** Opens (or resumes) the session for a newly connected power source. Returns its id. */
    suspend fun onPlugged(sample: BatterySample, quality: RecordingQuality): Long = mutex.withLock { openLocked(sample, quality) }

    /**
     * Returns [sessionId] while that session exists. If the user deleted it (or restored a backup)
     * in the middle of a charge, opens a new one so the recorder can carry on. A session that is
     * merely closed is left alone: its charger was unplugged.
     */
    suspend fun ensureSession(sessionId: Long, sample: BatterySample): Long = mutex.withLock {
        if (db.sessions().get(sessionId) != null) sessionId else openLocked(sample, RecordingQuality.DETAILED)
    }

    private suspend fun openLocked(sample: BatterySample, quality: RecordingQuality): Long {
        flushLocked()
        val last = db.sessions().latest()
        val decision = policy.onPlugged(sample.timestamp, sample.powerSource, last?.let { SessionBoundaryPolicy.LastSession(it.id, it.endTime, PowerSource.valueOf(it.powerSource)) })
        val id = when (decision) {
            is SessionBoundaryPolicy.Decision.Resume -> {
                val s = db.sessions().get(decision.sessionId)!!
                val upgraded = if (quality == RecordingQuality.DETAILED) RecordingQuality.DETAILED.name else s.quality
                db.sessions().update(s.copy(endTime = null, quality = upgraded))
                s.id
            }
            SessionBoundaryPolicy.Decision.StartNew -> db.sessions().insert(newSession(sample, quality))
        }
        buffer += sample
        bufferSessionId = id
        flushLocked()
        return id
    }

    /** Marks the open session as detailed (the recorder started after the plug event). */
    suspend fun markDetailed(sessionId: Long) = mutex.withLock {
        db.sessions().get(sessionId)?.let { if (it.quality != RecordingQuality.DETAILED.name) db.sessions().update(it.copy(quality = RecordingQuality.DETAILED.name)) }
    }

    /** Adds a sample to the open session (or to discharge history when [sessionId] is null). */
    suspend fun record(sample: BatterySample, sessionId: Long?, flushEveryMs: Long = 30_000) = mutex.withLock {
        if (bufferSessionId != sessionId && buffer.isNotEmpty()) flushLocked()
        bufferSessionId = sessionId
        buffer += sample
        if (sample.timestamp - lastFlush >= flushEveryMs || buffer.size >= 120) flushLocked()
    }

    suspend fun flush() = mutex.withLock { flushLocked() }

    private suspend fun flushLocked() {
        if (buffer.isEmpty()) return
        val sid = bufferSessionId
        if (sid != null && db.sessions().get(sid) == null) {
            // The session was deleted while it was being recorded; its samples have no owner.
            buffer.clear()
            bufferSessionId = null
            return
        }
        val entities = buffer.map { it.toEntity(sid) }
        db.samples().insertAll(entities)
        lastFlush = buffer.last().timestamp
        buffer.clear()
    }

    /** Closes the open session, computes final statistics and, if it qualifies, a capacity estimate. */
    suspend fun onUnplugged(sample: BatterySample?, endTime: Long = sample?.timestamp ?: System.currentTimeMillis()) = mutex.withLock {
        val open = db.sessions().open()
        if (open != null && sample != null) {
            bufferSessionId = open.id
            buffer += sample
        }
        flushLocked()
        if (open != null) finalizeLocked(open, endTime, sample?.levelPercent)
    }

    /** Recomputes statistics of the open session so the UI can show live totals. */
    suspend fun refreshOpen(): Long? = mutex.withLock {
        flushLocked()
        val open = db.sessions().open() ?: return@withLock null
        val samples = db.samples().forSession(open.id).map { it.toModel() }
        val end = samples.lastOrNull()?.timestamp ?: open.startTime
        db.sessions().update(withStats(open, samples, end, samples.lastOrNull()?.levelPercent ?: open.endLevel).copy(endTime = null))
        open.id
    }

    /**
     * Repairs state after missed broadcasts or process death: closes a session left open while
     * unplugged, opens a basic one if charging without a session.
     */
    suspend fun reconcile(sample: BatterySample) {
        val open = mutex.withLock { db.sessions().open() }
        val plugged = sample.powerSource.isPlugged
        when {
            open != null && !plugged -> {
                val lastTs = mutex.withLock { db.samples().forSession(open.id).lastOrNull()?.timestamp } ?: open.startTime
                onUnplugged(null, endTime = lastTs)
            }
            open == null && plugged -> onPlugged(sample, RecordingQuality.BASIC)
            open != null && plugged -> record(sample, open.id)
        }
    }

    suspend fun openSessionId(): Long? = mutex.withLock { db.sessions().open()?.id }

    private suspend fun finalizeLocked(open: SessionEntity, endTime: Long, endLevel: Int?) {
        val samples = db.samples().forSession(open.id).map { it.toModel() }
        val finished = withStats(open, samples, endTime, endLevel ?: samples.lastOrNull()?.levelPercent ?: open.endLevel)
        db.withTransaction {
            db.sessions().update(finished)
            db.capacity().deleteForSession(open.id)
            capacityEstimator.estimate(finished.toModel(), finished.usedChargeCounter)?.let { db.capacity().insert(it.toEntity()) }
        }
    }

    private suspend fun withStats(s: SessionEntity, samples: List<BatterySample>, end: Long, endLevel: Int): SessionEntity {
        val threshold = settings.current().statsTempThresholdC
        val st = SessionStatsCalculator.calculate(samples, s.startTime, end, s.startLevel, endLevel, threshold)
        // Same rule as SessionStatsCalculator: the counter only counts if it rose.
        val counters = samples.mapNotNull { it.chargeCounterMah }
        val counterUsed = st.chargeMah != null && counters.size >= 2 && counters.last() > counters.first()
        return s.copy(
            endTime = end,
            endLevel = endLevel,
            avgPowerW = st.avgPowerW,
            maxPowerW = st.maxPowerW,
            minPowerW = st.minPowerW,
            avgTempC = st.avgTempC,
            maxTempC = st.maxTempC,
            energyWh = st.energyWh,
            chargeMah = st.chargeMah,
            ratePctPerHour = st.avgRatePercentPerHour,
            timeAboveTempMs = st.timeAboveTempThresholdMs,
            timeAtFullMs = st.timeAtFullMs,
            sampleCount = st.sampleCount,
            longestGapMs = st.longestGapMs,
            usedChargeCounter = counterUsed,
        )
    }

    private fun newSession(sample: BatterySample, quality: RecordingQuality) = SessionEntity(
        startTime = sample.timestamp,
        endTime = null,
        powerSource = sample.powerSource.name,
        quality = quality.name,
        chargerProfileId = null,
        startLevel = sample.levelPercent,
        endLevel = sample.levelPercent,
        avgPowerW = null, maxPowerW = null, minPowerW = null, avgTempC = null, maxTempC = null,
        energyWh = null, chargeMah = null, ratePctPerHour = null,
        timeAboveTempMs = 0, timeAtFullMs = 0, sampleCount = 0, longestGapMs = 0,
        usedChargeCounter = false, note = null,
    )
}
