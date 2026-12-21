package app.reactum.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.core.ImageMeta
import coil.compose.AsyncImage

/**
 * Expressive IME surface (guide docs/ui-design.md): tinted container, chip row for tag
 * filtering (§1), adaptive key-tap grid with built-in ripple press feedback (§3),
 * persistent disabled/empty messaging (§7), 48dp action targets (§8).
 */
@Composable
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    fieldState: FieldState,
    loading: Boolean,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onBackspace: () -> Unit,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
) {
    val context = LocalContext.current
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        },
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    fieldState == FieldState.Disabled -> {
                        Text(
                            text = stringResource(R.string.disabled_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .semantics { testTag = "disabled-message" },
                        )
                    }
                    !loading && images.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onOpenApp,
                                modifier = Modifier.semantics { testTag = "open-app-empty" },
                            ) {
                                Icon(
                                    Icons.Filled.ExitToApp,
                                    contentDescription = stringResource(R.string.open_app),
                                )
                                Text(
                                    stringResource(R.string.open_app),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    else -> {
                        KeyboardTagChips(tags = tags, activeTag = activeTag, onTagSelected = onTagSelected)
                        if (loading) {
                            KeyboardSkeleton(modifier = Modifier.heightIn(max = KEY_GRID_MAX_HEIGHT))
                        } else {
                            KeyboardGrid(images = images, onImageTap = onImageTap, modifier = Modifier.heightIn(max = KEY_GRID_MAX_HEIGHT))
                        }
                    }
                }
                ActionRow(
                    onBackspace = onBackspace,
                    onOpenApp = onOpenApp,
                    onSwitchIme = onSwitchIme,
                )
            }
        }
    }
}

/**
 * The IME window is wrap-content height: an unbounded (weighted) grid expands the window to
 * the full screen, hiding the action row behind the nav bar. Cap the grid so the panel wraps
 * to a keyboard-sized surface and scrolls beyond the cap.
 */
private val KEY_GRID_MAX_HEIGHT = 320.dp

/** §1: tag filter chips — horizontally scrolling row, All chip clears. */
@Composable
private fun KeyboardTagChips(
    tags: List<String>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
        )
        tags.forEach { tag ->
            FilterChip(
                selected = tag == activeTag,
                onClick = { onTagSelected(tag) },
                label = { Text(tag) },
                modifier = Modifier.semantics { testTag = "tag-chip-$tag" },
            )
        }
    }
}

/** Key-tap grid: list order IS display order; built-in ripple is the press feedback (§3). */
@Composable
private fun KeyboardGrid(
    images: List<ImageMeta>,
    onImageTap: (ImageMeta) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 72.dp),
        modifier = modifier.fillMaxWidth(),
        userScrollEnabled = true,
    ) {
        items(images, key = { it.refId }) { image ->
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clickable { onImageTap(image) }
                    .semantics {
                        contentDescription = image.name
                        role = Role.Image
                    },
            ) {
                AsyncImage(
                    model = LibraryClient.fileUri(image.refId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Loading placeholder: 12 tonal cells (no network, provider-free skeleton path). */
@Composable
private fun KeyboardSkeleton(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 72.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { testTag = "grid-skeleton" },
    ) {
        items(12) {
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .padding(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ),
                )
            }
        }
    }
}

@Composable
fun ActionRow(
    onBackspace: () -> Unit,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBackspace, modifier = Modifier.semantics { testTag = "action-backspace" }) {
            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = stringResource(R.string.action_backspace))
        }
        IconButton(onClick = onOpenApp, modifier = Modifier.semantics { testTag = "action-open-app" }) {
            Icon(Icons.Filled.ExitToApp, contentDescription = stringResource(R.string.open_app))
        }
        IconButton(onClick = onSwitchIme, modifier = Modifier.semantics { testTag = "action-switch-ime" }) {
            Icon(Icons.Filled.Language, contentDescription = stringResource(R.string.switch_ime))
        }
    }
}