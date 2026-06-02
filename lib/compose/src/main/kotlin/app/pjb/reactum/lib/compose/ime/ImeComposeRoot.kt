// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.ime

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.ComposeView
import app.pjb.reactum.lib.compose.theme.AppTheme
import app.pjb.reactum.source.api.ImageBrowser
import app.pjb.reactum.source.api.InputFeedbackController

val LocalImageBrowser = staticCompositionLocalOf<ImageBrowser> {
    error("LocalImageBrowser not provided")
}

val LocalEditorInstance = staticCompositionLocalOf<Any?> { null }

val LocalInputFeedbackController = staticCompositionLocalOf<InputFeedbackController?> { null }

abstract class AbstractComposeRoot(
    private val context: Context,
) {

    protected abstract val picker: @Composable () -> Unit

    private val composeView = ComposeView(context)

    init {
        setComposableContent()
    }

    private fun setComposableContent() {
        composeView.setContent {
            AppTheme {
                CompositionLocalProvider(
                    LocalImageBrowser provides getImageBrowser(),
                    LocalEditorInstance provides getEditorInstance(),
                    LocalInputFeedbackController provides getInputFeedbackController(),
                ) {
                    picker()
                }
            }
        }
    }

    fun getComposeView(): ComposeView = composeView

    @Composable
    protected abstract fun getImageBrowser(): ImageBrowser

    @Composable
    protected abstract fun getEditorInstance(): Any?

    @Composable
    protected abstract fun getInputFeedbackController(): InputFeedbackController?
}
