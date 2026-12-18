package io.github.hesoyam.battery.feature.lab

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.Bin
import io.github.hesoyam.battery.designsystem.chart.BinChart
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList

@Composable
fun AnalyzerScreen(onBack: () -> Unit, vm: AnalyzerViewModel = hiltViewModel()) {
    val model by vm.model.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    ScreenList(title = stringResource(R.string.an_title), onBack = onBack) {
        item(key = "intro") { Text(stringResource(R.string.an_intro), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary) }
        if (model.levelCurve.isEmpty() && model.temperatureCurve.isEmpty()) {
            item(key = "empty") {
                Panel(Modifier.fillMaxWidth()) {
                    InfoState(Icons.Rounded.Insights, stringResource(R.string.an_empty_title), stringResource(R.string.an_empty_body))
                }
            }
            return@ScreenList
        }
        if (model.levelCurve.isNotEmpty()) {
            item(key = "level") {
                CurvePanel(
                    title = stringResource(R.string.an_by_level),
                    bins = model.levelCurve.map { Bin("${it.from.toInt()}", it.medianPowerW, it.p90PowerW) },
                    samples = model.levelCurve.sumOf { it.samples },
                    color = p.charge,
                )
            }
        }
        if (model.temperatureCurve.isNotEmpty()) {
            item(key = "temp") {
                CurvePanel(
                    title = stringResource(R.string.an_by_temp),
                    bins = model.temperatureCurve.map { Bin("${it.from.toInt()}°", it.medianPowerW, it.p90PowerW) },
                    samples = model.temperatureCurve.sumOf { it.samples },
                    color = p.warm,
                )
            }
        }
        item(key = "reading") {
            Panel(Modifier.fillMaxWidth(), tone = 0) {
                SectionLabel(stringResource(R.string.an_reading))
                Text(stringResource(R.string.an_reading_body), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.ch_battery_side_note), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
            }
        }
    }
}

@Composable
private fun CurvePanel(title: String, bins: List<Bin>, samples: Int, color: androidx.compose.ui.graphics.Color) {
    val p = AppTheme.palette
    Panel(Modifier.fillMaxWidth()) {
        SectionLabel(title)
        BinChart(
            bins = bins,
            color = color,
            modifier = Modifier.fillMaxWidth(),
            height = 180.dp,
            valueFormatter = { Fmt.d(it, 1) + " " + Fmt.u.w },
            description = title,
        )
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.an_samples, samples.toString()), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
    }
}

