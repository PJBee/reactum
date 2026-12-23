package app.pjb.reactum.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.pjb.reactum.ui.library.LibraryScreen
import app.pjb.reactum.ui.settings.SettingsScreen
import app.pjb.reactum.ui.tags.TagManagerScreen

const val ROUTE_LIBRARY = "library"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TAGS = "tags"

@Composable
fun ReactumNav() {
    val navController = rememberNavController()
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
