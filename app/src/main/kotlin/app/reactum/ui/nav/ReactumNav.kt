package app.reactum.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.reactum.ui.library.LibraryScreen
import app.reactum.ui.onboarding.OnboardingScreen
import app.reactum.ui.settings.SettingsScreen
import app.reactum.ui.tags.TagManagerScreen

const val ROUTE_LIBRARY = "library"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TAGS = "tags"

@Composable
fun ReactumNav(
    onboardingDone: Boolean = true,
    onOnboardingFinished: () -> Unit = {},
) {
    val navController = rememberNavController()
    if (!onboardingDone) {
        OnboardingScreen(onFinished = onOnboardingFinished)
        return
    }
    NavHost(navController = navController, startDestination = ROUTE_LIBRARY) {
        composable(ROUTE_LIBRARY) {
            LibraryScreen(
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenTags = { navController.navigate(ROUTE_TAGS) },
            )
        }
        composable(ROUTE_TAGS) {
            TagManagerScreen(onBack = { navController.popBackStack() })
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
