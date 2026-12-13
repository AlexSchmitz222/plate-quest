// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AtlasTest {
    private val m = Region("M", "München")
    private val mb = Region("MB", "Miesbach")
    private val de = Country("DE", "Germany", listOf(m, mb))
    private val nl = Country("NL", "Netherlands", emptyList())

    @Test fun `empty collection has no progress`() = assertEquals(Progress(0, 2), Atlas().progress(de))

    @Test fun `marking counts once per region`() {
        val c = Atlas().mark(de, m, 10).mark(de, m, 20)
        assertEquals(Progress(1, 2), c.progress(de))
        assertEquals(Sighting("DE", "M", 10, 2), c.all.single())
    }

    @Test fun `complete when all found`() {
        val c = Atlas().mark(de, m, 1).mark(de, mb, 2)
        assertTrue(c.progress(de).complete)
        assertEquals(1.0, c.progress(de).fraction)
        assertEquals(emptyList(), c.missing(de))
    }

    @Test fun `missing lists the rest in pack order`() =
        assertEquals(listOf(mb), Atlas().mark(de, m, 1).missing(de))

    @Test fun `country without regions is one item`() {
        assertEquals(Progress(0, 1), Atlas().progress(nl))
        assertEquals(Progress(1, 1), Atlas().markCountry(nl, 1).progress(nl))
    }

    @Test fun `unmark removes the sighting`() {
        val c = Atlas().mark(de, m, 1).unmark("DE", "M")
        assertFalse(c.isFound("DE", "M"))
    }

    @Test fun `foreign region is rejected`() {
        assertFailsWith<IllegalArgumentException> { Atlas().mark(de, Region("B", "Berlin"), 1) }
        assertFailsWith<IllegalArgumentException> { Atlas().markCountry(de, 1) }
    }

    @Test fun `collection is immutable`() {
        val empty = Atlas()
        empty.mark(de, m, 1)
        assertTrue(empty.all.isEmpty())
    }

    @Test fun `of restores sightings`() {
        val c = Atlas.of(listOf(Sighting("DE", "MB", 5, 3)))
        assertTrue(c.isFound("DE", "MB"))
    }
}
