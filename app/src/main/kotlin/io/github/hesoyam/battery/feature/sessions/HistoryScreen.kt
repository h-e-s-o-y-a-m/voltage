package io.github.hesoyam.battery.feature.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.InfoState
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.SectionLabel
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.text

@Composable
fun HistoryScreen(
    onOpenSession: (Long) -> Unit,
    onCompare: (Long, Long) -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenChargers: () -> Unit,
    vm: HistoryViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val p = AppTheme.palette
    val context = LocalContext.current
    ScreenList(
        title = stringResource(R.string.history_title),
        actions = {
            if (state.sessions.size >= 2) {
                IconButton(onClick = vm::toggleSelecting) { Icon(Icons.Rounded.CompareArrows, contentDescription = stringResource(R.string.history_compare), tint = if (state.selecting) p.accent else p.textSecondary) }
            }
        },
    ) {
        if (!state.loaded) return@ScreenList
        if (state.sessions.isEmpty()) {
            item { InfoState(Icons.Rounded.Power, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body)) }
            return@ScreenList
        }
        item(key = "tools") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onOpenAnalyzer, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.BarChart, null, Modifier.padding(end = 6.dp)); Text(stringResource(R.string.history_analyzer), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                FilledTonalButton(onClick = onOpenChargers, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.ElectricalServices, null, Modifier.padding(end = 6.dp)); Text(stringResource(R.string.history_chargers), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
        }
        state.summary?.let { s ->
            item(key = "summary") {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.history_summary))
                    if (s.comparableCount == 0) {
                        Text(stringResource(R.string.history_need_more), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    } else {
                        Row(Modifier.fillMaxWidth()) {
                            MetricCell(stringResource(R.string.history_sessions_count), s.sessionCount.toString(), "", Modifier.weight(1f), missingText = "")
                            MetricCell(stringResource(R.string.history_avg_time), s.averageDurationMs?.let { durationText(it) }, "", Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth()) {
                            MetricCell(stringResource(R.string.history_avg_rate), s.averageRatePctPerHour?.let { Fmt.d(it, 0) }, stringResource(R.string.unit_pct_h), Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                            MetricCell(stringResource(R.string.history_avg_power), s.averagePowerW?.let { Fmt.watts(it) }, stringResource(R.string.unit_w), Modifier.weight(1f), missingText = stringResource(R.string.not_available))
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth()) {
                            MetricCell(stringResource(R.string.history_max_power), s.maxPowerW?.let { Fmt.watts(it) }, stringResource(R.string.unit_w), Modifier.weight(1f), valueColor = p.accent, missingText = stringResource(R.string.not_available))
                            MetricCell(stringResource(R.string.history_hot_time, state.tempThreshold.toInt().toString()), durationText(s.timeAboveTempMs), "", Modifier.weight(1f), missingText = "")
                        }
                        Spacer(Modifier.height(14.dp))
                        s.fastest?.let { f -> SummaryLink(stringResource(R.string.history_fastest), f) { onOpenSession(f.id) } }
                        s.slowest?.takeIf { it.id != s.fastest?.id }?.let { sl -> SummaryLink(stringResource(R.string.history_slowest), sl) { onOpenSession(sl.id) } }
                    }
                }
            }
        }
        val insights = state.insights
        if (insights.isNotEmpty()) {
            item(key = "ins-label") { SectionLabel(stringResource(R.string.history_insights)) }
            items(insights, key = { "hi-${it.type}" }) { insight ->
                val t = context.text(insight)
                Panel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Insights, null, tint = insight.confidence.color(p))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(t.body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            TrustTag(stringResource(insight.confidence.label()), insight.confidence.color(p))
                        }
                    }
                }
            }
        }
        if (state.selecting) {
            item(key = "compare") {
                Panel(Modifier.fillMaxWidth(), tone = 2) {
                    Text(stringResource(R.string.history_compare_hint), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { state.selected.toList().let { if (it.size == 2) onCompare(it[0], it[1]) } }, enabled = state.selected.size == 2) {
                        Text(stringResource(R.string.history_compare_go))
                    }
                }
            }
        }
        item(key = "list-label") { SectionLabel(stringResource(R.string.nav_history)) }
        items(state.sessions, key = { it.id }) { s ->
            SessionRow(s, state.selecting, s.id in state.selected) { if (state.selecting) vm.toggle(s.id) else onOpenSession(s.id) }
        }
    }
}

@Composable
private fun SummaryLink(label: String, s: ChargingSession, onClick: () -> Unit) {
    val p = AppTheme.palette
    Panel(Modifier.fillMaxWidth().padding(vertical = 3.dp), tone = 2, onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = p.textSecondary, modifier = Modifier.weight(1f))
            Text("${s.stats.avgRatePercentPerHour?.let { Fmt.d(it, 0) } ?: "—"} ${Fmt.u.pctH} · ${Fmt.date(s.startTime)}", style = AppTheme.numbers.small)
        }
    }
}

@Composable
fun SessionRow(s: ChargingSession, selecting: Boolean, selected: Boolean, onClick: () -> Unit) {
    val p = AppTheme.palette
    Panel(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Icon(if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (selected) p.accent else p.textTertiary)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.history_session_line, s.stats.startLevel, s.stats.endLevel, if (s.isOngoing) stringResource(R.string.history_ongoing) else durationText(s.stats.durationMs)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text("${Fmt.dateTime(s.startTime)} · ${stringResource(s.powerSource.label())}", style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
            }
            Column(horizontalAlignment = Alignment.End) {
                s.stats.maxPowerW?.let { Text("${Fmt.watts(it)} ${Fmt.u.w}", style = AppTheme.numbers.small, color = p.accent) }
                Text(
                    stringResource(if (s.quality == RecordingQuality.DETAILED) R.string.history_detailed else R.string.history_basic),
                    style = MaterialTheme.typography.labelSmall, color = p.textTertiary,
                )
            }
        }
    }
}
