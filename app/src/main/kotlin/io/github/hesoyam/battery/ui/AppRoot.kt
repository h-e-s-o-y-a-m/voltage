package io.github.hesoyam.battery.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.designsystem.theme.AppTheme
import io.github.hesoyam.battery.feature.diagnostics.DiagnosticsScreen
import io.github.hesoyam.battery.feature.health.HealthScreen
import io.github.hesoyam.battery.feature.lab.AnalyzerScreen
import io.github.hesoyam.battery.feature.lab.ChargersScreen
import io.github.hesoyam.battery.feature.lab.DeviceInfoScreen
import io.github.hesoyam.battery.feature.lab.LabScreen
import io.github.hesoyam.battery.feature.live.LiveMonitorScreen
import io.github.hesoyam.battery.feature.now.NowScreen
import io.github.hesoyam.battery.feature.onboarding.OnboardingScreen
import io.github.hesoyam.battery.feature.sessions.CompareScreen
import io.github.hesoyam.battery.feature.sessions.HistoryScreen
import io.github.hesoyam.battery.feature.sessions.SessionDetailScreen
import io.github.hesoyam.battery.feature.settings.BackgroundHelpScreen
import io.github.hesoyam.battery.feature.settings.SettingsScreen

object Routes {
    const val NOW = "now"
    const val HISTORY = "history"
    const val HEALTH = "health"
    const val LAB = "lab"
    const val SETTINGS = "settings"
    const val LIVE = "live"
    const val SESSION = "session/{id}"
    const val COMPARE = "compare/{a}/{b}"
    const val DIAGNOSTICS = "diagnostics"
    const val DEVICE = "device"
    const val ANALYZER = "analyzer"
    const val CHARGERS = "chargers"
    const val BACKGROUND = "background"
    const val ONBOARDING = "onboarding"
    fun session(id: Long) = "session/$id"
    fun compare(a: Long, b: Long) = "compare/$a/$b"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.NOW, R.string.nav_now, Icons.Rounded.Bolt),
    Tab(Routes.HISTORY, R.string.nav_history, Icons.Rounded.History),
    Tab(Routes.HEALTH, R.string.nav_health, Icons.Rounded.FavoriteBorder),
    Tab(Routes.LAB, R.string.nav_lab, Icons.Rounded.Science),
)

@Composable
fun AppRoot(settings: AppSettings) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val haptics = LocalHapticFeedback.current
    val p = AppTheme.palette
    Scaffold(
        containerColor = p.background,
        bottomBar = {
            if (route in tabs.map { it.route }) {
                NavigationBar(containerColor = p.surface1, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                if (route != tab.route) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = p.background, indicatorColor = p.textPrimary,
                                selectedTextColor = p.textPrimary, unselectedIconColor = p.textTertiary, unselectedTextColor = p.textTertiary,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().background(p.background).padding(bottom = padding.calculateBottomPadding())) {
            AppNavHost(nav, if (settings.onboardingDone) Routes.NOW else Routes.ONBOARDING, AppTheme.reduceMotion)
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, start: String, reduceMotion: Boolean) {
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(
        navController = nav,
        startDestination = start,
        enterTransition = { if (reduceMotion) fadeIn() else fadeIn() + slideInHorizontally { it / 12 } },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { if (reduceMotion) fadeOut() else fadeOut() + slideOutHorizontally { it / 12 } },
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onDone = { nav.navigate(Routes.NOW) { popUpTo(Routes.ONBOARDING) { inclusive = true } } })
        }
        composable(Routes.NOW) {
            NowScreen(
                onOpenLive = { nav.navigate(Routes.LIVE) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenSession = { nav.navigate(Routes.session(it)) },
                onOpenBackgroundHelp = { nav.navigate(Routes.BACKGROUND) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onOpenSession = { nav.navigate(Routes.session(it)) },
                onCompare = { a, b -> nav.navigate(Routes.compare(a, b)) },
                onOpenAnalyzer = { nav.navigate(Routes.ANALYZER) },
                onOpenChargers = { nav.navigate(Routes.CHARGERS) },
            )
        }
        composable(Routes.HEALTH) { HealthScreen(onOpenSettings = { nav.navigate(Routes.SETTINGS) }) }
        composable(Routes.LAB) {
            LabScreen(
                onOpenDevice = { nav.navigate(Routes.DEVICE) },
                onOpenAnalyzer = { nav.navigate(Routes.ANALYZER) },
                onOpenChargers = { nav.navigate(Routes.CHARGERS) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
                onOpenLive = { nav.navigate(Routes.LIVE) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = back, onOpenBackgroundHelp = { nav.navigate(Routes.BACKGROUND) }) }
        composable(Routes.BACKGROUND) { BackgroundHelpScreen(onBack = back) }
        composable(Routes.LIVE) { LiveMonitorScreen(onBack = back) }
        composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(onBack = back) }
        composable(Routes.DEVICE) { DeviceInfoScreen(onBack = back) }
        composable(Routes.ANALYZER) { AnalyzerScreen(onBack = back) }
        composable(Routes.CHARGERS) { ChargersScreen(onBack = back) }
        composable(Routes.SESSION, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            SessionDetailScreen(id = entry.arguments?.getLong("id") ?: 0, onBack = back)
        }
        composable(Routes.COMPARE, arguments = listOf(navArgument("a") { type = NavType.LongType }, navArgument("b") { type = NavType.LongType })) { entry ->
            CompareScreen(a = entry.arguments?.getLong("a") ?: 0, b = entry.arguments?.getLong("b") ?: 0, onBack = back)
        }
    }
}
