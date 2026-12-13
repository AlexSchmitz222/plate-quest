// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CountryPackTest {
    private val de = """{"code":"DE","language":"de","name":"Deutschland","source":"test","license":"CC0-1.0",
        "regions":[{"code":"MB","name":"Miesbach"},{"code":"GÜ","name":"Güstrow"}]}"""

    @Test fun `parses a pack`() {
        val pack = CountryPack.parse(de)
        assertEquals("Deutschland", pack.toCountry("de").name)
        assertEquals(listOf(Region("MB", "Miesbach"), Region("GÜ", "Güstrow")), pack.toCountry("en").regions)
    }

    @Test fun `country without regions`() {
        val nl = CountryPack.parse("""{"code":"NL","language":"nl","name":"Nederland","source":"s","license":"l"}""")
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

    @Test fun `state and origin are read and optional`() {
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","source":"s","license":"l","regions":[
            {"code":"KÖT","name":"Anhalt-Bitterfeld","state":"Sachsen-Anhalt","origin":"Köthen"},
            {"code":"MB","name":"Miesbach"}]}""")
        val (koet, mb) = pack.regions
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
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","source":"s","license":"l","regions":[
            {"code":"BK","name":"Börde","states":["Baden-Württemberg","Sachsen-Anhalt"]},
            {"code":"M","name":"München","state":"Bayern"},{"code":"Z","name":"Zeta","states":[]}]}""")
        val bk = pack.regions.single { it.code == "BK" }
        assertEquals(listOf("Baden-Württemberg", "Sachsen-Anhalt"), bk.states)
        assertEquals("Baden-Württemberg / Sachsen-Anhalt", bk.stateLabel)
        assertEquals(listOf("Bayern"), pack.regions.single { it.code == "M" }.states)
        assertEquals(null, pack.regions.single { it.code == "Z" }.stateLabel)
    }

    @Test fun `texts of a language come before English before the pack`() {
        val pack = CountryPack.parse("""{"code":"DE","language":"de","name":"Deutschland","source":"s","license":"l","regions":[
            {"code":"Y","name":"Bundeswehr","special":true,"state":"Bundesweit"},{"code":"X","name":"NATO","special":true,"state":"Bundesweit"},
            {"code":"MB","name":"Miesbach","state":"Bayern"}]}""")
        val texts = mapOf(
            "en" to LanguageTexts.parse("""{"language":"en","countries":{"DE":{"name":"Germany","description":"d-en",
                "names":{"Y":"Armed Forces","X":"NATO HQ"},"states":{"Bundesweit":"Nationwide","Bayern":"Bavaria"}}}}"""),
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
        val pack = CountryPack.parse("""{"code":"FR","language":"fr","name":"France","source":"s","license":"l",
            "plate":{"background":"#FFFFFF","ink":"#000000","eu":"F","parts":[{"text":"AB-123-CD"}],"territorial":"75"}}""")
        val plate = pack.plate!!
        assertEquals("75", plate.collected)
        assertEquals("AB-123-CD 75", plate.text)
        val de = CountryPack.parse("""{"code":"DE","language":"de","name":"D","source":"s","license":"l","plate":{"background":"#FFF","ink":"#000",
            "parts":[{"text":"MB","collected":true},{"type":"seals"},{"text":"AB 1"}]}}""").plate!!
        assertEquals("MB", de.collected)
        assertEquals(PlatePart.Kind.SEALS, de.parts[1].kind)
        assertFailsWith<JsonException> { CountryPack.parse("""{"code":"X","language":"x","name":"x","source":"s","license":"l","plate":{"ink":"#000","parts":[]}}""") }
    }
}
