// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.ime

import android.inputmethodservice.InputMethodService
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ServiceLifecycleDispatcher
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

abstract class LifecycleInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private var _lifecycleDispatcher: ServiceLifecycleDispatcher? = null
    private val _viewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val viewModelStore: ViewModelStore get() = _viewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override val lifecycle: Lifecycle
        get() {
            val dispatcher = _lifecycleDispatcher
                ?: throw IllegalStateException("Lifecycle is not available before onCreate()")
            return dispatcher.lifecycle
        }

    override fun onCreate() {
        if (_lifecycleDispatcher == null) {
            _lifecycleDispatcher = ServiceLifecycleDispatcher(this)
        }
        _lifecycleDispatcher!!.onServicePreSuperOnCreate()
        super.onCreate()
        savedStateRegistryController.performRestore(null)
    }

    override fun onBindInput() {
        _lifecycleDispatcher!!.onServicePreSuperOnBind()
        super.onBindInput()
    }

    override fun onUnbindInput() {
        super.onUnbindInput()
    }

    override fun onDestroy() {
        _lifecycleDispatcher!!.onServicePreSuperOnDestroy()
        super.onDestroy()
        viewModelStore.clear()
    }

    fun setupComposeView(composeView: ComposeView) {
        composeView.setContent {
            // Content is set by AbstractComposeRoot
        }
    }
}
