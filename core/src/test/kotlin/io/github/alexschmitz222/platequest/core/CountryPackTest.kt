// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CountryPackTest {
    private val de = """{"code":"DE","language":"de","name":"Deutschland","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"CC0-1.0",
        "regions":[{"code":"MB","name":"Miesbach"},{"code":"GÜ","name":"Güstrow"}]}"""

    @Test fun `parses a pack`() {
        val pack = CountryPack.parse(de)
        assertEquals("Deutschland", pack.toCountry("de").name)
        assertEquals(listOf(Region("MB", "Miesbach", sources = listOf("s")), Region("GÜ", "Güstrow", sources = listOf("s"))), pack.toCountry("en").regions)
    }

    @Test fun `country without regions`() {
        val nl = CountryPack.parse("""{"code":"NL","language":"nl","name":"Nederland","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l"}""")
        assertTrue(!nl.toCountry("en").hasRegions)
    }

    @Test fun `rejects incomplete or duplicate data`() {
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"DE"}""") }
        assertFailsWith<JsonException> { CountryPack.parse(de.replace("GÜ", "MB")) }
        assertFailsWith<JsonException> { CountryPack.parse(de.replace("\"license\":\"CC0-1.0\",", "")) }
    }

    @Test fun `parsed pack feeds the parser`() {
        val parser = PlateParser(CountryPack.parse(de).regions)
        assertEquals(Region("MB", "Miesbach", sources = listOf("s")), (parser.parse("MB AB 12") as ParseResult.Match).region)
    }

    @Test fun `state and origin are read and optional`() {
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l","states":{"sachsen-anhalt":"Sachsen-Anhalt"},"regions":[
            {"code":"KÖT","name":"Anhalt-Bitterfeld","state":"sachsen-anhalt","origin":"Köthen"},
            {"code":"MB","name":"Miesbach"}]}""")
        val (koet, mb) = pack.toCountry("de").regions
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
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l",
            "states":{"bw":"Baden-Württemberg","st":"Sachsen-Anhalt","by":"Bayern"},"regions":[
            {"code":"BK","name":"Börde","states":["bw","st"]},
            {"code":"M","name":"München","state":"by"},{"code":"Z","name":"Zeta","states":[]}]}""")
        val country = pack.toCountry("de")
        val bk = country.regions.single { it.code == "BK" }
        assertEquals(listOf("Baden-Württemberg", "Sachsen-Anhalt"), bk.states)
        assertEquals("Baden-Württemberg / Sachsen-Anhalt", bk.stateLabel)
        assertEquals(listOf("by"), pack.regions.single { it.code == "M" }.states)  // the pack holds the keys
        assertEquals(listOf("Bayern"), country.regions.single { it.code == "M" }.states)
        assertEquals(null, country.regions.single { it.code == "Z" }.stateLabel)
        assertFailsWith<JsonException> { CountryPack.parse(pack.let { """{"code":"X","language":"de","name":"x","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l","regions":[{"code":"A","name":"a","state":"nowhere"}]}""" }) }
    }

    @Test fun `texts of a language come before English before the pack`() {
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l",
            "states":{"nationwide":"Bundesweit","bayern":"Bayern"},"regions":[
            {"code":"Y","name":"Bundeswehr","special":true,"state":"nationwide"},{"code":"X","name":"NATO","special":true,"state":"nationwide"},
            {"code":"MB","name":"Miesbach","state":"bayern"}]}""")
        val texts = mapOf(
            "en" to LanguageTexts.parse("""{"language":"en","countries":{"DE":{"name":"Germany","description":"d-en",
                "names":{"Y":"Armed Forces","X":"NATO HQ"},"states":{"nationwide":"Nationwide","bayern":"Bavaria"}}}}"""),
            "fr" to LanguageTexts.parse("""{"language":"fr","countries":{"DE":{"name":"Allemagne","names":{"Y":"Armée"}}}}"""),
            "de" to LanguageTexts.parse("""{"language":"de","countries":{"DE":{"description":"d-de"}}}"""),
        )
        val fr = pack.toCountry("fr", texts)
        assertEquals("Allemagne", fr.name)
        assertEquals("d-en", fr.description)  // missing in French: English
        assertEquals(listOf("Armée", "NATO HQ", "Miesbach"), fr.regions.map { it.name })  // by region: French, else English
        assertEquals(listOf("Nationwide", "Nationwide", "Bavaria"), fr.regions.map { it.stateLabel })
        // the pack's own language shows the pack, never English
        val de = pack.toCountry("de", texts)
        assertEquals("Deutschland", de.name)
        assertEquals("d-de", de.description)
        assertEquals(listOf("Bundeswehr", "NATO", "Miesbach"), de.regions.map { it.name })
        assertEquals("Bayern", de.regions.last().stateLabel)
        // without any texts: the pack
        assertEquals("Deutschland", pack.toCountry("en").name)
    }

    @Test fun `reads a plate sample`() {
        val pack = CountryPack.parse("""{"code":"FR","language":"fr","name":"France","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l",
            "plate":{"background":"#FFFFFF","ink":"#000000","eu":"F","parts":[{"text":"AB-123-CD"}],"territorial":"75"}}""")
        val plate = pack.plate!!
        assertEquals("75", plate.collected)
        assertEquals("AB-123-CD 75", plate.text)
        val de = CountryPack.parse("""{"code":"DE","language":"de","name":"D","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l","plate":{"background":"#FFFFFF","ink":"#000000",
            "parts":[{"text":"MB","collected":true},{"type":"seals"},{"text":"AB 1"}]}}""").plate!!
        assertEquals("MB", de.collected)
        assertEquals(PlatePart.Kind.SEALS, de.parts[1].kind)
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"X","language":"x","name":"x","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l","plate":{"ink":"#000000","parts":[]}}""") }
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"X","language":"x","name":"x","sources":[{"id":"s","name":"s","license":"l","covers":"c"}],"license":"l","plate":{"background":"red","ink":"#000000","parts":[{"text":"A"}]}}""") }
    }

    @Test fun `entries name their sources, by default the pack's first`() {
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"D","license":"l",
            "sources":[{"id":"a","name":"A: long name","license":"l","covers":"c"},{"id":"b","name":"B","license":"l","covers":"c","url":"u","version":"v"}],
            "defaultSources":["a"],
            "regions":[{"code":"X","name":"x"},{"code":"Y","name":"y","src":["a","b"]}]}""")
        val country = pack.toCountry("de")
        assertEquals(listOf("a"), country.regions[0].sources)
        assertEquals(listOf("A", "B"), country.sourcesOf(country.regions[1]).map { it.shortName })
        assertEquals("v", country.sources[1].version)
    }

    @Test fun `unknown sources and packs without sources are refused`() {
        assertFailsWith<JsonException> {
            CountryPack.parse("""{"code":"X","language":"x","name":"x","license":"l","sources":[{"id":"a","name":"A","license":"l","covers":"c"}],
                "regions":[{"code":"X","name":"x","src":["zzz"]}]}""")
        }
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"X","language":"x","name":"x","license":"l","regions":[{"code":"X","name":"x"}]}""") }
    }

    /** The shipped countries, those in [off] switched off, and the start country for [home] and the device's languages. */
    private fun start(vararg tags: String, home: String? = null, off: Set<String> = emptySet()): String? {
        val countries = ShippedAssets.packs.values.map { it.toCountry("de", ShippedAssets.texts) }.enabled(off)
        @Suppress("UNCHECKED_CAST")
        val byName = java.text.Collator.getInstance(java.util.Locale.GERMAN) as Comparator<String>
        return countries.startCountry(listOf(home) + tags.map { java.util.Locale.forLanguageTag(it).country }, byName)?.code
    }

    @Test fun `the start country is the home country, else the region of the device`() {
        assertEquals("CH", start("de-DE", home = "CH"))
        assertEquals("DE", start("de-DE"))
        assertEquals("AT", start("de-AT"))
        assertEquals("CH", start("fr-CH"))
        assertEquals("AT", start("en-US", "de-AT", "de-DE")) // the first region that is a country
        assertEquals("BE", start("nl-BE")) // also one without regions
    }

    @Test fun `without a region that fits it is the country with the most regular regions`() {
        assertEquals("DE", start("de"))
        assertEquals("DE", start("en-US"))
        assertEquals("DE", start())
        assertEquals("DE", start("en-US", home = "XX"))
    }

    @Test fun `a switched off country and an extra are never the start`() {
        assertEquals("AT", start("de-AT", home = "CH", off = setOf("CH")))
        assertEquals("DE", start("en-US", home = "CH", off = setOf("CH")))
        assertTrue(start("de-DE", off = setOf("DE")) != "DE")
        assertTrue(start("sv-AX") != "AX")
        assertTrue(start("de-DE", home = "AX") == "DE")
        val others = ShippedAssets.countryCodes.map { it.uppercase() }.toSet() - "BE"
        assertEquals("BE", start("de-DE", home = "CH", off = others))
    }

    @Test fun `the name decides only between equals`() {
        val whole = listOf(Country("NL", "Niederlande", emptyList()), Country("BE", "Belgien", emptyList()))
        @Suppress("UNCHECKED_CAST")
        val byName = java.text.Collator.getInstance(java.util.Locale.GERMAN) as Comparator<String>
        assertEquals("BE", whole.startCountry(listOf(null, ""), byName)?.code)
        assertEquals(null, emptyList<Country>().startCountry(listOf("DE"), byName))
    }
}
