// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.pjb.reactum.ImageDetail
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.ui.screens.ImageDetailScreen
import app.pjb.reactum.ui.screens.MainScreen
import kotlinx.coroutines.flow.MutableSharedFlow

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    importUris: List<String>? = null,
    themeTransitionFlow: MutableSharedFlow<ThemeTransitionRequest> = MutableSharedFlow(0, extraBufferCapacity = 0),
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "main",
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        composable("main") {
            MainScreen(
                onNavigateToImageDetail = { imageId -> navController.navigate(ImageDetail(imageId)) { launchSingleTop = true } },
                initialImportUris = importUris,
                themeTransitionFlow = themeTransitionFlow,
            )
        }

        composable<ImageDetail>(
            enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
            exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
            popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) },
            popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) },
        ) { backStackEntry ->
            val imageId = backStackEntry.toRoute<ImageDetail>().imageId
            ImageDetailScreen(imageId = imageId, onNavigateBack = { navController.popBackStack() })
        }
    }
}
