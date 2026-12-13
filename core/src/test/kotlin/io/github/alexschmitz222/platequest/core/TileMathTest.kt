// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TileMathTest {
    @Test fun `berlin at zoom 10 lies in the known tile`() {
        // OpenStreetMap wiki example: Berlin (52.52, 13.405) is tile 550/335 at zoom 10.
        val p = TileMath.tileOf(52.52, 13.405, 10)
        assertEquals(550, p.tileX)
        assertEquals(335, p.tileY)
    }

    @Test fun `origin of the grid`() {
        val p = TileMath.tileOf(0.0, 0.0, 1)
        assertEquals(1.0, p.x, 1e-9)
        assertEquals(1.0, p.y, 1e-9)
    }

    @Test fun `tiles wrap around the globe and the poles are clamped`() {
        assertEquals(3, TileMath.wrapX(-1, 2))
        assertEquals(0, TileMath.wrapX(4, 2))
        assertTrue(TileMath.tileOf(90.0, 0.0, 3).y >= 0.0)
    }
}
