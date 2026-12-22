package io.github.hesoyam.battery

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.capabilities.CapabilityRepository
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.db.SampleEntity
import io.github.hesoyam.battery.data.db.SessionEntity
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.external.ExternalMeterRegistry
import io.github.hesoyam.battery.data.platform.BatteryReader
import io.github.hesoyam.battery.data.platform.DesignCapacityReader
import io.github.hesoyam.battery.data.provider.BatteryDataProvider
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.feature.live.LiveMonitorViewModel
import io.github.hesoyam.battery.feature.now.NowViewModel
import io.github.hesoyam.battery.feature.sessions.HistoryViewModel
import io.github.hesoyam.battery.feature.sessions.SessionDetailViewModel
import io.github.hesoyam.battery.feature.sessions.SessionUiState
import io.github.hesoyam.battery.feature.settings.SettingsViewModel
import io.github.hesoyam.battery.monitor.AnalyticsRepository
import io.github.hesoyam.battery.monitor.LiveTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** Screen models on a real database. Its queries are slowed down, so states between them can be seen. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ViewModelsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val queries = Executors.newSingleThreadExecutor()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .setQueryExecutor { r -> queries.execute { Thread.sleep(20); r.run() } }.build()
    private val history = HistoryRepository(db)
    private val settings = SettingsRepository(context)
    private val capabilities = CapabilityRepository(context, BatteryReader(context), DesignCapacityReader(context))
    private val provider = BatteryDataProvider(BatteryReader(context), capabilities, settings, ExternalMeterRegistry())
    private val telemetry = LiveTelemetry(provider)
    private val analytics = AnalyticsRepository(history, capabilities, settings)

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runBlocking { settings.update { AppSettings() } }
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun session(end: Long?, vararg power: Pair<Int, Double>): Long {
        val id = db.sessions().insert(
            SessionEntity(
                startTime = 0, endTime = end, powerSource = "AC", quality = "DETAILED", chargerProfileId = null, startLevel = 20, endLevel = 30,
                avgPowerW = 10.0, maxPowerW = 12.0, minPowerW = 5.0, avgTempC = 30.0, maxTempC = 32.0, energyWh = 1.0, chargeMah = 100.0, ratePctPerHour = 50.0,
                timeAboveTempMs = 0, timeAtFullMs = 0, sampleCount = power.size, longestGapMs = 0, usedChargeCounter = false, note = null,
            ),
        )
        add(id, *power)
        return id
    }

    private suspend fun add(session: Long, vararg power: Pair<Int, Double>) = db.samples().insertAll(
        power.map { (level, w) ->
            SampleEntity(
                sessionId = session, timestamp = level * 1_000L, level = level, status = "CHARGING", powerSource = "AC", voltageMv = 4_000, currentMa = 2_500, powerW = w,
                temperatureC = 30.0, chargeCounterMah = null, screenOn = false, inputVoltageMv = null, inputCurrentMa = null, inputPowerW = null,
            )
        },
    )

    private suspend fun update(id: Long, change: (SessionEntity) -> SessionEntity) = db.sessions().update(change(db.sessions().get(id)!!))

    private suspend fun <T> StateFlow<T>.await(condition: (T) -> Boolean): T = withTimeout(15_000) { first(condition) }

    @Test fun curveFollowsAChargeContinuedAfterAShortBreak() = runBlocking<Unit> {
        val id = session(end = 25_000, 20 to 10.0, 21 to 12.0)
        val vm = HistoryViewModel(history, settings)
        val watching = launch(Dispatchers.Default) { vm.state.collect { } }
        vm.state.await { it.curves[id]?.size == 2 }
        // The recorder reopens the same session, adds samples and closes it again.
        update(id) { it.copy(endTime = null) }
        add(id, 22 to 11.0)
        update(id) { it.copy(endTime = 60_000, sampleCount = 3) }
        assertThat(vm.state.await { it.curves[id]?.size == 3 }.curves[id]!!.last()).isEqualTo(RidgePoint(0.22f, 11.0))
        watching.cancel()
    }

    @Test fun curveOfTheCurrentChargeDoesNotBlinkWhenItGrows() = runBlocking<Unit> {
        val id = session(end = null, 20 to 10.0, 21 to 12.0)
        val vm = HistoryViewModel(history, settings)
        val sizes = mutableListOf<Int>()
        val watching = launch(Dispatchers.Default) { vm.state.collect { s -> synchronized(sizes) { sizes += s.curves[id].orEmpty().size } } }
        vm.state.await { it.curves[id]?.size == 2 }
        for (level in 22..25) {
            add(id, level to 11.0)
            update(id) { it.copy(sampleCount = level) }
            vm.state.await { it.curves[id]?.size == level - 19 }
        }
        watching.cancel()
        val seen = synchronized(sizes) { sizes.dropWhile { it == 0 } }
        assertThat(seen).isInOrder()
        assertThat(seen).doesNotContain(0)
    }

    @Test fun curvesOfDeletedSessionsAreForgotten() = runBlocking<Unit> {
        val gone = session(end = 25_000, 20 to 10.0, 21 to 12.0)
        val stays = session(end = 25_000, 20 to 10.0, 21 to 12.0)
        val vm = HistoryViewModel(history, settings)
        val watching = launch(Dispatchers.Default) { vm.state.collect { } }
        vm.state.await { it.curves.size == 2 }
        history.deleteSession(gone)
        assertThat(vm.state.await { it.curves.size == 1 }.curves.keys).containsExactly(stays)
        watching.cancel()
    }

    @Test fun choosingAThirdSessionReplacesTheEarlierOne() = runBlocking<Unit> {
        val vm = HistoryViewModel(history, settings)
        val watching = launch(Dispatchers.Default) { vm.state.collect { } }
        vm.toggle(1)
        vm.toggleSelecting()
        listOf(1L, 2L, 3L).forEach(vm::toggle)
        assertThat(vm.state.await { it.selected.isNotEmpty() && 3L in it.selected }.selected).containsExactly(2L, 3L)
        vm.toggle(2)
        assertThat(vm.state.await { it.selected.size == 1 }.selected).containsExactly(3L)
        vm.toggleSelecting()
        assertThat(vm.state.await { !it.selecting }.selected).isEmpty()
        watching.cancel()
    }

    @Test fun deletedSessionStaysOnThePageThatIsClosing() = runBlocking<Unit> {
        val id = session(end = 25_000, 20 to 10.0, 21 to 12.0)
        val vm = SessionDetailViewModel(SavedStateHandle(mapOf("id" to id)), history, ExportService(db), settings, analytics)
        val states = mutableListOf<SessionUiState>()
        val watching = launch(Dispatchers.Default) { vm.state.collect { s -> synchronized(states) { states += s } } }
        vm.state.await { it.session != null }
        var closed = false
        vm.delete { closed = true }.join()
        delay(500)
        watching.cancel()
        assertThat(closed).isTrue()
        assertThat(history.allSessions()).isEmpty()
        assertThat(synchronized(states) { states.filter { it.loaded } }.map { it.session?.id }.toSet()).containsExactly(id)
    }

    @Test fun backupIsCompleteEvenIfTheScreenIsClosed() = runBlocking<Unit> {
        session(end = 25_000, 20 to 10.0, 21 to 12.0)
        val vm = SettingsViewModel(context, settings, history, ExportService(db))
        val uri = Uri.parse("content://test/backup.json")
        val out = ByteArrayOutputStream()
        shadowOf(context.contentResolver).registerOutputStream(uri, out)
        val job = vm.backup(uri)
        vm.viewModelScope.cancel()
        withTimeout(15_000) { job.join() }
        val db2 = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        assertThat(ExportService(db2).restore(out.toByteArray().inputStream()).samples).isEqualTo(2)
        db2.close()
    }

    @Test fun closingOneCopyOfAScreenDoesNotStopTheOther() {
        fun monitor() = LiveMonitorViewModel(telemetry, history, analytics, settings)
        val below = monitor()
        val closing = monitor()
        closing.onVisible()
        below.onVisible()
        closing.onHidden()
        assertThat(telemetry.isActive()).isTrue()
        below.onHidden()
        assertThat(telemetry.isActive()).isFalse()
    }

    @Test fun recorderIsTriedAgainOnlyIfAndroidRefusedIt() = runBlocking<Unit> {
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, 22).putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING).putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC)
                .putExtra(BatteryManager.EXTRA_VOLTAGE, 4_000).putExtra(BatteryManager.EXTRA_TEMPERATURE, 300),
        )
        val app = shadowOf(context as android.app.Application)
        val vm = NowViewModel(telemetry, history, analytics, capabilities, settings, SessionRecorder(db, settings))
        settings.update { it.copy(detailedRecording = true) }
        vm.retryRecorder(context)
        delay(500)
        assertThat(app.nextStartedService).isNull()

        settings.update { it.copy(recorderStartBlocked = true) }
        vm.retryRecorder(context)
        withTimeout(15_000) { settings.settings.first { !it.recorderStartBlocked } }
        assertThat(app.nextStartedService.component!!.className).endsWith("SessionRecorderService")
        // Charging was noticed without a session, so one was opened.
        assertThat(history.openSession().first()!!.stats.startLevel).isEqualTo(22)
    }
}
