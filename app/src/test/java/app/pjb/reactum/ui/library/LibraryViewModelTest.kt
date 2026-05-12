package app.pjb.reactum.ui.library

import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.prefs.ViewMode
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var repository: ImageRepository
    private lateinit var prefs: AppPrefs
    private lateinit var viewModel: LibraryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        repository = mockk()
        prefs = mockk()

        val images = listOf(
            ImageWithTags(
                Image(
                    id = 1L,
                    fileName = "test.jpg",
                    displayName = "Test",
                    importedAt = System.currentTimeMillis(),
                    sortOrder = 0,
                    width = 100,
                    height = 100,
                    mimeType = "image/jpeg",
                ),
                emptyList(),
            ),
        )

        coEvery { repository.observeAll() } returns flowOf(images)
        coEvery { repository.getTags() } returns emptyList()
        every { prefs.viewMode } returns flowOf(ViewMode.Grid)
        every { prefs.lastTagFilter } returns flowOf(emptySet())
        every { prefs.defaultTagId } returns flowOf(null)

        viewModel = LibraryViewModel(repository, prefs)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `viewMode flows from prefs`() {
        assertEquals(ViewMode.Grid, viewModel.viewMode.value)
    }

    @Test
    fun `selectedTagIds flows from prefs`() {
        assertEquals(emptySet<Long>(), viewModel.selectedTagIds.value)
    }

    @Test
    fun `tags are empty when no tags in repository`() {
        assertTrue(viewModel.tags.value.isEmpty())
    }

    @Test
    fun `selection state has empty selectedIds initially`() {
        assertEquals(emptySet<Long>(), viewModel.selection.value.selectedIds)
    }
}
