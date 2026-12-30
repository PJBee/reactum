package app.pjb.reactum.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRevealLogicTest {
    @Test
    fun `no tap never counts as user-initiated`() {
        assertFalse(isRecentTap(null, nowUptimeMillis = 5_000L))
    }

    @Test
    fun `tap within the window counts`() {
        assertTrue(isRecentTap(tapUptimeMillis = 5_000L, nowUptimeMillis = 5_699L))
        assertTrue(isRecentTap(tapUptimeMillis = 5_000L, nowUptimeMillis = 5_000L + TAP_WINDOW_MS))
    }

    @Test
    fun `tap older than the window does not count`() {
        assertFalse(isRecentTap(tapUptimeMillis = 5_000L, nowUptimeMillis = 5_000L + TAP_WINDOW_MS + 1L))
    }

    @Test
    fun `tap from the future does not count`() {
        assertFalse(isRecentTap(tapUptimeMillis = 5_001L, nowUptimeMillis = 5_000L))
    }

    @Test
    fun `centered reach is the half diagonal`() {
        val reach = farthestCornerRadius(Offset(50f, 50f), Size(100f, 100f))
        assertEquals(70.71068f, reach, 0.001f)
    }

    @Test
    fun `reach from a corner is the full diagonal`() {
        val reach = farthestCornerRadius(Offset.Zero, Size(100f, 100f))
        assertEquals(141.42136f, reach, 0.001f)
    }

    @Test
    fun `reach picks the farthest of four corners`() {
        // Near the top-left corner: the bottom-right corner dominates.
        val reach = farthestCornerRadius(Offset(10f, 10f), Size(100f, 80f))
        assertEquals(114.01754f, reach, 0.001f)
    }
}
