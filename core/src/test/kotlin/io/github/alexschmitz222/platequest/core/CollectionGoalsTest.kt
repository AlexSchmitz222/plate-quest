// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollectionGoalsTest {
    private val regions = listOf(
        Region("B", "Berlin", states = listOf("Berlin")),
        Region("M", "München", states = listOf("Bayern")),
        Region("MB", "Miesbach", states = listOf("Bayern")),
        Region("0-1", "Diplomaten", states = listOf("Berlin"), special = true),
    )
    private val de = Country("DE", "Deutschland", regions)

    @Test
    fun `short codes and states count regular codes only`() {
        val atlas = Atlas().mark(de, regions[0], 1L)
        val goals = CollectionGoals.all(atlas, listOf(de))
        val short = goals.single { it.kind == GoalKind.SHORT_CODES }
        assertEquals(1 to 2, short.found to short.total)
        val berlin = goals.single { it.state == "Berlin" }
        assertTrue(berlin.complete)
        val bayern = goals.single { it.state == "Bayern" }
        assertEquals(0 to 2, bayern.found to bayern.total)
    }
}
