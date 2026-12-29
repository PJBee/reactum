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
import app.pjb.reactum.keyboardui.BrandPalette

/**
 * Resolves a [ThemeMode] against the system dark state. SYSTEM follows the system
 * (nullable result: hosts that treat "follow system" as an explicit state — the
 * keyboard panel seam — keep null instead of resolving here).
 */
fun ThemeMode.resolveDark(systemDark: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

/** Nullable variant for panel hosts: SYSTEM → null (panel falls back to the system). */
fun ThemeMode.darkOrNull(systemDark: Boolean): Boolean? =
    when (this) {
        ThemeMode.SYSTEM -> null
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

/**
 * System bars follow the effective theme (settings-critique F11): dark UI gets dark
 * system bars (light glyphs), light UI the reverse. Shared by [ReactumTheme]'s
 * SideEffect and by hosts that must set bars before their first themed frame.
 * Platform API suffices: minSdk 31 (API 30+).
 */
fun WindowInsetsController.applyReactumThemeAppearance(darkTheme: Boolean) {
    val lightBars =
        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
    setSystemBarsAppearance(if (darkTheme) 0 else lightBars, lightBars)
}

/**
 * App theme: the Reactum brand palette ([BrandPalette], P1 Terracotta) by default, or
 * Material You dynamic color when the user opts in ("Wallpaper colors" setting,
 * `AppSettings.wallpaperColors`). Dynamic color is native at minSDK 31 (spec §10).
 */
@Composable
fun ReactumTheme(
    themeMode: ThemeMode,
    wallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = themeMode.resolveDark(isSystemInDarkTheme())
    val context = LocalContext.current
    val view = LocalView.current
    MaterialTheme(
        colorScheme =
            when {
                wallpaperColors && darkTheme -> dynamicDarkColorScheme(context)
                wallpaperColors -> dynamicLightColorScheme(context)
                darkTheme -> BrandPalette.dark
                else -> BrandPalette.light
            },
        // Explicit motion scheme per docs/ui-design.md: expressive (project direction).
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
    SideEffect {
        view.windowInsetsController?.applyReactumThemeAppearance(darkTheme)
    }
}
