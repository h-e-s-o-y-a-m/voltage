package io.github.hesoyam.battery.feature.sessions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.ChartLegend
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.durationText

@Composable
fun CompareScreen(a: Long, b: Long, onBack: () -> Unit, vm: CompareViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val na = stringResource(R.string.not_available)
    ScreenList(title = stringResource(R.string.compare_title), onBack = onBack) {
        val c = state.comparison ?: return@ScreenList
        item(key = "header") {
            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    SessionHead(stringResource(R.string.compare_a), c.a.startTime, p.charge, Modifier.weight(1f))
                    SessionHead(stringResource(R.string.compare_b), c.b.startTime, p.estimated, Modifier.weight(1f))
                }
            }
        }
        item(key = "table") {
            Panel(Modifier.fillMaxWidth()) {
                CompareRow("", stringResource(R.string.compare_a), stringResource(R.string.compare_b), stringResource(R.string.compare_diff), header = true)
                Hairline()
                CompareRow(stringResource(R.string.session_levels), "${c.a.stats.startLevel}→${c.a.stats.endLevel}%", "${c.b.stats.startLevel}→${c.b.stats.endLevel}%", "")
                CompareRow(stringResource(R.string.session_duration), durationText(c.a.stats.durationMs), durationText(c.b.stats.durationMs), "")
                CompareRow(stringResource(R.string.compare_speed), rate(c.a, na), rate(c.b, na), c.rateDiffPercent?.let { Fmt.signed(it, 0) + "%" } ?: "")
                CompareRow(stringResource(R.string.session_avg_power), c.a.stats.avgPowerW?.let { "${Fmt.watts(it)} ${Fmt.u.w}" } ?: na, c.b.stats.avgPowerW?.let { "${Fmt.watts(it)} ${Fmt.u.w}" } ?: na, c.avgPowerDiffPercent?.let { Fmt.signed(it, 0) + "%" } ?: "")
                CompareRow(stringResource(R.string.session_max_power), c.a.stats.maxPowerW?.let { "${Fmt.watts(it)} ${Fmt.u.w}" } ?: na, c.b.stats.maxPowerW?.let { "${Fmt.watts(it)} ${Fmt.u.w}" } ?: na, c.maxPowerDiffPercent?.let { Fmt.signed(it, 0) + "%" } ?: "")
                CompareRow(stringResource(R.string.session_max_temp), c.a.stats.maxTempC?.let { "${Fmt.temp(it)} ${Fmt.u.c}" } ?: na, c.b.stats.maxTempC?.let { "${Fmt.temp(it)} ${Fmt.u.c}" } ?: na, c.maxTempDiffC?.let { Fmt.signed(it, 1) + "°" } ?: "")
            }
        }
        if (state.a.size >= 3 || state.b.size >= 3) {
            item(key = "chart") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.session_curve))
                    ChartLegend(listOf(stringResource(R.string.compare_a) to p.charge, stringResource(R.string.compare_b) to p.estimated))
                    // Both sessions on a common axis: charge level (x) → power (y).
                    LineChart(
                        listOf(levelSeries(state.a, p.charge), levelSeries(state.b, p.estimated)),
                        xRange = 0L..100L, xLabel = { "$it%" }, description = stringResource(R.string.session_curve), maxGapMs = 100,
                    )
                }
            }
        }
    }
}

private fun rate(s: ChargingSession, na: String) = s.stats.avgRatePercentPerHour?.let { Fmt.d(it, 0) + " " + Fmt.u.pctH } ?: na

/** Median power per charge level, so sessions of different length are comparable. */
private fun levelSeries(samples: List<BatterySample>, color: Color): ChartSeries {
    val pts = samples.filter { (it.powerW ?: 0.0) > 0 }.groupBy { it.levelPercent }.toSortedMap()
        .map { (lvl, list) -> ChartPoint(lvl.toLong(), list.mapNotNull { it.powerW }.sorted()[list.size / 2]) }
    return ChartSeries(pts, color, fill = false, formatter = { Fmt.watts(it) + " " + Fmt.u.w }, axisFormatter = { Fmt.tick(it) + " " + Fmt.u.w })
}

@Composable
private fun SessionHead(label: String, start: Long, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = color)
        Text(Fmt.dateTime(start), style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textSecondary)
    }
}

@Composable
private fun CompareRow(label: String, a: String, b: String, diff: String, header: Boolean = false) {
    val p = AppTheme.palette
    val style = if (header) MaterialTheme.typography.labelMedium else AppTheme.numbers.small
    // The label has its own line: four columns do not fit a phone without breaking words.
    Column(Modifier.fillMaxWidth().padding(vertical = if (header) 0.dp else 8.dp).semantics(mergeDescendants = true) {}) {
        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
        Row(Modifier.fillMaxWidth()) {
            Text(a, style = style, color = if (header) p.charge else p.textPrimary, modifier = Modifier.weight(1f).alignByBaseline())
            Text(b, style = style, color = if (header) p.estimated else p.textPrimary, modifier = Modifier.weight(1f).alignByBaseline())
            Text(diff, style = style, color = p.textTertiary, textAlign = TextAlign.End, modifier = Modifier.weight(0.7f).alignByBaseline())
        }
    }
    if (header) Spacer(Modifier.height(8.dp))
}
