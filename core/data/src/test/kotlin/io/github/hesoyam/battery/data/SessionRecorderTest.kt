package io.github.hesoyam.battery.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class SessionRecorderTest {
    private lateinit var db: AppDatabase
    private lateinit var recorder: SessionRecorder

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        recorder = SessionRecorder(db, SettingsRepository(context))
    }

    @After fun tearDown() = db.close()

    private suspend fun chargeSession(start: Long = 0L, from: Int = 20, to: Int = 60): Long {
        val id = recorder.onPlugged(Fixtures.sample(start, from, counter = 1_000), RecordingQuality.DETAILED)
        var level = from
        var ts = start
        var counter = 1_000
        while (level < to) {
            ts += 60_000; level += 1; counter += 50
            recorder.record(Fixtures.sample(ts, level, counter = counter), id)
        }
        recorder.onUnplugged(Fixtures.sample(ts + 5_000, level, counter = counter))
        return id
    }

    @Test fun sessionIsFinalizedWithStats() = runTest {
        val id = chargeSession()
        val s = db.sessions().get(id)!!
        assertThat(s.endTime).isNotNull()
        assertThat(s.startLevel).isEqualTo(20)
        assertThat(s.endLevel).isEqualTo(60)
        assertThat(s.avgPowerW).isWithin(0.01).of(10.0)
        assertThat(s.sampleCount).isGreaterThan(40)
        assertThat(s.usedChargeCounter).isTrue()
        assertThat(db.sessions().open()).isNull()
    }

    @Test fun capacityEstimateFromChargeCounter() = runTest {
        val id = chargeSession()
        val est = db.capacity().all().single()
        assertThat(est.sessionId).isEqualTo(id)
        // 2000 mAh over 40 % → 5000 mAh
        assertThat(est.capacityMah).isWithin(100.0).of(5_000.0)
    }

    @Test fun quickReplugResumesSameSession() = runTest {
        val id = recorder.onPlugged(Fixtures.sample(0, 30), RecordingQuality.BASIC)
        recorder.onUnplugged(Fixtures.sample(60_000, 31))
        val again = recorder.onPlugged(Fixtures.sample(70_000, 31), RecordingQuality.DETAILED)
        assertThat(again).isEqualTo(id)
        assertThat(db.sessions().get(id)!!.quality).isEqualTo(RecordingQuality.DETAILED.name)
    }

    @Test fun reconcileClosesSessionLeftOpenWhileUnplugged() = runTest {
        val id = recorder.onPlugged(Fixtures.sample(0, 30), RecordingQuality.BASIC)
        recorder.record(Fixtures.sample(60_000, 31), id)
        recorder.flush()
        recorder.reconcile(Fixtures.sample(3_600_000, 29, source = PowerSource.NONE))
        assertThat(db.sessions().get(id)!!.endTime).isEqualTo(60_000)
    }

    @Test fun reconcileOpensBasicSessionWhenChargingWithoutOne() = runTest {
        recorder.reconcile(Fixtures.sample(0, 40))
        val open = db.sessions().open()!!
        assertThat(open.quality).isEqualTo(RecordingQuality.BASIC.name)
    }

    @Test fun backupRoundTripRemapsIds() = runTest {
        val id = chargeSession()
        val charger = db.chargers().insert(io.github.hesoyam.battery.data.db.ChargerProfileEntity(name = "65 W GaN", createdAt = 1))
        db.sessions().setCharger(id, charger)
        val export = ExportService(db)
        val out = ByteArrayOutputStream()
        export.writeBackup(out, "test")
        val samples = db.samples().count()

        db.sessions().deleteAll()
        db.chargers().deleteAll()
        db.chargers().insert(io.github.hesoyam.battery.data.db.ChargerProfileEntity(name = "other", createdAt = 2))

        val result = export.restore(ByteArrayInputStream(out.toByteArray()))
        assertThat(result.sessions).isEqualTo(1)
        assertThat(result.samples).isEqualTo(samples)
        val restored = db.sessions().all().single()
        val chargerName = db.chargers().all().single { it.id == restored.chargerProfileId }.name
        assertThat(chargerName).isEqualTo("65 W GaN")
        assertThat(db.samples().forSession(restored.id)).hasSize(samples)
        assertThat(db.capacity().all().single().sessionId).isEqualTo(restored.id)
    }

    @Test fun restoreRejectsForeignJson() = runTest {
        val export = ExportService(db)
        val bad = """{"format":"something-else","version":1,"appVersion":"x","createdAt":0,"sessions":[],"samples":[],"capacityEstimates":[],"chargers":[]}"""
        val r = runCatching { export.restore(ByteArrayInputStream(bad.toByteArray())) }
        assertThat(r.isFailure).isTrue()
    }

    @Test fun sessionsCsvHasHeaderAndRow() = runTest {
        chargeSession()
        val out = ByteArrayOutputStream()
        ExportService(db).writeSessionsCsv(out)
        val lines = out.toString(Charsets.UTF_8).trim().lines()
        assertThat(lines).hasSize(2)
        assertThat(lines[0]).contains("start")
    }

    @Test fun recordingSurvivesDeletionOfTheOpenSession() = runTest {
        val id = recorder.onPlugged(Fixtures.sample(0, 30), RecordingQuality.DETAILED)
        db.sessions().delete(id)
        recorder.record(Fixtures.sample(60_000, 31), id)
        recorder.flush()
        assertThat(db.samples().count()).isEqualTo(0)
    }

    @Test fun counterThatDidNotRiseIsNotReportedAsCounterBased() = runTest {
        val id = recorder.onPlugged(Fixtures.sample(0, 30, counter = 2_000), RecordingQuality.DETAILED)
        recorder.record(Fixtures.sample(60_000, 31, counter = 1_990), id)
        recorder.onUnplugged(Fixtures.sample(120_000, 32, counter = 1_980))
        assertThat(db.sessions().get(id)!!.usedChargeCounter).isFalse()
    }

    @Test fun restoredSessionsAreNeverLeftOpen() = runTest {
        val id = recorder.onPlugged(Fixtures.sample(0, 30), RecordingQuality.DETAILED)
        recorder.record(Fixtures.sample(60_000, 31), id, flushEveryMs = 0)
        val export = ExportService(db)
        val out = ByteArrayOutputStream()
        export.writeBackup(out, "test")
        export.restore(ByteArrayInputStream(out.toByteArray()))
        assertThat(db.sessions().open()).isNull()
        assertThat(db.sessions().all().single().endTime).isEqualTo(60_000)
    }
}
