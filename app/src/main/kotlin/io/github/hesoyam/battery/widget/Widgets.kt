package io.github.hesoyam.battery.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.hesoyam.battery.MainActivity
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.domain.power.ChargingClassifier
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.color
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.designsystem.theme.DarkPalette
import io.github.hesoyam.battery.designsystem.theme.LightPalette

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun provider(): BatteryDataProvider
    fun history(): HistoryRepository
}

/** Widgets refresh on power events, from the session recorder (≤ 1/min) and the 30-min worker. */
object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            if (manager.getGlanceIds(CompactWidget::class.java).isNotEmpty()) CompactWidget().updateAll(context)
            if (manager.getGlanceIds(MediumWidget::class.java).isNotEmpty()) MediumWidget().updateAll(context)
            if (manager.getGlanceIds(LargeWidget::class.java).isNotEmpty()) LargeWidget().updateAll(context)
        }
    }
}

private data class WidgetData(val snapshot: BatterySnapshot?, val samples: List<BatterySample>)

private suspend fun load(context: Context, withHistory: Boolean): WidgetData {
    val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
    val snap = runCatching { ep.provider().read()?.snapshot }.getOrNull()
    val samples = if (withHistory) runCatching { ep.history().samplesSince(System.currentTimeMillis() - 3 * 3_600_000L) }.getOrDefault(emptyList()) else emptyList()
    return WidgetData(snap, samples)
}

private val bg = ColorProvider(day = LightPalette.surface1, night = DarkPalette.surface1)
private val fg = ColorProvider(day = LightPalette.textPrimary, night = DarkPalette.textPrimary)
private val fg2 = ColorProvider(day = LightPalette.textSecondary, night = DarkPalette.textSecondary)
private val accent = ColorProvider(day = LightPalette.accent, night = DarkPalette.accent)

@Composable
private fun StateText(context: Context, snap: BatterySnapshot?) {
    val state = snap?.let { ChargingClassifier.classify(it).state }
    val color = state?.let { ColorProvider(day = it.color(LightPalette), night = it.color(DarkPalette)) } ?: fg2
    Text(state?.let { context.getString(it.label()) } ?: context.getString(R.string.not_available), style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
}

@Composable
private fun Updated(context: Context, snap: BatterySnapshot?) {
    snap?.let { Text(context.getString(R.string.widget_updated, Fmt.time(it.timestamp)), style = TextStyle(color = fg2, fontSize = 10.sp)) }
}

private val open = actionStartActivity<MainActivity>()

class CompactWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context, false)
        provideContent {
            Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(20.dp).padding(14.dp).clickable(open), verticalAlignment = Alignment.CenterVertically) {
                Text((data.snapshot?.levelPercent?.value?.let { "$it%" } ?: "—"), style = TextStyle(color = fg, fontSize = 30.sp, fontWeight = FontWeight.Normal))
                StateText(context, data.snapshot)
            }
        }
    }
}

class MediumWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context, false)
        provideContent {
            val s = data.snapshot
            Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(20.dp).padding(16.dp).clickable(open)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(s?.levelPercent?.value?.let { "$it%" } ?: "—", style = TextStyle(color = fg, fontSize = 30.sp))
                    Spacer(GlanceModifier.width(12.dp))
                    StateText(context, s)
                }
                Spacer(GlanceModifier.height(8.dp))
                Row {
                    Metric(context.getString(R.string.widget_power), s?.batteryPowerW?.value?.let { Fmt.watts(it) + " " + context.getString(R.string.unit_w) } ?: context.getString(R.string.not_available))
                    Spacer(GlanceModifier.width(16.dp))
                    Metric(context.getString(R.string.widget_temp), s?.temperatureC?.value?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: context.getString(R.string.not_available))
                }
                Spacer(GlanceModifier.height(6.dp))
                Updated(context, s)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label, style = TextStyle(color = fg2, fontSize = 11.sp))
        Text(value, style = TextStyle(color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}

class LargeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context, true)
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val chart = sparkline(data.samples, if (night) DarkPalette.accent else LightPalette.accent)
        provideContent {
            val s = data.snapshot
            Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(24.dp).padding(16.dp).clickable(open)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(s?.levelPercent?.value?.let { "$it%" } ?: "—", style = TextStyle(color = fg, fontSize = 34.sp))
                    Spacer(GlanceModifier.width(12.dp))
                    Column {
                        StateText(context, s)
                        Updated(context, s)
                    }
                }
                Spacer(GlanceModifier.height(10.dp))
                Row {
                    Metric(context.getString(R.string.widget_power), s?.batteryPowerW?.value?.let { Fmt.watts(it) + " " + context.getString(R.string.unit_w) } ?: context.getString(R.string.not_available))
                    Spacer(GlanceModifier.width(14.dp))
                    Metric(context.getString(R.string.widget_current), s?.batteryCurrentMa?.value?.let { Fmt.ma(it) + " " + context.getString(R.string.unit_ma) } ?: context.getString(R.string.not_available))
                    Spacer(GlanceModifier.width(14.dp))
                    Metric(context.getString(R.string.widget_temp), s?.temperatureC?.value?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: context.getString(R.string.not_available))
                }
                Spacer(GlanceModifier.height(10.dp))
                if (chart != null) {
                    Image(ImageProvider(chart), contentDescription = context.getString(R.string.widget_chart_desc), modifier = GlanceModifier.fillMaxWidth().height(56.dp))
                } else {
                    Text(context.getString(R.string.widget_no_history), style = TextStyle(color = fg2, fontSize = 11.sp))
                }
            }
        }
    }
}

/** Level over the last 3 hours, rendered to a bitmap (Glance has no canvas). */
private fun sparkline(samples: List<BatterySample>, color: Color): Bitmap? {
    if (samples.size < 2) return null
    val w = 600
    val h = 120
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val t0 = samples.first().timestamp
    val t1 = samples.last().timestamp.coerceAtLeast(t0 + 1)
    val path = Path()
    samples.forEachIndexed { i, s ->
        val x = (s.timestamp - t0).toFloat() / (t1 - t0) * w
        val y = h - s.levelPercent / 100f * (h - 8) - 4
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val argb = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
    c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; this.color = argb; strokeJoin = Paint.Join.ROUND })
    return bmp
}

class CompactWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CompactWidget() }
class MediumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWidget() }
class LargeWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LargeWidget() }
