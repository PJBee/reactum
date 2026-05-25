package app.pjb.reactum.ui.mapping

import app.pjb.reactum.lib.compose.model.ImageUiModel
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UiMappersTest {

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
        val model = iwts.toUiModel()

        assertEquals(1L, model.id)
        assertEquals("abc-123.jpg", model.fileName)
        assertEquals("My Photo", model.displayName)
        assertEquals(5, model.sortOrder)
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
        val model = iwts.toUiModel()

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
        val model = iwts.toUiModel()

        assertEquals(0, model.tags.size)
    }

    @Test
    fun `Tag toUiModel is identity for name`() {
        val tag = Tag(id = 1L, name = "a very long tag name with spaces")
        val model = tag.toUiModel()

        assertEquals(tag.name, model.name)
    }
}
