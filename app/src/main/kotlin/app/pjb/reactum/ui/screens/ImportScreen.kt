package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Arrow_back
import com.composables.icons.materialsymbols.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.appPrefs
import app.pjb.reactum.imageFileStore
import app.pjb.reactum.imageRepository
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.reactumApp
import app.pjb.reactum.ui.import.ImportCard
import app.pjb.reactum.ui.import.ImportViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    modifier: Modifier = Modifier,
    uris: List<String>,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val reactumApp = context.reactumApp
    val repository = reactumApp.imageRepository
    val fileStore = reactumApp.imageFileStore
    val prefs = reactumApp.appPrefs

    val vm: ImportViewModel = viewModel {
        ImportViewModel(context, repository, fileStore, prefs, uris)
    }

    val items = vm.items
    val sameTagsForAll by vm.sameTagsForAll.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(pageCount = { items.size })

    androidx.compose.material3.Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Import ${items.size} images") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Arrow_back,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = sameTagsForAll,
                        onCheckedChange = vm::setSameTagsForAll,
                    )
                    Text("Same tags for all")
                    Spacer(modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Check,
                            contentDescription = null,
                        )
                        Text("Save")
                    }
                }
            }
        },
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.padding(paddingValues),
        ) { page ->
            if (page < items.size) {
                val item = items[page]
                val effectiveTagIds = vm.getEffectiveTagIds(page)
                ImportCard(
                    item = item,
                    tags = tags,
                    onDisplayNameChanged = { vm.updateDisplayName(page, it) },
                    onTagIdsChanged = { vm.updateTagIds(page, it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
