// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AtlasImportTest {
    private val de = Country("DE", "Germany", listOf(Region("M", "München"), Region("GÖ", "Göttingen"), Region("Y", "Bundeswehr", special = true)))
    private val nl = Country("NL", "Netherlands", emptyList())
    private val sample = """{"format":"leifhacks.license_plate.collection","formatVersion":2,"items":[
      {"type":"code","countryCode":"DE","code":"M","createdAt":"2026-08-06T17:19:32.000Z","lastSeenAt":"2026-08-12T10:47:56.000Z","seenCount":2},
      {"type":"code","countryCode":"DE","code":"gö","createdAt":"2026-08-02T14:21:44.000Z","lastSeenAt":"2026-08-02T14:21:44.000Z","seenCount":1},
      {"type":"code","countryCode":"DE","code":"Y","createdAt":"2026-08-29T10:41:48.000Z","lastSeenAt":"2026-08-29T10:41:48.000Z","seenCount":1},
      {"type":"code","countryCode":"DE","code":"QQ","createdAt":"2026-08-29T10:41:48.000Z","lastSeenAt":"2026-08-29T10:41:48.000Z","seenCount":1},
      {"type":"country","plateCountryCode":"NL","createdAt":"2026-07-23T12:44:06.000Z","lastSeenAt":"2026-07-23T12:44:06.000Z","seenCount":1},
      {"type":"country","plateCountryCode":"BG","createdAt":"2026-07-23T12:44:06.000Z","lastSeenAt":"2026-07-23T12:44:06.000Z","seenCount":1}]}"""

    @Test fun `maps codes and countries and reports what it cannot place`() {
        val r = AtlasImport.read(sample, listOf(de, nl))
        assertEquals(4, r.imported)
        assertEquals(listOf("DE QQ", "BG"), r.skipped)
        val m = r.atlas.sighting("DE", "M")!!
        assertEquals(2, m.count)
        assertEquals(Instant.parse("2026-08-06T17:19:32Z").toEpochMilli(), m.firstSeenMillis)
        assertEquals(Instant.parse("2026-08-12T10:47:56Z").toEpochMilli(), m.lastSeenMillis)
        assertEquals(true, r.atlas.isFound("DE", "GÖ"))
        assertEquals(true, r.atlas.isFound("NL", null))
    }

    @Test fun `takes the place of the newest observation that has one`() {
        val text = """{"format":"leifhacks.license_plate.collection","formatVersion":2,"items":[
          {"type":"code","countryCode":"DE","code":"M","createdAt":"2026-08-06T17:19:32.000Z","lastSeenAt":"2026-08-12T10:47:56.000Z","seenCount":2,
           "observations":[{"observedAt":"2026-08-06T17:19:32.000Z","lat":48.1,"lng":11.5},{"observedAt":"2026-08-12T10:47:56.000Z","lat":null,"lng":null}]}]}"""
        val m = AtlasImport.read(text, listOf(de)).atlas.sighting("DE", "M")!!
        assertEquals(48.1, m.latitude)
        assertEquals(11.5, m.longitude)
    }

    @Test fun `own backups still import`() {
        val own = AtlasExport.export(Atlas().mark(de, de.regions[0], 5))
        assertEquals(1, AtlasImport.read(own, listOf(de)).imported)
    }

    @Test fun `unknown formats are rejected`() {
        assertFailsWith<JsonException> { AtlasImport.read("""{"format":"x"}""", listOf(de)) }
    }
}
