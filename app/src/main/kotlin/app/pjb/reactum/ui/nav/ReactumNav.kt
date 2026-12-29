package app.pjb.reactum.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.NavigationEvent
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.ui.debug.KeyboardTestScreen
import app.pjb.reactum.ui.library.LibraryScreen
import app.pjb.reactum.ui.settings.SettingsScreen
import app.pjb.reactum.ui.tags.TagManagerScreen

const val ROUTE_LIBRARY = "library"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TAGS = "tags"
const val ROUTE_KEYBOARD_TEST = "keyboard-test"

/** Partial-exit travel: the outgoing (forward push) or returning (pop enter) screen
 *  slides only one third of its width, so the previous screen stays partially visible
 *  behind the incoming one instead of vanishing off-screen (Android platform
 *  convention). Full-width travel is reserved for the screen leaving the stack. */
private const val PARTIAL_EXIT_FRACTION = 3f

@Composable
fun ReactumNav() {
    val navController = rememberNavController()
    // Motion specs captured here (transition lambdas have no composition context, so
    // MaterialTheme.motionScheme cannot be read inside them): expressive spatial springs
    // for translation, effects specs for fades (docs/ui-design.md §3 — never hand-rolled
    // tweens). Replaces Navigation Compose's defaults (verified against the shipped
    // 2.10.2 artifact): a 700ms fade both ways, and — on predictive back — the exiting
    // screen shrinking to 70% scale while the pop then only fades, so the gesture's
    // shrink snapped into a crossfade on completion.
    val transitions = navTransitions(MaterialTheme.motionScheme)
    NavHost(
        navController = navController,
        startDestination = ROUTE_LIBRARY,
        enterTransition = transitions.enter,
        exitTransition = transitions.exit,
        popEnterTransition = transitions.popEnter,
        popExitTransition = transitions.popExit,
        predictivePopEnterTransition = transitions.predictivePopEnter,
        predictivePopExitTransition = transitions.predictivePopExit,
    ) {
        composable(ROUTE_LIBRARY) {
            LibraryScreen(
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenTags = { navController.navigate(ROUTE_TAGS) },
                // Entries are BuildConfig-gated, so this never fires in release; the guard
                // keeps the unregistered route unreachable there even if a caller slips in.
                onOpenKeyboardTest = {
                    if (BuildConfig.DEBUG) navController.navigate(ROUTE_KEYBOARD_TEST)
                },
            )
        }
        composable(ROUTE_TAGS) {
            TagManagerScreen(onBack = { navController.popBackStack() })
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenKeyboardTest = {
                    if (BuildConfig.DEBUG) navController.navigate(ROUTE_KEYBOARD_TEST)
                },
            )
        }
        if (BuildConfig.DEBUG) {
            composable(ROUTE_KEYBOARD_TEST) {
                KeyboardTestScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun navTransitions(motionScheme: MotionScheme): NavTransitions {
    val spatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    // Forward: entering screen slides in from the start edge; exiting screen retreats
    // one third toward the end edge. Pop mirrors it: returning screen slides in from
    // one third toward the start, exiting screen slides out the full width toward the
    // start edge — the same offsets the predictive pair uses, so a predictive gesture
    // settles into the pop animation instead of snapping into a different one.
    val fullWidth: (Int) -> Int = { if (isLtr) it else -it }
    val partial: (Int) -> Int = {
        if (isLtr) {
            -(it / PARTIAL_EXIT_FRACTION).toInt()
        } else {
            it / PARTIAL_EXIT_FRACTION.toInt()
        }
    }
    return NavTransitions(
        enter = {
            slideInHorizontally(initialOffsetX = fullWidth, animationSpec = spatialSpec) +
                fadeIn(animationSpec = effectsSpec)
        },
        exit = {
            slideOutHorizontally(targetOffsetX = partial, animationSpec = spatialSpec) +
                fadeOut(animationSpec = effectsSpec)
        },
        popEnter = {
            slideInHorizontally(initialOffsetX = partial, animationSpec = spatialSpec) +
                fadeIn(animationSpec = effectsSpec)
        },
        popExit = {
            slideOutHorizontally(targetOffsetX = fullWidth, animationSpec = spatialSpec) +
                fadeOut(animationSpec = effectsSpec)
        },
        predictivePopEnter = { swipeEdge ->
            // Physical edge, not logical direction: a left-edge swipe is the LTR back
            // gesture, a right-edge swipe the RTL one (NavigationEvent.EDGE_LEFT=0,
            // EDGE_RIGHT=1; EDGE_NONE falls back to the logical start edge).
            val fromStart = swipeEdge != NavigationEvent.EDGE_RIGHT
            slideInHorizontally(
                initialOffsetX = {
                    if (fromStart) {
                        -(it / PARTIAL_EXIT_FRACTION).toInt()
                    } else {
                        it / PARTIAL_EXIT_FRACTION.toInt()
                    }
                },
                animationSpec = spatialSpec,
            ) + fadeIn(animationSpec = effectsSpec)
        },
        predictivePopExit = { swipeEdge ->
            val fromStart = swipeEdge != NavigationEvent.EDGE_RIGHT
            slideOutHorizontally(
                targetOffsetX = { if (fromStart) it else -it },
                animationSpec = spatialSpec,
            ) + fadeOut(animationSpec = effectsSpec)
        },
    )
}

private data class NavTransitions(
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition,
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition,
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition,
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition,
    val predictivePopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition,
    val predictivePopExit: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition,
)
