package io.github.hesoyam.battery

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.hesoyam.battery.notifications.Notifier
import io.github.hesoyam.battery.receiver.PowerConnectionReceiver
import io.github.hesoyam.battery.work.ChargingWorker
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: Notifier

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        io.github.hesoyam.battery.ui.Fmt.init(this)
        notifier.createChannels()
        PowerConnectionReceiver.registerAtRuntime(this)
        ChargingWorker.schedule(this)
    }
}
