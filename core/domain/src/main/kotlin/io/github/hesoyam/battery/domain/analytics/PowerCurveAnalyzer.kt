package io.github.hesoyam.battery.domain.analytics

import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.LevelPower

/**
 * Charging Power Analyzer: how battery-side power depends on charge level and temperature,
 * aggregated over many samples (one session or the whole history).
 */
object PowerCurveAnalyzer {

    data class Bin(val from: Double, val to: Double, val medianPowerW: Double, val p90PowerW: Double, val samples: Int)

    const val LEVEL_BIN = 5
    const val TEMP_BIN = 2.0
    const val MIN_SAMPLES_PER_BIN = 3

    /** Power by charge level in 5 % bins within one session. Only samples with positive power are used. */
    fun byLevel(samples: List<BatterySample>): List<Bin> = byLevelAcross(listOf(samples))

    /**
     * Usual power by charge level over several sessions. Every session counts the same: a slow
     * charge leaves many more samples than a fast one, and pooling them would call slow power usual.
     */
    fun byLevelAcross(sessions: List<List<BatterySample>>): List<Bin> =
        bin(sessions.map { l -> l.mapNotNull { s -> s.powerW?.takeIf { it > 0 }?.let { s.levelPercent.toDouble() to it } } }, LEVEL_BIN.toDouble())

    /** Power by battery temperature in 2 °C bins, every session counting the same. */
    fun byTemperatureAcross(sessions: List<List<BatterySample>>): List<Bin> =
        bin(sessions.map { l -> l.mapNotNull { s -> val p = s.powerW?.takeIf { it > 0 }; val t = s.temperatureC; if (p != null && t != null) t to p else null } }, TEMP_BIN)

    /** Mean power at every charge level of one session, ascending. */
    fun perLevel(samples: List<BatterySample>): List<LevelPower> =
        samples.mapNotNull { s -> s.powerW?.takeIf { it > 0 }?.let { s.levelPercent to it } }
            .groupBy({ it.first }, { it.second }).toSortedMap().map { (level, w) -> LevelPower(level, w.average()) }

    /** Typical (median) power at a level, used to detect slower-than-usual charging. */
    fun typicalAt(level: Int, curve: List<Bin>): Double? = curve.firstOrNull { level >= it.from && level < it.to }?.medianPowerW

    /** Average %/h per 5 % band from level samples over time; feeds the learned time-to-full. */
    fun ratePerLevelBand(sessions: List<List<BatterySample>>): Map<Int, Double> {
        val durations = HashMap<Int, MutableList<Double>>()
        for (samples in sessions) {
            val sorted = samples.sortedBy { it.timestamp }
            var bandStart: BatterySample? = null
            for (s in sorted) {
                val start = bandStart
                if (start == null) {
                    if (s.levelPercent >= 100) break
                    if (s.levelPercent % LEVEL_BIN == 0) bandStart = s
                    continue
                }
                if (s.levelPercent >= start.levelPercent + LEVEL_BIN) {
                    val hours = (s.timestamp - start.timestamp) / 3_600_000.0
                    if (hours > 0 && hours < 3) {
                        durations.getOrPut(start.levelPercent / LEVEL_BIN) { mutableListOf() }.add(LEVEL_BIN / hours)
                    }
                    bandStart = if (s.levelPercent % LEVEL_BIN == 0) s else null
                }
                // The first sample at 100 % closes the last band; the time held at 100 % is not charging.
                if (s.levelPercent >= 100) break
            }
        }
        return durations.filterValues { it.size >= 2 }.mapValues { (_, v) -> v.sorted()[v.size / 2] }
    }

    private fun bin(sessions: List<List<Pair<Double, Double>>>, width: Double): List<Bin> =
        sessions
            .flatMap { points -> points.groupBy({ kotlin.math.floor(it.first / width) }, { it.second }).filterValues { it.size >= MIN_SAMPLES_PER_BIN }.toList() }
            .groupBy({ it.first }, { it.second })
            .map { (k, perSession) ->
                val weighted = perSession.flatMap { powers -> powers.map { it to 1.0 / powers.size } }.sortedBy { it.first }
                Bin(k * width, k * width + width, quantile(weighted, 0.5), quantile(weighted, 0.9), weighted.size)
            }
            .sortedBy { it.from }

    /** First value with more than [q] of the total weight at or below it. [sorted] holds value to weight. */
    private fun quantile(sorted: List<Pair<Double, Double>>, q: Double): Double {
        val limit = sorted.sumOf { it.second } * q + 1e-9
        var sum = 0.0
        return sorted.firstOrNull { (_, w) -> sum += w; sum > limit }?.first ?: sorted.last().first
    }
}
