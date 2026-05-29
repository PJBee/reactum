@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.pjb.reactum.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.ui.import.ImportCard
import app.pjb.reactum.ui.import.ImportViewModel
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.ui.toolbar.ReactumFloatingToolbar
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ImportContent(
    modifier: Modifier = Modifier,
    uris: List<String>,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClose: () -> Unit,
) {
    val vm: ImportViewModel = koinViewModel(parameters = { parametersOf(uris) })
    var saveTriggered by remember { mutableStateOf(false) }

    LaunchedEffect(uris) {
        vm.reset(uris)
    }

    LaunchedEffect(vm, saveTriggered) {
        if (saveTriggered) {
            saveTriggered = false
            vm.viewModelScope.launch {
                val current = vm.items.value
                if (current.isNotEmpty() && current.any { it.uri.isNotBlank() }) {
                    vm.save()
                }
                onClose()
            }
        }
    }

    val items by vm.items.collectAsStateWithLifecycle()
    val tagsWithSmart by vm.tagsWithSmart.collectAsStateWithLifecycle()
    val tagsUi = remember(tagsWithSmart) { tagsWithSmart.map { it.toUiModel() } }
    val smartTagsUi = remember(tagsUi) { tagsUi.filter { it.isSmart } }
    val userTagsUi = remember(tagsUi) { tagsUi.filterNot { it.isSmart } }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val idx = selectedIndex
        if (uri != null && idx != null) {
            vm.replaceImage(idx, uri.toString())
        }
        selectedIndex = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(16.dp)
                .padding(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items.forEachIndexed { index: Int, item: app.pjb.reactum.ui.import.ImportItem ->
                val effectiveTagIds = remember(item) {
                    vm.getEffectiveTagIds(index)
                }
                ImportCard(
                    item = item,
                    smartTags = smartTagsUi,
                    userTags = userTagsUi,
                    onDisplayNameChanged = { vm.updateDisplayName(index, it) },
                    onTagIdsChanged = { vm.updateTagIds(index, it) },
                    effectiveTagIds = effectiveTagIds,
                    sameTagsForAll = false,
                    index = index,
                    imageReplaced = item.imageReplaced,
                    onImageTap = {
                        selectedIndex = index
                        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    smartTagSuggestions = vm.getSmartTagSuggestions(index),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        ReactumFloatingToolbar(
            onSave = { saveTriggered = true },
            onAddImage = {},
            onAddTag = {},
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(contentPadding)
                .padding(bottom = 16.dp),
        )
    }
}
