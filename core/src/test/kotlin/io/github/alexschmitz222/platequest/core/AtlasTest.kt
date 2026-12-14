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
        assertEquals(Sighting("DE", "M", 10, 2, 20), c.all.single())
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

    @Test fun `restore puts a removed sighting back unchanged`() {
        val note = Atlas().mark(de, m, 1).mark(de, m, 5).setNote("DE", "M", "A9")
        val gone = note.unmark("DE", "M")
        assertEquals(note.sighting("DE", "M"), gone.restore(note.sighting("DE", "M")!!).sighting("DE", "M"))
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

class AtlasRetiredTest {
    private val m = Region("M", "München")
    private val al = Region("AL", "Altena", retired = true)
    private val de = Country("DE", "Germany", listOf(m, al))

    @Test fun `retired codes are bonus, not part of the total`() {
        val atlas = Atlas().mark(de, al, 1)
        assertEquals(Progress(0, 1, 1), atlas.progress(de))
        assertEquals(Progress(1, 1, 1), atlas.mark(de, m, 2).progress(de))
    }

    @Test fun `retired codes are never missing`() = assertEquals(listOf(m), Atlas().missing(de))

    @Test fun `complete ignores the bonus`() = assertTrue(Atlas().mark(de, m, 1).progress(de).complete)
}

class AtlasSpecialTest {
    private val m = Region("M", "München")
    private val y = Region("Y", "Bundeswehr", special = true)
    private val de = Country("DE", "Germany", listOf(m, y))

    @Test fun `special codes are bonus, not part of the total`() {
        assertEquals(Progress(0, 1, 1), Atlas().mark(de, y, 1).progress(de))
        assertEquals(listOf(m), Atlas().missing(de))
    }
}

class AtlasMergeTest {
    private val m = Region("M", "München")
    private val mb = Region("MB", "Miesbach")
    private val de = Country("DE", "Germany", listOf(m, mb))

    @Test fun `merge keeps everything, the earlier date and the higher count`() {
        val a = Atlas().mark(de, m, 100).mark(de, m, 200)
        val b = Atlas().mark(de, m, 50).mark(de, mb, 300)
        val merged = a.merge(b)
        assertEquals(Progress(2, 2), merged.progress(de))
        val sighting = merged.all.single { it.regionCode == "M" }
        assertEquals(50L, sighting.firstSeenMillis)
        assertEquals(2, sighting.count)
    }
}

class AtlasNoteTest {
    private val m = Region("M", "München")
    private val de = Country("DE", "Germany", listOf(m))

    @Test fun `note is kept, trimmed and cleared when blank`() {
        val a = Atlas().mark(de, m, 1).setNote("DE", "M", "  A8 near Munich ")
        assertEquals("A8 near Munich", a.sighting("DE", "M")?.note)
        assertEquals("", a.setNote("DE", "M", "  ").sighting("DE", "M")?.note)
    }

    @Test fun `note of a region that is not found is ignored`() =
        assertEquals(null, Atlas().setNote("DE", "M", "x").sighting("DE", "M"))

    @Test fun `export keeps last seen and note, old exports still load`() {
        val a = Atlas().mark(de, m, 5).mark(de, m, 9).setNote("DE", "M", "Autobahn")
        assertEquals(a.all, AtlasExport.import(AtlasExport.export(a)).all)
        val old = """{"format":"plate-quest-atlas","version":1,"sightings":[{"country":"DE","region":"M","firstSeen":5,"count":2}]}"""
        assertEquals(Sighting("DE", "M", 5, 2, 5, ""), AtlasExport.import(old).all.single())
    }

    @Test fun `merge keeps the latest sighting and any note`() {
        val a = Atlas().mark(de, m, 5)
        val b = Atlas().mark(de, m, 50).setNote("DE", "M", "hello")
        val s = a.merge(b).sighting("DE", "M")!!
        assertEquals(50L, s.lastSeenMillis); assertEquals("hello", s.note)
    }
}

class AtlasLocationTest {
    private val m = Region("M", "München")
    private val de = Country("DE", "Germany", listOf(m))

    @Test fun `location is stored, exported and cleared`() {
        val a = Atlas().mark(de, m, 1).setLocation("DE", "M", 48.14, 11.58)
        assertEquals(48.14, a.sighting("DE", "M")?.latitude)
        assertEquals(a.all, AtlasExport.import(AtlasExport.export(a)).all)
        assertEquals(false, a.setLocation("DE", "M", null, null).sighting("DE", "M")?.hasLocation)
    }

    @Test fun `finds without location export as before and merge keeps any place`() {
        val plain = Atlas().mark(de, m, 1)
        assertEquals(false, AtlasExport.import(AtlasExport.export(plain)).sighting("DE", "M")?.hasLocation)
        val placed = Atlas().mark(de, m, 2).setLocation("DE", "M", 1.0, 2.0)
        assertEquals(2.0, plain.merge(placed).sighting("DE", "M")?.longitude)
    }
}
