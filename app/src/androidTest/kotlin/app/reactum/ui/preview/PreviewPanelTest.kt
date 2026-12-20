package app.reactum.ui.preview

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.reactum.MainActivity
import app.reactum.data.db.ImageEntity
import app.reactum.data.db.LibraryDatabase
import app.reactum.data.prefs.SettingsRepository
import app.reactum.data.prefs.settingsDataStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreviewPanelTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    @org.junit.Before
    fun skipOnboarding() = app.reactum.ui.SkipOnboarding.apply()


    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    // App's real DB file (ShareReceiveTest pattern): preview reads through the app Koin graph.
    private val db: LibraryDatabase by lazy {
        Room.databaseBuilder(context, LibraryDatabase::class.java, "reactum.db").build()
    }

    @Before
    fun setUp() {
        runBlocking {
            SettingsRepository(context.settingsDataStore).setPreviewExpanded(false)
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            SettingsRepository(context.settingsDataStore).setPreviewExpanded(false)
        }
    }

    private fun seed(name: String, position: Int) = runBlocking {
        db.imageDao().insert(
            ImageEntity(
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 1L,
                position = position,
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
    }

    private fun collapseIfOpen() {
        runBlocking {
            SettingsRepository(context.settingsDataStore).setPreviewExpanded(false)
        }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    @Test
    fun handleBarVisibleWhenCollapsed() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar")).assertExists()
        assertTrue(runCatching { rule.onNode(hasTestTag("preview-panel")).assertExists() }.isFailure)
    }

    @Test
    fun tapExpandsPanelRenderingLibraryImages() {
        collapseIfOpen()
        seed("alpha.png", 1)
        seed("beta.png", 2)
        rule.waitForIdle()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        rule.onNodeWithContentDescription("alpha.png").assertExists()
        rule.onNodeWithContentDescription("beta.png").assertExists()
    }

    @Test
    fun backCollapsesPanelBeforeExitingScreen() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        device.pressBack()
        rule.waitForIdle()
        assertTrue(runCatching { rule.onNode(hasTestTag("preview-panel")).assertExists() }.isFailure)
        rule.onNode(hasTestTag("handle-bar")).assertExists()
    }

    @Test
    fun expandedStateSurvivesActivityRecreation() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        rule.activityRule.scenario.recreate()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
    }
}