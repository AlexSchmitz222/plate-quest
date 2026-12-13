// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CountryPackTest {
    private val de = """{"code":"DE","name":{"en":"Germany","de":"Deutschland"},"source":"test","license":"CC0-1.0",
        "regions":[{"code":"MB","name":"Miesbach"},{"code":"GÜ","name":"Güstrow"}]}"""

    @Test fun `parses a pack`() {
        val pack = CountryPack.parse(de)
        assertEquals("Deutschland", pack.displayName("de"))
        assertEquals("Germany", pack.displayName("fr"))
        assertEquals(listOf(Region("MB", "Miesbach"), Region("GÜ", "Güstrow")), pack.toCountry("en").regions)
    }

    @Test fun `country without regions`() {
        val nl = CountryPack.parse("""{"code":"NL","name":{"en":"Netherlands"},"source":"s","license":"l"}""")
        assertTrue(!nl.toCountry("en").hasRegions)
    }

    @Test fun `rejects incomplete or duplicate data`() {
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"DE"}""") }
        assertFailsWith<JsonException> { CountryPack.parse(de.replace("GÜ", "MB")) }
        assertFailsWith<JsonException> { CountryPack.parse(de.replace("\"license\":\"CC0-1.0\",", "")) }
    }

    @Test fun `parsed pack feeds the parser`() {
        val parser = PlateParser(CountryPack.parse(de).regions)
        assertEquals(Region("MB", "Miesbach"), (parser.parse("MB AB 12") as ParseResult.Match).region)
    }

    @Test fun `state and origin are read and optional`() {
        val pack = CountryPack.parse("""{"code":"DE","name":{"en":"Germany"},"source":"s","license":"l","regions":[
            {"code":"KÖT","name":"Anhalt-Bitterfeld","state":"Sachsen-Anhalt","origin":"Köthen"},
            {"code":"MB","name":"Miesbach"}]}""")
        val (koet, mb) = pack.regions
        assertEquals("Sachsen-Anhalt", koet.stateLabel)
        assertEquals("Köthen", koet.origin)
        assertEquals(null, mb.stateLabel)
        assertEquals(null, mb.origin)
    }

    @Test fun `highlight marks the code letters in the origin`() {
        assertEquals(listOf(0, 1, 2), Region("KÖT", "x", origin = "Köthen").originHighlight())
        assertEquals(listOf(0, 3, 4), Region("SLE", "x", origin = "Schleiden").originHighlight())
        assertEquals(listOf(0, 1, 2), Region("HAS", "x", origin = "Haßfurt").originHighlight())
        assertEquals(emptyList(), Region("SLE", "x", origin = "Köthen").originHighlight())
        assertEquals(emptyList(), Region("SLE", "x").originHighlight())
    }

    @Test fun `a code can list several states`() {
        val pack = CountryPack.parse("""{"code":"DE","name":{"en":"Germany"},"source":"s","license":"l","regions":[
            {"code":"BK","name":"Börde","states":["Baden-Württemberg","Sachsen-Anhalt"]},
            {"code":"M","name":"München","state":"Bayern"},{"code":"Z","name":"Zeta","states":[]}]}""")
        val bk = pack.regions.single { it.code == "BK" }
        assertEquals(listOf("Baden-Württemberg", "Sachsen-Anhalt"), bk.states)
        assertEquals("Baden-Württemberg / Sachsen-Anhalt", bk.stateLabel)
        assertEquals(listOf("Bayern"), pack.regions.single { it.code == "M" }.states)
        assertEquals(null, pack.regions.single { it.code == "Z" }.stateLabel)
    }
}
