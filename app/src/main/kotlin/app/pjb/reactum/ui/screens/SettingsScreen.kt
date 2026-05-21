package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Check
import com.composables.icons.materialsymbols.rounded.Palette
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.source.api.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    prefs: AppPrefs,
    themeTransitionFlow: MutableSharedFlow<ThemeTransitionRequest>,
) {
    val scope = rememberCoroutineScope()
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val view = LocalView.current

    val themeMode by prefs.themeMode.collectAsState(initial = null)

    Column(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Theme",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(16.dp))
            val modes = ThemeMode.entries
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                val currentThemeMode = themeMode ?: return@Row
                val currentDark = when (currentThemeMode) {
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                    ThemeMode.System -> isDark
                }
                modes.forEachIndexed { index, mode ->
                    var buttonRootPosition by remember { mutableStateOf(Offset.Zero) }
                    var lastDownPosition by remember { mutableStateOf(Offset.Zero) }
                    var lastSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
                    val targetDark = when (mode) {
                        ThemeMode.Light -> false
                        ThemeMode.Dark -> true
                        ThemeMode.System -> isDark
                    }
                    ToggleButton(
                        checked = currentThemeMode == mode,
                        onCheckedChange = { checked ->
                            if (checked && currentThemeMode != mode) {
                                // Only run the animation when the effective dark/light state
                                // actually changes. Switching e.g. Light→System when the
                                // system is also light produces an invisible animation that
                                // exposes the button-group recomposition as a flicker.
                                if (targetDark != currentDark) {
                                    themeTransitionFlow.tryEmit(
                                        ThemeTransitionRequest(
                                            clickPosition = lastDownPosition,
                                            targetDark = targetDark,
                                            snapshot = lastSnapshot,
                                        ),
                                    )
                                }
                                scope.launch { prefs.setThemeMode(mode) }
                            }
                        },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(if (index == 1) 4f else 3f)
                            .onGloballyPositioned { coords ->
                                buttonRootPosition = coords.positionInRoot()
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    lastDownPosition = buttonRootPosition + down.position
                                    // Capture current screen before theme changes on UP.
                                    lastSnapshot = try {
                                        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                                        view.draw(AndroidCanvas(bmp))
                                        bmp.asImageBitmap()
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (themeMode == mode) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.width(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(mode.name, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
