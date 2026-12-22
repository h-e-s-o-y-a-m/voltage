package io.github.hesoyam.battery.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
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
import io.github.hesoyam.battery.designsystem.theme.Motion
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

private val tabRoutes = tabs.map { it.route }

@Composable
fun AppRoot(settings: AppSettings) {
    // Onboarding is not a destination: finishing it swaps the whole tree, so "back" never returns to it.
    Crossfade(settings.onboardingDone, Modifier.fillMaxSize().background(AppTheme.palette.background), Motion.enter(), label = "onboarding") { done ->
        if (done) MainNavigation() else OnboardingScreen()
    }
}

@Composable
private fun MainNavigation() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    var barHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    // The bar lies over the content instead of resizing it, so opening a detail screen does not re-lay
    // out the screen that is animating away.
    Box(Modifier.fillMaxSize()) {
        AppNavHost(nav, barHeight)
        AnimatedVisibility(
            visible = route == null || route in tabRoutes,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Motion.enter()) { it } + fadeIn(Motion.enter()),
            exit = slideOutVertically(Motion.exit()) { it } + fadeOut(Motion.exit()),
        ) {
            BottomBar(route, Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } }) { tab ->
                nav.navigate(tab) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
}

@Composable
private fun BottomBar(route: String?, modifier: Modifier, onSelect: (String) -> Unit) {
    val p = AppTheme.palette
    val haptics = LocalHapticFeedback.current
    NavigationBar(modifier, containerColor = p.background, tonalElevation = 0.dp) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = route == tab.route,
                onClick = {
                    if (route != tab.route) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(tab.route)
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = {
                    // Four tabs leave about 85 dp per name, so a long one shrinks instead of being cut.
                    Text(
                        stringResource(tab.label), maxLines = 1, softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize, stepSize = 0.25.sp),
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = p.accent, indicatorColor = p.surface3,
                    selectedTextColor = p.accent, unselectedIconColor = p.textTertiary, unselectedTextColor = p.textTertiary,
                ),
            )
        }
    }
}

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

private val Scope.betweenTabs get() = initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

/** Tabs are peers and fade through; going deeper slides forward and back along one axis. */
@Composable
private fun AppNavHost(nav: NavHostController, barHeight: Dp) {
    val back: () -> Unit = { nav.popBackStack() }
    val reduce = AppTheme.reduceMotion
    fun Scope.enter(sign: Int): EnterTransition = when {
        betweenTabs || reduce -> fadeIn(Motion.enter(Motion.MEDIUM, delayMs = 60))
        else -> fadeIn(Motion.enter()) + slideInHorizontally(Motion.enter(Motion.LONG)) { sign * it / 8 }
    }
    fun Scope.exit(sign: Int): ExitTransition = when {
        betweenTabs || reduce -> fadeOut(Motion.exit(90))
        else -> fadeOut(Motion.exit()) + slideOutHorizontally(Motion.enter(Motion.LONG)) { sign * it / 8 }
    }
    NavHost(
        navController = nav,
        startDestination = Routes.NOW,
        enterTransition = { enter(1) },
        exitTransition = { exit(-1) },
        popEnterTransition = { enter(-1) },
        popExitTransition = { exit(1) },
    ) {
        fun tab(route: String, content: @Composable () -> Unit) = composable(route) {
            CompositionLocalProvider(LocalBottomBarHeight provides barHeight) { content() }
        }
        tab(Routes.NOW) {
            NowScreen(
                onOpenLive = { nav.navigate(Routes.LIVE) },
                onOpenDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenSession = { nav.navigate(Routes.session(it)) },
                onOpenBackgroundHelp = { nav.navigate(Routes.BACKGROUND) },
            )
        }
        tab(Routes.HISTORY) {
            HistoryScreen(
                onOpenSession = { nav.navigate(Routes.session(it)) },
                onCompare = { a, b -> nav.navigate(Routes.compare(a, b)) },
                onOpenAnalyzer = { nav.navigate(Routes.ANALYZER) },
                onOpenChargers = { nav.navigate(Routes.CHARGERS) },
            )
        }
        tab(Routes.HEALTH) { HealthScreen(onOpenSettings = { nav.navigate(Routes.SETTINGS) }) }
        tab(Routes.LAB) {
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
