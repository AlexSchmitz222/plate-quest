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
}
