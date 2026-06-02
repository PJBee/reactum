// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Check_circle
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyStaggeredGridState
import app.pjb.reactum.lib.compose.model.ImageUiModel
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.compose.selection.SelectionState
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.source.api.ViewMode

@Composable
fun ImageGridList(
    images: List<ImageUiModel>,
    viewMode: ViewMode,
    modifier: Modifier = Modifier,
    columns: StaggeredGridCells = StaggeredGridCells.Adaptive(96.dp),
    onReorder: ((from: Int, to: Int) -> Unit)? = null,
    selection: SelectionState? = null,
    onImageClick: ((ImageUiModel) -> Unit)? = null,
    onImageLongClick: ((ImageUiModel) -> Unit)? = null,
    tagChipRowContentPadding: PaddingValues = PaddingValues(horizontal = 8.dp),
    tagsForImage: (Long) -> List<TagUiModel> = { emptyList() },
) {
    when (viewMode) {
        ViewMode.Grid -> ImageGrid(
            images = images,
            onReorder = onReorder,
            selection = selection,
            modifier = modifier,
            columns = columns,
            onImageClick = onImageClick,
            onImageLongClick = onImageLongClick,
            tagsForImage = tagsForImage,
        )
        ViewMode.List -> ImageRowList(
            images = images,
            selection = selection,
            modifier = modifier,
            onImageClick = onImageClick,
            onImageLongClick = onImageLongClick,
            tagChipRowContentPadding = tagChipRowContentPadding,
            tagsForImage = tagsForImage,
        )
    }
}

@Composable
private fun ImageGrid(
    images: List<ImageUiModel>,
    onReorder: ((from: Int, to: Int) -> Unit)?,
    selection: SelectionState?,
    modifier: Modifier = Modifier,
    columns: StaggeredGridCells = StaggeredGridCells.Adaptive(96.dp),
    onImageClick: ((ImageUiModel) -> Unit)? = null,
    onImageLongClick: ((ImageUiModel) -> Unit)? = null,
    tagsForImage: (Long) -> List<TagUiModel>,
) {
    val lazyGridState = rememberLazyStaggeredGridState()

    val reorderableState = onReorder?.let {
        rememberReorderableLazyStaggeredGridState(lazyGridState) { from, to ->
            onReorder(from.index, to.index)
        }
    }

    LazyVerticalStaggeredGrid(
        columns = columns,
        state = lazyGridState,
        modifier = modifier.fillMaxSize(),
        verticalItemSpacing = 8.dp,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        staggeredItems(images, key = { it.id }) { image ->
            val imageId = image.id
            val isSelected = selection?.isSelected(imageId) ?: false
            val itemModifier = Modifier.animateItem()

            if (reorderableState != null) {
                ReorderableItem(
                    state = reorderableState,
                    key = imageId,
                ) { isDragging ->
                    ImageGridItem(
                        image = image,
                        isSelected = isSelected,
                        onClick = { onImageClick?.invoke(image) },
                        onLongClick = { onImageLongClick?.invoke(image) },
                        isDragging = isDragging,
                        tagsForImage = tagsForImage,
                        modifier = itemModifier,
                    )
                }
            } else {
                ImageGridItem(
                    image = image,
                    isSelected = isSelected,
                    onClick = { onImageClick?.invoke(image) },
                    onLongClick = { onImageLongClick?.invoke(image) },
                    isDragging = false,
                    tagsForImage = tagsForImage,
                    modifier = itemModifier,
                )
            }
        }
    }
}

@Composable
private fun ImageRowList(
    images: List<ImageUiModel>,
    selection: SelectionState?,
    modifier: Modifier = Modifier,
    onImageClick: ((ImageUiModel) -> Unit)?,
    onImageLongClick: ((ImageUiModel) -> Unit)?,
    tagChipRowContentPadding: PaddingValues,
    tagsForImage: (Long) -> List<TagUiModel>,
) {
    val listState = rememberLazyListState()

    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
    ) {
        items(images, key = { it.id }) { image ->
            ImageListItem(
                image = image,
                selection = selection,
                onClick = { onImageClick?.invoke(image) },
                onLongClick = { onImageLongClick?.invoke(image) },
                tagChipRowContentPadding = tagChipRowContentPadding,
                tagsForImage = tagsForImage,
            )
        }
    }
}

@Composable
private fun ImageGridItem(
    image: ImageUiModel,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isDragging: Boolean,
    tagsForImage: (Long) -> List<TagUiModel>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(aspectRatioFor(image.width, image.height))
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(image.previewUri ?: image.fileName)
                .crossfade(300)
                .build(),
            contentDescription = image.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        if (isSelected) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Check_circle,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
            .padding(4.dp)
                    .size(24.dp),
            )
        }
    }
}

@Composable
private fun ImageListItem(
    image: ImageUiModel,
    selection: SelectionState?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    tagChipRowContentPadding: PaddingValues,
    tagsForImage: (Long) -> List<TagUiModel>,
) {
    val imageId = image.id
    val isSelected = selection?.isSelected(imageId) ?: false

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(image.previewUri ?: image.fileName)
                    .crossfade(300)
                    .build(),
                contentDescription = image.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small),
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = image.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                )

                val tags = tagsForImage(imageId)
                if (tags.isNotEmpty()) {
                    TagChipRow(
                        smartTags = emptyList(),
                        tags = tags,
                        selectedIds = emptySet<Long>(),
                        multiSelect = false,
                        onSelectionChanged = {},
                        onLongPressChip = {},
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = tagChipRowContentPadding,
                    )
                }
            }

            if (isSelected) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Check_circle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
