package io.github.hesoyam.battery.feature.live

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.ScrubState
import io.github.hesoyam.battery.designsystem.component.ChoiceStrip
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.ui.AxisRow
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroRow
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.Strip
import io.github.hesoyam.battery.ui.SwitchRow
import io.github.hesoyam.battery.ui.Tagged
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.largeFont
import io.github.hesoyam.battery.ui.missingText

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
    val reading = state.reading
    val scrub = remember { ScrubState() }
    ScreenList(
        title = stringResource(R.string.live_title), onBack = onBack,
        hero = reading?.let { r ->
            {
                val snap = r.snapshot
                val power = snap.batteryPowerW.value
                HeroRow(power?.let { Fmt.watts(it) } ?: snap.levelPercent.value?.toString() ?: "—", if (power != null) Fmt.u.w else "%") {
                    state.result?.let { res ->
                        Tagged(if (res.classification.confidence != Confidence.CONFIRMED) stringResource(res.classification.confidence.label()) else null) {
                            Text(stringResource(res.classification.state.label()), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (power != null) snap.levelPercent.value?.let { Text(stringResource(R.string.live_level) + " $it%", style = MaterialTheme.typography.bodyMedium) }
                    if (snap.isPlugged) state.result?.timeToFull?.let { Text(stringResource(R.string.now_full_in, durationText(it.millis)), style = MaterialTheme.typography.bodyMedium) }
                }
            }
        },
    ) {
        if (reading == null) {
            item { Notice(Icons.Rounded.HourglassEmpty, stringResource(R.string.live_waiting_title), stringResource(R.string.live_waiting_body)) }
            return@ScreenList
        }
        val snap = reading.snapshot
        if (!snap.isPlugged) {
            item(key = "unplugged") { Notice(Icons.Rounded.ElectricalServices, stringResource(R.string.live_not_charging_title), stringResource(R.string.live_not_charging_body)) }
        }
        item(key = "range") {
            Section {
                ChoiceStrip(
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
                state.stats?.let { st ->
                    val na = stringResource(R.string.not_available)
                    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), maxItemsInEachRow = if (largeFont()) 2 else 3) {
                        MetricCell(stringResource(R.string.live_max), st.maxW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = na)
                        MetricCell(stringResource(R.string.live_avg), st.avgW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = na)
                        MetricCell(stringResource(R.string.live_min), st.minW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = na)
                        MetricCell(stringResource(R.string.live_duration), durationText(st.durationMs), "", Modifier.weight(1f), missingText = "")
                        MetricCell(stringResource(R.string.live_level_change), st.levelChange?.let { Fmt.signed(it.toDouble(), 0) }, "%", Modifier.weight(1f), missingText = na)
                        MetricCell(stringResource(R.string.live_temp_change), st.tempChange?.let { Fmt.signed(it, 1) }, Fmt.u.c, Modifier.weight(1f), missingText = na)
                    }
                }
            }
        }
        val s = state.samples
        if (s.size >= 2) {
            // One item: the strips share a time axis and a reading position.
            item(key = "strips") {
                val range = state.from..state.to
                Section {
                    Strip(stringResource(R.string.live_power), s, range, if ((snap.batteryPowerW.value ?: 0.0) < 0) p.discharge else p.charge, Fmt.u.w, Fmt::watts, scrub, 110.dp, fromZero = true, selector = POWER)
                    Strip(stringResource(R.string.live_temperature), s, range, p.warm, Fmt.u.c, Fmt::temp, scrub, selector = TEMPERATURE)
                    Strip(stringResource(R.string.live_current), s, range, p.discharge, Fmt.u.ma, { Fmt.ma(it.toInt()) }, scrub, fromZero = true, selector = CURRENT)
                    Strip(stringResource(R.string.live_voltage), s, range, p.textSecondary, Fmt.u.v, { Fmt.volts(it.toInt()) }, scrub, selector = VOLTAGE)
                    Strip(stringResource(R.string.live_level), s, range, p.charge, "%", { Fmt.d(it, 0) }, scrub, selector = LEVEL)
                    AxisRow(Fmt.time(state.from), Fmt.time(state.to))
                }
            }
        } else {
            item(key = "waiting") { Notice(Icons.Rounded.HourglassEmpty, stringResource(R.string.live_waiting_title), stringResource(R.string.live_waiting_body)) }
        }
        item(key = "more") {
            Section {
                val input = snap.input.powerW
                ValueRow(
                    stringResource(R.string.live_input_power), input.value?.let { Fmt.watts(it) } ?: input.missingText(), unit = if (input.isAvailable) Fmt.u.w else "",
                    detail = if (!input.isAvailable) stringResource(R.string.live_input_unavailable) else null,
                )
                SwitchRow(stringResource(R.string.live_keep_screen_on), stringResource(R.string.live_background_note), state.keepScreenOn) { vm.setKeepScreenOn(it) }
            }
        }
    }
}

// Kept out of composition so that strips can remember their points.
internal val POWER: (BatterySample) -> Double? = { it.powerW }
internal val TEMPERATURE: (BatterySample) -> Double? = { it.temperatureC }
internal val LEVEL: (BatterySample) -> Double? = { it.levelPercent.toDouble() }
private val CURRENT: (BatterySample) -> Double? = { it.currentMa?.toDouble() }
private val VOLTAGE: (BatterySample) -> Double? = { it.voltageMv?.toDouble() }
