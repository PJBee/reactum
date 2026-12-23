package app.pjb.reactum.ui.theme

import android.view.WindowInsetsController
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import app.pjb.reactum.data.prefs.ThemeMode

/** Material You dynamic color; native at minSDK 31 (spec §10). */
@Composable
fun ReactumTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val context = LocalContext.current
    val view = LocalView.current
    MaterialTheme(
        colorScheme =
            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            },
        // Explicit motion scheme per docs/ui-design.md: expressive (project direction).
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
    SideEffect {
        // System bars follow the effective theme (settings-critique F11):
        // dark UI gets dark system bars (light glyphs), light UI the reverse.
        // Platform API suffices: minSdk 31 (API 30+).
        val controller = view.windowInsetsController ?: return@SideEffect
        val lightBars =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        controller.setSystemBarsAppearance(if (darkTheme) 0 else lightBars, lightBars)
    }
}
