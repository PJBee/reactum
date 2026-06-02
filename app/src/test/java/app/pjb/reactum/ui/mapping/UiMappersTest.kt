// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.mapping

import android.net.Uri
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.store.ImageFileStore
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class UiMappersTest {

    private lateinit var mockFileStore: ImageFileStore

    @Before
    fun setUp() {
        mockFileStore = mockk<ImageFileStore>().apply {
            every { providerUriFor(any<String>()) } returns Uri.parse("content://app.pjb.reactum.fileprovider/stub.jpg")
        }
    }

    @Test
    fun `Tag toUiModel maps id and name`() {
        val tag = Tag(id = 42L, name = "vacation")
        val model = tag.toUiModel()

        assertEquals(42L, model.id)
        assertEquals("vacation", model.name)
    }

    @Test
    fun `Tag toUiModel with null color still maps`() {
        val tag = Tag(id = 1L, name = "test", color = null)
        val model = tag.toUiModel()

        assertEquals(1L, model.id)
        assertEquals("test", model.name)
    }

    @Test
    fun `Tag toUiModel sets isSmart false for user tag`() {
        val tag = Tag(id = 1L, name = "user-tag", type = "user")
        val model = tag.toUiModel()

        assertEquals(false, model.isSmart)
    }

    @Test
    fun `Tag toUiModel sets isSmart true for smart tag`() {
        val tag = SmartTag.ALL.tag
        val model = tag.toUiModel()

        assertEquals(true, model.isSmart)
    }

    @Test
    fun `ImageWithTags toUiModel maps all image fields`() {
        val image = Image(
            id = 1L,
            fileName = "abc-123.jpg",
            displayName = "My Photo",
            importedAt = 1000L,
            sortOrder = 5,
            width = 1920,
            height = 1080,
            mimeType = "image/jpeg",
        )
        val iwts = ImageWithTags(image, emptyList())
        val model = iwts.toUiModel(mockFileStore)

        assertEquals(1L, model.id)
        assertEquals("abc-123.jpg", model.fileName)
        assertEquals("My Photo", model.displayName)
        assertEquals(5, model.sortOrder)
        assertEquals("content", model.previewUri?.scheme)
        assertEquals("app.pjb.reactum.fileprovider", model.previewUri?.authority)
    }

    @Test
    fun `ImageWithTags toUiModel maps tags`() {
        val tag1 = Tag(id = 10L, name = "tag1")
        val tag2 = Tag(id = 20L, name = "tag2")
        val image = Image(
            id = 1L, fileName = "x.jpg", displayName = "X",
            importedAt = 0L, sortOrder = 0,
            width = 100, height = 100, mimeType = "image/jpeg",
        )
        val iwts = ImageWithTags(image, listOf(tag1, tag2))
        val model = iwts.toUiModel(mockFileStore)

        assertEquals(2, model.tags.size)
        assertEquals(TagUiModel(10L, "tag1", false), model.tags[0])
        assertEquals(TagUiModel(20L, "tag2", false), model.tags[1])
    }

    @Test
    fun `ImageWithTags toUiModel with no tags returns empty list`() {
        val image = Image(
            id = 1L, fileName = "x.jpg", displayName = "X",
            importedAt = 0L, sortOrder = 0,
            width = 100, height = 100, mimeType = "image/jpeg",
        )
        val iwts = ImageWithTags(image, emptyList())
        val model = iwts.toUiModel(mockFileStore)

        assertEquals(0, model.tags.size)
    }

    @Test
    fun `Tag toUiModel is identity for name`() {
        val tag = Tag(id = 1L, name = "a very long tag name with spaces")
        val model = tag.toUiModel()

        assertEquals(tag.name, model.name)
    }

    @Test
    fun `ImageWithTags toUiModel maps width and height`() {
        val image = Image(
            id = 1L,
            fileName = "test.jpg",
            displayName = "Test",
            importedAt = 0L,
            sortOrder = 0,
            width = 800,
            height = 600,
            mimeType = "image/jpeg",
        )
        val iwts = ImageWithTags(image, emptyList())
        val model = iwts.toUiModel(mockFileStore)

        assertEquals(800, model.width)
        assertEquals(600, model.height)
    }
}
