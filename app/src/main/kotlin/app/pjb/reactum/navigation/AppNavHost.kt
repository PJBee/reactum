package app.pjb.reactum.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pjb.reactum.Import
import app.pjb.reactum.Library
import app.pjb.reactum.Settings
import app.pjb.reactum.Tags
import app.pjb.reactum.ui.screens.ImageDetailScreen
import app.pjb.reactum.ui.screens.ImportScreen
import app.pjb.reactum.ui.screens.LibraryScreen
import app.pjb.reactum.ui.screens.SettingsScreen
import app.pjb.reactum.ui.screens.TagsScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    importUris: List<String>? = null,
) {
    val navController = rememberNavController()

    var startDestination by remember { mutableStateOf<Any>(Library) }

    androidx.compose.runtime.LaunchedEffect(importUris) {
        if (importUris != null && importUris.isNotEmpty()) {
            startDestination = "import"
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable<Library> {
            LibraryScreen(
                onNavigateToTags = { navController.navigate(Tags) },
                onNavigateToSettings = { navController.navigate(Settings()) },
                onNavigateToImport = { uris -> navController.navigate("import/${uris.joinToString("|")}") },
            )
        }

        composable<Tags> {
            TagsScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(
            route = "import/{uris}",
            arguments = listOf(
                navArgument("uris") {
                    type = NavType.StringArrayType
                    defaultValue = null
                    nullable = true
                }
            ),
        ) { backStackEntry ->
            val uris = backStackEntry.arguments?.getStringArray("uris")?.toList() ?: emptyList()
            ImportScreen(uris = uris, onNavigateBack = { navController.popBackStack() })
        }

        composable(
            route = "image_detail/{imageId}",
            arguments = listOf(
                navArgument("imageId") { type = NavType.LongType }
            ),
        ) { backStackEntry ->
            val imageId = backStackEntry.arguments?.getLong("imageId") ?: 0L
            ImageDetailScreen(imageId = imageId, onNavigateBack = { navController.popBackStack() })
        }

        composable<Settings>(
            deepLinks = listOf(
                androidx.navigation.navDeepLink {
                    uriPattern = "https://${Settings.DEEP_LINK_BASE_PATH}/"
                }
            ),
        ) {
            SettingsScreen(onNavigateBack = { navController.popBackStack() })
        }
    }
}
