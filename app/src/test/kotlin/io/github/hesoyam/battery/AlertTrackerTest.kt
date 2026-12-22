package io.github.hesoyam.battery

import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.notifications.AlertTracker
import io.github.hesoyam.battery.notifications.AlertTracker.Alert
import org.junit.Test

class AlertTrackerTest {
    private val all = AlertTracker.Config(l80 = true, l90 = true, l100 = true, overheat = true, overheatC = 42.0, complete = true)

    @Test fun eachLevelIsReportedOnce() {
        val t = AlertTracker(startLevel = 40, startTime = 1_000)
        assertThat(t.evaluate(79, 30.0, false, 2_000, all)).isEmpty()
        assertThat(t.evaluate(80, 30.0, false, 61_000, all)).containsExactly(Alert.Level(80, 40, 60_000))
        assertThat(t.evaluate(80, 30.0, false, 62_000, all)).isEmpty()
        assertThat(t.evaluate(100, 30.0, true, 90_000, all)).containsExactly(Alert.Level(90, 40, 89_000), Alert.Level(100, 40, 89_000), Alert.Complete).inOrder()
        assertThat(t.evaluate(100, 30.0, true, 95_000, all)).isEmpty()
    }

    @Test fun levelsPassedBeforePluggingInAreNotNews() {
        assertThat(AlertTracker(85, 0).evaluate(86, null, false, 1, all)).isEmpty()
    }

    @Test fun overheatRepeatsOnlyAfterCoolingDown() {
        val t = AlertTracker(20, 0)
        fun at(temp: Double) = t.evaluate(30, temp, false, 1, all)
        assertThat(at(42.0)).containsExactly(Alert.Overheat(42.0))
        assertThat(at(43.0)).isEmpty()
        assertThat(at(41.0)).isEmpty()
        assertThat(at(42.5)).isEmpty()
        assertThat(at(39.9)).isEmpty()
        assertThat(at(42.5)).containsExactly(Alert.Overheat(42.5))
    }

    @Test fun switchedOffAlertsAreSilent() {
        val off = AlertTracker.Config(false, false, false, false, 42.0, false)
        assertThat(AlertTracker(20, 0).evaluate(100, 50.0, true, 1, off)).isEmpty()
    }
}
