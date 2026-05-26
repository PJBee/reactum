package app.pjb.reactum.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pjb.reactum.Import
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.ui.screens.ImageDetailScreen
import app.pjb.reactum.ui.screens.ImportScreen
import app.pjb.reactum.ui.screens.MainScreen
import kotlinx.coroutines.flow.MutableSharedFlow

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    importUris: List<String>? = null,
    themeTransitionFlow: MutableSharedFlow<ThemeTransitionRequest> = MutableSharedFlow(0, extraBufferCapacity = 0),
) {
    val navController = rememberNavController()

    var startDestination by remember { mutableStateOf<String>("main") }

    androidx.compose.runtime.LaunchedEffect(importUris) {
        if (importUris != null && importUris.isNotEmpty()) {
            startDestination = "import"
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier.background(MaterialTheme.colorScheme.surface),
        popEnterTransition = { EnterTransition.None },
    ) {
        composable("main") {
            MainScreen(
                onNavigateToImport = { uris -> navController.navigate("import/${uris.joinToString("|")}") },
                onNavigateToImageDetail = { imageId -> navController.navigate("image_detail/$imageId") { launchSingleTop = true } },
                themeTransitionFlow = themeTransitionFlow,
            )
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
            enterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300))
            },
            exitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300))
            },
            popEnterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300))
            },
            popExitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300))
            },
            content = {
                val uris = it.arguments?.getStringArray("uris")?.toList() ?: emptyList()
                ImportScreen(uris = uris, onNavigateBack = { navController.popBackStack() })
            },
        )

        composable(
            route = "image_detail/{imageId}",
            arguments = listOf(
                navArgument("imageId") { type = NavType.LongType }
            ),
            enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
            exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
            popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) },
            popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) },
        ) { backStackEntry ->
            val imageId = backStackEntry.arguments?.getLong("imageId") ?: 0L
            ImageDetailScreen(imageId = imageId, onNavigateBack = { navController.popBackStack() })
        }
    }
}
