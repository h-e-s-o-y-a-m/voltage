package io.github.hesoyam.battery.feature.lab

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.Bin
import io.github.hesoyam.battery.designsystem.chart.BinChart
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.NoteItem
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color

@Composable
fun AnalyzerScreen(onBack: () -> Unit, vm: AnalyzerViewModel = hiltViewModel()) {
    val model by vm.model.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    ScreenList(title = stringResource(R.string.an_title), onBack = onBack) {
        item(key = "intro") { NoteItem(stringResource(R.string.an_intro)) }
        if (model.levelCurve.isEmpty() && model.temperatureCurve.isEmpty()) {
            item(key = "empty") { Notice(Icons.Rounded.Insights, stringResource(R.string.an_empty_title), stringResource(R.string.an_empty_body)) }
            return@ScreenList
        }
        if (model.levelCurve.isNotEmpty()) {
            item(key = "level") {
                Curve(stringResource(R.string.an_by_level), model.levelCurve.map { Bin("${it.from.toInt()}", it.medianPowerW, it.p90PowerW) }, model.levelCurve.sumOf { it.samples }, p.charge)
            }
        }
        if (model.temperatureCurve.isNotEmpty()) {
            item(key = "temp") {
                Curve(stringResource(R.string.an_by_temp), model.temperatureCurve.map { Bin("${it.from.toInt()}°", it.medianPowerW, it.p90PowerW) }, model.temperatureCurve.sumOf { it.samples }, p.warm)
            }
        }
        item(key = "reading") {
            Section(title = stringResource(R.string.an_reading)) {
                Text(stringResource(R.string.an_reading_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
                Note(stringResource(R.string.ch_battery_side_note))
            }
        }
    }
}

@Composable
private fun Curve(title: String, bins: List<Bin>, samples: Int, color: Color) {
    Section(title = title) {
        BinChart(bins = bins, color = color, height = 190.dp, valueFormatter = { Fmt.tick(it) + " " + Fmt.u.w }, description = title)
        Note(stringResource(R.string.an_samples, Fmt.mah(samples.toDouble())), Modifier.padding(top = 6.dp))
    }
}
