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

    @Test fun `empty atlas`() = assertEquals(emptyList(), AtlasExport.import(AtlasExport.export(Atlas())).all)

    @Test fun `rejects foreign and newer files`() {
        assertFailsWith<JsonException> { AtlasExport.import("""{"format":"other","version":1,"sightings":[]}""") }
        assertFailsWith<JsonException> { AtlasExport.import("""{"format":"plate-quest-atlas","version":2,"sightings":[]}""") }
        assertFailsWith<JsonException> { AtlasExport.import("not json") }
    }
}
