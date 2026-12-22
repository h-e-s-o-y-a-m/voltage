package io.github.hesoyam.battery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.chart.ScrubState
import io.github.hesoyam.battery.designsystem.chart.sky
import io.github.hesoyam.battery.designsystem.component.Hairline
import io.github.hesoyam.battery.designsystem.component.Section
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Sky
import io.github.hesoyam.battery.designsystem.theme.boundedSp
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.Measurement

/** Height of the navigation bar drawn over the current screen; zero on screens without it. */
val LocalBottomBarHeight = compositionLocalOf { 0.dp }

/** Top bar over the content: clear above the sky, solid once the page moves under it. */
@Composable
private fun ScreenHeader(title: String, onBack: (() -> Unit)?, solid: () -> Float, modifier: Modifier, actions: @Composable () -> Unit) {
    val p = AppTheme.palette
    CompositionLocalProvider(LocalContentColor provides p.onSky) {
        Row(
            modifier
                .fillMaxWidth()
                .drawBehind { drawRect(p.background, alpha = solid()) }
                .statusBarsPadding()
                .heightIn(min = BAR)
                .padding(start = if (onBack != null) 4.dp else Space.screen, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
            }
            Text(
                title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
        }
    }
}

private val BAR = 60.dp

/**
 * Standard screen: a title over a lazy list. The list starts with the sky, which holds the main
 * reading ([hero]) and may end in a landscape ([scene], full width). Without them only a glow of the
 * sky is left behind the title. Items span the full width and bring their own margins, see [Section].
 */
@Composable
fun ScreenList(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    sky: Sky = AppTheme.palette.skyCharge,
    hero: (@Composable ColumnScope.() -> Unit)? = null,
    scene: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val p = AppTheme.palette
    val density = LocalDensity.current
    val bottom: Dp = maxOf(LocalBottomBarHeight.current, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var measured by remember { mutableStateOf(0.dp) }
    val bar = maxOf(status + BAR, measured)
    val start = with(density) { 12.dp.toPx() }
    val span = with(density) { 90.dp.toPx() }
    Box(Modifier.fillMaxSize().background(p.background)) {
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(bottom = bottom + 28.dp),
            modifier = Modifier.fillMaxSize().imePadding(),
        ) {
            if (hero != null) {
                item(key = "hero") {
                    CompositionLocalProvider(LocalContentColor provides p.onSky) {
                        Column(Modifier.fillMaxWidth().sky(sky, p.background, scene = scene != null, stars = p.isDark)) {
                            Column(Modifier.fillMaxWidth().padding(start = Space.screen, end = Space.screen, top = bar + 6.dp, bottom = if (scene == null) 24.dp else 0.dp), content = hero)
                            scene?.invoke()
                        }
                    }
                }
            } else {
                // The sky reaches under the first rows and leaves with the scroll. By the time this item
                // is gone, the rest of the sky is behind the solid header.
                item(key = "sky") {
                    Box(Modifier.fillMaxWidth().height(bar)) {
                        Spacer(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(bar + 90.dp).sky(sky, p.background, scene = false, stars = p.isDark))
                    }
                }
            }
            content()
        }
        ScreenHeader(
            title, onBack, { if (state.firstVisibleItemIndex > 0) 1f else ((state.firstVisibleItemScrollOffset - start) / span).coerceIn(0f, 1f) },
            Modifier.onSizeChanged { measured = with(density) { it.height.toDp() } }, actions,
        )
    }
}

/** Large system font: groups that sit side by side by default need a line of their own. */
@Composable
fun largeFont(): Boolean = LocalDensity.current.fontScale > 1.2f

/** Main reading of a screen: a large number in the sky with a few lines under it. */
@Composable
fun HeroRow(value: String, unit: String, modifier: Modifier = Modifier, lines: @Composable ColumnScope.() -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = AppTheme.numbers.hero.copy(fontSize = boundedSp(96f, 1.1f))
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints {
            // A range of levels or a capacity is longer than a percentage and takes a smaller size.
            val style = remember(value, unit, base, maxWidth) {
                val used = measurer.measure(value, base).size.width + measurer.measure(unit, base.copy(fontSize = base.fontSize * 0.34f)).size.width
                val room = with(density) { (maxWidth - 12.dp).toPx() }
                if (used > room) base.copy(fontSize = base.fontSize * (room / used)) else base
            }
            Row(Modifier.semantics(mergeDescendants = true) {}) {
                Text(value, style = style, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
                Text(unit, style = style.copy(fontSize = base.fontSize * 0.34f, letterSpacing = 0.sp, fontWeight = FontWeight.Normal), maxLines = 1, modifier = Modifier.padding(start = 8.dp).alignByBaseline())
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), content = lines)
    }
}

/** Secondary line in the header. */
@Composable
fun HeroNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.onSkyDim, modifier = modifier)
}

/** Text with the mark of an estimate. Wraps as a unit when it does not fit on one line. */
@Composable
fun Tagged(tag: String?, modifier: Modifier = Modifier, tagFirst: Boolean = false, text: @Composable () -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (tag != null && tagFirst) TrustTag(tag)
        text()
        if (tag != null && !tagFirst) TrustTag(tag)
    }
}

/** Explanatory text under or between groups. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textSecondary, modifier = modifier)
}

/** Introduction or footnote as an item of [ScreenList]. */
@Composable
fun NoteItem(text: String, modifier: Modifier = Modifier) = Note(text, modifier.padding(start = Space.screen, end = Space.screen, top = 18.dp))

/** Findings as one list; an estimate carries its mark. */
@Composable
fun InsightSection(title: String, insights: List<Insight>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Section(modifier, title = title) {
        insights.forEach { insight ->
            val t = context.text(insight)
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                val marked = insight.confidence != Confidence.CONFIRMED && insight.confidence != Confidence.UNKNOWN
                Tagged(if (marked) stringResource(insight.confidence.label()) else null) { Text(t.title, style = MaterialTheme.typography.titleMedium) }
                Note(t.body, Modifier.padding(top = 3.dp))
            }
        }
    }
}

/** Link row inside a [Section]. */
@Composable
fun NavRow(title: String, onClick: () -> Unit, body: String? = null, icon: ImageVector? = null, danger: Boolean = false) {
    val p = AppTheme.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.accent)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = if (danger) p.danger else p.textPrimary)
            if (body != null) Note(body, Modifier.padding(top = 2.dp))
        }
        if (!danger) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.textSecondary)
        }
    }
    Hairline()
}

/** Switch row inside a [Section]; the whole row toggles. */
@Composable
fun SwitchRow(title: String, body: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) Note(body, Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
    Hairline()
}

/** One measurement over time: its name and value above, the bare curve below. Stack them for a common time axis. */
@Composable
fun Strip(
    title: String,
    samples: List<BatterySample>,
    range: LongRange,
    color: Color,
    unit: String,
    format: (Double) -> String,
    scrub: ScrubState,
    height: Dp = 52.dp,
    fromZero: Boolean = false,
    peak: Boolean = false,
    selector: (BatterySample) -> Double?,
) {
    val p = AppTheme.palette
    val points = remember(samples, selector) { samples.map { ChartPoint(it.timestamp, selector(it)) } }
    val values = remember(points) { points.mapNotNull { it.y } }
    if (values.isEmpty()) return
    val large = largeFont()
    if (large) Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
    Row(Modifier.fillMaxWidth().padding(top = if (large) 0.dp else 10.dp, bottom = 6.dp).semantics(mergeDescendants = true) {}) {
        Text(if (large) "" else title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).alignByBaseline())
        Text(format(if (peak) values.max() else values.last()), style = AppTheme.numbers.medium, modifier = Modifier.padding(start = 8.dp).alignByBaseline())
        Text("\u00A0$unit", style = AppTheme.numbers.unit, color = p.textSecondary, modifier = Modifier.alignByBaseline())
        Text("${format(values.min())} … ${format(values.max())}", style = AppTheme.numbers.axis, color = p.textSecondary, textAlign = TextAlign.End, modifier = Modifier.padding(start = 8.dp).widthIn(min = 92.dp).alignByBaseline())
    }
    LineChart(
        listOf(ChartSeries(points, color, formatter = { format(it) + "\u00A0" + unit })),
        height = height, xRange = range, yInclude = if (fromZero) 0.0 else null, xLabel = { Fmt.time(it) }, description = title, scrub = scrub,
    )
    Hairline()
}

/** Ends of the time axis under a chart or a stack of [Strip]s. */
@Composable
fun AxisRow(start: String, end: String, middle: String = "") {
    val p = AppTheme.palette
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(start, middle, end).forEach { Text(it, style = AppTheme.numbers.axis, color = p.textSecondary) }
    }
}

@Composable
fun <T> Measurement<T>.text(format: (T) -> String): String? = value?.let(format)

@Composable
fun Measurement<*>.missingText(): String = LocalContext.current.missing(this)
