package app.pjb.reactum.ui

import android.content.Intent
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import app.pjb.reactum.lib.compose.theme.AppTheme
import app.pjb.reactum.lib.compose.theme.ThemeTransitionRequest
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.source.api.ThemeMode
import app.pjb.reactum.navigation.AppNavHost
import org.koin.compose.koinInject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private const val TAG = "MainActivity"

class MainActivity : ComponentActivity() {

    private val _importUris = MutableSharedFlow<List<String>>(extraBufferCapacity = 1)
    val importUris = _importUris.asSharedFlow()

    val themeTransitionFlow = MutableSharedFlow<ThemeTransitionRequest>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            val prefs = koinInject<AppPrefs>()
            val themeMode by prefs.themeMode.collectAsState(initial = ThemeMode.System)

            AppTheme(themeMode = themeMode, transitionRequestFlow = themeTransitionFlow) {
                var pendingUris by remember { mutableStateOf<List<String>?>(null) }

                LaunchedEffect(Unit) {
                    importUris.collect { uris ->
                        pendingUris = uris
                    }
                }

                pendingUris?.let { uris ->
                    pendingUris = null
                    AppNavHost(importUris = uris, themeTransitionFlow = themeTransitionFlow)
                } ?: AppNavHost(themeTransitionFlow = themeTransitionFlow)
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val action = intent.action
        val type = intent.type

        if (Intent.ACTION_SEND == action && type != null) {
            handleSendIntent(intent)
        } else if (Intent.ACTION_SEND_MULTIPLE == action && type != null) {
            handleSendMultipleIntent(intent)
        }
    }

    private fun handleSendIntent(intent: Intent) {
        intent.getClipData()?.let { clipData ->
            val uris = (0 until clipData.itemCount).mapNotNull { i ->
                clipData.getItemAt(i).uri?.toString()
            }
            if (uris.isNotEmpty()) {
                Log.d(TAG, "handleSendIntent: ${uris.size} URIs")
                _importUris.tryEmit(uris)
            }
        } ?: intent.data?.let { uri ->
            Log.d(TAG, "handleSendIntent: single URI")
            _importUris.tryEmit(listOf(uri.toString()))
        }
    }

    private fun handleSendMultipleIntent(intent: Intent) {
        intent.getClipData()?.let { clipData ->
            val uris = (0 until clipData.itemCount).mapNotNull { i ->
                clipData.getItemAt(i).uri?.toString()
            }
            if (uris.isNotEmpty()) {
                Log.d(TAG, "handleSendMultipleIntent: ${uris.size} URIs")
                _importUris.tryEmit(uris)
            }
        }
    }
}
