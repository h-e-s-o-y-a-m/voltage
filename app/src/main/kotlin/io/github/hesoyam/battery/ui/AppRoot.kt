package io.github.hesoyam.battery.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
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
    const val HOME = "home"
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

@Composable
fun AppRoot(settings: AppSettings) {
    // Onboarding is not a destination: finishing it swaps the whole tree, so "back" never returns to it.
    Crossfade(settings.onboardingDone, Modifier.fillMaxSize().background(AppTheme.palette.background), Motion.enter(), label = "onboarding") { done ->
        if (done) MainNavigation() else OnboardingScreen()
    }
}

@Composable
private fun MainNavigation() = PageHost(tabs = { open -> Tabs(open) }) {
    page(Routes.SETTINGS) { SettingsScreen(onBack = back, onOpenBackgroundHelp = { open(Routes.BACKGROUND) }) }
    page(Routes.BACKGROUND) { BackgroundHelpScreen(onBack = back) }
    page(Routes.LIVE) { LiveMonitorScreen(onBack = back) }
    page(Routes.DIAGNOSTICS) { DiagnosticsScreen(onBack = back) }
    page(Routes.DEVICE) { DeviceInfoScreen(onBack = back) }
    page(Routes.ANALYZER) { AnalyzerScreen(onBack = back) }
    page(Routes.CHARGERS) { ChargersScreen(onBack = back) }
    page(Routes.SESSION, listOf(navArgument("id") { type = NavType.LongType })) { entry ->
        SessionDetailScreen(id = entry.arguments?.getLong("id") ?: 0, onBack = back)
    }
    page(Routes.COMPARE, listOf(navArgument("a") { type = NavType.LongType }, navArgument("b") { type = NavType.LongType })) { entry ->
        CompareScreen(a = entry.arguments?.getLong("a") ?: 0, b = entry.arguments?.getLong("b") ?: 0, onBack = back)
    }
}

/**
 * Ways out of one page. They work only while the page is the current one: it still receives touches
 * while it slides away, and a second tap would close or open something else.
 */
internal class PageNav(private val nav: NavHostController, private val entry: NavBackStackEntry) {
    private val current get() = nav.currentBackStackEntry?.id == entry.id
    val back: () -> Unit = { if (current) nav.popBackStack() }
    val open: (String) -> Unit = { if (current) nav.navigate(it) }
}

internal class PageScope(private val graph: NavGraphBuilder, private val nav: NavHostController) {
    fun page(route: String, arguments: List<NamedNavArgument> = emptyList(), content: @Composable PageNav.(NavBackStackEntry) -> Unit) = graph.composable(route, arguments) { entry ->
        val here = remember(entry) { PageNav(nav, entry) }
        // Takes the touches that miss its controls, otherwise they would reach the tabs below.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {}) { here.content(entry) }
    }
}

/**
 * The four tabs with their bar stay composed all the time, and everything else opens as a page over
 * them. Rebuilding a tab takes several frames, which made every return start with a hitch.
 */
@Composable
internal fun PageHost(tabs: @Composable (open: (String) -> Unit) -> Unit, pages: PageScope.() -> Unit) {
    val nav = rememberNavController()
    val reduce = AppTheme.reduceMotion
    val ground = AppTheme.palette.background
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val covered = route != null && route != Routes.HOME
    var visible by rememberSaveable { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        // Under a page the tabs are stopped: no polling, no back handling, nothing for a screen reader.
        val owner = rememberLifecycleOwner(maxLifecycle = if (covered) Lifecycle.State.CREATED else Lifecycle.State.RESUMED)
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (visible) 1f else 0f }.then(if (covered) Modifier.clearAndSetSemantics {} else Modifier)) {
                // The tabs can still be touched beside a page that is sliding in: the first tap wins.
                tabs { if (nav.currentDestination?.route == Routes.HOME) nav.navigate(it) }
            }
        }
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            enterTransition = { if (reduce) fadeIn(Motion.enter()) else slideInHorizontally(Motion.page()) { it } },
            exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { if (reduce) fadeOut(Motion.enter()) else slideOutHorizontally(Motion.page()) { it } },
            // The back gesture has its own pair. The library default shrinks the page and drops it in one frame.
            predictivePopEnterTransition = { EnterTransition.None },
            predictivePopExitTransition = { if (reduce) fadeOut(Motion.enter()) else slideOutHorizontally(Motion.drag()) { it } },
        ) {
            // Home itself is only the shade between the tabs and a page. It exists while the tabs can be seen.
            composable(Routes.HOME) {
                val shade by transition.animateFloat({ Motion.page() }, label = "shade") { if (it == EnterExitState.Visible) 0f else SHADE }
                Spacer(Modifier.fillMaxSize().drawBehind { drawRect(ground, alpha = shade) })
                DisposableEffect(Unit) {
                    visible = true
                    onDispose { visible = false }
                }
            }
            PageScope(this, nav).pages()
        }
    }
}

/** How much of a tab the background hides while a page lies over it. */
private const val SHADE = 0.55f

@Composable
private fun Tabs(open: (String) -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    var barHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().background(AppTheme.palette.background)) {
        TabHost(nav, barHeight, open)
        BottomBar(backStack?.destination?.route, Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = with(density) { it.height.toDp() } }) { tab ->
            nav.navigate(tab) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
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
                        stringResource(tab.label), Modifier.padding(horizontal = 4.dp), maxLines = 1, softWrap = false,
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

/** Tabs are peers and fade through each other. */
@Composable
private fun TabHost(nav: NavHostController, barHeight: Dp, open: (String) -> Unit) {
    NavHost(
        navController = nav,
        startDestination = Routes.NOW,
        enterTransition = { fadeIn(Motion.enter(Motion.MEDIUM, delayMs = 60)) },
        exitTransition = { fadeOut(Motion.exit(90)) },
        predictivePopEnterTransition = { fadeIn(Motion.enter()) },
        predictivePopExitTransition = { fadeOut(Motion.enter()) },
    ) {
        fun tab(route: String, content: @Composable () -> Unit) = composable(route) {
            CompositionLocalProvider(LocalBottomBarHeight provides barHeight) { content() }
        }
        tab(Routes.NOW) {
            NowScreen(
                onOpenLive = { open(Routes.LIVE) },
                onOpenDiagnostics = { open(Routes.DIAGNOSTICS) },
                onOpenSettings = { open(Routes.SETTINGS) },
                onOpenSession = { open(Routes.session(it)) },
                onOpenBackgroundHelp = { open(Routes.BACKGROUND) },
            )
        }
        tab(Routes.HISTORY) {
            HistoryScreen(
                onOpenSession = { open(Routes.session(it)) },
                onCompare = { a, b -> open(Routes.compare(a, b)) },
                onOpenAnalyzer = { open(Routes.ANALYZER) },
                onOpenChargers = { open(Routes.CHARGERS) },
            )
        }
        tab(Routes.HEALTH) { HealthScreen(onOpenSettings = { open(Routes.SETTINGS) }) }
        tab(Routes.LAB) {
            LabScreen(
                onOpenDevice = { open(Routes.DEVICE) },
                onOpenAnalyzer = { open(Routes.ANALYZER) },
                onOpenChargers = { open(Routes.CHARGERS) },
                onOpenDiagnostics = { open(Routes.DIAGNOSTICS) },
                onOpenLive = { open(Routes.LIVE) },
                onOpenSettings = { open(Routes.SETTINGS) },
            )
        }
    }
}
