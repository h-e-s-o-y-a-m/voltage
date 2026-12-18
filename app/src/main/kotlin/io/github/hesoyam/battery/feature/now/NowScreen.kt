package io.github.hesoyam.battery.feature.now

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.BuildConfig
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.PowerGauge
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.StatusPill
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.temperature
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.isCharging
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.missing
import io.github.hesoyam.battery.ui.text
import kotlin.math.abs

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

    ScreenList(
        title = BuildConfig.PRODUCT_NAME,
        actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings)) } },
    ) {
        val reading = state.reading
        val result = state.result
        if (reading == null || result == null) {
            if (!state.loading) item { InfoState(Icons.Rounded.BatteryAlert, stringResource(R.string.now_error_title), stringResource(R.string.now_error_body)) }
            return@ScreenList
        }
        val snap = reading.snapshot
        val charging = result.classification.state.isCharging
        val plugged = snap.isPlugged

        item(key = "hero") { Hero(state) }

        item(key = "metrics") {
            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(
                        stringResource(R.string.now_voltage), snap.batteryVoltageMv.text { Fmt.volts(it) }, stringResource(R.string.unit_v), Modifier.weight(1f),
                        missingText = context.missing(snap.batteryVoltageMv),
                    )
                    MetricCell(
                        stringResource(R.string.now_current), snap.batteryCurrentMa.text { Fmt.ma(it) }, stringResource(R.string.unit_ma), Modifier.weight(1f),
                        missingText = context.missing(snap.batteryCurrentMa),
                        footnote = snap.batteryCurrentMa.takeIf { it.isAvailable && it.confidence != Confidence.CONFIRMED }?.let { stringResource(R.string.conf_estimated) },
                        footnoteColor = AppTheme.palette.estimated,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell(
                        stringResource(R.string.now_temperature), snap.temperatureC.text { Fmt.temp(it) }, stringResource(R.string.unit_c), Modifier.weight(1f),
                        valueColor = AppTheme.palette.temperature(snap.temperatureC.value), missingText = context.missing(snap.temperatureC),
                    )
                    MetricCell(
                        stringResource(R.string.now_rate), result.ratePctPerHour?.let { Fmt.signed(it, 1) }, stringResource(R.string.unit_pct_h), Modifier.weight(1f),
                        missingText = stringResource(R.string.collecting),
                    )
                }
            }
        }

        item(key = "eta") { EtaPanel(plugged, result.timeToFull, result.timeToEmpty, full = snap.status == ChargeStatus.FULL || (snap.levelPercent.value ?: 0) >= 100) }

        if (state.settings.detailedRecording && state.settings.recorderStartBlocked && plugged && state.openSession?.quality?.name != "DETAILED") {
            item(key = "blocked") {
                InfoState(Icons.Rounded.NotificationsPaused, stringResource(R.string.now_recording_blocked_title), stringResource(R.string.now_recording_blocked_body), actionLabel = stringResource(R.string.now_allow_background), onAction = onOpenBackgroundHelp, tint = AppTheme.palette.warm)
            }
        }

        if (plugged && state.recent.size >= 3) {
            item(key = "chart") {
                val from = snap.timestamp - 5 * 60_000
                val pts = state.recent.filter { it.timestamp >= from }
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.now_live_chart), trailing = {
                        Text(stringResource(R.string.now_open_live), style = MaterialTheme.typography.labelLarge, color = AppTheme.palette.accent)
                    })
                    LineChart(
                        series = listOf(ChartSeries(pts.map { ChartPoint(it.timestamp, it.powerW) }, AppTheme.palette.charge, formatter = { Fmt.watts(it) + " " + Fmt.u.w })),
                        height = 120.dp, xRange = from..snap.timestamp, xLabel = { Fmt.time(it) },
                        description = stringResource(R.string.now_live_chart),
                        maxGapMs = 15_000,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onOpenLive) {
                            Icon(Icons.Rounded.ShowChart, null, Modifier.padding(end = 6.dp))
                            Text(stringResource(R.string.now_open_live))
                        }
                        if (charging) {
                            FilledTonalButton(onClick = onOpenDiagnostics) {
                                Icon(Icons.Rounded.Troubleshoot, null, Modifier.padding(end = 6.dp))
                                Text(stringResource(R.string.now_why_slow))
                            }
                        }
                    }
                }
            }
        }

        if (result.insights.isNotEmpty()) {
            item(key = "insights-label") { SectionLabel(stringResource(R.string.now_insights)) }
            result.insights.forEach { insight ->
                item(key = "ins-${insight.type}") {
                    val t = context.text(insight)
                    Panel(Modifier.fillMaxWidth(), tone = 1) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Insights, null, tint = insight.confidence.color(AppTheme.palette), modifier = Modifier.padding(top = 2.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(t.body, style = MaterialTheme.typography.bodyMedium, color = AppTheme.palette.textSecondary)
                                Spacer(Modifier.height(8.dp))
                                TrustTag(stringResource(insight.confidence.label()), insight.confidence.color(AppTheme.palette))
                            }
                        }
                    }
                }
            }
        }

        if (!state.settings.detailedRecording) {
            item(key = "rec-off") {
                InfoState(Icons.Rounded.History, stringResource(R.string.now_recording_off_title), stringResource(R.string.now_recording_off_body), actionLabel = stringResource(R.string.now_recording_turn_on), onAction = { vm.enableDetailedRecording(context) })
            }
        }

        if (!plugged) {
            item(key = "plug") { InfoState(Icons.Rounded.ElectricalServices, stringResource(R.string.now_plug_in_title), stringResource(R.string.now_plug_in_body)) }
            state.lastSession?.let { last ->
                item(key = "last") {
                    Panel(Modifier.fillMaxWidth(), onClick = { onOpenSession(last.id) }) {
                        SectionLabel(stringResource(R.string.now_last_session))
                        Text(stringResource(R.string.now_last_session_line, last.stats.startLevel, last.stats.endLevel, durationText(last.stats.durationMs)), style = MaterialTheme.typography.titleMedium)
                        Text(Fmt.dateTime(last.startTime), style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textTertiary)
                    }
                }
            }
        }

        if (state.capabilities?.currentSignConfidence != Confidence.CONFIRMED && snap.batteryCurrentMa.isAvailable) {
            item(key = "learning") {
                Text(
                    stringResource(R.string.now_learning_sign) + " " + stringResource(R.string.now_learning_sign_body),
                    style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textTertiary, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        item(key = "note") {
            Text(stringResource(R.string.now_unit_note), style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textTertiary, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun Hero(state: NowUiState) {
    val p = AppTheme.palette
    val reading = state.reading ?: return
    val result = state.result ?: return
    val snap = reading.snapshot
    val cls = result.classification
    val power = snap.batteryPowerW.value
    val charging = cls.state.isCharging
    val stateColor by animateColorAsState(cls.state.color(p), label = "stateColor")
    val level = snap.levelPercent.value

    Panel(Modifier.fillMaxWidth(), tone = 1) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(cls.state, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "state") { st ->
                StatusPill(stringResource(st.label()), st.color(p), live = st.isCharging)
            }
            Spacer(Modifier.weight(1f))
            if (cls.confidence != Confidence.CONFIRMED) TrustTag(stringResource(cls.confidence.label()), cls.confidence.color(p))
        }
        if (cls.confidence != Confidence.CONFIRMED || cls.state.name.startsWith("FAST") || cls.state.name.startsWith("SLOW")) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(cls.reason.label()), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        Spacer(Modifier.height(8.dp))
        val fraction = power?.let { (abs(it) / if (charging) state.gaugeMaxW else 10.0).toFloat() } ?: 0f
        PowerGauge(
            fraction = fraction,
            levelFraction = level?.div(100f),
            color = if (power != null && power < 0) p.discharge else p.charge,
            active = power != null && abs(power) > 0.01,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                if (power != null) {
                    Text(stringResource(R.string.now_battery_power).uppercase(), style = MaterialTheme.typography.labelSmall, color = p.textTertiary)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Fmt.watts(abs(power)), style = AppTheme.numbers.hero, color = p.textPrimary, modifier = Modifier.semantics { contentDescription = "${Fmt.watts(abs(power))} ${Fmt.u.w}" })
                        Text(" " + stringResource(R.string.unit_w), style = AppTheme.numbers.large, color = stateColor, modifier = Modifier.padding(bottom = 10.dp))
                    }
                    Text(stringResource(if (power >= 0) R.string.now_into_battery else R.string.now_from_battery), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    level?.let { Text("$it%", style = AppTheme.numbers.medium, color = p.textSecondary) }
                } else {
                    level?.let {
                        Text("$it%", style = AppTheme.numbers.hero, color = p.textPrimary)
                    }
                    Text(stringResource(R.string.now_power_unavailable_title), style = MaterialTheme.typography.bodySmall, color = p.textTertiary, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 36.dp))
                }
            }
        }
        if (power == null) {
            Text(stringResource(R.string.now_power_unavailable_body), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(snap.powerSource.label()), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
            if (power != null) Text("0 – ${state.gaugeMaxW.toInt()} ${Fmt.u.w}", style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        state.openSession?.let { s ->
            if (snap.isPlugged) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth()) {
                        MetricCell(stringResource(R.string.now_session_duration), durationText(snap.timestamp - s.startTime), "", Modifier.weight(1f), missingText = "")
                        MetricCell(stringResource(R.string.now_session_gained), level?.let { "+" + (it - s.stats.startLevel).coerceAtLeast(0) } , "%", Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        MetricCell(stringResource(R.string.now_session_peak), result.sessionPeakW?.let { Fmt.watts(it) }, stringResource(R.string.unit_w), Modifier.weight(1f), missingText = stringResource(R.string.collecting))
                    }
                }
            }
        }
    }
}

@Composable
private fun EtaPanel(plugged: Boolean, ttf: TimeForecast?, tte: TimeForecast?, full: Boolean) {
    val p = AppTheme.palette
    val forecast = if (plugged) ttf else tte
    Panel(Modifier.fillMaxWidth(), tone = 2) {
        if (plugged && full) {
            Text(stringResource(R.string.now_eta_full), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
        } else if (forecast != null) {
            Text(
                stringResource(if (plugged) R.string.now_full_in else R.string.now_empty_in, durationText(forecast.millis)),
                style = MaterialTheme.typography.titleLarge, color = p.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrustTag(stringResource(forecast.confidence.label()), forecast.confidence.color(p))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(
                        when (forecast.method) {
                            TimeForecast.Method.SYSTEM -> R.string.now_eta_system
                            TimeForecast.Method.LEARNED_CURVE -> R.string.now_eta_curve
                            TimeForecast.Method.CURRENT_AND_CAPACITY -> R.string.now_eta_current
                            TimeForecast.Method.LEVEL_TREND -> R.string.now_eta_trend
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall, color = p.textTertiary,
                )
            }
        } else {
            Text(stringResource(if (plugged) R.string.now_eta_unknown_charging else R.string.now_eta_unknown_discharging), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
        }
    }
}
