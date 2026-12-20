package app.reactum.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "reactum_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ShareInMode { QUICK, REVIEW }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val shareInMode: ShareInMode = ShareInMode.QUICK,
    val previewExpanded: Boolean = false,
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            theme = prefs[KEY_THEME].toEnumOrNull<ThemeMode>() ?: ThemeMode.SYSTEM,
            shareInMode = prefs[KEY_SHARE_IN_MODE].toEnumOrNull<ShareInMode>() ?: ShareInMode.QUICK,
            previewExpanded = prefs[KEY_PREVIEW_EXPANDED] ?: false,
        )
    }

    suspend fun setTheme(theme: ThemeMode) {
        dataStore.edit { it[KEY_THEME] = theme.name }
    }

    suspend fun setShareInMode(mode: ShareInMode) {
        dataStore.edit { it[KEY_SHARE_IN_MODE] = mode.name }
    }

    suspend fun setPreviewExpanded(expanded: Boolean) {
        dataStore.edit { it[KEY_PREVIEW_EXPANDED] = expanded }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_SHARE_IN_MODE = stringPreferencesKey("shareInMode")
        val KEY_PREVIEW_EXPANDED = booleanPreferencesKey("previewExpanded")
    }
}

private inline fun <reified T : Enum<T>> String?.toEnumOrNull(): T? =
    this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }