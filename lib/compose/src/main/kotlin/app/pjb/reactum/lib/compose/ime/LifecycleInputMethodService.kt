package app.pjb.reactum.lib.compose.ime

import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewTreeLifecycleOwner
import androidx.compose.ui.platform.ViewTreeSavedStateRegistryOwner
import androidx.compose.ui.platform.ViewTreeViewModelStoreOwner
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
    private val viewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val viewModelStore: ViewModelStore get() = viewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override fun getLifecycle(): Lifecycle {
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
        enableEdgeToEdge()
    }

    override fun onBindInput() {
        _lifecycleDispatcher!!.onServicePreSuperOnBind()
        super.onBindInput()
    }

    override fun onUnbindInput() {
        _lifecycleDispatcher!!.onServicePreSuperOnUnbind()
        super.onUnbindInput()
    }

    override fun onDestroy() {
        _lifecycleDispatcher!!.onServicePreSuperOnDestroy()
        super.onDestroy()
        viewModelStore.clear()
    }

    fun setupComposeView(composeView: ComposeView) {
        composeView.setViewCompositionConfiguration(
            androidx.compose.ui.platform.ComposeView.Configuration(
                androidx.compose.ui.platform.ComposeView.DisposeOnViewTreeLifecycleDestroyed()
            )
        )

        val decorView = window?.decorView
        if (decorView != null) {
            ViewTreeLifecycleOwner.set(decorView, this)
            ViewTreeViewModelStoreOwner.set(decorView, this)
            ViewTreeSavedStateRegistryOwner.set(decorView, this)
        }
    }
}
