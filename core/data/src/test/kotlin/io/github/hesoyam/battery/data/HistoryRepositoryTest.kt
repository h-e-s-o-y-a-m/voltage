package io.github.hesoyam.battery.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.db.AppDatabase
import io.github.hesoyam.battery.data.db.toEntity
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.recording.SessionRecorder
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.model.LevelPower
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class HistoryRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var history: HistoryRepository
    private lateinit var recorder: SessionRecorder
    private lateinit var export: ExportService
    private val locale = Locale.getDefault()

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        history = HistoryRepository(db)
        recorder = SessionRecorder(db, SettingsRepository(context))
        export = ExportService(db)
    }

    @After fun tearDown() {
        db.close()
        Locale.setDefault(locale)
    }

    private suspend fun session(start: Long = 0, vararg samples: Pair<Int, Double?>): Long {
        val id = recorder.onPlugged(Fixtures.sample(start, samples.first().first, samples.first().second), RecordingQuality.DETAILED)
        samples.drop(1).forEachIndexed { i, (level, w) -> recorder.record(Fixtures.sample(start + (i + 1) * 60_000, level, w), id) }
        recorder.onUnplugged(null, endTime = start + samples.size * 60_000)
        return id
    }

    private suspend fun csv(write: suspend (ByteArrayOutputStream) -> Unit): List<String> =
        ByteArrayOutputStream().also { write(it) }.toString(Charsets.UTF_8).trim().lines()

    @Test fun powerByLevelAveragesChargingOnlyAndIsSorted() = runTest {
        val id = session(0, 31 to 12.0, 30 to 10.0, 30 to 20.0, 30 to -5.0, 32 to null)
        session(600_000, 30 to 99.0)
        assertThat(history.powerByLevel(id)).containsExactly(LevelPower(30, 15.0), LevelPower(31, 12.0)).inOrder()
    }

    @Test fun deletingASessionTakesItsSamplesAndLeavesOthers() = runTest {
        val first = session(0, 30 to 10.0, 31 to 10.0)
        val second = session(600_000, 40 to 10.0)
        history.deleteSession(first)
        assertThat(history.sessions().first().map { it.id }).containsExactly(second)
        assertThat(history.samplesOnce(first)).isEmpty()
        assertThat(history.samplesOnce(second)).hasSize(1)
    }

    @Test fun onlyOldDischargeSamplesArePruned() = runTest {
        val now = System.currentTimeMillis()
        val old = now - 61 * 86_400_000L
        val id = session(old, 30 to 10.0)
        db.samples().insertAll(listOf(old, now).map { Fixtures.sample(it, 50, -1.0, source = PowerSource.NONE).toEntity(null) })
        history.pruneDischargeHistory()
        assertThat(db.samples().all().map { it.sessionId to it.timestamp }).containsExactly(id to old, null to now)
    }

    @Test fun blankNoteIsRemovedAndNamesAreTrimmed() = runTest {
        val id = session(0, 30 to 10.0)
        history.setNote(id, "desk")
        assertThat(history.session(id).first()!!.note).isEqualTo("desk")
        history.setNote(id, "  ")
        assertThat(history.session(id).first()!!.note).isNull()
        val charger = history.addCharger(" 65 W ")
        history.renameCharger(charger, " 67 W ")
        assertThat(history.chargers().first().single().name).isEqualTo("67 W")
    }

    @Test fun openSessionIsTheOngoingOne() = runTest {
        session(0, 30 to 10.0)
        assertThat(history.openSession().first()).isNull()
        val id = recorder.onPlugged(Fixtures.sample(600_000, 40), RecordingQuality.BASIC)
        assertThat(history.openSession().first()!!.id).isEqualTo(id)
    }

    @Test fun csvDoesNotDependOnTheLocaleAndQuotesNotes() = runTest {
        Locale.setDefault(Locale.forLanguageTag("ru"))
        val id = session(0, 30 to 10.5, 31 to 10.5)
        history.setNote(id, "wall, \"fast\"")
        val row = csv { export.writeSessionsCsv(it) }[1]
        assertThat(row).contains(",10.500,")
        assertThat(row).endsWith("\"wall, \"\"fast\"\"\"")
    }

    @Test fun samplesCsvCanBeLimitedToOneSession() = runTest {
        val id = session(0, 30 to 10.0, 31 to 10.0)
        session(600_000, 40 to 10.0)
        db.samples().insertAll(listOf(Fixtures.sample(900_000, 50, -1.0, source = PowerSource.NONE).toEntity(null)))
        val one = csv { export.writeSamplesCsv(it, id) }
        assertThat(one).hasSize(3)
        assertThat(one.drop(1).all { it.startsWith("$id,") }).isTrue()
        val all = csv { export.writeSamplesCsv(it) }
        assertThat(all).hasSize(5)
        assertThat(all.map { it.split(',').size }.toSet()).hasSize(1)
    }

    @Test fun failedRestoreKeepsTheHistory() = runTest {
        val id = session(0, 30 to 10.0)
        val good = ByteArrayOutputStream().also { export.writeBackup(it, "test") }.toString(Charsets.UTF_8)
        val broken = listOf(good.dropLast(good.length / 2), good.replace("\"version\": 1", "\"version\": 99"), good.replace(ExportService.FORMAT, "other"))
        for (file in broken) {
            assertThat(file).isNotEqualTo(good)
            assertThat(runCatching { export.restore(ByteArrayInputStream(file.toByteArray())) }.isFailure).isTrue()
            assertThat(history.allSessions().single().id).isEqualTo(id)
        }
    }

    @Test fun restoreKeepsDischargeHistoryWithoutASession() = runTest {
        db.samples().insertAll(listOf(Fixtures.sample(5_000, 50, -1.0, source = PowerSource.NONE).toEntity(null)))
        val out = ByteArrayOutputStream().also { export.writeBackup(it, "test") }
        history.deleteAll()
        assertThat(history.sampleCount()).isEqualTo(0)
        export.restore(ByteArrayInputStream(out.toByteArray()))
        assertThat(db.samples().all().single().sessionId).isNull()
    }
}
