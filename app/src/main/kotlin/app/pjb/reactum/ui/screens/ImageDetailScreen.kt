package app.pjb.reactum.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ImageDetailScreen(
    modifier: Modifier = Modifier,
    imageId: Long,
    onNavigateBack: () -> Unit,
) {
    Text(text = "TODO: Image detail screen (id=$imageId)", modifier = modifier)
}
