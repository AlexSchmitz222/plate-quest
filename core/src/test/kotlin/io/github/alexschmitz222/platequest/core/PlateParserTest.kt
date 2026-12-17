// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlateParserTest {
    private val b = Region("B", "Berlin")
    private val m = Region("M", "München")
    private val ma = Region("MA", "Mannheim")
    private val mb = Region("MB", "Miesbach")
    private val ab = Region("AB", "Aschaffenburg")
    private val a = Region("A", "Augsburg")
    private val ul = Region("UL", "Ulm")
    private val gue = Region("GÜ", "Güstrow")
    private val mue = Region("MÜ", "Mühldorf am Inn")
    private val hs = Region("HS", "Heinsberg")
    private val parser = PlateParser(listOf(b, m, ma, mb, ab, a, ul, gue, mue, hs))

    private fun match(input: String) = (parser.parse(input) as? ParseResult.Match)?.region

    @Test fun `plate with spaces`() = assertEquals(m, match("M AB 123"))
    @Test fun `plate with dashes and lower case`() = assertEquals(mb, match("mb-xy-1234"))
    @Test fun `code and digits only`() = assertEquals(b, match("B 12"))
    @Test fun `letters heard as separate words are one code`() { assertEquals(mb, match("M B")); assertEquals(ma, match("m a")) }
    @Test fun `a single letter code followed by a series letter and digits stays`() = assertEquals(m, match("M B 123"))
    @Test fun `a place heard slightly wrong is only offered, and only for speech`() {
        assertEquals(null, match("Miesbah"))
        assertEquals(listOf(mb), (parser.parse("Miesbah", fuzzy = true) as ParseResult.Ambiguous).candidates)
    }
    @Test fun `short words are not guessed`() = assertEquals(null, match("Xyzq"))
    @Test fun `code alone`() = assertEquals(mb, match("mb"))
    @Test fun `umlaut codes`() = assertEquals(gue, match("gü ab 1"))
    @Test fun `electric and historic suffix is ignored`() = assertEquals(m, match("M AB 123E"))
    @Test fun `two letter code with series run together`() = assertEquals(mb, match("MB12"))

    @Test fun `run together code is ambiguous`() {
        val result = parser.parse("MAB123")
        assertIs<ParseResult.Ambiguous>(result)
        assertEquals(listOf(m, ma), result.candidates)
    }

    @Test fun `exact code beats run together reading`() = assertEquals(ab, match("AB123"))

    @Test fun `separated first token must be a code`() {
        assertIs<ParseResult.NotFound>(parser.parse("ZZ AB 123"))
    }

    @Test fun `place name`() = assertEquals(m, match("München"))
    @Test fun `place name without umlaut`() = assertEquals(m, match("Munchen"))
    @Test fun `place name with filler word`() = assertEquals(mb, match("Landkreis Miesbach"))
    @Test fun `place name beats code reading`() = assertEquals(ul, match("Ulm"))
    @Test fun `partial place name`() = assertEquals(mue, match("Mühldorf"))
    @Test fun `eszett`() = assertEquals(gue, match("Güstrow"))

    @Test fun `spelled out with german alphabet`() = assertEquals(mb, match("Martha Berta 12"))
    @Test fun `spelled out with nato alphabet`() = assertEquals(hs, match("Hotel Sierra 5"))
    @Test fun `spelled out run together reading`() {
        assertIs<ParseResult.Ambiguous>(parser.parse("Martha Anton Berta 12"))
    }

    @Test fun `spelled out with umlaut word`() = assertEquals(gue, match("Gustav Übermut 3"))

    @Test fun `unknown`() { assertIs<ParseResult.NotFound>(parser.parse("Atlantis")) }
    @Test fun `blank`() { assertIs<ParseResult.NotFound>(parser.parse("  ")) }
    @Test fun `digits only`() { assertIs<ParseResult.NotFound>(parser.parse("123")) }
}

class PlateParserRetiredTest {
    private val eich = Region("EI", "Eichstätt")
    private val old = Region("EIH", "Eichstätt", retired = true)
    private val altena = Region("AL", "Altena", retired = true)
    private val parser = PlateParser(listOf(eich, old, altena))

    @Test fun `retired code is recognised`() =
        assertEquals(altena, (parser.parse("AL AB 12") as ParseResult.Match).region)

    @Test fun `retired place name is found`() =
        assertEquals(altena, (parser.parse("Altena") as ParseResult.Match).region)

    @Test fun `current code beats retired one for the same place name`() =
        assertEquals(eich, (parser.parse("Eichstätt") as ParseResult.Match).region)
}

class PlateParserNumericTest {
    private val paris = Region("75", "Paris")
    private val corse = Region("2A", "Corse-du-Sud")
    private val guyane = Region("973", "Guyane")
    private val parser = PlateParser(listOf(paris, corse, guyane))

    private fun match(input: String) = (parser.parse(input) as? ParseResult.Match)?.region

    @Test fun `number alone`() = assertEquals(paris, match("75"))
    @Test fun `alphanumeric code alone`() = assertEquals(corse, match("2a"))
    @Test fun `three digit code`() = assertEquals(guyane, match("973"))
    @Test fun `old plate ends in the code`() = assertEquals(paris, match("123 ABC 75"))
    @Test fun `place name`() = assertEquals(paris, match("Paris"))
    @Test fun `unknown number`() { assertIs<ParseResult.NotFound>(parser.parse("42")) }

    @Test
    fun `suggestions list places that start with the text before codes read as code plus series`() {
        val k = Region("K", "Köln")
        val kr = Region("KR", "Krefeld")
        val m = Region("M", "München")
        val ma = Region("MA", "Mannheim")
        val mb = Region("MB", "Miesbach")
        val p = PlateParser(listOf(k, kr, m, ma, mb))
        assertEquals(listOf("KR"), p.suggest("KRE").map { it.code })
        assertEquals(listOf("M", "MA", "MB"), p.suggest("M").map { it.code }.take(3))
        assertEquals(listOf("MB"), p.suggest("Mies").map { it.code })
        val alt = PlateParser(listOf(Region("KR", "Krefeld"), Region("SAW", "Altmarkkreis Salzwedel")))
        assertEquals(listOf("KR"), alt.suggest("kre").map { it.code })
        assertEquals(listOf("SAW"), alt.suggest("markkre").map { it.code })
    }

    @Test
    fun `suggestions for a plate with digits follow the parser`() {
        val p = PlateParser(listOf(Region("M", "München"), Region("MB", "Miesbach")))
        assertEquals(listOf("MB"), p.suggest("MB AB 12").map { it.code })
        assertEquals(emptyList<Region>(), p.suggest(""))
    }

    @Test fun `a Czech plate carries the region as its second character`() {
        val p = PlateParser(listOf(Region("A", "Hlavní město Praha"), Region("B", "Jihomoravský kraj")), PlateLayout.SECOND_CHARACTER)
        assertEquals("A", (p.parse("1A2 3456") as ParseResult.Match).region.code)
        assertEquals("B", (p.parse("5B7-1234") as ParseResult.Match).region.code)
        assertEquals("A", (p.parse("1A23456") as ParseResult.Match).region.code) // run together
        assertEquals("B", (p.parse("5 b 7 1234") as ParseResult.Match).region.code) // as speech splits it
        assertEquals("B", (p.parse("B") as ParseResult.Match).region.code)
        assertEquals("A", (p.parse("1AB 1234") as ParseResult.Match).region.code) // two letters since 2009
        // A Belgian plate is no Czech one: three letters after the digit.
        assertTrue(p.parse("1-ABC-123") is ParseResult.NotFound)
        assertTrue(p.parse("1ABC123") is ParseResult.NotFound)
        // the same input in a country with the code at the start finds nothing
        assertTrue(PlateParser(listOf(Region("A", "Augsburg"))).parse("1A2 3456") is ParseResult.NotFound)
    }

    @Test fun `an Irish plate carries the county after the year`() {
        val p = PlateParser(listOf(Region("D", "Dublin"), Region("KY", "Kerry")), PlateLayout.AFTER_NUMBER)
        assertEquals("D", (p.parse("241-D-12345") as ParseResult.Match).region.code)
        assertEquals("KY", (p.parse("08 KY 1234") as ParseResult.Match).region.code)
        assertEquals("D", (p.parse("241D12345") as ParseResult.Match).region.code)
        assertEquals("KY", (p.parse("08ky1234") as ParseResult.Match).region.code)
        assertEquals("KY", (p.parse("Kerry") as ParseResult.Match).region.code)
    }

    @Test fun `the layout is read from the pack`() {
        assertEquals(PlateLayout.AFTER_NUMBER, PlateLayout.of("after-number"))
        assertEquals(PlateLayout.START, PlateLayout.of(null))
    }

    @Test fun `umlauts can be typed as ae, oe and ue`() {
        val parser = PlateParser(listOf(Region("M", "München"), Region("MB", "Miesbach"), Region("KÖ", "Köthen"), Region("SO", "Soest")))
        assertEquals("M", parser.suggest("mue").first().code)
        assertEquals("M", parser.suggest("Muenchen").first().code)
        assertEquals("KÖ", parser.suggest("koethen").first().code)
        assertEquals("SO", parser.suggest("soest").first().code)
        assertEquals("M", parser.suggest("münch").first().code)
    }

    @Test fun `a hit shows the name in the app language, whichever name matched`() {
        // The app language comes first in the list, then English (CountryPack.searchRegions).
        val p = PlateParser(listOf(Region("BYL 6", "Staatsministerium der Finanzen"), Region("BYL 6", "Ministry of Finance")))
        assertEquals(listOf("Staatsministerium der Finanzen"), p.suggest("by").map { it.name })
        assertEquals(listOf("Staatsministerium der Finanzen"), p.suggest("ministry").map { it.name })
        assertEquals("Staatsministerium der Finanzen", (p.parse("Ministry of Finance") as ParseResult.Match).region.name)
    }
}
