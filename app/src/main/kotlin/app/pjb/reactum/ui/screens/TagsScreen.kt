package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedSuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.icons.HeroiconsSparkles
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.ui.tags.TagViewModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Delete
import com.composables.icons.materialsymbols.rounded.Label
import org.koin.androidx.compose.koinViewModel

@Composable
fun TagsScreen(
    modifier: Modifier = Modifier,
    viewModel: TagViewModel = koinViewModel(),
) {
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val smartTags = remember { SmartTag.allTags() }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Smart Tags",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        SmartTagChipRow(smartTags.map { it.toUiModel() })

        Text(
            text = "Tags",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 8.dp),
        )
        UserTagsList(
            tags = tags,
            onDelete = { viewModel.deleteAsync(it.id) },
            modifier = Modifier.weight(1f).padding(top = 4.dp),
        )
    }
}

@Composable
private fun SmartTagChipRow(smartTags: List<TagUiModel>, modifier: Modifier = Modifier) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.padding(horizontal = 16.dp),
    ) {
        items(smartTags, key = { it.id }) { tag ->
            ElevatedSuggestionChip(
                onClick = {},
                label = {
                    Text("${tag.name} (${tag.imageCount})")
                },
                icon = {
                    Icon(
                        HeroiconsSparkles,
                        contentDescription = null,
                        modifier = Modifier.size(SuggestionChipDefaults.IconSize),
                    )
                },
                colors = SuggestionChipDefaults.elevatedSuggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                elevation = SuggestionChipDefaults.elevatedSuggestionChipElevation(
                    elevation = 1.dp,
                ),
            )
        }
    }
}

@Composable
private fun UserTagsList(
    tags: List<TagUiModel>,
    onDelete: (TagUiModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val userTags = remember(tags) { tags.filter { !it.isSmart } }
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        items(userTags, key = { it.id }) { tag ->
            ListItem(
                headlineContent = {
                    Text(
                        tag.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        tag.imageCount.let { if (it == 1) "1 image" else "$it images" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingContent = {
                    Icon(
                        MaterialSymbols.Rounded.Label,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailingContent = {
                    IconButton(onClick = { onDelete(tag) }) {
                        Icon(
                            MaterialSymbols.Rounded.Delete,
                            contentDescription = "Delete tag ${tag.name}",
                        )
                    }
                },
            )
        }
    }
}
