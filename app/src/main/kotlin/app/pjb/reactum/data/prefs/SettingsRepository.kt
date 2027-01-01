package app.pjb.reactum.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pjb.reactum.data.backup.BackupSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "reactum_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ShareInMode { QUICK, REVIEW }

/** Share-in mode used when nothing is stored yet (fresh install): review before import. */
val DEFAULT_SHARE_IN_MODE = ShareInMode.REVIEW

/** User-selectable grid column counts; the settings UI offers exactly these, in order. */
val GRID_COLUMN_OPTIONS = listOf(2, 3, 4, 5)

/** Column count used when nothing is stored yet (fresh install). */
const val DEFAULT_GRID_COLUMNS = 3

/** Keyboard-size step bounds (2026-12-27 decision): 0 = Short … 3 = Tall. */
val KEYBOARD_HEIGHT_STEP_RANGE = 0..3

/** Keyboard-size step used when nothing is stored yet (fresh install). */
const val DEFAULT_KEYBOARD_HEIGHT_STEP = 2

/** Keyboard grid row count range and default (TODO item 1; Settings Rows control 1/2). */
val KEYBOARD_ROWS_RANGE = 1..2
const val DEFAULT_KEYBOARD_ROWS = 1

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    // Material You opt-in ("Wallpaper colors"); false (default) = Reactum brand palette.
    val wallpaperColors: Boolean = false,
    val shareInMode: ShareInMode = DEFAULT_SHARE_IN_MODE,
    val previewExpanded: Boolean = false,
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    // Keyboard-size step 0..3 (2026-12-27 decision): drives the IME strip geometry
    // through the provider settings query; 2 = the settled default.
    val keyboardHeightStep: Int = DEFAULT_KEYBOARD_HEIGHT_STEP,
    /** Grid row count 1..2 (TODO item 1); one row is the settled default. */
    val keyboardRows: Int = DEFAULT_KEYBOARD_ROWS,
    val seededImages: Boolean = false,
)

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> =
        dataStore.data.map { prefs ->
            AppSettings(
                theme = prefs[KEY_THEME].coercedEnumOrNull<ThemeMode>() ?: ThemeMode.SYSTEM,
                wallpaperColors = prefs[KEY_WALLPAPER_COLORS] ?: false,
                shareInMode = prefs[KEY_SHARE_IN_MODE].coercedEnumOrNull<ShareInMode>() ?: DEFAULT_SHARE_IN_MODE,
                previewExpanded = prefs[KEY_PREVIEW_EXPANDED] ?: false,
                gridColumns = coerceGridColumns(prefs[KEY_GRID_COLUMNS]),
                keyboardHeightStep = coerceKeyboardHeightStep(prefs[KEY_KEYBOARD_HEIGHT_STEP]),
                keyboardRows = coerceKeyboardRows(prefs[KEY_KEYBOARD_ROWS]),
                seededImages = prefs[KEY_SEEDED_IMAGES] ?: false,
            )
        }

    /** Current grid column count (provider settings query + keyboard plumbing read this). */
    suspend fun gridColumns(): Int = settings.first().gridColumns

    suspend fun setTheme(theme: ThemeMode) {
        dataStore.edit { it[KEY_THEME] = theme.name }
    }

    suspend fun setWallpaperColors(enabled: Boolean) {
        dataStore.edit { it[KEY_WALLPAPER_COLORS] = enabled }
    }

    suspend fun setShareInMode(mode: ShareInMode) {
        dataStore.edit { it[KEY_SHARE_IN_MODE] = mode.name }
    }

    suspend fun setPreviewExpanded(expanded: Boolean) {
        dataStore.edit { it[KEY_PREVIEW_EXPANDED] = expanded }
    }

    suspend fun setGridColumns(columns: Int) {
        val bounded = columns.coerceIn(GRID_COLUMN_OPTIONS.first(), GRID_COLUMN_OPTIONS.last())
        dataStore.edit { it[KEY_GRID_COLUMNS] = bounded }
    }

    suspend fun setKeyboardHeightStep(step: Int) {
        val bounded = step.coerceIn(KEYBOARD_HEIGHT_STEP_RANGE.first(), KEYBOARD_HEIGHT_STEP_RANGE.last())
        dataStore.edit { it[KEY_KEYBOARD_HEIGHT_STEP] = bounded }
    }

    suspend fun setKeyboardRows(rows: Int) {
        val bounded = rows.coerceIn(KEYBOARD_ROWS_RANGE.first(), KEYBOARD_ROWS_RANGE.last())
        dataStore.edit { it[KEY_KEYBOARD_ROWS] = bounded }
    }

    suspend fun setSeededImages(seeded: Boolean) {
        dataStore.edit { it[KEY_SEEDED_IMAGES] = seeded }
    }

    /** Backup snapshot of the six user settings; the debug-only seeded flag is excluded. */
    suspend fun exportSettings(): BackupSettings =
        settings.first().let {
            BackupSettings(
                theme = it.theme.name,
                wallpaperColors = it.wallpaperColors,
                shareInMode = it.shareInMode.name,
                previewExpanded = it.previewExpanded,
                gridColumns = it.gridColumns,
                keyboardHeightStep = it.keyboardHeightStep,
                keyboardRows = it.keyboardRows,
            )
        }

    /**
     * Applies a backup's settings. Bounded values coerce through the existing setters; an
     * unrecognized enum value is skipped (current setting kept) so a hand-edited backup can
     * never brick the UI. seededImages is not part of the snapshot and stays untouched.
     */
    suspend fun applyBackupSettings(snapshot: BackupSettings) {
        runCatching { ThemeMode.valueOf(snapshot.theme) }.getOrNull()?.let { setTheme(it) }
        setWallpaperColors(snapshot.wallpaperColors)
        runCatching { ShareInMode.valueOf(snapshot.shareInMode) }.getOrNull()?.let { setShareInMode(it) }
        setPreviewExpanded(snapshot.previewExpanded)
        setGridColumns(snapshot.gridColumns)
        setKeyboardHeightStep(snapshot.keyboardHeightStep)
        setKeyboardRows(snapshot.keyboardRows)
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_WALLPAPER_COLORS = booleanPreferencesKey("wallpaperColors")
        val KEY_SHARE_IN_MODE = stringPreferencesKey("shareInMode")
        val KEY_PREVIEW_EXPANDED = booleanPreferencesKey("previewExpanded")
        val KEY_GRID_COLUMNS = intPreferencesKey("gridColumns")
        val KEY_KEYBOARD_HEIGHT_STEP = intPreferencesKey("keyboard_height_step")
        val KEY_KEYBOARD_ROWS = intPreferencesKey("keyboard_rows")
        val KEY_SEEDED_IMAGES = booleanPreferencesKey("seededImages")
    }
}
