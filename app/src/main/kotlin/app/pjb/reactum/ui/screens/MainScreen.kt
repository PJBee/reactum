package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.R
import app.pjb.reactum.appPrefs
import app.pjb.reactum.imageRepository
import app.pjb.reactum.lib.compose.icons.ViewModeToggleIcon
import app.pjb.reactum.reactumApp
import app.pjb.reactum.ui.library.LibraryViewModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Home
import com.composables.icons.materialsymbols.rounded.Label
import com.composables.icons.materialsymbols.rounded.Settings
import com.composables.icons.materialsymbols.rounded.Check_box_outline_blank
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.composables.icons.materialsymbols.rounded.Delete
import com.composables.icons.materialsymbols.rounded.Check_box_outline_blank
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.database
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.ui.tags.TagViewModel
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.PaddingValues

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(1) }

    val tabs = listOf(
        MainScreenTab(stringResource(R.string.tab_tags), MaterialSymbols.Rounded.Label),
        MainScreenTab(stringResource(R.string.tab_library), MaterialSymbols.Rounded.Home),
        MainScreenTab(stringResource(R.string.tab_settings), MaterialSymbols.Rounded.Settings),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { tab.icon?.let { Icon(it, contentDescription = tab.label) } },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { paddingValues ->
        when (selectedTab) {
            0 -> TagsScreen(paddingValues = paddingValues)
            1 -> LibraryScreen(
                modifier = Modifier.padding(paddingValues),
                onNavigateToImport = onNavigateToImport,
                onNavigateToImageDetail = onNavigateToImageDetail,
            )
            2 -> {
                SettingsScreen(
                    modifier = Modifier.padding(paddingValues),
                )
            }
        }
    }
}

data class MainScreenTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
)
