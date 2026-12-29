package app.pjb.reactum.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SettingsRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun dataStore(name: String) =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(tmp.root, "$name.preferences_pb")
        }

    @Test
    fun defaultSettingsAreSystemReviewCollapsed() =
        runTest {
            val settings = SettingsRepository(dataStore("defaults")).settings.first()
            assertEquals(AppSettings(), settings)
            assertEquals(ThemeMode.SYSTEM, settings.theme)
            // Brand palette is the default; Material You is opt-in.
            assertEquals(false, settings.wallpaperColors)
            assertEquals(ShareInMode.REVIEW, settings.shareInMode)
            assertEquals(false, settings.previewExpanded)
            assertEquals(DEFAULT_GRID_COLUMNS, settings.gridColumns)
        }

    /** Brand/Wallpaper toggle: the flag round-trips and survives repository recreation. */
    @Test
    fun setWallpaperColorsPersistsAcrossRepositoryRecreation() =
        runTest {
            val firstScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            SettingsRepository(
                PreferenceDataStoreFactory.create(scope = firstScope) { File(tmp.root, "wallpaper.preferences_pb") },
            ).apply { setWallpaperColors(true) }
            // DataStore singleton rule: cancel AND wait for the store actor to
            // release the file before recreating on the same file. cancel()
            // alone returns before shutdown completes and races the new store.
            firstScope.cancel()
            firstScope.coroutineContext[Job]?.join()
            val recreated = SettingsRepository(dataStore("wallpaper")).settings.first()
            assertEquals(true, recreated.wallpaperColors)
            // Toggling back off persists too (brand is the stored-false state).
            val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
            SettingsRepository(
                PreferenceDataStoreFactory.create(scope = scope2) { File(tmp.root, "wallpaper2.preferences_pb") },
            ).apply {
                setWallpaperColors(true)
                setWallpaperColors(false)
            }
            scope2.cancel()
            scope2.coroutineContext[Job]?.join()
            assertEquals(false, SettingsRepository(dataStore("wallpaper2")).settings.first().wallpaperColors)
        }

    /** Feature A: out-of-range writes are coerced into the selectable set. */
    @Test
    fun gridColumnsCoercedIntoValidRange() =
        runTest {
            val repository = SettingsRepository(dataStore("coerce"))
            repository.setGridColumns(9)
            assertEquals(GRID_COLUMN_OPTIONS.last(), repository.settings.first().gridColumns)
            repository.setGridColumns(0)
            assertEquals(GRID_COLUMN_OPTIONS.first(), repository.settings.first().gridColumns)
        }

    /** Review audit §3.5: a garbage theme string written out-of-band (adb backup
     * restore, hand edit) must coerce to the documented default, never crash the
     * IME or app. One store instance for write AND read (DataStore singleton rule —
     * no second store on the same file), replacing the old private CoroutineScope. */
    @Test
    fun corruptThemeStringFallsBackToSystem() =
        runTest {
            val store = dataStore("corrupt-theme")
            store.edit { it[stringPreferencesKey("theme")] = "not-a-mode" }
            val settings = SettingsRepository(store).settings.first()
            assertEquals(ThemeMode.SYSTEM, settings.theme)
        }

    @Test
    fun setThemePersistsAcrossRepositoryRecreation() =
        runTest {
            val firstScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            SettingsRepository(
                PreferenceDataStoreFactory.create(scope = firstScope) { File(tmp.root, "persist.preferences_pb") },
            ).apply {
                setTheme(ThemeMode.DARK)
                setShareInMode(ShareInMode.REVIEW)
                setPreviewExpanded(true)
                setGridColumns(3)
            }
            // DataStore singleton rule: cancel AND wait for the store actor to
            // release the file before recreating on the same file. cancel()
            // alone returns before shutdown completes and races the new store.
            firstScope.cancel()
            firstScope.coroutineContext[Job]?.join()
            val recreated = SettingsRepository(dataStore("persist")).settings.first()
            assertEquals(ThemeMode.DARK, recreated.theme)
            assertEquals(ShareInMode.REVIEW, recreated.shareInMode)
            assertEquals(true, recreated.previewExpanded)
            assertEquals(3, recreated.gridColumns)
        }
}
