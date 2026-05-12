package app.pjb.reactum.lib.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode {
    System,
    Light,
    Dark,
}

enum class ViewMode {
    Grid,
    List,
}

private val ThemeMode.toString: String
    get() = name.lowercase()

private fun parseThemeMode(mode: String): ThemeMode {
    return try {
        ThemeMode.valueOf(mode.uppercase())
    } catch (_: IllegalArgumentException) {
        ThemeMode.System
    }
}

private val ViewMode.toString: String
    get() = name.lowercase()

private fun parseViewMode(mode: String): ViewMode {
    return try {
        ViewMode.valueOf(mode.uppercase())
    } catch (_: IllegalArgumentException) {
        ViewMode.Grid
    }
}

private val THEME_MODE = stringPreferencesKey("theme_mode")
private val VIEW_MODE = stringPreferencesKey("view_mode")
private val DEFAULT_TAG_ID = longPreferencesKey("default_tag_id")
private val LAST_TAG_FILTER = stringPreferencesKey("last_tag_filter")

class AppPrefs(
    private val dataStore: DataStore<Preferences>,
) {
    val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[THEME_MODE]?.let { parseThemeMode(it) } ?: ThemeMode.System
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.toString
        }
    }

    val viewMode: Flow<ViewMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[VIEW_MODE]?.let { parseViewMode(it) } ?: ViewMode.Grid
        }

    val defaultTagId: Flow<Long?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[DEFAULT_TAG_ID]
        }

    val lastTagFilter: Flow<Set<Long>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[LAST_TAG_FILTER]?.let {
                it.split(',')
                    .filterNot { s -> s.isBlank() }
                    .mapNotNull { s -> s.toLongOrNull() }
                    .toSet()
            } ?: emptySet()
        }

    suspend fun setViewMode(mode: ViewMode) {
        dataStore.edit { preferences ->
            preferences[VIEW_MODE] = mode.toString
        }
    }

    suspend fun setDefaultTagId(tagId: Long?) {
        dataStore.edit { preferences ->
            if (tagId != null) {
                preferences[DEFAULT_TAG_ID] = tagId
            } else {
                preferences.remove(DEFAULT_TAG_ID)
            }
        }
    }

    suspend fun setLastTagFilter(tagIds: Set<Long>) {
        dataStore.edit { preferences ->
            if (tagIds.isNotEmpty()) {
                preferences[LAST_TAG_FILTER] = tagIds.joinToString(",")
            } else {
                preferences.remove(LAST_TAG_FILTER)
            }
        }
    }
}
