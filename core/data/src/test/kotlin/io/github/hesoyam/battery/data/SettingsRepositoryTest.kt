package io.github.hesoyam.battery.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.data.settings.SignOverride
import io.github.hesoyam.battery.data.settings.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {
    private val settings = SettingsRepository(ApplicationProvider.getApplicationContext<Context>())

    /** Every value differs from the default, so a field missing from the storage would be noticed. */
    private val changed = AppSettings(
        onboardingDone = true, detailedRecording = true, backgroundSnapshots = false, highResolutionRecording = true, liveNotification = false,
        alert80 = true, alert90 = true, alert100 = false, overheatAlert = false, overheatThresholdC = 45.5, chargeCompleteAlert = true, statsTempThresholdC = 38.0,
        theme = ThemeMode.LIGHT, keepScreenOnLive = true, designCapacityOverrideMah = 5_200, currentScale = 2.0, signOverride = SignOverride.INVERTED,
        useShizuku = true, wakeLockWhileCharging = true, recorderStartBlocked = true,
    )

    @Test fun everySettingIsStoredAndCanBeReset() = runTest {
        settings.update { changed }
        assertThat(settings.current()).isEqualTo(changed)
        settings.update { AppSettings() }
        assertThat(settings.current()).isEqualTo(AppSettings())
    }

    @Test fun updateSeesTheLatestValue() = runTest {
        settings.update { AppSettings() }
        settings.update { it.copy(alert80 = true) }
        settings.update { it.copy(designCapacityOverrideMah = 4_000) }
        assertThat(settings.current()).isEqualTo(AppSettings(alert80 = true, designCapacityOverrideMah = 4_000))
    }
}
