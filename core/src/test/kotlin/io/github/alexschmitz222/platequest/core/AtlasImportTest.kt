// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AtlasImportTest {
    private val de = Country("DE", "Germany", listOf(Region("M", "München"), Region("B", "Berlin"), Region("GÖ", "Göttingen"), Region("Y", "Bundeswehr", special = true)))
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

    // Sample files exported from the two apps on 2026-12-17.
    private val rallye = "country,code,region,state,first_seen,sightings,points_earned,rare,special_tags,pkw,bus,lkw,motorrad,wohnmobil\r\n" +
        "DE,B,Berlin,BE,2026-12-17T17:12:53.563Z,3,50,false,,1,0,0,0,0\r\nDE,QQ,\"Nirgendwo, Stadt\",XX,2026-12-17T17:12:53.563Z,1,50,false,,1,0,0,0,0\r\n"
    private val kennzeichenCsv = "\uFEFFcode,city,country,type,seenDate,plateId\n" +
        "D,Deutschland,INT,country,2026-12-17T17:14:18Z,int_D_Germany\nB,Berlin,DE,main,2026-12-17T17:14:18Z,de_B_Berlin\nNL,Niederlande,INT,country,2026-12-17T17:14:18Z,int_NL_Netherlands\n"
    private val kennzeichenJson = """{"version":1,"statuses":[
      {"plateId":"int_D_Germany","isFavorite":false,"isSeen":true,"seenDate":1797527658101,"seenLocation":"","seenType":"country"},
      {"plateId":"de_B_Berlin","isFavorite":false,"isSeen":true,"seenDate":1797527658102,"seenLocation":"","seenType":"main"},
      {"plateId":"de_M_Munich","isFavorite":true,"isSeen":false,"seenDate":0,"seenLocation":"","seenType":"main"}]}"""

    @Test fun `reads the Kennzeichenrallye CSV`() {
        val r = AtlasImport.read(rallye, listOf(de, nl))
        assertEquals(1, r.imported)
        assertEquals(listOf("DE QQ"), r.skipped)
        val b = r.atlas.sighting("DE", "B")!!
        assertEquals(3, b.count)
        assertEquals(Instant.parse("2026-12-17T17:12:53.563Z").toEpochMilli(), b.firstSeenMillis)
    }

    @Test fun `reads the Kennzeichen CSV with country signs`() {
        val r = AtlasImport.read(kennzeichenCsv, listOf(de, nl))
        assertEquals(true, r.atlas.isFound("DE", "B"))
        // NL is a country without regions: one find. D is Germany, which has regions: nothing to count, but it is reported.
        assertEquals(true, r.atlas.isFound("NL", null))
        assertEquals(emptyList(), r.skipped)
        assertEquals(listOf("Germany"), r.countryOnly)
    }

    @Test fun `reads the Kennzeichen JSON and leaves out what was not seen`() {
        val r = AtlasImport.read(kennzeichenJson, listOf(de, nl))
        assertEquals(1, r.imported)
        assertEquals(true, r.atlas.isFound("DE", "B"))
        assertEquals(false, r.atlas.isFound("DE", "M"))
        assertEquals(Instant.ofEpochMilli(1797527658102).toEpochMilli(), r.atlas.sighting("DE", "B")!!.firstSeenMillis)
    }

    @Test fun `text that is neither JSON nor a plate list is rejected`() {
        assertFailsWith<JsonException> { AtlasImport.read("hello\nworld", listOf(de)) }
    }
}
