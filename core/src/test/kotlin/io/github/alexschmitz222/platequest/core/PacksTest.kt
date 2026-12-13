// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Structural checks of every shipped pack (built by `tools/packs/build_*.py`). */
class PacksTest {
    private fun load(name: String) = CountryPack.parse(File("../app/src/main/assets/packs/$name.json").readText())
    private val packs = listOf("de", "at", "ch", "fr").associateWith(::load)

    @Test fun `every pack states source and licence and has unique codes`() {
        for ((name, pack) in packs) {
            assertTrue(pack.source.isNotBlank() && pack.license.startsWith("CC-BY-NC-4.0"), name)
            assertEquals(pack.regions.size, pack.regions.map { it.code }.toSet().size, name)
            assertTrue(pack.regions.none { it.name.isBlank() }, name)
        }
    }

    @Test fun `austria and france name a state or region for every code`() {
        for (name in listOf("at", "fr")) assertTrue(packs.getValue(name).regions.all { it.states.isNotEmpty() }, name)
    }

    @Test fun `austria`() {
        val at = packs.getValue("at")
        assertEquals("Niederösterreich", at.regions.single { it.code == "AM" }.stateLabel)
        assertEquals(98, at.regions.count { !it.special })
        assertEquals(setOf("A", "BH", "CD", "WD"), at.regions.filter { it.special && it.code in setOf("A", "BH", "CD", "WD") }.map { it.code }.toSet())
        assertEquals("Wien", at.regions.single { it.code == "W" }.name)
        assertEquals("Bad Aussee", at.regions.single { it.code == "BA" }.name.substringBefore(","))
    }

    @Test fun `switzerland has the 26 cantons`() {
        val ch = packs.getValue("ch")
        assertEquals(26, ch.regions.size)
        assertTrue(ch.regions.all { it.code.length == 2 })
        assertEquals("Zürich", ch.regions.single { it.code == "ZH" }.name)
    }

    @Test fun `france has 101 departements`() {
        val fr = packs.getValue("fr")
        assertEquals(101, fr.regions.size)
        assertEquals(setOf("2A", "2B", "971", "972", "973", "974", "976"),
            fr.regions.map { it.code }.filter { !it.all(Char::isDigit) || it.length == 3 }.toSet())
        assertEquals("Paris", fr.regions.single { it.code == "75" }.name)
    }

    @Test fun `netherlands and belgium are collected as a whole`() {
        for (name in listOf("nl", "be")) {
            val country = load(name).toCountry("de")
            assertEquals(false, country.hasRegions, name)
            val atlas = Atlas().markCountry(country, 1)
            assertEquals(Progress(1, 1), atlas.progress(country), name)
        }
        assertEquals("Niederlande", load("nl").displayName("de"))
        assertEquals("Belgium", load("be").displayName("en"))
    }

    @Test fun `codes overlap between countries, so parsers are per country`() {
        val shared = packs.getValue("de").regions.map { it.code }.toSet() intersect
            packs.getValue("ch").regions.map { it.code }.toSet()
        assertTrue("BE" in shared)
    }

    @Test fun `every country explains its plates in every language`() {
        for (name in listOf("de", "at", "ch", "fr", "nl", "be")) {
            val pack = load(name)
            for (language in listOf("en", "de")) {
                assertTrue(pack.descriptions[language].orEmpty().length > 80, "$name $language")
                assertEquals(pack.descriptions[language], pack.toCountry(language).description, "$name $language")
            }
        }
    }
}
