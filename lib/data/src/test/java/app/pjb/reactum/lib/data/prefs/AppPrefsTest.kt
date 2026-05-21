package app.pjb.reactum.lib.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.pjb.reactum.source.api.ThemeMode
import app.pjb.reactum.source.api.ViewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AppPrefsTest {

    private lateinit var dataStore: DataStore<Preferences>
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = RuntimeEnvironment.getApplication() as Context
        dataStore = PreferenceDataStoreFactory.create {
            preferencesDataStoreFile(context, "test_settings")
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `themeMode defaults to System when not set`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        assertEquals(ThemeMode.System, prefs.themeMode.first())
    }

    @Test
    fun `setThemeMode saves and reads Light mode`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setThemeMode(ThemeMode.Light)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(ThemeMode.Light, prefs.themeMode.first())
    }

    @Test
    fun `setThemeMode saves and reads Dark mode`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setThemeMode(ThemeMode.Dark)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(ThemeMode.Dark, prefs.themeMode.first())
    }

    @Test
    fun `setThemeMode saves and reads System mode`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setThemeMode(ThemeMode.System)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(ThemeMode.System, prefs.themeMode.first())
    }

    @Test
    fun `viewMode defaults to Grid when not set`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        assertEquals(ViewMode.Grid, prefs.viewMode.first())
    }

    @Test
    fun `setViewMode saves and reads List mode`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setViewMode(ViewMode.List)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(ViewMode.List, prefs.viewMode.first())
    }

    @Test
    fun `defaultTagId defaults to null when not set`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        assertNull(prefs.defaultTagId.first())
    }

    @Test
    fun `setDefaultTagId saves and reads tag id`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setDefaultTagId(42L)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(42L, prefs.defaultTagId.first())
    }

    @Test
    fun `setDefaultTagId with null removes the value`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setDefaultTagId(42L)
        prefs.setDefaultTagId(null)
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(prefs.defaultTagId.first())
    }

    @Test
    fun `lastTagFilter defaults to empty set when not set`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        assertEquals(emptySet<Long>(), prefs.lastTagFilter.first())
    }

    @Test
    fun `setLastTagFilter saves and reads single tag id`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setLastTagFilter(setOf(1L))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(setOf(1L), prefs.lastTagFilter.first())
    }

    @Test
    fun `setLastTagFilter saves and reads multiple tag ids`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setLastTagFilter(setOf(1L, 2L, 3L, 100L))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(setOf(1L, 2L, 3L, 100L), prefs.lastTagFilter.first())
    }

    @Test
    fun `setLastTagFilter with empty set removes the value`() = runTest(testDispatcher) {
        val prefs = AppPrefs(dataStore)
        prefs.setLastTagFilter(setOf(1L, 2L))
        prefs.setLastTagFilter(emptySet())
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(emptySet<Long>(), prefs.lastTagFilter.first())
    }

    @Test
    fun `parseThemeMode handles unknown string by defaulting to System`() {
        assertEquals(ThemeMode.System, parseThemeMode("unknown_mode"))
    }

    @Test
    fun `parseViewMode handles unknown string by defaulting to Grid`() {
        assertEquals(ViewMode.Grid, parseViewMode("unknown_mode"))
    }

    @Test
    fun `parseThemeMode parses all valid modes`() {
        assertEquals(ThemeMode.Light, parseThemeMode("light"))
        assertEquals(ThemeMode.System, parseThemeMode("system"))
        assertEquals(ThemeMode.Dark, parseThemeMode("dark"))
    }

    @Test
    fun `parseViewMode parses all valid modes`() {
        assertEquals(ViewMode.Grid, parseViewMode("grid"))
        assertEquals(ViewMode.List, parseViewMode("list"))
    }
}
