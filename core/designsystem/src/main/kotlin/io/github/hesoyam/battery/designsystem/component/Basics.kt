package io.github.hesoyam.battery.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme

/** Spacing shared by all screens. */
object Space {
    val screen = 16.dp

    /** Above every group. Groups have no background, so distance is what separates them. */
    val gap = 30.dp
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(AppTheme.palette.divider))
}

/** Title of a group. [sub] is a short remark in regular weight on the same line. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, sub: String? = null) {
    FlowRow(modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = AppTheme.palette.textPrimary, modifier = Modifier.semantics { heading() })
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textSecondary, modifier = Modifier.align(Alignment.Bottom))
    }
}

/** A group of related content: an optional title, then rows. */
@Composable
fun Section(
    modifier: Modifier = Modifier,
    title: String? = null,
    sub: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(top = Space.gap).padding(horizontal = Space.screen)) {
        if (title != null) SectionLabel(title, sub = sub)
        content()
    }
}

/**
 * Table row: name on the left, value on the right, a hairline below. [detail] explains the name,
 * [tag] marks a value that is not a direct reading.
 */
@Composable
fun ValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String = "",
    detail: String? = null,
    tag: String? = null,
    valueColor: Color = AppTheme.palette.textPrimary,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = AppTheme.palette
    // A sentence squeezed beside the value would become a tall column; it goes below instead.
    val long = detail != null && detail.length > 60
    // With a large font a wordy or tagged value leaves no room for the name, so it takes the next line.
    val stacked = LocalDensity.current.fontScale > 1.2f && (value.length > 9 || tag != null)
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                if (detail != null && !long) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            if (stacked) return@Row
            Spacer(Modifier.width(14.dp))
            if (tag != null) {
                TrustTag(tag)
                Spacer(Modifier.width(8.dp))
            }
            Reading(value, unit, Modifier.widthIn(max = 230.dp), color = valueColor)
            trailing?.invoke()
        }
        if (stacked) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Reading(value, unit, Modifier.weight(1f), color = valueColor)
                if (tag != null) TrustTag(tag)
                trailing?.invoke()
            }
        }
        if (detail != null && long) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.padding(bottom = 10.dp))
        Hairline()
    }
}

/** Number with its unit on one baseline; words use a smaller size than numbers. */
@Composable
private fun Reading(value: String, unit: String, modifier: Modifier, color: Color) {
    val numeric = value.length < 3 || (value.length <= 12 && value.any(Char::isDigit))
    Row(modifier) {
        Text(value, style = if (numeric) AppTheme.numbers.medium else AppTheme.numbers.small, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false).alignByBaseline())
        if (unit.isNotEmpty()) Text("\u00A0$unit", style = AppTheme.numbers.unit, color = AppTheme.palette.textSecondary, maxLines = 1, modifier = Modifier.alignByBaseline())
    }
}

/** A metric in a grid: value + unit above, label below. Shows [missingText] when value is null. */
@Composable
fun MetricCell(
    label: String,
    value: String?,
    unit: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AppTheme.palette.textPrimary,
    missingText: String,
) {
    val dim = AppTheme.palette.textSecondary
    Column(modifier.padding(end = 8.dp, top = 9.dp, bottom = 9.dp).semantics(mergeDescendants = true) {}) {
        // Same height with and without a value, so cells in a row stay aligned while data arrives.
        Box(Modifier.heightIn(min = 26.dp), contentAlignment = Alignment.BottomStart) {
            if (value != null) {
                Row {
                    Text(value, style = AppTheme.numbers.medium, color = valueColor, maxLines = if (unit.isEmpty()) 2 else 1, modifier = Modifier.alignByBaseline())
                    if (unit.isNotEmpty()) Text("\u00A0$unit", style = AppTheme.numbers.unit, color = dim, maxLines = 1, modifier = Modifier.alignByBaseline())
                }
            } else {
                Text(missingText, style = MaterialTheme.typography.bodySmall, color = dim)
            }
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = dim, modifier = Modifier.padding(top = 1.dp))
    }
}

/** Quiet label: the value next to it is an estimate or otherwise not a direct reading. */
@Composable
fun TrustTag(text: String, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1,
        modifier = modifier.background(color.copy(alpha = 0.16f), CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
    )
}

/** The one button style of the app: a tonal pill, or one in the colour of the sun when [primary]. */
@Composable
fun AppButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, primary: Boolean = false, enabled: Boolean = true) {
    val p = AppTheme.palette
    val colors = if (primary) ButtonDefaults.buttonColors(p.accent, p.onAccent, p.surface2, p.textSecondary) else ButtonDefaults.buttonColors(p.surface3, p.textPrimary, p.surface2, p.textSecondary)
    Button(onClick, modifier.heightIn(min = 48.dp), enabled, CircleShape, colors, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Explains a state instead of showing an empty screen: what is happening and how to get data. */
@Composable
fun Notice(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    tint: Color = AppTheme.palette.textPrimary,
) {
    val p = AppTheme.palette
    Section(modifier) {
        Row(Modifier.fillMaxWidth().background(p.surface2, MaterialTheme.shapes.large).padding(18.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.padding(top = 3.dp))
                if (actionLabel != null && onAction != null) AppButton(actionLabel, onAction, Modifier.padding(top = 12.dp))
            }
        }
    }
}

/** Single choice in one strip. Options stack when their labels do not fit side by side. */
@Composable
fun <T> ChoiceStrip(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val p = AppTheme.palette
    val shape = MaterialTheme.shapes.large
    val style = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slot = with(density) { (maxWidth / options.size - 10.dp).toPx() }
        val fits = options.all { measurer.measure(label(it), style).size.width <= slot }

        @Composable
        fun option(o: T, m: Modifier) {
            val on = o == selected
            Box(
                m.heightIn(min = 48.dp).clip(shape).background(if (on) p.accent else Color.Transparent).selectable(on, role = Role.RadioButton) { onSelect(o) }.padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label(o), style = style, color = if (on) p.onAccent else p.textPrimary, textAlign = TextAlign.Center) }
        }

        val frame = Modifier.fillMaxWidth().background(p.surface2, shape).selectableGroup()
        if (fits) {
            Row(frame.height(IntrinsicSize.Min)) {
                options.forEach { option(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        } else {
            Column(frame) {
                options.forEach { option(it, Modifier.fillMaxWidth()) }
            }
        }
    }
}

/** Raw platform field. A long value moves to its own line, so property names are never broken. */
@Composable
fun RawRow(name: String, value: String, detail: String? = null) {
    val p = AppTheme.palette
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = AppTheme.numbers.mono, color = p.textSecondary, modifier = Modifier.padding(end = 12.dp))
            Text(value, style = AppTheme.numbers.mono, color = p.textPrimary)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.fillMaxWidth())
        }
        Hairline()
    }
}

/** Names the ridges of a landscape or the lines of a chart. */
@Composable
fun ChartLegend(entries: List<Pair<String, Color>>, modifier: Modifier = Modifier) {
    FlowRow(modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        entries.forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(name, style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textSecondary)
            }
        }
    }
}
