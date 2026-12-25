// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlateFormatTest {
    @Test fun `letters, digits and counts`() {
        val belgian = PlateFormat("#-@@@-###")
        assertTrue(belgian.matches("1-ABC-123"))
        assertFalse(belgian.matches("1-AB-123"))
        assertFalse(belgian.matches("A-ABC-123"))
        val finnish = PlateFormat("@{2,3}-#{1,3}")
        assertTrue(finnish.matches("AB-1") && finnish.matches("ABC-123"))
        assertFalse(finnish.matches("ABCD-123") || finnish.matches("ABC-1234"))
    }

    @Test fun `separators are loose and case does not matter`() {
        val belgian = PlateFormat("#-@@@-###")
        listOf("1ABC123", "1 abc 123", "1.ABC.123", " 1 - ABC - 123 ").forEach { assertTrue(belgian.matches(it), it) }
        assertFalse(belgian.matches("1A BC123"))
        // Separators in only some of the places do not count: "AB 1234" is no Dutch "AB-12-34".
        assertFalse(belgian.matches("1 ABC123"))
        assertFalse(PlateFormat("@@-##-##").matches("AB 1234"))
    }

    @Test fun `other characters stand for themselves`() {
        val aland = PlateFormat("ÅL #####")
        assertTrue(aland.matches("ÅL 12345") && aland.matches("ål12345"))
        assertFalse(aland.matches("AL 12345"))
    }

    @Test fun `letters run together are split only into a plate written like the country's`() {
        val austria = ShippedAssets.packs.getValue("at").parser("de", ShippedAssets.texts)
        assertTrue(austria.parse("AB-123-CD") is ParseResult.NotFound, "AB is no Austrian code, and A with the series B is no Austrian plate")
        assertEquals("KB", (austria.parse("KB 123 CD") as ParseResult.Match).region.code)
        assertEquals("W", (austria.parse("WAB 1") as ParseResult.Match).region.code) // a personalised plate: W AB 1
        val germany = ShippedAssets.packs.getValue("de").parser("de", ShippedAssets.texts)
        assertEquals("M", (germany.parse("MXY 123") as ParseResult.Match).region.code)
    }

    @Test fun `broken patterns are refused`() {
        listOf("@{2", "{2}", "@{a}", "CD").forEach { assertFailsWith<JsonException>(it) { PlateFormat(it) } }
    }

    @Test fun `every shipped country has formats with a source, and its sample plate fits one of them`() {
        for ((code, pack) in ShippedAssets.packs) {
            assertTrue(pack.formats.isNotEmpty(), "$code has no formats")
            assertTrue(pack.formatSources.isNotEmpty(), "$code formats without a source")
            val plate = pack.plate ?: continue
            val sample = plate.parts.filter { it.text.isNotEmpty() }.joinToString("") { (if (it.joined) "" else " ") + it.text }.trim()
            assertTrue(pack.toCountry("en").matchesFormat(sample), "$code: \"$sample\" fits none of ${pack.formats}")
        }
    }

    @Test fun `typed plates point to the countries written that way`() {
        fun matching(plate: String) = ShippedAssets.packs.values.filter { it.toCountry("en").matchesFormat(plate) }.map { it.code }.sorted()
        assertEquals(listOf("BE"), matching("1-ABC-123"))
        assertEquals(listOf("ES"), matching("1234 BCD"))
        assertEquals(listOf("DK"), matching("AB 12 345"))
        assertEquals(listOf("AT", "FR", "IT", "SI", "SK"), matching("AB-123-CD"))
    }
}

class FormatSearchTest {
    private val countries = ShippedAssets.packs.values.map { it.toCountry("de", ShippedAssets.texts) }
    private fun country(code: String) = countries.first { it.code == code }

    @Test fun `a belgian plate is not read as a czech code`() {
        assertFalse(FormatSearch.mayRead(country("CZ"), "1-ABC-123", countries))
        assertTrue(FormatSearch.mayRead(country("CZ"), "1A2 3456", countries))
        // Codes and places, and plates typed only in part, are read as before.
        assertTrue(FormatSearch.mayRead(country("CZ"), "A", countries))
        assertTrue(FormatSearch.mayRead(country("DE"), "M AB 12", countries))
    }

    @Test fun `countries come selected first, then home, then by name, without those already offered`() {
        assertEquals(listOf("IT", "AT", "FR", "SK", "SI"), FormatSearch.countries("AB-123-CD", countries, selected = "IT", home = "AT").map { it.code })
        assertEquals(listOf("FR", "IT", "SK", "SI"), FormatSearch.countries("AB-123-CD", countries, selected = "DE", home = "FR", except = setOf("AT")).map { it.code })
        assertEquals(emptyList(), FormatSearch.countries(" ", countries, null, null))
    }
}
