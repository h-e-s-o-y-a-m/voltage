package io.github.hesoyam.battery

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.data.settings.ThemeMode
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.ui.AppRoot
import io.github.hesoyam.battery.ui.Fmt
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        var ready = false
        installSplashScreen().setKeepOnScreenCondition { !ready }
        io.github.hesoyam.battery.ui.Fmt.init(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(initialValue = null as AppSettings?)
            val current = s ?: return@setContent
            SideEffect { ready = true }
            val dark = when (current.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            // The theme can be fixed in Settings, so bar icons follow the app rather than the system.
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            }
            AppTheme(dark = dark) { AppRoot(current) }
        }
    }
}
