package io.github.hesoyam.battery.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.hesoyam.battery.receiver.PowerEvents
import java.util.concurrent.TimeUnit

/**
 * Notices a charger when the system withholds `ACTION_POWER_CONNECTED` (see [PowerEvents]). Android
 * runs it only while the battery is charging, so it costs nothing when unplugged. While a charge
 * lasts, each run adds one reading to the session.
 */
@HiltWorker
class ChargingWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val events: PowerEvents,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        events.onChargingNoticed()
        return Result.success()
    }

    companion object {
        private const val NAME = "charging-watch"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ChargingWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiresCharging(true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
