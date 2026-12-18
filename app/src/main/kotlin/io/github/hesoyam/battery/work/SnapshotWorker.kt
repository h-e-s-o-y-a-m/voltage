package io.github.hesoyam.battery.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.provider.toSample
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * Sparse background snapshot (every 30 min, batched by the OS). Gives basic sessions a few
 * intermediate points, records discharge history for time-to-empty, repairs session state after
 * missed broadcasts and refreshes widgets. No foreground service, no wake lock of its own.
 */
@HiltWorker
class SnapshotWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val provider: BatteryDataProvider,
    private val recorder: SessionRecorder,
    private val history: HistoryRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sample = provider.read()?.toSample() ?: return Result.success()
        recorder.reconcile(sample)
        if (!sample.powerSource.isPlugged) recorder.record(sample, null, flushEveryMs = 0)
        recorder.flush()
        history.pruneDischargeHistory()
        WidgetUpdater.updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAME = "battery-snapshot"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<SnapshotWorker>(30, TimeUnit.MINUTES).build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
