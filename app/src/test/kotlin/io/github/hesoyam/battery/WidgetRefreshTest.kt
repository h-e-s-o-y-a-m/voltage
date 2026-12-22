package io.github.hesoyam.battery

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.widget.fresh
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetRefreshTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun aRunningWidgetReadsAgainOnEveryUpdate() {
        val turns = MutableStateFlow(7)
        var reads = 0
        var shown = ""
        compose.setContent { shown = fresh("first", 7, turns) { "read ${++reads}" } }
        compose.waitForIdle()
        assertThat(shown).isEqualTo("first")
        assertThat(reads).isEqualTo(0)
        turns.value++
        compose.waitUntil { shown == "read 1" }
        turns.value++
        compose.waitUntil { shown == "read 2" }
    }

    @Test fun anUpdateBeforeTheFirstFrameIsNotLost() {
        var shown = ""
        compose.setContent { shown = fresh("first", 7, MutableStateFlow(8)) { "second" } }
        compose.waitUntil { shown == "second" }
    }
}
