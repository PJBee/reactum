package app.reactum.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.reactum.ui.library.LibraryScreen
import app.reactum.ui.settings.SettingsScreen

const val ROUTE_LIBRARY = "library"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TAGS = "tags"

@Composable
fun ReactumNav() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = ROUTE_LIBRARY) {
        composable(ROUTE_LIBRARY) {
            LibraryScreen(onOpenSettings = { navController.navigate(ROUTE_SETTINGS) })
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}