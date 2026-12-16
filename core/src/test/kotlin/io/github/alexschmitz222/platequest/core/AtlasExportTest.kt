// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AtlasExportTest {
    private val de = Country("DE", "Germany", listOf(Region("M", "München"), Region("MB", "Miesbach")))
    private val nl = Country("NL", "Netherlands", emptyList())

    @Test fun `round trip keeps dates and counts`() {
        val atlas = Atlas().mark(de, de.regions[1], 1_700_000_000_000).mark(de, de.regions[1], 5).markCountry(nl, 7)
        assertEquals(atlas.all, AtlasExport.import(AtlasExport.export(atlas)).all)
    }

    @Test fun `an old export with an Åland find keeps it under AX and counts it with Finland`() {
        // Written by 0.9.1, when Åland was a country of its own.
        val old = """{"format":"plate-quest-atlas","version":1,"sightings":[
            {"country":"AX","region":null,"firstSeen":1765000000000,"count":2,"lastSeen":1765100000000,"note":"Mariehamn"}]}"""
        val atlas = AtlasExport.import(old)
        val fi = Country("FI", "Finland", emptyList())
        val ax = Country("AX", "Åland", emptyList(), partOf = "FI")
        assertEquals(Sighting("AX", null, 1765000000000, 2, 1765100000000, "Mariehamn"), atlas.sighting("AX", null))
        val stats = Achievements.stats(atlas, listOf(fi, ax), 1765200000000)
        assertEquals(1, stats.countries)
        assertEquals(1, stats.bonus)
    }

    @Test fun `empty atlas`() = assertEquals(emptyList(), AtlasExport.import(AtlasExport.export(Atlas())).all)

    @Test fun `rejects foreign and newer files`() {
        assertFailsWith<JsonException> { AtlasExport.import("""{"format":"other","version":1,"sightings":[]}""") }
        assertFailsWith<JsonException> { AtlasExport.import("""{"format":"plate-quest-atlas","version":2,"sightings":[]}""") }
        assertFailsWith<JsonException> { AtlasExport.import("not json") }
    }
}
