package io.github.hesoyam.battery.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "sessions", indices = [Index("startTime")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long?,
    val powerSource: String,
    val quality: String,
    val chargerProfileId: Long?,
    val startLevel: Int,
    val endLevel: Int,
    val avgPowerW: Double?,
    val maxPowerW: Double?,
    val minPowerW: Double?,
    val avgTempC: Double?,
    val maxTempC: Double?,
    val energyWh: Double?,
    val chargeMah: Double?,
    val ratePctPerHour: Double?,
    val timeAboveTempMs: Long,
    val timeAtFullMs: Long,
    val sampleCount: Int,
    val longestGapMs: Long,
    val usedChargeCounter: Boolean,
    val note: String?,
)

@Serializable
@Entity(
    tableName = "samples",
    foreignKeys = [ForeignKey(entity = SessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("timestamp")],
)
data class SampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null for samples taken while not charging (discharge history). */
    val sessionId: Long?,
    val timestamp: Long,
    val level: Int,
    val status: String,
    val powerSource: String,
    val voltageMv: Int?,
    val currentMa: Int?,
    val powerW: Double?,
    val temperatureC: Double?,
    val chargeCounterMah: Int?,
    val screenOn: Boolean?,
    val inputVoltageMv: Int?,
    val inputCurrentMa: Int?,
    val inputPowerW: Double?,
)

@Serializable
@Entity(tableName = "capacity_estimates", indices = [Index("timestamp"), Index("sessionId")])
data class CapacityEstimateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    @ColumnInfo(name = "sessionId") val sessionId: Long?,
    val capacityMah: Double,
    val method: String,
    val levelDelta: Int,
    val avgTempC: Double?,
    val weight: Double,
)

@Serializable
@Entity(tableName = "charger_profiles")
data class ChargerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)
