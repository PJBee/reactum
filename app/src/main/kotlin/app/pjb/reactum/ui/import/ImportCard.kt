// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.pjb.reactum.ui.import

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.lib.compose.image.AppAsyncImage
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.compose.tags.TagChipRow
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Broken_image

@Composable
fun ImportCard(
    item: ImportItem,
    smartTags: List<TagUiModel>,
    userTags: List<TagUiModel>,
    onDisplayNameChanged: (String) -> Unit,
    onTagIdsChanged: (Set<Long>) -> Unit,
    effectiveTagIds: Set<Long>,
    sameTagsForAll: Boolean,
    index: Int,
    imageReplaced: Boolean,
    onImageTap: () -> Unit,
    smartTagSuggestions: Set<Long>,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.elevatedCardElevation(4.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 2f)
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    .clickable(onClick = onImageTap),
            ) {
                if (imageReplaced) {
                    AppAsyncImage(
                        model = item.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Broken_image,
                            contentDescription = stringResource(R.string.import_image_placeholder),
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Text(
                            text = stringResource(R.string.import_image_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clickable(onClick = onImageTap),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 2.dp,
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Add,
                        contentDescription = stringResource(R.string.import_replace_image),
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }

            if (imageReplaced) {
                OutlinedTextField(
                    value = item.displayName,
                    onValueChange = onDisplayNameChanged,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    label = { Text(stringResource(R.string.import_name_field)) },
                    placeholder = { Text(stringResource(R.string.import_name_placeholder)) },
                    singleLine = true,
                )

                Text(
                    text = stringResource(R.string.import_tags_label),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                TagChipRow(
                    smartTags = smartTags,
                    tags = userTags,
                    selectedIds = effectiveTagIds,
                    multiSelect = true,
                    onSelectionChanged = onTagIdsChanged,
                    onLongPressChip = {},
                    modifier = Modifier.fillMaxWidth(),
                    suggestedIds = smartTagSuggestions,
                    wrap = true,
                )
            }
        }
    }
}
