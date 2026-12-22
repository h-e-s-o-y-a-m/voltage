package io.github.hesoyam.battery.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.domain.power.ChargingClassifier
import io.github.hesoyam.battery.model.ChargeStatus
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveAnalysis
import io.github.hesoyam.battery.monitor.LiveTelemetry
import io.github.hesoyam.battery.notifications.AlertTracker
import io.github.hesoyam.battery.notifications.Notifier
import io.github.hesoyam.battery.ui.label
import io.github.hesoyam.battery.widget.WidgetUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Detailed charging-session recorder. Runs only while a charger is connected and only if the user
 * enabled detailed recording; stops itself on disconnect. Samples every 5 s (1 s in high-resolution
 * mode), writes in batches, posts the live notification and alerts.
 *
 * Foreground service type `specialUse`: none of the predefined types fits on-device battery
 * telemetry (see docs/architecture.md).
 */
@AndroidEntryPoint
class SessionRecorderService : LifecycleService() {

    @Inject lateinit var telemetry: LiveTelemetry
    @Inject lateinit var recorder: SessionRecorder
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var analytics: AnalyticsRepository

    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = notifier.live(null, null, null, false)
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, Notifier.ID_LIVE, notification, type)
        } catch (e: Exception) {
            // Not allowed to start in foreground right now (background start restriction).
            stopSelf()
            return START_NOT_STICKY
        }
        if (job == null) job = lifecycleScope.launch { record() }
        return START_NOT_STICKY
    }

    private suspend fun record() {
        val s = settings.current()
        val interval = if (s.highResolutionRecording) 1_000L else 5_000L
        telemetry.acquire(OWNER, interval)
        if (s.wakeLockWhileCharging) acquireWakeLock()

        val first = telemetry.readOnce()
        val firstSample = first?.toSample()
        if (first == null || firstSample == null || !first.snapshot.isPlugged) {
            stopSelf()
            return
        }
        var sessionId = recorder.openSessionId() ?: recorder.onPlugged(firstSample, RecordingQuality.DETAILED)
        recorder.markDetailed(sessionId)
        val tracker = AlertTracker(firstSample.levelPercent, firstSample.timestamp)
        var lastNotif = 0L
        var lastRefresh = 0L
        var lastWidget = 0L
        var lastTs = 0L

        telemetry.latest.filterNotNull().collect { reading ->
            val snap = reading.snapshot
            if (snap.timestamp == lastTs) return@collect
            lastTs = snap.timestamp
            val sample = reading.toSample() ?: return@collect
            if (!snap.isPlugged) {
                recorder.onUnplugged(sample)
                WidgetUpdater.updateAll(applicationContext)
                stopSelf()
                return@collect
            }
            sessionId = recorder.ensureSession(sessionId, sample)
            recorder.record(sample, sessionId)
            val now = snap.timestamp
            val cfg = settings.current()
            if (now - lastNotif >= 5_000) {
                lastNotif = now
                val result = LiveAnalysis.analyze(snap, telemetry.history.value, null, analytics.model.value, analytics.health.value, analytics.designCapacity.value?.mah, false)
                val label = getString(ChargingClassifier.classify(snap).state.label())
                notifier.showLive(notifier.live(snap, label, result.timeToFull, cfg.liveNotification))
                tracker.evaluate(
                    sample.levelPercent, snap.temperatureC.value, snap.status == ChargeStatus.FULL, now,
                    AlertTracker.Config(cfg.alert80, cfg.alert90, cfg.alert100, cfg.overheatAlert, cfg.overheatThresholdC, cfg.chargeCompleteAlert),
                ).forEach { alert ->
                    when (alert) {
                        is AlertTracker.Alert.Level -> notifier.levelReached(alert.level, alert.from, alert.durationMs)
                        is AlertTracker.Alert.Overheat -> notifier.overheat(alert.tempC)
                        AlertTracker.Alert.Complete -> notifier.complete()
                    }
                }
            }
            if (now - lastRefresh >= 60_000) {
                lastRefresh = now
                recorder.refreshOpen()
            }
            if (now - lastWidget >= 60_000) {
                lastWidget = now
                WidgetUpdater.updateAll(applicationContext)
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "battery:session-recorder").apply {
            setReferenceCounted(false)
            // Safety net: never longer than 12 h even if a disconnect is missed.
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    override fun onDestroy() {
        job?.cancel()
        telemetry.release(OWNER)
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        private const val OWNER = "session-recorder"
        private const val ACTION_STOP = "stop"

        fun stopIntent(context: Context): Intent = Intent(context, SessionRecorderService::class.java).setAction(ACTION_STOP)

        /** Starts the recorder. Returns false if Android does not allow it right now. */
        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, SessionRecorderService::class.java))
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) extends IllegalStateException.
            false
        } catch (e: SecurityException) {
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SessionRecorderService::class.java))
        }
    }
}
