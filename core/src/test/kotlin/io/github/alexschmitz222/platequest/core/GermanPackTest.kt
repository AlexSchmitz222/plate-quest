// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Checks the shipped German pack (built by `tools/packs/build_de.py`) for structural errors. */
class GermanPackTest {
    private val pack = CountryPack.parse(File("../app/src/main/assets/countries/de/pack.json").readText())
    /** The country as a German user sees it: the states are named, not keys. */
    private val german = pack.toCountry("de")
    private fun codes(length: Int) = german.regions.count { !it.bonus && it.code.length == length }

    @Test fun `has the number of codes the KBA states`() {
        assertEquals(716, german.regions.count { !it.bonus })
        assertEquals(53, german.regions.count { it.retired })
        assertEquals(german.regions.size, german.regions.map { it.code }.toSet().size)
        assertEquals(Triple(19, 307, 390), Triple(codes(1), codes(2), codes(3)))
    }

    @Test fun `a state body plate draws its state, a nationwide plate the whole country`() {
        val geo = GeoPack.parse(File("../app/src/main/assets/countries/de/shapes.json").readText())
        fun districts(code: String) = german.codesOfStateOf(german.regions.first { it.code == code })
            .let { MapScenes.outline(geo, it)?.shapes?.size }
        val nrw = assertNotNull(districts("NRW 5"))
        val whole = geo.districts.size
        assertTrue(nrw in 20..100 && nrw < whole, "NRW has $nrw of $whole districts")
        assertNotEquals(districts("BWL 4"), nrw)
        assertEquals(emptySet(), german.codesOfStateOf(german.regions.first { it.code == "BD 20" }))
        assertEquals(emptySet(), german.codesOfStateOf(german.regions.first { it.code == "Y" }))
    }

    @Test fun `codes are upper case letters`() =
        assertTrue(german.regions.filter { !it.special }.all { r -> r.code.all { it.isLetter() && it.isUpperCase() } })

    @Test fun `names carry no footnote or layout leftovers`() {
        val bad = german.regions.filter { !it.special }.filter { Regex("""\d|\s{2}|- |^\W|[,/]\s*$""").containsMatchIn(it.name) }
        assertEquals(emptyList(), bad)
    }

    @Test fun `source and licence are stated`() {
        assertTrue(pack.sources.any { "Kraftfahrt-Bundesamt" in it.name })
        assertEquals("CC-BY-SA-4.0", pack.license)
    }

    @Test fun `known codes`() {
        val byCode = german.regions.associateBy { it.code }
        assertEquals("Miesbach", byCode["MB"]?.name)
        assertEquals("München / Rosenheim", byCode["AIB"]?.name)
        assertEquals("Mühldorf am Inn", byCode["MÜ"]?.name)
        assertEquals(true, byCode["ALS"]?.retired)
        assertEquals(false, byCode["L"]?.retired)
        assertEquals("Hünfeld", byCode["HÜN"]?.name)
    }

    @Test fun `parser works on the real pack`() {
        val parser = PlateParser(german.regions)
        assertEquals("MB", ((parser.parse("MB AB 12")) as ParseResult.Match).region.code)
        assertEquals("MB", ((parser.parse("Landkreis Miesbach")) as ParseResult.Match).region.code)
        assertEquals("GÜ", ((parser.parse("gü ab 1")) as ParseResult.Match).region.code)
    }

    @Test fun `every code has a state`() = assertTrue(german.regions.all { it.states.isNotEmpty() })

    @Test fun `state and origin of well known codes`() {
        val byCode = german.regions.associateBy { it.code }
        assertEquals("Sachsen-Anhalt", byCode["KÖT"]?.stateLabel)
        assertEquals("Köthen", byCode["KÖT"]?.origin)
        assertEquals("Düren / Euskirchen", byCode["SLE"]?.name)
        assertEquals("Schleiden", byCode["SLE"]?.origin)
        assertEquals("Friedrichshafen", byCode["FN"]?.origin)
        assertEquals("Winsen (Luhe)", byCode["WL"]?.origin)
        assertEquals(null, byCode["M"]?.origin)  // the code stands for the district itself
    }

    @Test fun `an origin always contains the code letters in order`() {
        val bad = german.regions.filter { it.origin != null && it.originHighlight().isEmpty() }
        assertEquals(emptyList(), bad)
    }

    @Test fun `special plates are bonus entries from the FZV`() {
        val special = german.regions.filter { it.special }
        // 24 FZV codes, 156 diplomatic codes (Berlin open data, status 2012), 62 more diplomatic codes and
        // 22 federal body codes and codes of the state leadership (0-1 to 0-4), both from Wikipedia, and
        // 79 state body plates (the digit after a state code: NRW 5, BWL 4, ...), also from Wikipedia
        assertEquals(343, special.size)
        assertEquals("Diplomaten: USA", special.single { it.code == "0-17" }.name)
        assertEquals("Bundesweit", special.single { it.code == "BD 16" }.stateLabel)
        for (code in listOf("Y", "THW", "BP", "X", "1-1", "NRW", "BD 4", "BD 8", "0-1", "0-4")) assertTrue(special.any { it.code == code }, code)
        assertEquals("Bundesweit", special.single { it.code == "Y" }.stateLabel)
        assertEquals("Brandenburg", special.single { it.code == "BBL" }.stateLabel)
        // B, HB, HH and BN are regular places, not special entries
        assertTrue(special.none { it.code in setOf("B", "HB", "HH", "BN") })
        assertEquals(ParseResult.Match(special.single { it.code == "Y" }), PlateParser(german.regions).parse("Bundeswehr"))
        assertEquals("0-17", ((PlateParser(german.regions).parse("0 17-123")) as ParseResult.Match).region.code)
        assertEquals("0-4", ((PlateParser(german.regions).parse("0-4")) as ParseResult.Match).region.code)
        assertEquals("1-1", ((PlateParser(german.regions).parse("1-1")) as ParseResult.Match).region.code)
        // the digit after a state code tells the body
        assertEquals("Nordrhein-Westfalen: Innenministerium (mit Katastrophenschutz)", special.single { it.code == "NRW 8" }.name)
        assertEquals("NRW 5", ((PlateParser(german.regions).parse("NRW 5-1234")) as ParseResult.Match).region.code)
        assertEquals("NRW", ((PlateParser(german.regions).parse("NRW 12-1234")) as ParseResult.Match).region.code)
        assertEquals("Nordrhein-Westfalen", special.single { it.code == "NRW 5" }.stateLabel)
        // a place name still finds the district, not the state body of the same name
        assertEquals("BRB", ((PlateParser(german.regions).parse("Brandenburg")) as ParseResult.Match).region.code)
    }

    @Test fun `special plates and states are translated into English`() {
        val en = pack.toCountry("en", ShippedAssets.texts).regions.associateBy { it.code }
        assertEquals("Diplomats: USA", en.getValue("0-17").name)
        assertEquals("Nationwide", en.getValue("Y").stateLabel)
        assertEquals("Bavaria", en.getValue("M").stateLabel)  // regular places use the same state name
        assertEquals("Bavaria", en.getValue("BYL").stateLabel)
        assertEquals("Federal Armed Forces", en.getValue("Y").name)
        assertEquals(listOf("Baden-Württemberg", "Saxony-Anhalt"), en.getValue("BK").states)
        assertEquals("Bundeswehr", pack.toCountry("de", ShippedAssets.texts).regions.single { it.code == "Y" }.name)
        // every special plate has an English name that differs from the German one
        assertEquals(emptyList(), german.regions.filter { it.special && en.getValue(it.code).name == it.name }.map { it.code })
    }

    @Test fun `a parser built for the app language also knows English and German names`() {
        val de = ShippedAssets.packs.getValue("de")
        val parser = PlateParser(de.searchRegions("en", ShippedAssets.texts))
        val en = de.toCountry("en", ShippedAssets.texts).regions.first { it.code == "Y" }
        assertTrue(en.name != "Bundeswehr")
        val match = parser.parse(en.name) as ParseResult.Match
        assertEquals("Y", match.region.code)
        // The result carries the name of the app language, the German input still works.
        assertEquals(en.name, match.region.name)
        assertEquals("Y", (parser.parse("Bundeswehr") as ParseResult.Match).region.code)
    }

    @Test fun `special plates name the source they come from`() {
        fun of(code: String) = german.regions.first { it.code == code }.sources
        assertEquals(listOf("fzv"), of("Y"))
        assertEquals(listOf("berlin-diplomats"), of("0-17"))
        assertEquals(listOf("wikipedia-kfz"), of("0-1"))
        assertEquals(listOf("kba"), german.regions.first { it.retired }.sources)
        assertTrue("bmvi" in of("MB") || "bkg" in of("MB"))
    }
}
