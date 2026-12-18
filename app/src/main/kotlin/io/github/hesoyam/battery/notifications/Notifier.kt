package io.github.hesoyam.battery.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.MainActivity
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.domain.estimate.TimeForecast
import io.github.hesoyam.battery.model.BatterySnapshot
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.duration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LIVE, context.getString(R.string.channel_live), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_live_desc)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_alerts_desc)
            },
        )
    }

    fun canPost(): Boolean =
        manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun stopAction(): NotificationCompat.Action = NotificationCompat.Action(
        0, context.getString(R.string.notif_action_stop),
        PendingIntent.getService(context, 1, SessionRecorderService.stopIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
    )

    /** Notification of the session recorder. Battery-side power is labelled as such. */
    fun live(snapshot: BatterySnapshot?, stateLabel: String?, eta: TimeForecast?, showValues: Boolean): Notification {
        val b = NotificationCompat.Builder(context, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openApp())
            .addAction(stopAction())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        val level = snapshot?.levelPercent?.value
        if (!showValues || snapshot == null || level == null) {
            return b.setContentTitle(context.getString(R.string.notif_recording_title)).setContentText(context.getString(R.string.notif_live_minimal)).build()
        }
        val parts = buildList {
            snapshot.batteryPowerW.value?.let { add(context.getString(R.string.notif_live_power, Fmt.watts(it))) }
            snapshot.temperatureC.value?.let { add(context.getString(R.string.notif_live_temp, Fmt.temp(it))) }
            eta?.let { add(context.getString(R.string.notif_live_eta, context.duration(it.millis))) }
        }
        return b.setContentTitle(context.getString(R.string.notif_live_title, stateLabel ?: "", level.toString()))
            .setContentText(parts.joinToString(" · "))
            .setProgress(100, level, false)
            .build()
    }

    fun showLive(n: Notification) = post(ID_LIVE, n)

    fun levelReached(level: Int, fromLevel: Int, durationMs: Long) = post(
        ID_LEVEL,
        alert(context.getString(R.string.notif_level_title, level), context.getString(R.string.notif_level_body, fromLevel, context.duration(durationMs))),
    )

    fun overheat(tempC: Double) = post(ID_OVERHEAT, alert(context.getString(R.string.notif_overheat_title, Fmt.temp(tempC)), context.getString(R.string.notif_overheat_body)))

    fun complete() = post(ID_COMPLETE, alert(context.getString(R.string.notif_complete_title), context.getString(R.string.notif_complete_body)))

    private fun alert(title: String, body: String): Notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
        .setSmallIcon(R.drawable.ic_stat_bolt)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setAutoCancel(true)
        .setContentIntent(openApp())
        .build()

    private fun post(id: Int, n: Notification) {
        if (!canPost()) return
        try {
            manager.notify(id, n)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    companion object {
        const val CHANNEL_LIVE = "live"
        const val CHANNEL_ALERTS = "alerts"
        const val ID_LIVE = 1
        const val ID_LEVEL = 10
        const val ID_OVERHEAT = 11
        const val ID_COMPLETE = 12
    }
}

/**
 * Decides when alerts fire: each level threshold once per session, overheat with 2 °C hysteresis,
 * completion once.
 */
class AlertTracker(private val startLevel: Int, private val startTime: Long) {
    private val fired = HashSet<Int>()
    private var overheatArmed = true
    private var completeFired = false

    data class Config(val l80: Boolean, val l90: Boolean, val l100: Boolean, val overheat: Boolean, val overheatC: Double, val complete: Boolean)

    sealed interface Alert {
        data class Level(val level: Int, val from: Int, val durationMs: Long) : Alert
        data class Overheat(val tempC: Double) : Alert
        data object Complete : Alert
    }

    fun evaluate(level: Int, tempC: Double?, full: Boolean, now: Long, c: Config): List<Alert> {
        val out = mutableListOf<Alert>()
        for ((threshold, enabled) in listOf(80 to c.l80, 90 to c.l90, 100 to c.l100)) {
            if (enabled && level >= threshold && startLevel < threshold && fired.add(threshold)) out += Alert.Level(threshold, startLevel, now - startTime)
        }
        if (tempC != null && c.overheat) {
            if (overheatArmed && tempC >= c.overheatC) {
                overheatArmed = false
                out += Alert.Overheat(tempC)
            } else if (tempC < c.overheatC - 2) {
                overheatArmed = true
            }
        }
        if (c.complete && full && !completeFired) {
            completeFired = true
            out += Alert.Complete
        }
        return out
    }
}
