package io.github.hesoyam.battery.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.designsystem.theme.AppTheme

/** Base container. Flat surface, no shadow; hierarchy comes from tone and spacing. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    tone: Int = 1,
    contentPadding: PaddingValues = PaddingValues(18.dp),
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
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides p.textPrimary) { content() }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = AppTheme.palette.textTertiary, modifier = Modifier.weight(1f))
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
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = p.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        if (value != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = AppTheme.numbers.medium, color = valueColor, maxLines = 1)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(3.dp))
                    Text(unit, style = AppTheme.numbers.unit, color = p.textTertiary, modifier = Modifier.padding(bottom = 2.dp))
                }
            }
        } else {
            Text(missingText, style = MaterialTheme.typography.bodyMedium, color = p.textTertiary, modifier = Modifier.padding(vertical = 3.dp))
        }
        if (footnote != null) {
            Spacer(Modifier.height(2.dp))
            Text(footnote, style = MaterialTheme.typography.bodySmall, color = footnoteColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Small colored dot + label that tells how trustworthy a value is. */
@Composable
fun TrustTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Status pill with an optional breathing dot for live states. */
@Composable
fun StatusPill(text: String, color: Color, live: Boolean, modifier: Modifier = Modifier) {
    val alpha = if (live && !AppTheme.reduceMotion) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulseAlpha").value
    } else {
        1f
    }
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).alpha(alpha).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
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
    val p = AppTheme.palette
    Panel(modifier.fillMaxWidth(), tone = 1) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                        Text(actionLabel, color = p.accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** Horizontally scrollable single-choice chips (chart ranges, filters). */
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val p = AppTheme.palette
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) p.textPrimary else p.surface2)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .semantics { contentDescription = label(option) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(label(option), style = MaterialTheme.typography.labelLarge, color = if (isSelected) p.background else p.textSecondary)
            }
        }
    }
}

/** Label / value row for technical lists (Device information, Charging Lab). */
@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier, detail: String? = null, valueColor: Color = AppTheme.palette.textPrimary, mono: Boolean = false) {
    val p = AppTheme.palette
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Text(value, style = if (mono) AppTheme.numbers.mono else AppTheme.numbers.small, color = valueColor, modifier = Modifier.weight(1f, fill = false))
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(AppTheme.palette.divider))
}
