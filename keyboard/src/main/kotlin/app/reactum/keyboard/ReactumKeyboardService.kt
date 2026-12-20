package app.reactum.keyboard

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import android.inputmethodservice.InputMethodService

/**
 * Reactum IME (spec §8 lean path): the initial view is a ComposeView skeleton —
 * chip-row + grid placeholders with NO provider/DB work (that lands in Tasks 17-18).
 */
class ReactumKeyboardService : InputMethodService() {

    override fun onCreateInputView(): View =
        ComposeView(this).apply {
            setContent { SkeletonPanel() }
        }
}

@Composable
private fun SkeletonPanel() {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxSize()
                .height(40.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(5) { Text("chip $it") }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // grid placeholder — real grid arrives with the provider client (Task 17)
            Row { Text("Reactum") }
        }
    }
}