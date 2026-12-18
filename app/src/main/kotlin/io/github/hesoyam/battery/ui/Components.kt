package io.github.hesoyam.battery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.designsystem.component.TrustTag
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.model.Confidence
import io.github.hesoyam.battery.model.DataSource
import io.github.hesoyam.battery.model.Measurement

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = AppTheme.palette.textPrimary, modifier = Modifier.weight(1f).semantics { heading() })
        actions()
    }
}

/** Standard screen: header + lazily laid-out content with consistent margins. */
@Composable
fun ScreenList(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") { ScreenHeader(title, onBack, actions) }
            content()
        }
    }
}

/** "Confirmed · BatteryManager" style provenance line. */
@Composable
fun Provenance(confidence: Confidence, source: DataSource, modifier: Modifier = Modifier) {
    val p = AppTheme.palette
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        TrustTag(stringResource(confidence.label()), confidence.color(p))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(source.label()), style = MaterialTheme.typography.bodySmall, color = p.textTertiary)
    }
}

@Composable
fun <T> Measurement<T>.text(format: (T) -> String): String? = value?.let(format)

@Composable
fun Measurement<*>.missingText(): String = LocalContext.current.missing(this)

val NoInsets = WindowInsets(0, 0, 0, 0)
