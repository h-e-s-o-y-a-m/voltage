package io.github.hesoyam.battery.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.unit.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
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
import io.github.hesoyam.battery.designsystem.chart.sky
import io.github.hesoyam.battery.designsystem.theme.DarkPalette
import io.github.hesoyam.battery.domain.power.ChargingClassifier
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.label
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun provider(): BatteryDataProvider
    fun history(): HistoryRepository
}

/** Widgets refresh on power events, from the session recorder (≤ 1/min) and the 30-min worker. */
object WidgetUpdater {
    private val _turn = MutableStateFlow(0)

    /** Grows with every update. */
    internal val turn: StateFlow<Int> = _turn.asStateFlow()

    suspend fun updateAll(context: Context) {
        _turn.update { it + 1 }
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

/**
 * [first] until the next update, then whatever [load] returns. Glance keeps a widget running for
 * about a minute and answers an update by drawing it again, so data read before that would stay.
 */
@Composable
internal fun <T> fresh(first: T, since: Int, turns: StateFlow<Int>, load: suspend () -> T): T {
    val turn by turns.collectAsState()
    val data by produceState(first, turn) { if (turn != since) value = load() }
    return data
}

/**
 * Widgets always show the evening landscape: the picture is a bitmap made at the last update, so it
 * could not follow the system theme on its own.
 */
private val palette = DarkPalette
private val fg = ColorProvider(palette.onSky)
private val fg2 = ColorProvider(palette.onSkyDim)
private val open = actionStartActivity<MainActivity>()

@Composable
private fun Scene(picture: Bitmap, description: String?, content: @Composable () -> Unit) {
    Box(GlanceModifier.fillMaxSize().background(ColorProvider(palette.background)).cornerRadius(24.dp).clickable(open)) {
        Image(ImageProvider(picture), contentDescription = description, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
        content()
    }
}

@Composable
private fun Level(context: Context, snap: BatterySnapshot?, size: Int, time: Int?) {
    val state = snap?.let { ChargingClassifier.classify(it).state }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(snap?.levelPercent?.value?.let { "$it%" } ?: "—", style = TextStyle(color = fg, fontSize = size.sp, fontWeight = FontWeight.Normal), maxLines = 1)
        Spacer(GlanceModifier.width(12.dp))
        Column {
            Text(context.getString(state?.label() ?: R.string.not_available), style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 2)
            if (time != null && snap != null) Text(context.getString(time, Fmt.time(snap.timestamp)), style = TextStyle(color = fg2, fontSize = 11.sp), maxLines = 1)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: GlanceModifier) {
    Column(modifier) {
        Text(value, style = TextStyle(color = fg, fontSize = 16.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        Text(label, style = TextStyle(color = fg2, fontSize = 11.sp), maxLines = 1)
    }
}

@Composable
private fun Power(context: Context, s: BatterySnapshot?, modifier: GlanceModifier) =
    Metric(context.getString(R.string.widget_power), s?.batteryPowerW?.value?.let { Fmt.watts(it) + " " + context.getString(R.string.unit_w) } ?: context.getString(R.string.not_available), modifier)

@Composable
private fun Temperature(context: Context, s: BatterySnapshot?, modifier: GlanceModifier) =
    Metric(context.getString(R.string.widget_temp), s?.temperatureC?.value?.let { Fmt.temp(it) + " " + Fmt.u.c } ?: context.getString(R.string.not_available), modifier)

class CompactWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val since = WidgetUpdater.turn.value
        val first = load(context, false)
        provideContent {
            val data = fresh(first, since, WidgetUpdater.turn) { load(context, false) }
            val picture = remember(data) { landscape(400, 200, data.snapshot?.isPlugged == true, emptyList(), 0f, 0f) }
            Scene(picture, null) {
                Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { Level(context, data.snapshot, 34, time = null) }
            }
        }
    }
}

class MediumWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val since = WidgetUpdater.turn.value
        val first = load(context, false)
        provideContent {
            val data = fresh(first, since, WidgetUpdater.turn) { load(context, false) }
            val picture = remember(data) { landscape(600, 300, data.snapshot?.isPlugged == true, emptyList(), 0f, 0f) }
            Scene(picture, null) {
                Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Level(context, data.snapshot, 36, time = R.string.widget_as_of)
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth()) {
                        Power(context, data.snapshot, GlanceModifier.defaultWeight())
                        Temperature(context, data.snapshot, GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

class LargeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val since = WidgetUpdater.turn.value
        val first = load(context, true)
        provideContent {
            val data = fresh(first, since, WidgetUpdater.turn) { load(context, true) }
            val picture = remember(data) { landscape(600, 500, data.snapshot?.isPlugged == true, data.samples, 0.4f, 0.74f) }
            val s = data.snapshot
            Scene(picture, if (data.samples.size >= 2) context.getString(R.string.widget_chart_desc) else null) {
                Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Level(context, s, 40, time = R.string.widget_updated)
                    if (data.samples.size < 2) Text(context.getString(R.string.widget_no_history), style = TextStyle(color = fg2, fontSize = 12.sp))
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth()) {
                        Power(context, s, GlanceModifier.defaultWeight())
                        Metric(context.getString(R.string.widget_current), s?.batteryCurrentMa?.value?.let { Fmt.ma(it) + " " + context.getString(R.string.unit_ma) } ?: context.getString(R.string.not_available), GlanceModifier.defaultWeight())
                        Temperature(context, s, GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

/**
 * Sky that fades into the ground, and the charge level of the last 3 hours as a ridge between
 * [top] and [foot] (shares of the height). Glance has no canvas, so it is a bitmap.
 */
private fun landscape(w: Int, h: Int, plugged: Boolean, samples: List<BatterySample>, top: Float, foot: Float): Bitmap {
    val sky = if (plugged) palette.skyCharge else palette.skyRest
    val ground = palette.background
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    fun fill(from: Float, to: Float, vararg stops: Pair<Float, Color>) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, from, 0f, to, stops.map { it.second.toArgb() }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
    }
    val size = h.toFloat()
    if (samples.size < 2) {
        c.drawRect(0f, 0f, w.toFloat(), size, fill(0f, size, 0f to sky.top, 0.6f to sky.middle, 1f to ground))
        return bmp
    }
    c.drawRect(0f, 0f, w.toFloat(), size, fill(0f, size, 0f to sky.top, 0.35f to sky.middle, 0.62f to sky.low, 0.8f to ground))
    val t0 = samples.first().timestamp
    val t1 = samples.last().timestamp.coerceAtLeast(t0 + 1)
    val line = Path()
    samples.forEachIndexed { i, s ->
        val x = (s.timestamp - t0).toFloat() / (t1 - t0) * w
        val y = size * (foot - (foot - top) * s.levelPercent / 100f)
        if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
    }
    val area = Path(line).apply { lineTo(w.toFloat(), size); lineTo(0f, size); close() }
    c.drawPath(area, fill(size * top, size * (foot + 0.04f), 0f to sky.near, 1f to ground))
    c.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; strokeJoin = Paint.Join.ROUND; color = sky.line.toArgb() })
    return bmp
}

class CompactWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CompactWidget() }
class MediumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWidget() }
class LargeWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LargeWidget() }
