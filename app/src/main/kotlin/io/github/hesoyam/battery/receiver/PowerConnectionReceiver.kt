package io.github.hesoyam.battery.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.widget.WidgetUpdater
import io.github.hesoyam.battery.work.SnapshotWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Power connection events. `ACTION_POWER_CONNECTED/DISCONNECTED` are exempt from the implicit
 * broadcast restrictions, so they reach the app even when it is not running. Every connection
 * creates a session (basic quality); if the user enabled detailed recording, the foreground
 * recorder is started on top.
 */
@AndroidEntryPoint
class PowerConnectionReceiver : BroadcastReceiver() {

    @Inject lateinit var provider: BatteryDataProvider
    @Inject lateinit var recorder: SessionRecorder
    @Inject lateinit var settings: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                handle(context.applicationContext, intent.action)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, action: String?) {
        when (action) {
            Intent.ACTION_POWER_CONNECTED -> {
                // The sticky battery broadcast can lag the connection event slightly.
                delay(1_500)
                val reading = provider.read() ?: return
                val sample = reading.toSample() ?: return
                val fixed = if (sample.powerSource.isPlugged) sample else sample.copy(powerSource = PowerSource.UNKNOWN)
                recorder.onPlugged(fixed, RecordingQuality.BASIC)
                if (settings.current().detailedRecording) {
                    val started = SessionRecorderService.start(context)
                    settings.update { it.copy(recorderStartBlocked = !started) }
                }
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                SessionRecorderService.stop(context)
                val sample = provider.read()?.toSample()
                recorder.onUnplugged(sample)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                SnapshotWorker.schedule(context, settings.current().backgroundSnapshots)
                provider.read()?.toSample()?.let { recorder.reconcile(it) }
                // Android 14+ forbids starting most foreground services from BOOT_COMPLETED; the
                // recorder starts with the next power connection or when the app is opened.
            }
        }
        WidgetUpdater.updateAll(context)
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
