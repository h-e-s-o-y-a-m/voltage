package io.github.hesoyam.battery

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.designsystem.chart.ChartPoint
import io.github.hesoyam.battery.designsystem.chart.ChartSeries
import io.github.hesoyam.battery.designsystem.chart.LineChart
import io.github.hesoyam.battery.designsystem.component.MetricCell
import io.github.hesoyam.battery.designsystem.component.Panel
import io.github.hesoyam.battery.designsystem.component.PowerGauge
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.feature.sessions.SessionRow
import io.github.hesoyam.battery.model.ChargingSession
import io.github.hesoyam.battery.model.PowerSource
import io.github.hesoyam.battery.model.RecordingQuality
import io.github.hesoyam.battery.model.SessionStats
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** UI tests with test-only fixture data; production screens read real telemetry only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class ComponentsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun session(ongoing: Boolean = false) = ChargingSession(
        id = 1, startTime = 1_700_000_000_000, endTime = if (ongoing) null else 1_700_003_600_000,
        powerSource = PowerSource.AC, quality = RecordingQuality.DETAILED, chargerProfileId = null,
        stats = SessionStats(
            durationMs = 3_600_000, startLevel = 18, endLevel = 92, avgPowerW = 21.4, maxPowerW = 38.9, minPowerW = 4.2,
            avgTempC = 33.0, maxTempC = 38.5, energyWh = 18.2, chargeMah = 3_700.0, avgRatePercentPerHour = 74.0,
            timeAboveTempThresholdMs = 0, timeAtFullMs = 0, sampleCount = 720, longestGapMs = 5_000,
        ),
    )

    @Test fun missingMetricShowsNotAvailableInsteadOfZero() {
        compose.setContent {
            AppTheme(dark = true, reduceMotionOverride = true) {
                MetricCell(label = "Current", value = null, unit = "mA", missingText = "Not available")
            }
        }
        compose.onNodeWithText("Not available").assertIsDisplayed()
        assertThat(runCatching { compose.onNodeWithText("0").assertExists() }.isFailure).isTrue()
    }

    @Test fun sessionRowShowsLevelsAndPowerAndIsClickable() {
        var clicked = false
        compose.setContent {
            AppTheme(dark = true, reduceMotionOverride = true) {
                SessionRow(session(), selecting = false, selected = false, onClick = { clicked = true })
            }
        }
        compose.onNodeWithText("18", substring = true).assertIsDisplayed()
        compose.onNodeWithText("92", substring = true).performClick()
        assertThat(clicked).isTrue()
    }

    @Test fun designSystemSnapshotDark() = snapshot(dark = true, name = "designsystem_dark")

    @Test fun designSystemSnapshotLight() = snapshot(dark = false, name = "designsystem_light")

    private fun snapshot(dark: Boolean, name: String) {
        compose.setContent {
            AppTheme(dark = dark, reduceMotionOverride = true) {
                val p = AppTheme.palette
                Column(Modifier.background(p.background).padding(16.dp)) {
                    Panel(Modifier.fillMaxWidth()) {
                        PowerGauge(fraction = 0.62f, levelFraction = 0.48f, color = p.charge, active = true, modifier = Modifier.size(220.dp)) {
                            Text("24.8 W", style = AppTheme.numbers.large, color = p.textPrimary)
                        }
                    }
                    Panel(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        MetricCell(label = "Voltage", value = "4.21", unit = "V", missingText = "Not available", footnote = "Confirmed · BatteryManager")
                        MetricCell(label = "Input power", value = null, unit = "W", missingText = "Requires USB-C meter")
                    }
                    Panel(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        val pts = (0 until 60).map { ChartPoint(it * 60_000L, 30.0 - it * 0.3 + (it % 5)) }
                        LineChart(series = listOf(ChartSeries(pts, p.charge)), description = "Power")
                    }
                    SessionRow(session(), selecting = false, selected = false, onClick = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
