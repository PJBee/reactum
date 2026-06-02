// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.grid

import kotlin.test.assertEquals
import org.junit.Test

class AspectRatioTest {

    @Test
    fun aspectRatioFor_100x200_returns0_5() {
        assertEquals(0.5f, aspectRatioFor(100, 200))
    }

    @Test
    fun aspectRatioFor_200x100_returns2_0() {
        assertEquals(2.0f, aspectRatioFor(200, 100))
    }

    @Test
    fun aspectRatioFor_0x0_returns1_0() {
        assertEquals(1.0f, aspectRatioFor(0, 0))
    }

    @Test
    fun aspectRatioFor_100x0_returns1_0() {
        assertEquals(1.0f, aspectRatioFor(100, 0))
    }
}
