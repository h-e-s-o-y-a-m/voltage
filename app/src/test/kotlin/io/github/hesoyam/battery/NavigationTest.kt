package io.github.hesoyam.battery

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.PageHost
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pages over the tabs, with stand-ins for the screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var tabStarted = 0

    @androidx.compose.runtime.Composable
    private fun Content() = AppTheme(dark = true, reduceMotionOverride = false) {
        PageHost(
            tabs = { open ->
                var count by remember { mutableIntStateOf(0) }
                LifecycleStartEffect(Unit) {
                    tabStarted++
                    onStopOrDispose { tabStarted-- }
                }
                Column(Modifier.fillMaxSize().background(Color.Green)) {
                    Text("tab $count", Modifier.clickable { count++ })
                    Text("open one", Modifier.clickable { open("one") })
                    Text("open two", Modifier.clickable { open("two") })
                }
            },
        ) {
            page("one") {
                Column(Modifier.fillMaxSize().background(Color.Red)) {
                    Text("page one")
                    Text("close one", Modifier.clickable { back() })
                    Text("deeper", Modifier.clickable { open("two") })
                }
            }
            page("two") {
                Column(Modifier.fillMaxSize().background(Color.Blue)) {
                    Text("page two")
                    Box(Modifier.size(80.dp))
                    Text("close two", Modifier.clickable { back() })
                }
            }
        }
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    /** Two touches of one place, the second while the page is already moving. */
    private fun doubleTap(text: String) {
        val place = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { click(place) }
        compose.mainClock.advanceTimeBy(48)
        compose.onRoot().performTouchInput { click(place) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    /** What is really visible: a transparent tab still has its nodes. */
    private fun colour(): Int = compose.onRoot().captureToImage().asAndroidBitmap().run { getPixel(width / 2, height * 3 / 4) }

    private fun assertTabs() {
        compose.onNodeWithText("open one").assertIsDisplayed()
        assertThat(colour()).isEqualTo(AndroidColor.GREEN)
        assertThat(tabStarted).isEqualTo(1)
    }

    @Test fun pageCoversTheTabsAndBackReturnsThemAsTheyWere() {
        compose.setContent { Content() }
        assertTabs()
        tap("tab 0")
        tap("open one")
        assertThat(colour()).isEqualTo(AndroidColor.RED)
        compose.onNodeWithText("page one").assertIsDisplayed()
        // Stopped and silent for a screen reader, though still composed.
        assertThat(tabStarted).isEqualTo(0)
        compose.onNodeWithText("tab 1").assertDoesNotExist()
        tap("close one")
        assertTabs()
        compose.onNodeWithText("tab 1").assertIsDisplayed()
    }

    @Test fun doubleTapOnBackDoesNotLeaveAnEmptyScreen() {
        compose.setContent { Content() }
        tap("open one")
        doubleTap("close one")
        assertTabs()
        tap("open two")
        compose.onNodeWithText("page two").assertIsDisplayed()
    }

    @Test fun doubleTapOnBackClosesOnePageOnly() {
        compose.setContent { Content() }
        tap("open one")
        tap("deeper")
        doubleTap("close two")
        compose.onNodeWithText("page one").assertIsDisplayed()
        assertThat(colour()).isEqualTo(AndroidColor.RED)
    }

    @Test fun doubleTapOnALinkOpensOnePage() {
        compose.setContent { Content() }
        doubleTap("open one")
        compose.onNodeWithText("page one").assertIsDisplayed()
        doubleTap("deeper")
        compose.onNodeWithText("page two").assertIsDisplayed()
        tap("close two")
        tap("close one")
        assertTabs()
    }

    @Test fun systemBackClosesThePage() {
        compose.setContent { Content() }
        tap("open one")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertTabs()
        assertThat(compose.activity.isFinishing).isFalse()
    }

    @Test fun openPageSurvivesRecreation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Content() }
        tap("open one")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("page one").assertIsDisplayed()
        assertThat(colour()).isEqualTo(AndroidColor.RED)
        tap("close one")
        assertTabs()
    }
}
