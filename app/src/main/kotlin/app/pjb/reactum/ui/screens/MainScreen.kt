package app.pjb.reactum.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import app.pjb.reactum.R
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Arrow_back
import com.composables.icons.materialsymbols.rounded.Home
import com.composables.icons.materialsymbols.rounded.Label
import com.composables.icons.materialsymbols.rounded.Settings
import kotlinx.coroutines.flow.MutableSharedFlow
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private const val TAB_TAGS = 0
private const val TAB_LIBRARY = 1
private const val TAB_SETTINGS = 2

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    onNavigateToImageDetail: (imageId: Long) -> Unit,
    initialImportUris: List<String>? = null,
    themeTransitionFlow: MutableSharedFlow<ThemeTransitionRequest> = MutableSharedFlow(0, extraBufferCapacity = 0),
    prefs: AppPrefs = koinInject(),
    libraryViewModel: LibraryViewModel = koinViewModel(),
    tagViewModel: TagViewModel = koinViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_LIBRARY) }
    var importUris by remember { mutableStateOf(initialImportUris) }
    var showCreateTagDialog by rememberSaveable { mutableStateOf(false) }
    var newTagName by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(initialImportUris) {
        if (!initialImportUris.isNullOrEmpty()) {
            importUris = initialImportUris
            selectedTab = TAB_LIBRARY
        }
    }

    BackHandler(importUris != null) { importUris = null }

    val tabs = listOf(
        MainScreenTab(stringResource(R.string.tab_tags), MaterialSymbols.Rounded.Label),
        MainScreenTab(stringResource(R.string.tab_library), MaterialSymbols.Rounded.Home),
        MainScreenTab(stringResource(R.string.tab_settings), MaterialSymbols.Rounded.Settings),
    )

    val importing = importUris != null

    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec: FiniteAnimationSpec<IntOffset> = motionScheme.defaultSpatialSpec()
    val effectsSpec: FiniteAnimationSpec<Float> = motionScheme.defaultEffectsSpec()

    // A single, fixed-position FAB. It never moves between screens — only its action
    // (and accessibility label) changes per tab, and it scales in/out in place when a
    // screen has no primary action (Settings / the import flow).
    val fabVisible = !importing && (selectedTab == TAB_TAGS || selectedTab == TAB_LIBRARY)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (importing) R.string.import_title else R.string.app_name))
                },
                navigationIcon = {
                    if (importing) {
                        IconButton(onClick = { importUris = null }) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Arrow_back,
                                contentDescription = "Back",
                            )
                        }
                    }
                },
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
                        onClick = {
                            importUris = null
                            selectedTab = index
                        },
                        icon = { tab.icon?.let { Icon(it, contentDescription = tab.label) } },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        TAB_TAGS -> showCreateTagDialog = true
                        TAB_LIBRARY -> importUris = emptyList()
                    }
                },
                modifier = Modifier.animateFloatingActionButton(
                    visible = fabVisible,
                    alignment = Alignment.BottomEnd,
                ),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    MaterialSymbols.Rounded.Add,
                    contentDescription = stringResource(
                        if (selectedTab == TAB_TAGS) {
                            R.string.tag_add_content_description
                        } else {
                            R.string.fab_import
                        },
                    ),
                )
            }
        },
    ) { paddingValues ->
        AnimatedContent(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            targetState = selectedTab,
            transitionSpec = {
                val duration = 300

                if (targetState > initialState) {
                    slideInHorizontally(animationSpec = tween(duration), initialOffsetX = { it }) + fadeIn(animationSpec = tween(duration)) togetherWith slideOutHorizontally(animationSpec = tween(duration), targetOffsetX = { -it }) + fadeOut(animationSpec = tween(duration))
                } else {
                    slideInHorizontally(animationSpec = tween(duration), initialOffsetX = { -it }) + fadeIn(animationSpec = tween(duration)) togetherWith slideOutHorizontally(animationSpec = tween(duration), targetOffsetX = { it }) + fadeOut(animationSpec = tween(duration))
                }.using(SizeTransform(clip = true))
            },
            contentKey = { it },
        ) { tab ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                when (tab) {
                    TAB_TAGS -> TagsScreen(modifier = Modifier.padding(paddingValues))
                    TAB_LIBRARY -> AnimatedContent(
                        targetState = importUris,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val enteringImport = initialState == null && targetState != null
                            val direction = if (enteringImport) SlideDirection.Start else SlideDirection.End
                            (slideIntoContainer(direction, animationSpec = spatialSpec) togetherWith
                                slideOutOfContainer(direction, animationSpec = spatialSpec) +
                                    fadeOut(animationSpec = effectsSpec))
                                .using(SizeTransform(clip = false))
                        },
                        contentKey = { it != null },
                        label = "library-import",
                    ) { uris ->
                        if (uris != null) {
                            ImportContent(
                                uris = uris,
                                contentPadding = paddingValues,
                                onClose = { importUris = null },
                            )
                        } else {
                            LibraryScreen(
                                modifier = Modifier.padding(paddingValues),
                                onNavigateToImport = { newUris -> importUris = newUris },
                                onNavigateToImageDetail = onNavigateToImageDetail,
                                onImportClicked = { importUris = emptyList() },
                            )
                        }
                    }
                    TAB_SETTINGS -> SettingsScreen(
                        modifier = Modifier.padding(paddingValues),
                        prefs = prefs,
                        themeTransitionFlow = themeTransitionFlow,
                    )
                }
            }
        }
    }

    if (showCreateTagDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateTagDialog = false
                newTagName = ""
            },
            title = { Text(stringResource(R.string.tag_new_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text(stringResource(R.string.tag_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        tagViewModel.createAsync(newTagName.trim())
                        newTagName = ""
                        showCreateTagDialog = false
                    },
                    enabled = newTagName.isNotBlank(),
                ) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateTagDialog = false
                    newTagName = ""
                }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

data class MainScreenTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
)
