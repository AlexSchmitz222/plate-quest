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
        val own = AtlasExport.export(Atlas().mark(de, de.regions[0], 1_785_000_000_000))
        assertEquals(1, AtlasImport.read(own, listOf(de)).imported)
    }

    private fun own(vararg entries: String) =
        AtlasImport.read("""{"format":"plate-quest-atlas","version":1,"sightings":[${entries.joinToString(",")}]}""", listOf(de, nl))

    @Test fun `an own backup comes back unchanged`() {
        val atlas = Atlas.of(listOf(
            Sighting("DE", "M", 1_785_000_000_000, 3, 1_786_000_000_000, "A8", 48.14, 11.58),
            Sighting("DE", "B", 0, 1, 1_785_000_000_000),
            Sighting("NL", null, 0),
        ))
        assertEquals(atlas.all, AtlasImport.read(AtlasExport.export(atlas), listOf(de, nl)).atlas.all)
    }

    @Test fun `a hand written file may leave things out and write dates`() {
        val r = own(
            """{"country":"DE","region":"gö","firstSeen":"2025-03-01T12:00:00Z"}""",
            """{"country":"NL"}""",
        )
        assertEquals(emptyList(), r.skipped)
        val g = r.atlas.sighting("DE", "GÖ")!!
        assertEquals(1, g.count)
        assertEquals(Instant.parse("2025-03-01T12:00:00Z").toEpochMilli(), g.firstSeenMillis)
        assertEquals(g.firstSeenMillis, g.lastSeenMillis)
        assertEquals(null, r.atlas.sighting("NL", null)!!.firstSeen)
    }

    @Test fun `the same code twice adds up`() {
        val m = own(
            """{"country":"DE","region":"M","firstSeen":"2025-03-01T12:00:00Z","count":2}""",
            """{"country":"DE","region":"M","firstSeen":"2025-01-01T12:00:00Z","note":"A8"}""",
        ).atlas.sighting("DE", "M")!!
        assertEquals(3, m.count)
        assertEquals("A8", m.note)
        assertEquals(Instant.parse("2025-01-01T12:00:00Z").toEpochMilli(), m.firstSeenMillis)
        assertEquals(Instant.parse("2025-03-01T12:00:00Z").toEpochMilli(), m.lastSeenMillis)
    }

    @Test fun `reports what it cannot take from an own file and keeps the rest`() {
        val r = own(
            """{"country":"DE","region":"M"}""",
            """{"country":"DE","region":"QQ"}""",
            """{"country":"DE","region":"B","firstSeen":"last summer"}""",
            """{"country":"DE","region":"B","count":0}""",
            """{"region":"B"}""",
            """{"country":"DE"}""",
        )
        assertEquals(1, r.imported)
        assertEquals(listOf("DE B (last summer)", "DE B (×0)", "? B", "DE QQ"), r.skipped)
        assertEquals(listOf("Germany"), r.countryOnly)
    }

    @Test fun `a code written as a number is read, any other value is reported`() {
        val fr = Country("FR", "France", listOf(Region("75", "Paris"), Region("01", "Ain")))
        val r = AtlasImport.read(
            """{"format":"plate-quest-atlas","version":1,"sightings":[{"country":"FR","region":75},{"country":"FR","region":1},
              {"country":"FR","region":["75"]},{"country":"NL","region":5},{"region":75}]}""", listOf(fr, nl),
        )
        assertEquals(listOf("75"), r.atlas.all.map { it.regionCode })
        assertEquals(listOf("? 75", "FR 1", "FR [\"75\"]", "NL 5"), r.skipped)
        assertEquals(emptyList(), r.countryOnly)
    }

    @Test fun `a number that is no time costs the date, not the find`() {
        val r = own(
            """{"country":"DE","region":"M","firstSeen":2025}""", """{"country":"DE","region":"B","firstSeen":202503011200,"lastSeen":1785000000000}""",
            """{"country":"DE","region":"GÖ","firstSeen":-1}""", """{"country":"DE","region":"Y","firstSeen":1785000000}""",
        )
        assertEquals(emptyList(), r.skipped)
        assertEquals(listOf(null, null, null, 1_785_000_000_000), listOf("M", "B", "GÖ", "Y").map { r.atlas.sighting("DE", it)!!.firstSeen })
        assertEquals(1_785_000_000_000, r.atlas.sighting("DE", "B")!!.lastSeen)
    }

    @Test fun `whatever an import takes survives an export`() {
        val dates = listOf("\"1998-07-12\"", "\"1980-01-02\"", "\"01.03.2025\"", "900194400000", "2025", "0", "\"\"", "null")
        for (date in dates) for (count in listOf("1", "1000000", "1500000000")) {
            val first = own("""{"country":"DE","region":"M","firstSeen":$date,"count":$count}""")
            assertEquals(emptyList(), first.skipped, "$date $count")
            val again = AtlasImport.read(AtlasExport.export(first.atlas.mark(de, de.regions[0], 1_785_000_000_000)), listOf(de))
            assertEquals(emptyList(), again.skipped, "$date $count")
            assertEquals(first.atlas.sighting("DE", "M")!!.firstSeen, again.atlas.sighting("DE", "M")!!.firstSeen, date)
        }
        assertEquals(listOf("DE M (1975-05-01)"), own("""{"country":"DE","region":"M","firstSeen":"1975-05-01"}""").skipped)
    }

    @Test fun `counting stops at the limit and sums stay readable`() {
        val r = own(
            """{"country":"DE","region":"M","count":1000000}""", """{"country":"DE","region":"M","count":1000000}""",
            """{"country":"DE","region":"B","count":2.5}""", """{"country":"DE","region":"GÖ","count":1e300}""",
        )
        assertEquals(listOf("DE B (×2.5)"), r.skipped)
        assertEquals(1_000_000, r.atlas.sighting("DE", "M")!!.count)
        assertEquals(1_000_000, r.atlas.sighting("DE", "GÖ")!!.count)
        assertEquals(1_000_000, r.atlas.mark(de, de.regions[0], 1_785_000_000_000).sighting("DE", "M")!!.count)
        assertEquals(r.atlas.all, AtlasExport.import(AtlasExport.export(r.atlas)).all)
        val csv = AtlasImport.read("country,code,sightings\nDE,B,2147483647\nDE,B,2147483647\n", listOf(de)).atlas
        assertEquals(1_000_000, csv.sighting("DE", "B")!!.count)
    }

    @Test fun `a newer format version is rejected`() {
        assertFailsWith<JsonException> { AtlasImport.read("""{"format":"plate-quest-atlas","version":2,"sightings":[]}""", listOf(de)) }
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

    private fun firstSeen(date: String) =
        AtlasImport.read("country,code,first_seen\nDE,B,$date\n", listOf(de)).atlas.sighting("DE", "B")!!.firstSeen

    @Test fun `dates in other forms are understood`() {
        val zone = java.time.ZoneId.systemDefault()
        val day = java.time.LocalDate.of(2025, 3, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val minute = java.time.LocalDateTime.of(2025, 3, 1, 14, 5, 6).atZone(zone).toInstant().toEpochMilli()
        val instant = Instant.parse("2025-03-01T12:00:00Z").toEpochMilli()
        assertEquals(day, firstSeen("2025-03-01"))
        assertEquals(day, firstSeen("01.03.2025"))
        assertEquals(day, firstSeen("1.3.2025"))
        assertEquals(minute, firstSeen("2025-03-01 14:05:06"))
        assertEquals(minute, firstSeen("2025-03-01T14:05:06"))
        assertEquals(instant, firstSeen("2025-03-01T14:00:00+02:00"))
        assertEquals(instant, firstSeen("$instant"))
        assertEquals(instant, firstSeen("${instant / 1000}"))
    }

    @Test fun `a date that is missing or makes no sense is unknown, not 1970`() {
        for (date in listOf("", "gestern", "2025", "0", "-5", "1970-01-01T00:00:00Z")) assertEquals(null, firstSeen(date), date)
    }

    @Test fun `an import without a date keeps the real one`() {
        val mine = Atlas().mark(de, de.regions[1], 1_700_000_000_000)
        val undated = AtlasImport.read("country,code\nDE,B\n", listOf(de)).atlas
        assertEquals(1_700_000_000_000, mine.merge(undated).sighting("DE", "B")!!.firstSeenMillis)
        assertEquals(1_700_000_000_000, undated.merge(mine).sighting("DE", "B")!!.firstSeenMillis)
    }

    @Test fun `the same code twice keeps the known date`() {
        val r = AtlasImport.read("country,code,first_seen\nDE,B,\nDE,B,2025-03-01T12:00:00Z\n", listOf(de))
        val b = r.atlas.sighting("DE", "B")!!
        assertEquals(Instant.parse("2025-03-01T12:00:00Z").toEpochMilli(), b.firstSeenMillis)
        assertEquals(2, b.count)
    }
}
