package io.github.hesoyam.battery.data.repository

import androidx.room.withTransaction
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.db.ChargerProfileEntity
import io.github.hesoyam.battery.data.db.toModel
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.CapacityEstimate
import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Read access and user edits for the stored history. */
@Singleton
class HistoryRepository @Inject constructor(private val db: AppDatabase) {

    fun sessions(): Flow<List<ChargingSession>> = db.sessions().observeAll().map { list -> list.map { it.toModel() } }

    fun session(id: Long): Flow<ChargingSession?> = db.sessions().observe(id).map { it?.toModel() }

    fun openSession(): Flow<ChargingSession?> = db.sessions().observeOpen().map { it?.toModel() }

    suspend fun allSessions(): List<ChargingSession> = db.sessions().all().map { it.toModel() }

    fun samples(sessionId: Long): Flow<List<BatterySample>> = db.samples().observeForSession(sessionId).map { l -> l.map { it.toModel() } }

    suspend fun samplesOnce(sessionId: Long): List<BatterySample> = db.samples().forSession(sessionId).map { it.toModel() }

    suspend fun samplesSince(from: Long): List<BatterySample> = db.samples().since(from).map { it.toModel() }

    /** Recent charging samples for the power-by-level / temperature analysis. */
    suspend fun recentChargingSamples(limit: Int = 20_000): List<BatterySample> = db.samples().recentChargingSamples(limit).map { it.toModel() }

    fun capacityEstimates(): Flow<List<CapacityEstimate>> = db.capacity().observeAll().map { l -> l.map { it.toModel() } }

    fun chargers(): Flow<List<ChargerProfile>> = db.chargers().observeAll().map { l -> l.map { it.toModel() } }

    suspend fun addCharger(name: String): Long = db.chargers().insert(ChargerProfileEntity(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun renameCharger(id: Long, name: String) = db.chargers().rename(id, name.trim())

    suspend fun deleteCharger(id: Long) = db.chargers().delete(id)

    suspend fun setCharger(sessionId: Long, profileId: Long?) = db.sessions().setCharger(sessionId, profileId)

    suspend fun setNote(sessionId: Long, note: String?) = db.sessions().setNote(sessionId, note?.takeIf { it.isNotBlank() })

    /** Deletes one session with its samples (cascade) and its capacity estimate. */
    suspend fun deleteSession(id: Long) = db.withTransaction {
        db.capacity().deleteForSession(id)
        db.sessions().delete(id)
    }

    /** Deletes every stored record. */
    suspend fun deleteAll() = db.withTransaction {
        db.samples().deleteAll()
        db.capacity().deleteAll()
        db.sessions().deleteAll()
        db.chargers().deleteAll()
    }

    /** Discharge-history samples older than [days] are pruned to keep the database small. */
    suspend fun pruneDischargeHistory(days: Int = 60) = db.samples().pruneDischarge(System.currentTimeMillis() - days * 86_400_000L)

    suspend fun sampleCount(): Int = db.samples().count()
}
