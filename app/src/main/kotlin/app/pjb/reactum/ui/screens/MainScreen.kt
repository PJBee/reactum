package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Label
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun MainScreen(
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, "Library") },
                    label = { Text("Library") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Label, "Tag Manager") },
                    label = { Text("Tag Manager") },
                )
            }
        },
    ) { paddingValues ->
        when (selectedTab) {
            0 -> LibraryScreen(
                modifier = Modifier.padding(paddingValues).fillMaxSize(),
                onNavigateToTags = {},
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToImport = onNavigateToImport,
                onNavigateToImageDetail = onNavigateToImageDetail,
            )
            1 -> TagsScreen(
                modifier = Modifier.padding(paddingValues).fillMaxSize(),
                onNavigateBack = {},
            )
        }
    }
}
