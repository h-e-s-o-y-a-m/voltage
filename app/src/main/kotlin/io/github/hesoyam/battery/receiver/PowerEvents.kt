package io.github.hesoyam.battery.receiver

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.model.BatterySample
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.widget.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Opens and closes sessions when a charger is connected or removed.
 *
 * `ACTION_POWER_CONNECTED/DISCONNECTED` are not exempt from the implicit broadcast restrictions:
 * the manifest receiver gets them only while the app is in the foreground or exempt from battery
 * optimisation. Two more sources fill the gap: the same receiver registered at runtime while the
 * process is alive, and [io.github.hesoyam.battery.work.ChargingWorker] when it is not. The same
 * event can therefore arrive twice, so handling is serialized and idempotent.
 */
@Singleton
class PowerEvents @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val provider: BatteryDataProvider,
    private val recorder: SessionRecorder,
    private val settings: SettingsRepository,
) {
    private val mutex = Mutex()

    suspend fun onConnected() = mutex.withLock {
        // The sticky battery broadcast can lag the connection event slightly.
        var sample: BatterySample? = null
        for (attempt in 1..PLUG_CHECKS) {
            delay(PLUG_CHECK_DELAY_MS)
            sample = provider.read()?.toSample()
            if (sample?.powerSource?.isPlugged == true) break
        }
        // Unplugged again in the meantime: opening a session now would leave it open forever.
        val plugged = sample?.takeIf { it.powerSource.isPlugged } ?: return@withLock
        if (recorder.openSessionId() == null) recorder.onPlugged(plugged, RecordingQuality.BASIC)
        startDetailed()
        WidgetUpdater.updateAll(context)
    }

    suspend fun onDisconnected() = mutex.withLock {
        SessionRecorderService.stop(context)
        recorder.onUnplugged(provider.read()?.toSample())
        WidgetUpdater.updateAll(context)
    }

    /** Called periodically while charging. */
    suspend fun onChargingNoticed() = mutex.withLock {
        val sample = provider.read()?.toSample() ?: return@withLock
        val isNew = recorder.openSessionId() == null && sample.powerSource.isPlugged
        recorder.reconcile(sample)
        recorder.flush()
        // Only for a new session: the user may have stopped the recorder from its notification.
        if (isNew) startDetailed()
        WidgetUpdater.updateAll(context)
    }

    private suspend fun startDetailed() {
        if (!settings.current().detailedRecording) return
        val started = SessionRecorderService.start(context)
        settings.update { it.copy(recorderStartBlocked = !started) }
    }

    private companion object {
        const val PLUG_CHECKS = 3
        const val PLUG_CHECK_DELAY_MS = 1_500L
    }
}
