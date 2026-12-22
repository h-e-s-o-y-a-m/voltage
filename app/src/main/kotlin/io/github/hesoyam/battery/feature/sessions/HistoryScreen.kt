package io.github.hesoyam.battery.feature.sessions

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.designsystem.chart.RidgeRow
import io.github.hesoyam.battery.designsystem.component.AppButton
import io.github.hesoyam.battery.designsystem.component.Notice
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.component.ValueRow
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion
import io.github.hesoyam.battery.domain.analytics.HistoryAnalytics
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.HeroNote
import io.github.hesoyam.battery.ui.InsightSection
import io.github.hesoyam.battery.ui.Note
import io.github.hesoyam.battery.ui.ScreenList
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.durationText
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.ui.largeFont
import io.github.hesoyam.battery.ui.midSentence

/** Longer lists start short, so that the totals below stay reachable. */
private const val SHORT_LIST = 10

@Composable
fun HistoryScreen(
    onOpenSession: (Long) -> Unit,
    onCompare: (Long, Long) -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenChargers: () -> Unit,
    vm: HistoryViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var showAll by rememberSaveable { mutableStateOf(false) }
    val summary = state.summary?.takeIf { it.comparableCount > 0 }
    ScreenList(
        title = stringResource(R.string.history_title),
        actions = {
            if (state.sessions.size >= 2) {
                IconButton(onClick = vm::toggleSelecting) {
                    Icon(if (state.selecting) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = stringResource(if (state.selecting) R.string.cancel else R.string.history_compare))
                }
            }
        },
        hero = summary?.let { s -> { Totals(s) } },
    ) {
        if (!state.loaded) return@ScreenList
        if (state.sessions.isEmpty()) {
            item { Notice(Icons.Rounded.Power, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body)) }
            return@ScreenList
        }
        if (state.selecting) {
            item(key = "compare") {
                Section(Modifier.animateItem()) {
                    Text(stringResource(R.string.history_compare_hint), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
                    AppButton(stringResource(R.string.history_compare_go), { state.selected.toList().let { if (it.size == 2) onCompare(it[0], it[1]) } }, primary = true, enabled = state.selected.size == 2)
                }
            }
        } else {
            item(key = "tools") {
                Section(Modifier.animateItem()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton(stringResource(R.string.history_analyzer), onOpenAnalyzer, icon = Icons.Rounded.BarChart)
                        AppButton(stringResource(R.string.history_chargers), onOpenChargers, icon = Icons.Rounded.ElectricalServices)
                    }
                }
            }
        }
        item(key = "list-label") {
            Section(title = stringResource(R.string.history_list)) { Note(stringResource(R.string.history_scale_hint)) }
        }
        val short = !showAll && !state.selecting && state.sessions.size > SHORT_LIST + 2
        val shown = if (short) state.sessions.take(SHORT_LIST) else state.sessions
        val fastest = summary?.fastest
        val slowest = summary?.slowest?.takeIf { it.id != fastest?.id }
        // One scale for the whole list: a taller ridge means more power.
        val top = maxOf(state.sessions.mapNotNull { it.stats.maxPowerW }.maxOrNull() ?: 0.0, 10.0)
        itemsIndexed(shown, key = { _, s -> s.id }) { index, s ->
            val label = when (s.id) {
                fastest?.takeIf { slowest != null }?.id -> R.string.history_fastest
                slowest?.id -> R.string.history_slowest
                else -> null
            }
            val rate = s.stats.avgRatePercentPerHour
            SessionRow(
                s, state.curves[s.id].orEmpty(), top, ridgeColor(index), state.selecting, s.id in state.selected, Modifier.animateItem(),
                note = if (label != null && rate != null) stringResource(R.string.history_tag_rate, stringResource(label), Fmt.d(rate, 0), Fmt.u.pctH).unbrokenRate() else null,
            ) { if (state.selecting) vm.toggle(s.id) else onOpenSession(s.id) }
        }
        if (short) {
            item(key = "all") { AppButton(stringResource(R.string.history_show_all, state.sessions.size), { showAll = true }, Modifier.padding(start = Space.screen, end = Space.screen, top = 14.dp)) }
        }
        if (state.insights.isNotEmpty()) item(key = "insights") { InsightSection(stringResource(R.string.history_insights), state.insights, Modifier.animateItem()) }
        item(key = "summary") {
            val na = stringResource(R.string.not_available)
            Section(title = stringResource(R.string.history_summary)) {
                if (summary == null) {
                    Note(stringResource(R.string.history_need_more), Modifier.padding(vertical = 12.dp))
                } else {
                    ValueRow(stringResource(R.string.history_avg_power), summary.averagePowerW?.let { Fmt.watts(it) } ?: na, unit = if (summary.averagePowerW != null) Fmt.u.w else "")
                    ValueRow(stringResource(R.string.history_max_power), summary.maxPowerW?.let { Fmt.watts(it) } ?: na, unit = if (summary.maxPowerW != null) Fmt.u.w else "")
                    ValueRow(stringResource(R.string.history_hot_time, state.tempThreshold.toInt().toString()), durationText(summary.timeAboveTempMs))
                    if (short) {
                        // Sessions named in the totals but hidden in the short list.
                        if (fastest != null && shown.none { it.id == fastest.id }) SessionLink(stringResource(R.string.history_fastest), fastest) { onOpenSession(fastest.id) }
                        if (slowest != null && shown.none { it.id == slowest.id }) SessionLink(stringResource(R.string.history_slowest), slowest) { onOpenSession(slowest.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Totals(s: HistoryAnalytics.Summary) {
    @Composable
    fun FlowRowScope.total(label: Int, value: String?, unit: String, weight: Float) {
        Column(Modifier.weight(weight).semantics(mergeDescendants = true) {}) {
            Row {
                Text(value ?: "—", style = AppTheme.numbers.large, modifier = Modifier.alignByBaseline())
                if (value != null && unit.isNotEmpty()) Text("\u00A0$unit", style = AppTheme.numbers.unit, modifier = Modifier.alignByBaseline())
            }
            HeroNote(stringResource(label))
        }
    }
    // One under another with a large font, so that words are not broken.
    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (largeFont()) 1 else 3) {
        total(R.string.history_sessions_count, s.sessionCount.toString(), "", 0.7f)
        total(R.string.history_avg_time, s.averageDurationMs?.let { durationText(it) }, "", 1.2f)
        total(R.string.history_avg_rate, s.averageRatePctPerHour?.let { Fmt.d(it, 0) }, Fmt.u.pctH, 1f)
    }
}

@Composable
private fun SessionLink(label: String, s: ChargingSession, onClick: () -> Unit) {
    ValueRow(
        label, s.stats.avgRatePercentPerHour?.let { Fmt.d(it, 0) } ?: "—", Modifier.clickable(role = Role.Button, onClick = onClick),
        unit = Fmt.u.pctH, detail = Fmt.date(s.startTime),
        trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = AppTheme.palette.textSecondary) },
    )
}

/** Sunset colours from the newest session down; a long list goes through them back and forth. */
@Composable
private fun ridgeColor(index: Int): Color {
    val colors = AppTheme.palette.ridges
    val turn = index % (colors.size * 2 - 2)
    return colors[if (turn < colors.size) turn else colors.size * 2 - 2 - turn]
}

/** One charge as a ridge on a common 0–100 % scale, with its date, levels, duration and peak below. */
@Composable
fun SessionRow(
    s: ChargingSession,
    curve: List<RidgePoint>,
    top: Double,
    color: Color,
    selecting: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    note: String? = null,
    onClick: () -> Unit,
) {
    val p = AppTheme.palette
    val time = if (s.isOngoing) stringResource(R.string.history_ongoing) else durationText(s.stats.durationMs)
    val shown by animateFloatAsState(if (selecting && !selected) 0.35f else 1f, Motion.enter(), label = "ridge")
    Column(modifier.fillMaxWidth().semantics { if (selecting) this.selected = selected }.clickable(role = Role.Button, onClick = onClick).padding(top = 10.dp)) {
        RidgeRow(curve, s.stats.startLevel / 100f, s.stats.endLevel / 100f, top, color, Modifier.graphicsLayer { alpha = shown })
        Row(Modifier.padding(start = Space.screen, end = Space.screen, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Icon(if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (selected) p.accent else p.textSecondary)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(Fmt.dateTime(s.startTime), style = MaterialTheme.typography.labelMedium)
                Note(stringResource(R.string.history_session_line, s.stats.startLevel, s.stats.endLevel, time) + ", " + stringResource(s.powerSource.label()).midSentence())
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = p.accent)
                if (s.quality == RecordingQuality.BASIC) Note(stringResource(R.string.history_basic))
            }
            s.stats.maxPowerW?.let { w ->
                Row(Modifier.padding(start = 12.dp)) {
                    Text(Fmt.watts(w), style = AppTheme.numbers.medium, maxLines = 1, modifier = Modifier.alignByBaseline())
                    Text("\u00A0${Fmt.u.w}", style = AppTheme.numbers.unit, color = p.textSecondary, maxLines = 1, modifier = Modifier.alignByBaseline())
                }
            }
        }
    }
}

/** Keeps "58 %/h" on one line: a no-break space before the unit and word joiners around the slash. */
private fun String.unbrokenRate() = replace(" " + Fmt.u.pctH, "\u00A0" + Fmt.u.pctH.replace("/", "\u2060/\u2060"))
