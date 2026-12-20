package app.reactum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import app.reactum.data.prefs.AppSettings
import app.reactum.data.prefs.SettingsRepository
import app.reactum.ui.nav.ReactumNav
import app.reactum.ui.theme.ReactumTheme
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsState(initial = AppSettings())
            val scope = rememberCoroutineScope()
            ReactumTheme(settings.theme) {
                ReactumNav(
                    onboardingDone = settings.onboardingDone,
                    onOnboardingFinished = {
                        scope.launch { settingsRepository.setOnboardingDone(true) }
                    },
                )
            }
        }
    }
}