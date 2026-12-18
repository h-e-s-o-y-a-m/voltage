package io.github.hesoyam.battery.domain.analytics

import io.github.hesoyam.battery.model.ChargerProfile
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.RecordingQuality

/** Aggregates across the charging history. */
object HistoryAnalytics {

    /** Sessions considered for "fastest / slowest": at least 10 % gained and 10 minutes long. */
    fun comparable(sessions: List<ChargingSession>): List<ChargingSession> = sessions.filter {
        !it.isOngoing && it.stats.levelDelta >= 10 && it.stats.durationMs >= 10 * 60_000 && it.stats.avgRatePercentPerHour != null
    }

    data class Summary(
        val sessionCount: Int,
        val comparableCount: Int,
        val fastest: ChargingSession?,
        val slowest: ChargingSession?,
        val averageDurationMs: Long?,
        val averagePowerW: Double?,
        val maxPowerW: Double?,
        val maxPowerSession: ChargingSession?,
        val timeAboveTempMs: Long,
        val averageRatePctPerHour: Double?,
    )

    fun summarize(sessions: List<ChargingSession>): Summary {
        val done = sessions.filter { !it.isOngoing }
        val comparable = comparable(done)
        val detailed = done.filter { it.quality == RecordingQuality.DETAILED }
        val maxSession = detailed.filter { it.stats.maxPowerW != null }.maxByOrNull { it.stats.maxPowerW!! }
        return Summary(
            sessionCount = done.size,
            comparableCount = comparable.size,
            fastest = comparable.maxByOrNull { it.stats.avgRatePercentPerHour!! },
            slowest = comparable.minByOrNull { it.stats.avgRatePercentPerHour!! },
            averageDurationMs = comparable.takeIf { it.isNotEmpty() }?.map { it.stats.durationMs }?.average()?.toLong(),
            averagePowerW = detailed.mapNotNull { it.stats.avgPowerW }.takeIf { it.isNotEmpty() }?.average(),
            maxPowerW = maxSession?.stats?.maxPowerW,
            maxPowerSession = maxSession,
            timeAboveTempMs = detailed.sumOf { it.stats.timeAboveTempThresholdMs },
            averageRatePctPerHour = comparable.mapNotNull { it.stats.avgRatePercentPerHour }.takeIf { it.isNotEmpty() }?.average(),
        )
    }

    /** Side-by-side comparison of two sessions. Differences are b relative to a. */
    data class Comparison(
        val a: ChargingSession,
        val b: ChargingSession,
        val rateDiffPercent: Double?,
        val avgPowerDiffPercent: Double?,
        val maxPowerDiffPercent: Double?,
        val maxTempDiffC: Double?,
    )

    fun compare(a: ChargingSession, b: ChargingSession): Comparison = Comparison(
        a = a,
        b = b,
        rateDiffPercent = relDiff(a.stats.avgRatePercentPerHour, b.stats.avgRatePercentPerHour),
        avgPowerDiffPercent = relDiff(a.stats.avgPowerW, b.stats.avgPowerW),
        maxPowerDiffPercent = relDiff(a.stats.maxPowerW, b.stats.maxPowerW),
        maxTempDiffC = a.stats.maxTempC?.let { ta -> b.stats.maxTempC?.let { tb -> tb - ta } },
    )

    private fun relDiff(a: Double?, b: Double?): Double? =
        if (a == null || b == null || a == 0.0) null else (b - a) / a * 100.0

    /** Charger comparison: per user-defined charger profile, over detailed sessions. */
    data class ChargerStats(
        val profile: ChargerProfile,
        val sessions: Int,
        val medianMaxPowerW: Double?,
        val medianAvgPowerW: Double?,
        val medianRate20to80: Double?,
        val medianMaxTempC: Double?,
    )

    fun byCharger(sessions: List<ChargingSession>, profiles: List<ChargerProfile>): List<ChargerStats> = profiles.map { p ->
        val own = sessions.filter { it.chargerProfileId == p.id && !it.isOngoing && it.quality == RecordingQuality.DETAILED }
        ChargerStats(
            profile = p,
            sessions = own.size,
            medianMaxPowerW = median(own.mapNotNull { it.stats.maxPowerW }),
            medianAvgPowerW = median(own.mapNotNull { it.stats.avgPowerW }),
            medianRate20to80 = median(own.filter { it.stats.startLevel <= 30 && it.stats.endLevel >= 70 }.mapNotNull { it.stats.avgRatePercentPerHour }),
            medianMaxTempC = median(own.mapNotNull { it.stats.maxTempC }),
        )
    }.sortedByDescending { it.medianAvgPowerW ?: -1.0 }

    fun median(values: List<Double>): Double? = values.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
}
