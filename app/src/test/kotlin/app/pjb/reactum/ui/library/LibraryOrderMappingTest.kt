package app.pjb.reactum.ui.library

import app.pjb.reactum.data.db.ImageEntity
import app.pjb.reactum.data.db.ImageEntityWithTags
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-JVM coverage for the drag working-order mapping (2026-12-29 oscillation fix):
 * crossing application, global-order splicing for filtered views, and the render gate that
 * keeps Room order emissions from fighting an in-progress drag.
 */
class LibraryOrderMappingTest {
    private fun row(
        id: Long,
        name: String,
    ) = ImageEntityWithTags(
        image =
            ImageEntity(
                id = id,
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 1L,
                position = id.toInt(),
                createdAt = 0L,
                updatedAt = 0L,
            ),
        tagsCsv = null,
    )

    @Test
    fun movedOrderAppliesCrossingAndGuardsBounds() {
        assertEquals(listOf(2L, 1L, 3L), LibraryViewModel.movedOrder(listOf(1L, 2L, 3L), 0, 1))
        assertEquals(listOf(2L, 3L, 1L), LibraryViewModel.movedOrder(listOf(1L, 2L, 3L), 0, 2))
        // Same index / out-of-range crossing: no-op (stale callbacks must not crash).
        assertEquals(listOf(1L, 2L), LibraryViewModel.movedOrder(listOf(1L, 2L), 1, 1))
        assertEquals(listOf(1L, 2L), LibraryViewModel.movedOrder(listOf(1L, 2L), 0, 5))
    }

    @Test
    fun applyWorkingOrderGatesRoomOrderAndKeepsConcurrentChanges() {
        val images = listOf(row(1, "a"), row(2, "b"), row(3, "c"))
        // Not dragging: identity.
        assertEquals(images, LibraryViewModel.applyWorkingOrder(images, null))
        // Dragging: the working order wins over the Room order.
        val reordered = LibraryViewModel.applyWorkingOrder(images, listOf(3L, 1L, 2L))
        assertEquals(listOf("c", "a", "b"), reordered.map { it.image.name })
        // Imported mid-drag (not in the working snapshot) stays appended.
        val withNew = LibraryViewModel.applyWorkingOrder(images + row(4, "d"), listOf(2L, 1L, 3L))
        assertEquals(listOf("b", "a", "c", "d"), withNew.map { it.image.name })
        // Deleted mid-drag drops out (working order b, a, c → a, c).
        val withDeleted = LibraryViewModel.applyWorkingOrder(listOf(row(1, "a"), row(3, "c")), listOf(2L, 1L, 3L))
        assertEquals(listOf("a", "c"), withDeleted.map { it.image.name })
    }

    @Test
    fun applyDisplayOrderMapsFilteredViewsOntoGlobalOrder() {
        val full = listOf(1L, 2L, 3L, 4L)
        // Unfiltered view: display == full → identity.
        assertEquals(full, LibraryViewModel.applyDisplayOrder(full, 1L, full))
        // Filtered view: subset [3,1] anchored at the pre-drag display first (1) → [3,1,2,4].
        assertEquals(listOf(3L, 1L, 2L, 4L), LibraryViewModel.applyDisplayOrder(listOf(3L, 1L), 1L, full))
        // Anchor deleted mid-drag → splice falls back to position 0.
        assertEquals(listOf(3L, 1L, 2L, 4L), LibraryViewModel.applyDisplayOrder(listOf(3L, 1L), 99L, full))
    }
}
