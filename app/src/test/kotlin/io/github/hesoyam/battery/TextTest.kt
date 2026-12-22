package io.github.hesoyam.battery

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.designsystem.chart.RidgePoint
import io.github.hesoyam.battery.domain.analytics.PowerCurveAnalyzer.Bin
import io.github.hesoyam.battery.model.LevelPower
import io.github.hesoyam.battery.ui.Fmt
import io.github.hesoyam.battery.ui.duration
import io.github.hesoyam.battery.ui.midSentence
import io.github.hesoyam.battery.ui.ridge
import io.github.hesoyam.battery.ui.ridgeDescription
import io.github.hesoyam.battery.ui.ridgeTop
import io.github.hesoyam.battery.ui.usualRidge
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/** Numbers and descriptions as they are shown. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TextTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val locale = Locale.getDefault()

    @Before fun english() = Locale.setDefault(Locale.US)

    @After fun restore() = Locale.setDefault(locale)

    @Test fun smallPowerHasTwoDecimalsAndLargeOne() {
        assertThat(Fmt.watts(4.256)).isEqualTo("4.26")
        assertThat(Fmt.watts(42.56)).isEqualTo("42.6")
        assertThat(Fmt.watts(-1.5)).isEqualTo("\u22121.50")
    }

    @Test fun zeroHasNoSign() {
        assertThat(Fmt.d(-0.04, 1)).isEqualTo("0.0")
        assertThat(Fmt.signed(0.04, 1)).isEqualTo("0.0")
        assertThat(Fmt.signed(-0.04, 1)).isEqualTo("0.0")
        assertThat(Fmt.signed(0.0, 0)).isEqualTo("0")
    }

    @Test fun changesCarryTheirSign() {
        assertThat(Fmt.signed(0.05, 1)).isEqualTo("+0.1")
        assertThat(Fmt.signed(12.0, 0)).isEqualTo("+12")
        assertThat(Fmt.signed(-12.0, 0)).isEqualTo("\u221212")
    }

    @Test fun numbersFollowTheLocale() {
        assertThat(Fmt.ma(-1234)).isEqualTo("\u22121,234")
        Locale.setDefault(Locale.forLanguageTag("ru"))
        assertThat(Fmt.temp(30.5)).isEqualTo("30,5")
        assertThat(Fmt.volts(4_123)).isEqualTo("4,12")
    }

    @Test fun ticksHaveOnlyTheDecimalsTheyNeed() {
        assertThat(listOf(5.0, 2.5, 0.25, 0.1 + 0.2).map(Fmt::tick)).containsExactly("5", "2.5", "0.25", "0.3").inOrder()
    }

    @Test fun durations() {
        assertThat(listOf(-5L, 0, 59_999, 60_000, 3_599_999, 3_600_000, 90 * 60_000).map(context::duration))
            .containsExactly("0 min", "0 min", "< 1 min", "1 min", "59 min", "1 h 0 min", "1 h 30 min").inOrder()
    }

    @Test fun abbreviationsKeepTheirCapitalsInsideASentence() {
        assertThat("Wall charger".midSentence()).isEqualTo("wall charger")
        assertThat("USB port".midSentence()).isEqualTo("USB port")
        assertThat("".midSentence()).isEmpty()
    }

    @Test fun ridgesLeaveOutTheHoldAtFull() {
        assertThat(listOf(LevelPower(20, 10.0), LevelPower(100, 0.4)).ridge()).containsExactly(RidgePoint(0.2f, 10.0))
        assertThat(listOf(Bin(20.0, 25.0, 9.0, 12.0, 30), Bin(100.0, 105.0, 0.4, 0.5, 30)).usualRidge()).containsExactly(RidgePoint(0.225f, 9.0))
    }

    @Test fun trickleDoesNotFillTheScene() {
        assertThat(ridgeTop(listOf(RidgePoint(0.1f, 2.0)))).isEqualTo(10.0)
        assertThat(ridgeTop(emptyList(), listOf(RidgePoint(0.1f, 42.0), RidgePoint(0.2f, 30.0)))).isEqualTo(42.0)
    }

    @Test fun ridgeIsDescribedByTenthsOfTheCharge() {
        val texts = mutableMapOf<String, String>()
        compose.setContent {
            texts["empty"] = ridgeDescription("Power", emptyList())
            texts["tens"] = ridgeDescription("Power", (0..9).map { RidgePoint(it * 10 / 100f, it.toDouble()) })
            texts["full"] = ridgeDescription("Power", listOf(RidgePoint(0.95f, 4.0), RidgePoint(1f, 2.0)))
        }
        compose.waitForIdle()
        assertThat(texts["empty"]).isEqualTo("Power")
        (0..9).forEach { assertThat(texts["tens"]).contains("${it * 10}–${it * 10 + 10}%: $it W") }
        assertThat(texts["full"]).isEqualTo("Power. 90–100%: 3 W")
    }
}
