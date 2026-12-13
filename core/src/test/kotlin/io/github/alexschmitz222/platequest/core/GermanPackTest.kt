// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Checks the shipped German pack (built by `tools/packs/build_de.py`) for structural errors. */
class GermanPackTest {
    private val pack = CountryPack.parse(File("../app/src/main/assets/packs/de.json").readText())
    private fun codes(length: Int) = pack.regions.count { !it.retired && it.code.length == length }

    @Test fun `has the number of codes the KBA states`() {
        assertEquals(716, pack.regions.count { !it.retired })
        assertEquals(53, pack.regions.count { it.retired })
        assertEquals(pack.regions.size, pack.regions.map { it.code }.toSet().size)
        assertEquals(Triple(19, 307, 390), Triple(codes(1), codes(2), codes(3)))
    }

    @Test fun `codes are upper case letters`() =
        assertTrue(pack.regions.all { r -> r.code.all { it.isLetter() && it.isUpperCase() } })

    @Test fun `names carry no footnote or layout leftovers`() {
        val bad = pack.regions.filter { Regex("""\d|\s{2}|- |^\W|[,/]\s*$""").containsMatchIn(it.name) }
        assertEquals(emptyList(), bad)
    }

    @Test fun `source and licence are stated`() {
        assertTrue("Kraftfahrt-Bundesamt" in pack.source)
        assertTrue(pack.license.startsWith("CC-BY-NC-4.0"))
    }

    @Test fun `known codes`() {
        val byCode = pack.regions.associateBy { it.code }
        assertEquals("Miesbach", byCode["MB"]?.name)
        assertEquals("München / Rosenheim", byCode["AIB"]?.name)
        assertEquals("Mühldorf am Inn", byCode["MÜ"]?.name)
        assertEquals(true, byCode["ALS"]?.retired)
        assertEquals(false, byCode["L"]?.retired)
        assertEquals("Hünfeld", byCode["HÜN"]?.name)
    }

    @Test fun `parser works on the real pack`() {
        val parser = PlateParser(pack.regions)
        assertEquals("MB", ((parser.parse("MB AB 12")) as ParseResult.Match).region.code)
        assertEquals("MB", ((parser.parse("Landkreis Miesbach")) as ParseResult.Match).region.code)
        assertEquals("GÜ", ((parser.parse("gü ab 1")) as ParseResult.Match).region.code)
    }

    @Test fun `every code has a state`() = assertTrue(pack.regions.all { !it.state.isNullOrBlank() })

    @Test fun `state and origin of well known codes`() {
        val byCode = pack.regions.associateBy { it.code }
        assertEquals("Sachsen-Anhalt", byCode["KÖT"]?.state)
        assertEquals("Köthen", byCode["KÖT"]?.origin)
        assertEquals("Düren / Euskirchen", byCode["SLE"]?.name)
        assertEquals("Schleiden", byCode["SLE"]?.origin)
        assertEquals("Friedrichshafen", byCode["FN"]?.origin)
        assertEquals("Winsen (Luhe)", byCode["WL"]?.origin)
        assertEquals(null, byCode["M"]?.origin)  // the code stands for the district itself
    }

    @Test fun `an origin always contains the code letters in order`() {
        val bad = pack.regions.filter { it.origin != null && it.originHighlight().isEmpty() }
        assertEquals(emptyList(), bad)
    }
}
