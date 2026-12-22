package io.github.hesoyam.battery.feature.live

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.ChartLegend
import io.github.hesoyam.battery.designsystem.component.ChoiceChips
import io.github.hesoyam.battery.designsystem.component.GroupPanel
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.StatusPill
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.temperature
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.SwitchRow
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.missingText
import io.github.hesoyam.battery.ui.text

@Composable
fun LiveMonitorScreen(onBack: () -> Unit, vm: LiveMonitorViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val p = AppTheme.palette
    LifecycleStartEffect(Unit) {
        vm.onVisible()
        onStopOrDispose { vm.onHidden() }
    }
    DisposableEffect(state.keepScreenOn) {
        view.keepScreenOn = state.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    ScreenList(title = stringResource(R.string.live_title), onBack = onBack) {
        val reading = state.reading
        if (reading == null) {
            item { InfoState(Icons.Rounded.HourglassEmpty, stringResource(R.string.live_waiting_title), stringResource(R.string.live_waiting_body)) }
            return@ScreenList
        }
        val snap = reading.snapshot
        val result = state.result
        item(key = "status") {
            Panel(Modifier.fillMaxWidth()) {
                result?.let { StatusPill(stringResource(it.classification.state.label()), it.classification.state.color(p), live = snap.isPlugged) }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.live_power), snap.batteryPowerW.text { Fmt.watts(it) }, stringResource(R.string.unit_w), Modifier.weight(1f), valueColor = if ((snap.batteryPowerW.value ?: 0.0) < 0) p.discharge else p.charge, missingText = snap.batteryPowerW.missingText())
                    MetricCell(stringResource(R.string.live_current), snap.batteryCurrentMa.text { Fmt.ma(it) }, stringResource(R.string.unit_ma), Modifier.weight(1f), missingText = snap.batteryCurrentMa.missingText())
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.live_voltage), snap.batteryVoltageMv.text { Fmt.volts(it) }, stringResource(R.string.unit_v), Modifier.weight(1f), missingText = snap.batteryVoltageMv.missingText())
                    MetricCell(stringResource(R.string.live_temperature), snap.temperatureC.text { Fmt.temp(it) }, stringResource(R.string.unit_c), Modifier.weight(1f), valueColor = p.temperature(snap.temperatureC.value), missingText = snap.temperatureC.missingText())
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(stringResource(R.string.live_level), snap.levelPercent.text { it.toString() }, "%", Modifier.weight(1f), missingText = snap.levelPercent.missingText())
                    MetricCell(stringResource(R.string.live_eta), result?.timeToFull?.let { durationText(it.millis) }, "", Modifier.weight(1f), missingText = if (snap.isPlugged) stringResource(R.string.collecting) else stringResource(R.string.not_applicable))
                }
                Spacer(Modifier.height(14.dp))
                MetricCell(
                    stringResource(R.string.live_input_power), snap.input.powerW.text { Fmt.watts(it) }, stringResource(R.string.unit_w), Modifier.fillMaxWidth(),
                    missingText = snap.input.powerW.missingText(), footnote = if (!snap.input.powerW.isAvailable) stringResource(R.string.live_input_unavailable) else null,
                )
            }
        }
        if (!snap.isPlugged) {
            item(key = "unplugged") { InfoState(Icons.Rounded.ElectricalServices, stringResource(R.string.live_not_charging_title), stringResource(R.string.live_not_charging_body)) }
        }
        item(key = "range") {
            ChoiceChips(
                LiveRange.entries, state.range,
                label = {
                    resources.getString(
                        when (it) {
                            LiveRange.M1 -> R.string.live_range_1m
                            LiveRange.M5 -> R.string.live_range_5m
                            LiveRange.M15 -> R.string.live_range_15m
                            LiveRange.H1 -> R.string.live_range_1h
                            LiveRange.SESSION -> R.string.live_range_session
                        },
                    )
                },
                onSelect = vm::setRange,
            )
        }
        state.stats?.let { st ->
            item(key = "stats") {
                Panel(Modifier.fillMaxWidth(), tone = 2) {
                    Row(Modifier.fillMaxWidth()) {
                        MetricCell(stringResource(R.string.live_max), st.maxW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        MetricCell(stringResource(R.string.live_avg), st.avgW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        MetricCell(stringResource(R.string.live_min), st.minW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth()) {
                        MetricCell(stringResource(R.string.live_duration), durationText(st.durationMs), "", Modifier.weight(1f), missingText = "")
                        MetricCell(stringResource(R.string.live_level_change), st.levelChange?.let { Fmt.signed(it.toDouble(), 0) }, "%", Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        MetricCell(stringResource(R.string.live_temp_change), st.tempChange?.let { Fmt.signed(it, 1) }, Fmt.u.c, Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                    }
                }
            }
        }
        val s = state.samples
        if (s.size >= 2) {
            item(key = "power") { ChartPanel(stringResource(R.string.live_power), s, state.from..state.to, p.charge, { Fmt.watts(it) + " " + Fmt.u.w }, { Fmt.tick(it) + " " + Fmt.u.w }, { it.powerW }, secondary = Triple(p.warm, { v: Double -> Fmt.tick(v) + "°" }, { b: BatterySample -> b.temperatureC })) }
            item(key = "current") { ChartPanel(stringResource(R.string.live_current), s, state.from..state.to, p.estimated, { Fmt.ma(it.toInt()) + " " + Fmt.u.ma }, { Fmt.ma(it.toInt()) }, { it.currentMa?.toDouble() }, include = null) }
            item(key = "voltage") { ChartPanel(stringResource(R.string.live_voltage), s, state.from..state.to, p.textSecondary, { Fmt.d(it / 1000, 2) + " " + Fmt.u.v }, { Fmt.d(it / 1000, 2) + " " + Fmt.u.v }, { it.voltageMv?.toDouble() }, include = null) }
            item(key = "level") { ChartPanel(stringResource(R.string.live_level), s, state.from..state.to, p.normal, { Fmt.d(it, 0) + "%" }, { Fmt.tick(it) + "%" }, { it.levelPercent.toDouble() }, include = null) }
        } else {
            item { InfoState(Icons.Rounded.HourglassEmpty, stringResource(R.string.live_waiting_title), stringResource(R.string.live_waiting_body)) }
        }
        item(key = "keep") {
            GroupPanel { SwitchRow(stringResource(R.string.live_keep_screen_on), stringResource(R.string.live_background_note), state.keepScreenOn) { vm.setKeepScreenOn(it) } }
        }
    }
}

@Composable
private fun ChartPanel(
    title: String,
    samples: List<BatterySample>,
    range: LongRange,
    color: Color,
    format: (Double) -> String,
    axis: (Double) -> String,
    selector: (BatterySample) -> Double?,
    include: Double? = 0.0,
    secondary: Triple<Color, (Double) -> String, (BatterySample) -> Double?>? = null,
) {
    Panel(Modifier.fillMaxWidth()) {
        SectionLabel(title)
        secondary?.let { ChartLegend(listOf(title to color, stringResource(R.string.live_temperature) to it.first)) }
        val series = buildList {
            add(ChartSeries(samples.map { ChartPoint(it.timestamp, selector(it)) }, color, formatter = format, axisFormatter = axis))
            secondary?.let { (c, f, sel) -> add(ChartSeries(samples.map { ChartPoint(it.timestamp, sel(it)) }, c, fill = false, secondary = true, formatter = f)) }
        }
        LineChart(series, xRange = range, yInclude = include, xLabel = { Fmt.time(it) }, description = title, maxGapMs = 120_000)
    }
}
