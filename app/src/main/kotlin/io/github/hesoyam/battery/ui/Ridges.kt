package io.github.hesoyam.battery.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer
import io.github.hesoyam.battery.model.LevelPower

/** Session curve on the 0–100 % axis. The hold at 100 % is not part of charging. */
fun List<LevelPower>.ridge(): List<RidgePoint> = filter { it.level < 100 }.map { RidgePoint(it.level / 100f, it.powerW) }

/** Usual power from history. A bin is placed at its middle; the hold at 100 % is left out. */
@JvmName("usualRidge")
fun List<PowerCurveAnalyzer.Bin>.usualRidge(): List<RidgePoint> =
    filter { it.from < 100 }.map { RidgePoint(((it.from + it.to) / 200).toFloat(), it.medianPowerW) }

/** What a landscape shows, for screen readers: power at every tenth of the charge. */
@Composable
fun ridgeDescription(title: String, points: List<RidgePoint>): String {
    if (points.isEmpty()) return title
    val parts = points.groupBy { (it.x * 10).toInt().coerceAtMost(9) }.toSortedMap().map { (tenth, list) ->
        stringResource(R.string.ridge_desc_part, tenth * 10, tenth * 10 + 10, Fmt.tick(Math.round(list.map { it.y }.average()).toDouble()), Fmt.u.w)
    }
    return title + ". " + parts.joinToString("; ")
}

/** Top of the scene: the highest crest, but not less than what makes a trickle look like a hill. */
fun ridgeTop(vararg curves: List<RidgePoint>, value: Double = 0.0): Double = maxOf(curves.flatMap { c -> c.map { it.y } }.maxOrNull() ?: 0.0, value, 10.0)

/** Charge scale under a scene. */
val LevelTicks = listOf("0", "50", "100%")
