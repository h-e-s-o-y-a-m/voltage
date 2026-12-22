package io.github.hesoyam.battery.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.github.hesoyam.battery.model.LevelPower
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startTime DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startTime DESC")
    suspend fun all(): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions ORDER BY startTime DESC LIMIT 1")
    suspend fun latest(): SessionEntity?

    @Query("SELECT * FROM sessions WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun open(): SessionEntity?

    @Query("SELECT * FROM sessions WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    fun observeOpen(): Flow<SessionEntity?>

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Query("UPDATE sessions SET chargerProfileId = :profileId WHERE id = :id")
    suspend fun setCharger(id: Long, profileId: Long?)

    @Query("UPDATE sessions SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String?)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(sessions: List<SessionEntity>): List<Long>
}

@Dao
interface SampleDao {
    @Insert
    suspend fun insertAll(samples: List<SampleEntity>)

    @Query("SELECT * FROM samples WHERE sessionId = :sessionId ORDER BY timestamp")
    suspend fun forSession(sessionId: Long): List<SampleEntity>

    @Query("SELECT * FROM samples WHERE sessionId = :sessionId ORDER BY timestamp")
    fun observeForSession(sessionId: Long): Flow<List<SampleEntity>>

    /** Outline of a session, computed in the database: a list of sessions needs no raw samples. */
    @Query("SELECT level, AVG(powerW) AS powerW FROM samples WHERE sessionId = :sessionId AND powerW > 0 GROUP BY level ORDER BY level")
    suspend fun powerByLevel(sessionId: Long): List<LevelPower>

    @Query("SELECT * FROM samples WHERE timestamp >= :from ORDER BY timestamp")
    suspend fun since(from: Long): List<SampleEntity>

    @Query("SELECT * FROM samples ORDER BY timestamp")
    suspend fun all(): List<SampleEntity>

    @Query("SELECT COUNT(*) FROM samples")
    suspend fun count(): Int

    @Query("DELETE FROM samples WHERE sessionId IS NULL AND timestamp < :before")
    suspend fun pruneDischarge(before: Long)

    @Query("DELETE FROM samples")
    suspend fun deleteAll()
}

@Dao
interface CapacityDao {
    @Query("SELECT * FROM capacity_estimates ORDER BY timestamp")
    fun observeAll(): Flow<List<CapacityEstimateEntity>>

    @Query("SELECT * FROM capacity_estimates ORDER BY timestamp")
    suspend fun all(): List<CapacityEstimateEntity>

    @Insert
    suspend fun insert(e: CapacityEstimateEntity): Long

    @Insert
    suspend fun insertAll(e: List<CapacityEstimateEntity>)

    @Query("DELETE FROM capacity_estimates WHERE sessionId = :sessionId")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM capacity_estimates")
    suspend fun deleteAll()
}

@Dao
interface ChargerDao {
    @Query("SELECT * FROM charger_profiles ORDER BY name")
    fun observeAll(): Flow<List<ChargerProfileEntity>>

    @Query("SELECT * FROM charger_profiles ORDER BY name")
    suspend fun all(): List<ChargerProfileEntity>

    @Insert
    suspend fun insert(p: ChargerProfileEntity): Long

    @Insert
    suspend fun insertAll(p: List<ChargerProfileEntity>): List<Long>

    @Query("UPDATE charger_profiles SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM charger_profiles WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM charger_profiles")
    suspend fun deleteAll()
}
