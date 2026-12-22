package io.github.hesoyam.battery.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.widget.WidgetUpdater
import io.github.hesoyam.battery.work.SnapshotWorker
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Power, boot and app-update events. How power events reach the app is described in [PowerEvents]. */
@AndroidEntryPoint
class PowerConnectionReceiver : BroadcastReceiver() {

    @Inject lateinit var events: PowerEvents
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
            Intent.ACTION_POWER_CONNECTED -> events.onConnected()
            Intent.ACTION_POWER_DISCONNECTED -> events.onDisconnected()
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                SnapshotWorker.schedule(context, settings.current().backgroundSnapshots)
                provider.read()?.toSample()?.let { recorder.reconcile(it) }
                // Android 14+ forbids starting most foreground services from BOOT_COMPLETED; the
                // recorder starts with the next power connection or when the app is opened.
                WidgetUpdater.updateAll(context)
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Receives power events for as long as the process is alive, also in the background. */
        fun registerAtRuntime(context: Context) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            ContextCompat.registerReceiver(context, PowerConnectionReceiver(), filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }
}
