package io.github.hesoyam.battery.data.export

import androidx.room.withTransaction
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.db.CapacityEstimateEntity
import io.github.hesoyam.battery.data.db.ChargerProfileEntity
import io.github.hesoyam.battery.data.db.SampleEntity
import io.github.hesoyam.battery.data.db.SessionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CSV / JSON export and full backup / restore. Everything is written to a stream the user chose
 * through the system file picker; nothing leaves the device otherwise.
 */
@Singleton
class ExportService @Inject constructor(private val db: AppDatabase) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    /** One row per session. */
    suspend fun writeSessionsCsv(out: OutputStream) {
        val sessions = db.sessions().all().sortedBy { it.startTime }
        out.bufferedWriter().use { w ->
            w.appendLine("id,start_epoch_ms,end_epoch_ms,duration_min,source,quality,start_level,end_level,avg_power_w,max_power_w,min_power_w,avg_temp_c,max_temp_c,energy_wh,charge_mah,rate_pct_per_h,time_above_temp_min,time_at_full_min,samples,charger_profile_id,note")
            for (s in sessions) {
                val dur = s.endTime?.let { (it - s.startTime) / 60_000.0 }
                w.appendLine(
                    listOf(
                        s.id, s.startTime, s.endTime ?: "", num(dur), s.powerSource, s.quality, s.startLevel, s.endLevel,
                        num(s.avgPowerW), num(s.maxPowerW), num(s.minPowerW), num(s.avgTempC), num(s.maxTempC), num(s.energyWh),
                        num(s.chargeMah), num(s.ratePctPerHour), num(s.timeAboveTempMs / 60_000.0), num(s.timeAtFullMs / 60_000.0),
                        s.sampleCount, s.chargerProfileId ?: "", csv(s.note),
                    ).joinToString(","),
                )
            }
        }
    }

    /** Raw telemetry samples (Charging Lab export). [sessionId] null = all samples. */
    suspend fun writeSamplesCsv(out: OutputStream, sessionId: Long? = null) {
        val samples = if (sessionId != null) db.samples().forSession(sessionId) else db.samples().all()
        out.bufferedWriter().use { w ->
            w.appendLine("session_id,epoch_ms,level_pct,status,source,battery_voltage_mv,battery_current_ma,battery_power_w,temperature_c,charge_counter_mah,screen_on,input_voltage_mv,input_current_ma,input_power_w")
            for (s in samples) {
                w.appendLine(
                    listOf(
                        s.sessionId ?: "", s.timestamp, s.level, s.status, s.powerSource, s.voltageMv ?: "", s.currentMa ?: "",
                        num(s.powerW), num(s.temperatureC), s.chargeCounterMah ?: "", s.screenOn ?: "", s.inputVoltageMv ?: "",
                        s.inputCurrentMa ?: "", num(s.inputPowerW),
                    ).joinToString(","),
                )
            }
        }
    }

    /** Full, re-importable backup in JSON. Also the "detailed JSON export". */
    suspend fun writeBackup(out: OutputStream, appVersion: String) {
        val backup = Backup(
            format = FORMAT,
            version = VERSION,
            appVersion = appVersion,
            createdAt = System.currentTimeMillis(),
            sessions = db.sessions().all(),
            samples = db.samples().all(),
            capacityEstimates = db.capacity().all(),
            chargers = db.chargers().all(),
        )
        out.bufferedWriter().use { it.write(json.encodeToString(Backup.serializer(), backup)) }
    }

    data class RestoreResult(val sessions: Int, val samples: Int)

    /**
     * Restores a backup, replacing the current history. Ids are remapped so a backup from another
     * device can be imported cleanly.
     */
    suspend fun restore(input: InputStream): RestoreResult {
        val backup = input.bufferedReader().use { json.decodeFromString(Backup.serializer(), it.readText()) }
        require(backup.format == FORMAT) { "Not a backup file" }
        require(backup.version <= VERSION) { "Backup was made by a newer app version" }
        return db.withTransaction {
            db.samples().deleteAll()
            db.capacity().deleteAll()
            db.sessions().deleteAll()
            db.chargers().deleteAll()
            val chargerIds = backup.chargers.zip(db.chargers().insertAll(backup.chargers.map { it.copy(id = 0) })).associate { (old, new) -> old.id to new }
            // A session that was ongoing when the backup was made ended there; left open, the next
            // charge would be appended to it.
            val lastSample = backup.samples.groupBy { it.sessionId }.mapValues { (_, l) -> l.maxOf { it.timestamp } }
            val sessionIds = backup.sessions.zip(
                db.sessions().insertAll(backup.sessions.map { it.copy(id = 0, endTime = it.endTime ?: lastSample[it.id] ?: it.startTime, chargerProfileId = it.chargerProfileId?.let(chargerIds::get)) }),
            ).associate { (old, new) -> old.id to new }
            backup.samples.chunked(500).forEach { chunk ->
                db.samples().insertAll(chunk.map { it.copy(id = 0, sessionId = it.sessionId?.let(sessionIds::get)) })
            }
            db.capacity().insertAll(backup.capacityEstimates.map { it.copy(id = 0, sessionId = it.sessionId?.let(sessionIds::get)) })
            RestoreResult(backup.sessions.size, backup.samples.size)
        }
    }

    private fun num(v: Double?): String = v?.let { String.format(Locale.US, "%.3f", it) } ?: ""

    private fun csv(v: String?): String = v?.let { "\"" + it.replace("\"", "\"\"") + "\"" } ?: ""

    @Serializable
    data class Backup(
        val format: String,
        val version: Int,
        val appVersion: String,
        val createdAt: Long,
        val sessions: List<SessionEntity>,
        val samples: List<SampleEntity>,
        val capacityEstimates: List<CapacityEstimateEntity>,
        val chargers: List<ChargerProfileEntity>,
    )

    companion object {
        const val FORMAT = "battery-history-backup"
        const val VERSION = 1
    }
}
