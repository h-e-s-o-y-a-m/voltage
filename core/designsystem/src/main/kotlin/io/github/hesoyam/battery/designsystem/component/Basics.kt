package io.github.hesoyam.battery.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion

/** Spacing shared by all screens. Everything on a screen starts at [screen]; panel content at [panel] from its edge. */
object Space {
    val screen = 16.dp
    val panel = 18.dp
    val item = 12.dp
}

/** Base container. Flat surface, no shadow; hierarchy comes from tone and spacing. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    tone: Int = 1,
    contentPadding: PaddingValues = PaddingValues(Space.panel),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = AppTheme.palette
    val bg = when (tone) {
        0 -> Color.Transparent
        2 -> p.surface2
        3 -> p.surface3
        else -> p.surface1
    }
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(if (tone == 0) Modifier.border(1.dp, p.outline, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides p.textPrimary) { content() }
    }
}

/** Panel for full-width rows (switches, links): rows bring their own side padding so ripples reach the edges. */
@Composable
fun GroupPanel(modifier: Modifier = Modifier, title: String? = null, tone: Int = 1, content: @Composable ColumnScope.() -> Unit) {
    Panel(modifier.fillMaxWidth(), tone = tone, contentPadding = PaddingValues(top = if (title != null) Space.panel else 6.dp, bottom = 6.dp)) {
        if (title != null) SectionLabel(title, Modifier.padding(horizontal = Space.panel))
        content()
    }
}

/** Title of a panel or of a group of panels. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = AppTheme.palette.textPrimary, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

/** A metric with label above and value + unit below. Shows [missingText] when value is null. */
@Composable
fun MetricCell(
    label: String,
    value: String?,
    unit: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AppTheme.palette.textPrimary,
    missingText: String,
    footnote: String? = null,
    footnoteColor: Color = AppTheme.palette.textTertiary,
) {
    val p = AppTheme.palette
    Column(modifier.padding(end = 8.dp).semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = p.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        // Same height with and without a value, so cells in a row stay aligned while data arrives.
        Box(Modifier.heightIn(min = 30.dp), contentAlignment = Alignment.CenterStart) {
            if (value != null) {
                Row {
                    Text(value, style = AppTheme.numbers.medium, color = valueColor, maxLines = 1, modifier = Modifier.alignByBaseline())
                    if (unit.isNotEmpty()) {
                        Spacer(Modifier.width(4.dp))
                        Text(unit, style = AppTheme.numbers.unit, color = p.textTertiary, maxLines = 1, modifier = Modifier.alignByBaseline())
                    }
                }
            } else {
                Text(missingText, style = MaterialTheme.typography.bodyMedium, color = p.textTertiary)
            }
        }
        if (footnote != null) {
            Text(footnote, style = MaterialTheme.typography.bodySmall, color = footnoteColor, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Small colored dot + label that tells how trustworthy a value is. */
@Composable
fun TrustTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

private const val PULSES = 3

/**
 * Status pill. When a live state begins its dot sends out a few rings and then rests: an endless
 * pulse would redraw the screen 60–120 times a second for as long as it is open.
 */
@Composable
fun StatusPill(text: String, color: Color, live: Boolean, modifier: Modifier = Modifier) {
    val ring = remember { Animatable(1f) }
    val reduce = AppTheme.reduceMotion
    LaunchedEffect(text, live) {
        ring.snapTo(1f)
        if (live && !reduce) repeat(PULSES) {
            ring.snapTo(0f)
            ring.animateTo(1f, tween(900, easing = LinearEasing))
        }
    }
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier.size(8.dp).drawBehind {
                val t = ring.value
                if (t < 1f) drawCircle(color, radius = size.minDimension / 2 * (1f + t * 1.4f), alpha = (1f - t) * 0.6f)
                drawCircle(color)
            },
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Icon, title and text side by side: insights, hints, empty states. [footer] goes under the text. */
@Composable
fun InfoPanel(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, tint: Color = AppTheme.palette.textSecondary, footer: (@Composable ColumnScope.() -> Unit)? = null) {
    val p = AppTheme.palette
    Panel(modifier.fillMaxWidth()) {
        Row {
            IconBadge(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).heightIn(min = 40.dp), verticalArrangement = Arrangement.Center) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                if (body.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                }
                if (footer != null) {
                    Spacer(Modifier.height(10.dp))
                    footer()
                }
            }
        }
    }
}

/**
 * Explains a state instead of showing an empty screen: what is happening and how to get data.
 */
@Composable
fun InfoState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    tint: Color = AppTheme.palette.textSecondary,
) {
    val action: (@Composable ColumnScope.() -> Unit)? = if (actionLabel != null && onAction != null) {
        {
            FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    } else {
        null
    }
    InfoPanel(icon, title, body, modifier, tint, action)
}

/** Single-choice chips (chart ranges, filters). Wraps instead of hiding options behind the edge. */
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val p = AppTheme.palette
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(if (isSelected) p.accentDim else p.surface2, Motion.enter(Motion.SHORT), label = "chip")
            Box(
                Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(bg)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(label(option), style = MaterialTheme.typography.labelLarge, color = if (isSelected) p.accent else p.textSecondary)
            }
        }
    }
}

/** Label / value row for technical lists (Device information, Charging Lab). Values line up on the right. */
@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier, detail: String? = null, valueColor: Color = AppTheme.palette.textPrimary, mono: Boolean = false) {
    val p = AppTheme.palette
    Row(modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {}) {
        Column(Modifier.weight(1.25f).alignByBaseline()) {
            // A line may break after an underscore, so raw property names never split inside a word.
            Text(if (mono) label.replace("_", "_\u200B") else label, style = if (mono) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Text(value, style = if (mono) AppTheme.numbers.mono else AppTheme.numbers.small, color = valueColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f).alignByBaseline())
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(AppTheme.palette.divider))
}

/** Names the lines of a chart with more than one series. */
@Composable
fun ChartLegend(entries: List<Pair<String, Color>>, modifier: Modifier = Modifier) {
    FlowRow(modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        entries.forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 12.dp, height = 3.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(name, style = MaterialTheme.typography.labelMedium, color = AppTheme.palette.textSecondary)
            }
        }
    }
}
