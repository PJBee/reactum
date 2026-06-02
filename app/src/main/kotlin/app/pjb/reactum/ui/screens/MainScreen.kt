// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import app.pjb.reactum.ui.toolbar.ReactumFloatingToolbar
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

private const val CREATE_TAG_SHARED_KEY = "create-tag"
private const val IMPORT_FAB_SHARED_KEY = "import-fab"

private val ImportFabBoundsTransform = BoundsTransform { initialBounds, targetBounds ->
    keyframes {
        durationMillis = 300
        initialBounds at 0 using FastOutSlowInEasing
        targetBounds at durationMillis using FastOutSlowInEasing
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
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
    // Set by the import toolbar's Save button; observed by ImportContent (which owns the VM).
    var saveRequested by remember { mutableStateOf(false) }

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

    val scrollBehavior = BottomAppBarDefaults.exitAlwaysScrollBehavior()

    val motionScheme = MaterialTheme.motionScheme
    val spatialSpec: FiniteAnimationSpec<IntOffset> = motionScheme.defaultSpatialSpec()
    val effectsSpec: FiniteAnimationSpec<Float> = motionScheme.defaultEffectsSpec()

    // A single, fixed-position FAB. It never moves between screens — only its action
    // (and accessibility label) changes per tab, and it scales in/out in place when a
    // screen has no primary action (Settings / the import flow).
    val fabVisible = !importing && (selectedTab == TAB_TAGS || selectedTab == TAB_LIBRARY)

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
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
            FlexibleBottomAppBar(
                horizontalArrangement = BottomAppBarDefaults.FlexibleFixedHorizontalArrangement,
                scrollBehavior = scrollBehavior,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                content = {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarTabItem(
                            selected = selectedTab == index,
                            onClick = {
                                importUris = null
                                selectedTab = index
                            },
                            icon = tab.icon,
                            label = tab.label,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            // Hidden while the create-tag dialog is open so its shared bounds can morph
            // into the dialog container (and back). The AnimatedVisibility also supplies the
            // AnimatedVisibilityScope the shared element needs.
            AnimatedVisibility(
                visible = fabVisible && !showCreateTagDialog,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                // Library -> import is a shape morph into the Save button: sharedElement (no
                // content crossfade). Tags -> create-tag dialog stays a container transform.
                val fabSharedModifier = if (selectedTab == TAB_LIBRARY) {
                    Modifier.sharedElement(
                        rememberSharedContentState(key = IMPORT_FAB_SHARED_KEY),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        boundsTransform = ImportFabBoundsTransform,
                    )
                } else {
                    Modifier.sharedBounds(
                        rememberSharedContentState(key = CREATE_TAG_SHARED_KEY),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        clipInOverlayDuringTransition = OverlayClip(MaterialTheme.shapes.large),
                    )
                }
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            TAB_TAGS -> showCreateTagDialog = true
                            TAB_LIBRARY -> importUris = emptyList()
                        }
                    },
                    modifier = fabSharedModifier,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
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
            }
        },
    ) { paddingValues ->
        AnimatedContent(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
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
                    TAB_LIBRARY -> Box(modifier = Modifier.fillMaxSize()) {
                        // Cards / library swap with a horizontal slide. The bottom toolbar is
                        // NOT part of this content, so it doesn't slide in from the edge.
                        AnimatedContent(
                            targetState = importUris,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val enteringImport = initialState == null && targetState != null
                                val direction =
                                    if (enteringImport) SlideDirection.Start else SlideDirection.End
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
                                    saveRequested = saveRequested,
                                    onSaveHandled = { saveRequested = false },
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

                        // Bottom-anchored toolbar overlay. Stays put (no slide); the library FAB
                        // morphs into its Save button while the secondary actions roll out from
                        // behind it.
                        AnimatedVisibility(
                            visible = importing,
                            // Roll the pill out from / collapse it back toward the Save button
                            // (trailing edge). The Save button itself is a shared element, so it
                            // morphs in place regardless of this expand/shrink.
                            enter = expandHorizontally(expandFrom = Alignment.End),
                            exit = shrinkHorizontally(shrinkTowards = Alignment.End),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(paddingValues)
                                .padding(bottom = 16.dp, end = 16.dp),
                        ) {
                            ReactumFloatingToolbar(
                                onSave = { saveRequested = true },
                                onAddImage = {},
                                onAddTag = {},
                                saveButtonModifier = Modifier.sharedElement(
                                    rememberSharedContentState(key = IMPORT_FAB_SHARED_KEY),
                                    animatedVisibilityScope = this@AnimatedVisibility,
                                    boundsTransform = ImportFabBoundsTransform,
                                ),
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

    CreateTagDialog(
        visible = showCreateTagDialog,
        name = newTagName,
        onNameChange = { newTagName = it },
        onConfirm = {
            tagViewModel.createAsync(newTagName.trim())
            newTagName = ""
            showCreateTagDialog = false
        },
        onDismiss = {
            showCreateTagDialog = false
            newTagName = ""
        },
    )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SharedTransitionScope.CreateTagDialog(
    visible: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Dismiss on system back while the dialog is showing.
    BackHandler(enabled = visible, onBack = onDismiss)

    // Scrim fades in/out independently of the morphing container.
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
        )
    }

    // The dialog container is the end of the transform, sharing the FAB's bounds key.
    AnimatedContent(
        targetState = visible,
        transitionSpec = { fadeIn(tween(90)) togetherWith fadeOut(tween(90)) },
        label = "createTagDialog",
    ) { isVisible ->
        if (isVisible) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 40.dp)
                        .sharedBounds(
                            rememberSharedContentState(key = CREATE_TAG_SHARED_KEY),
                            animatedVisibilityScope = this@AnimatedContent,
                            clipInOverlayDuringTransition = OverlayClip(MaterialTheme.shapes.large),
                        ),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = stringResource(R.string.tag_new_dialog_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = onNameChange,
                            label = { Text(stringResource(R.string.tag_name_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { if (name.isNotBlank()) onConfirm() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            TextButton(onClick = onConfirm, enabled = name.isNotBlank()) {
                                Text(stringResource(R.string.action_create))
                            }
                        }
                    }
                }
            }
        }
    }
}

data class MainScreenTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
)

@Composable
private fun RowScope.NavigationBarTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
    modifier: Modifier = Modifier,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null)
            }
        },
        label = { Text(text = label) },
        modifier = modifier,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
            unselectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
        ),
    )
}
