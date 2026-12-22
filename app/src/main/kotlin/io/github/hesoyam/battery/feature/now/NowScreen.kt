package io.github.hesoyam.battery.feature.now

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.BuildConfig
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.chart.Orb
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.designsystem.chart.RidgeScene
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.ChartLegend
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion
import io.github.hesoyam.battery.designsystem.theme.temperature
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.feature.sessions.SessionRow
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.ChargingState
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.monitor.LiveResult
import io.github.hesoyam.battery.ui.AxisRow
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.HeroRow
import io.github.hesoyam.battery.ui.InsightSection
import io.github.hesoyam.battery.ui.LevelTicks
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.NoteItem
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.Tagged
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.isCharging
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.largeFont
import io.github.hesoyam.battery.ui.midSentence
import io.github.hesoyam.battery.ui.missing
import io.github.hesoyam.battery.ui.ridgeDescription
import io.github.hesoyam.battery.ui.ridgeTop
import kotlin.math.abs
import kotlinx.coroutines.flow.first

@Composable
fun NowScreen(
    onOpenLive: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenBackgroundHelp: () -> Unit,
    vm: NowViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleStartEffect(Unit) {
        vm.onVisible()
        onStopOrDispose { vm.onHidden() }
    }
    LaunchedEffect(Unit) { vm.ensureRecorder(context) }

    val reading = state.reading
    val result = state.result
    ScreenList(
        title = BuildConfig.PRODUCT_NAME,
        actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings)) } },
        sky = if (reading?.snapshot?.isPlugged == false) AppTheme.palette.skyRest else AppTheme.palette.skyCharge,
        hero = if (reading != null && result != null) { { Hero(state, result) } } else null,
        scene = if (reading?.snapshot?.batteryPowerW?.value != null) { { Landscape(state, reading.snapshot) } } else null,
    ) {
        if (reading == null || result == null) {
            if (!state.loading) item { Notice(Icons.Rounded.BatteryAlert, stringResource(R.string.now_error_title), stringResource(R.string.now_error_body)) }
            return@ScreenList
        }
        val snap = reading.snapshot
        val plugged = snap.isPlugged

        item(key = "metrics") {
            Section {
                if (snap.batteryPowerW.value == null) {
                    Text(stringResource(R.string.now_power_unavailable_title), style = MaterialTheme.typography.titleMedium)
                    Note(stringResource(R.string.now_power_unavailable_body), Modifier.padding(top = 3.dp, bottom = 12.dp))
                } else {
                    Legend(state, plugged)
                }
                Metrics(state, snap, result)
                val cls = result.classification
                if (cls.confidence != Confidence.CONFIRMED || cls.state == ChargingState.FAST_CHARGING || cls.state == ChargingState.SLOW_CHARGING) {
                    Note(stringResource(cls.reason.label()), Modifier.padding(top = 8.dp))
                }
                FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(stringResource(R.string.now_open_live), onOpenLive, primary = true)
                    if (result.classification.state.isCharging) AppButton(stringResource(R.string.now_why_slow), onOpenDiagnostics)
                }
            }
        }

        if (state.settings.detailedRecording && state.settings.recorderStartBlocked && plugged && state.openSession?.quality?.name != "DETAILED") {
            item(key = "blocked") {
                Notice(Icons.Rounded.NotificationsPaused, stringResource(R.string.now_recording_blocked_title), stringResource(R.string.now_recording_blocked_body), Modifier.animateItem(), stringResource(R.string.now_allow_background), onOpenBackgroundHelp, tint = AppTheme.palette.warm)
            }
        }

        if (plugged && state.recent.size >= 3) {
            item(key = "chart") {
                val from = snap.timestamp - 5 * 60_000
                val pts = state.recent.filter { it.timestamp >= from }.map { ChartPoint(it.timestamp, it.powerW) }
                val top = NowViewModel.gaugeScale(pts.maxOfOrNull { it.y ?: 0.0 } ?: 0.0)
                Section(Modifier.animateItem(), title = stringResource(R.string.now_live_chart)) {
                    LineChart(
                        series = listOf(ChartSeries(pts, if (AppTheme.palette.isDark) AppTheme.palette.accent else AppTheme.palette.charge, formatter = { Fmt.watts(it) + " " + Fmt.u.w })),
                        height = 84.dp, xRange = from..snap.timestamp, yMax = top, xLabel = { Fmt.time(it) },
                        description = stringResource(R.string.now_live_chart), maxGapMs = 15_000,
                    )
                    AxisRow(Fmt.time(from), Fmt.time(snap.timestamp), if (pts.all { (it.y ?: 0.0) >= 0 }) "0–${top.toInt()} ${Fmt.u.w}" else "")
                }
            }
        }

        if (result.insights.isNotEmpty()) item(key = "insights") { InsightSection(stringResource(R.string.now_insights), result.insights, Modifier.animateItem()) }

        if (!state.settings.detailedRecording) {
            item(key = "rec-off") {
                Notice(Icons.Rounded.History, stringResource(R.string.now_recording_off_title), stringResource(R.string.now_recording_off_body), Modifier.animateItem(), stringResource(R.string.now_recording_turn_on), { vm.enableDetailedRecording(context) })
            }
        }

        if (!plugged) {
            state.lastSession?.let { last ->
                item(key = "last") {
                    Column(Modifier.animateItem()) {
                        Section(title = stringResource(R.string.now_last_session)) { }
                        SessionRow(last, state.lastCurve, maxOf(last.stats.maxPowerW ?: 0.0, 10.0), AppTheme.palette.ridges.first(), selecting = false, selected = false) { onOpenSession(last.id) }
                    }
                }
            }
            item(key = "plug") { Notice(Icons.Rounded.ElectricalServices, stringResource(R.string.now_plug_in_title), stringResource(R.string.now_plug_in_body), Modifier.animateItem()) }
        }

        if (state.capabilities?.currentSignConfidence != Confidence.CONFIRMED && snap.batteryCurrentMa.isAvailable) {
            item(key = "learning") { NoteItem(stringResource(R.string.now_learning_sign) + " " + stringResource(R.string.now_learning_sign_body)) }
        }
        item(key = "note") { NoteItem(stringResource(R.string.now_unit_note)) }
    }
}

@Composable
private fun Hero(state: NowUiState, result: LiveResult) {
    val snap = state.reading?.snapshot ?: return
    val cls = result.classification
    val power = snap.batteryPowerW.value
    HeroRow(if (power != null) Fmt.watts(abs(power)) else snap.levelPercent.value?.toString() ?: "—", if (power != null) Fmt.u.w else "%") {
        // Unplugged is named by the state below; on a charger that cannot keep up it has to be said.
        if (power != null && power < 0 && snap.isPlugged) Text(stringResource(R.string.now_from_battery).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
        Tagged(if (cls.confidence != Confidence.CONFIRMED) stringResource(cls.confidence.label()) else null) {
            // Only the state is announced; reading out a number every second would drown TalkBack users.
            Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                AnimatedContent(cls.state, transitionSpec = { fadeIn(Motion.enter()) togetherWith fadeOut(Motion.exit()) }, label = "state") { st ->
                    Text(stringResource(st.label()), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        val full = snap.status == ChargeStatus.FULL || (snap.levelPercent.value ?: 0) >= 100
        Eta(snap.isPlugged, if (snap.isPlugged) result.timeToFull else result.timeToEmpty, full)
    }
}

@Composable
private fun Eta(plugged: Boolean, forecast: TimeForecast?, full: Boolean) {
    when {
        plugged && full -> Text(stringResource(R.string.now_eta_full), style = MaterialTheme.typography.bodyMedium)
        forecast != null -> {
            Text(stringResource(if (plugged) R.string.now_full_in else R.string.now_empty_in, durationText(forecast.millis)), style = MaterialTheme.typography.titleMedium)
            val method = stringResource(
                when (forecast.method) {
                    TimeForecast.Method.SYSTEM -> R.string.now_eta_system
                    TimeForecast.Method.LEARNED_CURVE -> R.string.now_eta_curve
                    TimeForecast.Method.CURRENT_AND_CAPACITY -> R.string.now_eta_current
                    TimeForecast.Method.LEVEL_TREND -> R.string.now_eta_trend
                },
            )
            HeroNote(if (forecast.confidence != Confidence.CONFIRMED) stringResource(forecast.confidence.label()) + " " + method.midSentence() else method)
        }
        else -> HeroNote(stringResource(if (plugged) R.string.now_eta_unknown_charging else R.string.now_eta_unknown_discharging))
    }
}

/** Usual power by charge level behind, this charge in front; the sun or the moon stands at the current level. */
@Composable
private fun Landscape(state: NowUiState, snap: BatterySnapshot) {
    val p = AppTheme.palette
    val power = snap.batteryPowerW.value ?: return
    val level = snap.levelPercent.value ?: 0
    val at = level / 100f
    val charging = snap.isPlugged && power > 0
    // The crest ends at the live reading; the stored average of the current level would lag behind it.
    val near = if (charging) state.current.filter { it.x < at } + RidgePoint(at, power) else emptyList()
    RidgeScene(
        sky = if (snap.isPlugged) p.skyCharge else p.skyRest, far = state.usual, near = near, top = ridgeTop(state.usual, near),
        description = ridgeDescription(stringResource(R.string.ridge_title), near.ifEmpty { state.usual }),
        orb = Orb(at, power.takeIf { charging }, "$level%"), ticks = LevelTicks,
    )
}

@Composable
private fun Legend(state: NowUiState, plugged: Boolean) {
    val p = AppTheme.palette
    Text(stringResource(if (state.usual.isEmpty() && !plugged) R.string.ridge_title_empty else R.string.ridge_title), style = MaterialTheme.typography.bodyMedium)
    if (state.usual.isEmpty()) {
        Note(stringResource(R.string.ridge_no_history), Modifier.padding(top = 3.dp, bottom = 12.dp))
    } else {
        ChartLegend(
            listOfNotNull(
                if (plugged) stringResource(R.string.ridge_this) to p.skyCharge.line else null,
                stringResource(if (plugged) R.string.ridge_usual else R.string.ridge_usual_charging) to (if (plugged) p.skyCharge.farLow else p.skyRest.farLow),
            ),
        )
    }
}

@Composable
private fun Metrics(state: NowUiState, snap: BatterySnapshot, result: LiveResult) {
    val context = LocalContext.current
    val collecting = stringResource(R.string.collecting)
    val open = state.openSession?.takeIf { snap.isPlugged }
    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (largeFont()) 2 else 3) {
        val temp = snap.temperatureC
        MetricCell(
            stringResource(R.string.now_temperature), temp.value?.let { Fmt.temp(it) }, Fmt.u.c, Modifier.weight(1f), missingText = context.missing(temp),
            valueColor = temp.value?.takeIf { it >= 38 || it < 15 }?.let { AppTheme.palette.temperature(it) } ?: AppTheme.palette.textPrimary,
        )
        if (open != null) {
            MetricCell(stringResource(R.string.now_session_gained), snap.levelPercent.value?.let { Fmt.signed((it - open.stats.startLevel).coerceAtLeast(0).toDouble(), 0) }, "%", Modifier.weight(1f), missingText = collecting)
            MetricCell(stringResource(R.string.now_session_peak), result.sessionPeakW?.let { Fmt.watts(it) }, Fmt.u.w, Modifier.weight(1f), missingText = collecting)
        }
        val current = snap.batteryCurrentMa
        val estimated = current.isAvailable && current.confidence != Confidence.CONFIRMED
        MetricCell(
            stringResource(R.string.now_current) + if (estimated) ", " + stringResource(R.string.conf_estimated).lowercase() else "",
            current.value?.let { Fmt.ma(it) }, Fmt.u.ma, Modifier.weight(1f), missingText = context.missing(current),
        )
        MetricCell(stringResource(R.string.now_voltage), snap.batteryVoltageMv.value?.let { Fmt.volts(it) }, Fmt.u.v, Modifier.weight(1f), missingText = context.missing(snap.batteryVoltageMv))
        MetricCell(stringResource(if (snap.isPlugged) R.string.now_rate else R.string.now_rate_out), result.ratePctPerHour?.let { Fmt.signed(it, if (it >= 100 || it <= -100) 0 else 1) }, Fmt.u.pctH, Modifier.weight(1f), missingText = collecting)
        if (open != null) {
            MetricCell(stringResource(R.string.now_session_duration), durationText(snap.timestamp - open.startTime), "", Modifier.weight(1f), missingText = "")
            MetricCell(stringResource(R.string.session_source), stringResource(snap.powerSource.label()), "", Modifier.weight(if (largeFont()) 1f else 2f), missingText = "")
        }
    }
}
