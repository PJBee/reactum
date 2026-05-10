package app.pjb.reactum.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ImportScreen(
    modifier: Modifier = Modifier,
    uris: List<String>,
    onNavigateBack: () -> Unit,
) {
    Text(text = "TODO: Import screen (${uris.size} URIs)", modifier = modifier)
}
