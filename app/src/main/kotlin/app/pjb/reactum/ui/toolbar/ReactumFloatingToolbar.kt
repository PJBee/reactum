// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.toolbar

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Check
import com.composables.icons.materialsymbols.rounded.Label

/**
 * Import toolbar. The primary Save action is a solid, contrasting button at the trailing edge
 * inside the toolbar pill (not a floating action button); [saveButtonModifier] carries the
 * shared-element bounds so the library FAB morphs into just the Save button. The pill's
 * roll-out/collapse is driven by the caller's enter/exit (the toolbar is laid out at full
 * width and revealed from the Save side).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReactumFloatingToolbar(
    onSave: () -> Unit,
    onAddImage: () -> Unit,
    onAddTag: () -> Unit,
    modifier: Modifier = Modifier,
    saveButtonModifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        content = {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    TooltipAnchorPosition.Above,
                ),
                tooltip = { PlainTooltip { Text("Add tag") } },
                state = rememberTooltipState(),
            ) {
                IconButton(
                    onClick = {
                        onAddTag()
                        focusManager.clearFocus()
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Label,
                        contentDescription = null,
                    )
                }
            }

            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    TooltipAnchorPosition.Above,
                ),
                tooltip = { PlainTooltip { Text("Add image") } },
                state = rememberTooltipState(),
            ) {
                IconButton(
                    onClick = {
                        onAddImage()
                        focusManager.clearFocus()
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Add,
                        contentDescription = null,
                    )
                }
            }

            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    TooltipAnchorPosition.Above,
                ),
                tooltip = { PlainTooltip { Text("Save") } },
                state = rememberTooltipState(),
            ) {
                FilledIconButton(
                    onClick = onSave,
                    modifier = saveButtonModifier.size(IconButtonDefaults.smallContainerSize() * 1.2f),
                    shape = IconButtonDefaults.smallRoundShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Check,
                        contentDescription = "Save",
                    )
                }
            }
        },
    )
}
