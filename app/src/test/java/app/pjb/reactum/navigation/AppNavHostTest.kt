package app.pjb.reactum.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class AppNavHostTest : KoinTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockRepository: ImageRepository = mockk()
    private val mockPrefs: AppPrefs = mockk()

    private val testModule = module {
        single { LibraryViewModel(mockRepository, mockPrefs) }
        single { TagViewModel(mockRepository) }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun appNavHost_doesNotCrashOnStartup() {
        composeRule.setContent {
            AppNavHost()
        }
        // If we reach here without exception, the test passes.
    }
}
