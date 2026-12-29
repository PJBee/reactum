package app.pjb.reactum

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.data.prefs.AppSettings
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.ui.nav.ReactumNav
import app.pjb.reactum.ui.theme.ReactumTheme
import app.pjb.reactum.ui.theme.ThemeReveal
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Default enableEdgeToEdge() navigation style protects the 3-button bar with a
        // translucent scrim (default #E6FFFFFF light / #801B1B1B dark), which paints over
        // the page canvas as an opaque band (color-contrast-spec §4.9 residual case).
        // A transparent scrim + nightMode=NO keeps the bar truly transparent; the
        // light/dark glyph appearance is still set per theme in ReactumTheme.
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            ReactumTheme(settings.theme, settings.wallpaperColors) {
                ThemeReveal(themeKey = settings.theme to settings.wallpaperColors) {
                    ReactumNav()
                }
            }
        }
    }
}
