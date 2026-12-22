package io.github.hesoyam.battery.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.InfoPanel
import io.github.hesoyam.battery.designsystem.component.Space
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.designsystem.theme.Motion
import io.github.hesoyam.battery.domain.insight.Insight
import io.github.hesoyam.battery.model.Measurement

/** Height of the navigation bar drawn over the current screen; zero on screens without it. */
val LocalBottomBarHeight = compositionLocalOf { 0.dp }

@Composable
private fun ScreenHeader(title: String, onBack: (() -> Unit)?, scrolled: () -> Boolean, actions: @Composable () -> Unit) {
    val p = AppTheme.palette
    val divider = animateFloatAsState(if (scrolled()) 1f else 0f, Motion.enter(Motion.SHORT), label = "headerDivider")
    Row(
        Modifier
            .fillMaxWidth()
            .background(p.background)
            .drawBehind { drawLine(p.outline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(), alpha = divider.value) }
            .statusBarsPadding()
            .heightIn(min = 60.dp)
            .padding(start = if (onBack != null) 4.dp else Space.screen, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
        }
        Text(
            title,
            style = if (onBack != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            color = p.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}

/** Standard screen: a pinned header over lazily laid-out content with consistent margins. */
@Composable
fun ScreenList(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val scrolled by remember(state) { derivedStateOf { state.canScrollBackward } }
    val bottom: Dp = maxOf(LocalBottomBarHeight.current, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    Column(Modifier.fillMaxSize().background(AppTheme.palette.background)) {
        ScreenHeader(title, onBack, { scrolled }, actions)
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = 4.dp, bottom = bottom + 24.dp),
            verticalArrangement = Arrangement.spacedBy(Space.item),
            modifier = Modifier.fillMaxSize().imePadding(),
            content = content,
        )
    }
}

/** Introductory or explanatory text outside a panel. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = AppTheme.palette.textTertiary, modifier = modifier)
}

@Composable
fun InsightCard(insight: Insight, modifier: Modifier = Modifier) {
    val t = LocalContext.current.text(insight)
    val color = insight.confidence.color(AppTheme.palette)
    InfoPanel(Icons.Rounded.Insights, t.title, t.body, modifier, tint = color) {
        TrustTag(stringResource(insight.confidence.label()), color)
    }
}

/** Link row for [io.github.hesoyam.battery.designsystem.component.GroupPanel]. */
@Composable
fun NavRow(title: String, onClick: () -> Unit, body: String? = null, icon: ImageVector? = null, danger: Boolean = false) {
    val p = AppTheme.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = Space.panel, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.accent)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) p.danger else p.textPrimary)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        if (!danger) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.textTertiary)
        }
    }
}

/** Switch row for [io.github.hesoyam.battery.designsystem.component.GroupPanel]; the whole row toggles. */
@Composable
fun SwitchRow(title: String, body: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = AppTheme.palette
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp).padding(horizontal = Space.panel, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun <T> Measurement<T>.text(format: (T) -> String): String? = value?.let(format)

@Composable
fun Measurement<*>.missingText(): String = LocalContext.current.missing(this)
