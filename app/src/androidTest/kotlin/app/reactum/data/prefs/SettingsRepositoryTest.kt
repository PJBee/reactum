package app.reactum.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    fun defaultSettingsAreSystemQuickCollapsed() =
        runTest {
            val settings = SettingsRepository(dataStore("defaults")).settings.first()
            assertEquals(AppSettings(), settings)
            assertEquals(ThemeMode.SYSTEM, settings.theme)
            assertEquals(ShareInMode.QUICK, settings.shareInMode)
            assertEquals(false, settings.previewExpanded)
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
            }
            firstScope.cancel() // DataStore singleton rule: cancel before recreating on the same file
            val recreated = SettingsRepository(dataStore("persist")).settings.first()
            assertEquals(ThemeMode.DARK, recreated.theme)
            assertEquals(ShareInMode.REVIEW, recreated.shareInMode)
            assertEquals(true, recreated.previewExpanded)
        }
}
