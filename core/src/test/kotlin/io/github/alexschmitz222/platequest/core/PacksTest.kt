// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Structural checks of every shipped pack (built by `tools/packs/build_*.py`). */
class PacksTest {
    private fun load(name: String) = CountryPack.parse(File("../app/src/main/assets/countries/$name/pack.json").readText())
    private val packs = listOf("de", "at", "ch", "fr", "cz", "ro", "bg", "ie").associateWith(::load)

    @Test fun `every pack states source and licence and has unique codes`() {
        for ((name, pack) in packs) {
            assertTrue(pack.sources.isNotEmpty() && pack.license == "CC-BY-SA-4.0", name)
            assertTrue(pack.sources.all { it.name.isNotBlank() && it.license.isNotBlank() && it.covers.isNotBlank() }, name)
            // Every entry traces back to at least one source.
            assertTrue(pack.regions.all { it.sources.isNotEmpty() }, name)
            assertEquals(pack.regions.size, pack.regions.map { it.code }.toSet().size, name)
            assertTrue(pack.regions.none { it.name.isBlank() }, name)
        }
    }

    @Test fun `austria and france name a state or region for every code`() {
        for (name in listOf("at", "fr")) assertTrue(packs.getValue(name).regions.all { it.states.isNotEmpty() }, name)
    }

    @Test fun `austria`() {
        val at = packs.getValue("at").toCountry("de")
        assertEquals("Niederösterreich", at.regions.single { it.code == "AM" }.stateLabel)
        assertEquals(98, at.regions.count { !it.special })
        assertEquals(setOf("A", "BH", "CD", "WD"), at.regions.filter { it.special && it.code in setOf("A", "BH", "CD", "WD") }.map { it.code }.toSet())
        assertEquals("Wien", at.regions.single { it.code == "W" }.name)
        assertEquals("Bad Aussee", at.regions.single { it.code == "BA" }.name.substringBefore(","))
    }

    @Test fun `switzerland has the 26 cantons`() {
        val ch = packs.getValue("ch")
        assertEquals(26, ch.regions.count { !it.special })
        assertTrue(ch.regions.filter { !it.special }.all { it.code.length == 2 })
        assertEquals("Zürich", ch.regions.single { it.code == "ZH" }.name)
    }

    @Test fun `france has 101 departements`() {
        val fr = packs.getValue("fr")
        assertEquals(101, fr.regions.count { !it.special })
        assertEquals(setOf("2A", "2B", "971", "972", "973", "974", "976"),
            fr.regions.filter { !it.special }.map { it.code }.filter { !it.all(Char::isDigit) || it.length == 3 }.toSet())
        assertEquals("Paris", fr.regions.single { it.code == "75" }.name)
    }

    @Test fun `czechia, romania, bulgaria and ireland have their regions and the right plate layout`() {
        val cz = packs.getValue("cz")
        assertEquals(14, cz.regions.size)
        assertEquals("Praha", cz.regions.single { it.code == "A" }.name)
        assertEquals("A", (cz.parser("cs", ShippedAssets.texts).parse("1A2 3456") as ParseResult.Match).region.code)
        assertEquals("1A2 3456", cz.plate!!.text) // joined parts, no gaps around the code
        assertEquals("Prag", cz.toCountry("de", ShippedAssets.texts).regions.single { it.code == "A" }.name)

        val ro = packs.getValue("ro")
        assertEquals(42, ro.regions.size)
        assertEquals("Cluj", ro.regions.single { it.code == "CJ" }.name)
        assertEquals("CJ", (ro.parser("ro", ShippedAssets.texts).parse("CJ 12 ABC") as ParseResult.Match).region.code)

        val bg = packs.getValue("bg")
        assertEquals(30, bg.regions.size)  // 28 provinces, Sofia city has three codes
        assertEquals(setOf("C", "CA", "CB"), bg.toCountry("en", ShippedAssets.texts).regions.filter { it.name == "Sofia City Province" }.map { it.code }.toSet())
        assertEquals("PB", (bg.parser("de", ShippedAssets.texts).parse("PB 1234 AB") as ParseResult.Match).region.code)

        val ie = packs.getValue("ie")
        assertEquals(26, ie.regions.count { !it.retired })
        assertEquals(setOf("LK", "TN", "TS", "WD"), ie.regions.filter { it.retired }.map { it.code }.toSet())
        assertEquals("Kerry", ie.regions.single { it.code == "KY" }.name)
        assertEquals("D", (ie.parser("en", ShippedAssets.texts).parse("241-D-12345") as ParseResult.Match).region.code)
        assertEquals("241-D-12345", ie.plate!!.text)
    }

    @Test fun `poland has a code for every powiat and its own shape`() {
        val pl = load("pl")
        assertEquals(setOf("NOG"), pl.regions.filter { it.retired }.map { it.code }.toSet())
        assertEquals(16, pl.regions.mapNotNull { it.states.firstOrNull() }.toSet().size)
        val geo = GeoPack.parse(File("../app/src/main/assets/countries/pl/shapes.json").readText())
        assertEquals(380, geo.districts.size)  // every powiat of the State Register of Borders
        for (region in pl.regions) assertTrue(geo.codes.getValue(region.code).isNotEmpty(), region.code)
        assertEquals(setOf("DW", "DX", "VW"), pl.regions.filter { it.name == "Wrocław" }.map { it.code }.toSet())
        assertEquals("WI", (pl.parser("en", ShippedAssets.texts).parse("WI 255RY") as ParseResult.Match).region.code)
        assertEquals("Wałbrzych County", pl.toCountry("en", ShippedAssets.texts).regions.single { it.code == "DBA" }.name)
    }

    @Test fun `slovenia has 11 areas that are made of the 58 administrative units`() {
        val si = load("si")
        assertEquals(11, si.regions.size)
        val geo = GeoPack.parse(File("../app/src/main/assets/countries/si/shapes.json").readText())
        assertEquals(58, geo.districts.size)
        assertEquals(58, geo.codes.values.flatten().toSet().size)  // every unit belongs to exactly one area
        assertEquals(13, geo.codes.getValue("LJ").size)
        assertEquals("LJ", (si.parser("en", ShippedAssets.texts).parse("LJ 898-KP") as ParseResult.Match).region.code)
    }

    @Test fun `netherlands and belgium are collected as a whole`() {
        for (name in listOf("nl", "be", "it", "es", "pt", "hu", "dk", "se", "fi", "ax", "lu", "lt", "ee", "no", "sk")) {
            val country = load(name).toCountry("de")
            assertEquals(false, country.hasRegions, name)
            val atlas = Atlas().markCountry(country, 1)
            assertEquals(Progress(1, 1), atlas.progress(country), name)
        }
        assertEquals("Niederlande", load("nl").toCountry("de", ShippedAssets.texts).name)
        assertEquals("Belgium", load("be").toCountry("en", ShippedAssets.texts).name)
        assertEquals("België", load("be").toCountry("nl", ShippedAssets.texts).name)
    }

    @Test fun `plate varieties exist in english and german for the four big countries`() {
        for (name in listOf("de", "at", "ch", "fr")) for (language in listOf("en", "de")) {
            assertTrue(load(name).toCountry(language, ShippedAssets.texts).plateTypes.size >= 3, "$name $language")
        }
    }

    @Test fun `plate kinds can change the sample text and drop the EU strip`() {
        fun kinds(code: String) = load(code).toCountry("en", ShippedAssets.texts).plateTypes
        assertEquals("CD-12-34", kinds("nl").first { it.title.startsWith("Diplomatic") }.sample)
        assertTrue(kinds("lu").first { it.title == "Historic" }.noEu)
        assertEquals("EA", kinds("bg").first { it.title == "Electric" }.sample)
    }

    @Test fun `every country but Aaland lists plate kinds in english and german`() {
        for ((name, pack) in ShippedAssets.packs) {
            if (name == "ax") continue
            for (language in listOf("en", "de")) assertTrue(pack.toCountry(language, ShippedAssets.texts).plateTypes.isNotEmpty(), "$name $language")
        }
    }

    @Test fun `every plate kind has an english text and every english text has a kind`() {
        val en = ShippedAssets.texts.getValue("en").countries
        for ((name, pack) in ShippedAssets.packs) {
            val ids = pack.plateKinds.map { it.id }
            assertEquals(ids.toSet(), en[name.uppercase()]?.kinds?.keys.orEmpty(), name)
            for ((language, texts) in ShippedAssets.texts) {
                val unknown = texts.countries[name.uppercase()]?.kinds?.keys.orEmpty() - ids.toSet()
                assertTrue(unknown.isEmpty(), "$name $language: texts for unknown kinds $unknown")
            }
        }
    }

    @Test fun `a plate kind with a prefix shows it in its sample and names it in the text`() {
        for ((name, pack) in ShippedAssets.packs) for (kind in pack.plateKinds) {
            val prefix = kind.prefix ?: continue
            assertTrue(kind.sample?.removePrefix("*")?.startsWith(prefix) == true, "$name ${kind.id}: the sample must start with $prefix")
            val text = ShippedAssets.texts.getValue("en").countries.getValue(name.uppercase()).kinds.getValue(kind.id).text
            assertTrue(text.contains(prefix), "$name ${kind.id}: the text must name $prefix")
        }
    }

    @Test fun `a text that says a plate starts with letters has them as its prefix`() {
        val startsWith = Regex("""\b[Ss]tarts? with ([A-Z]{1,3})\b|\b[Bb]egins? with ([A-Z]{1,3})\b""")
        for ((name, pack) in ShippedAssets.packs) for (kind in pack.plateKinds) {
            val text = ShippedAssets.texts.getValue("en").countries.getValue(name.uppercase()).kinds.getValue(kind.id).text
            val said = startsWith.find(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() } ?: continue
            assertEquals(said, kind.prefix, "$name ${kind.id}: the text says it starts with $said")
        }
    }

    @Test fun `a country with regions ships its shapes`() {
        for ((name, pack) in ShippedAssets.packs) if (pack.regions.isNotEmpty()) {
            assertTrue(java.io.File("../app/src/main/assets/countries/$name/shapes.json").exists(), "$name has no shapes.json")
        }
    }

    @Test fun `ranked suggestions put the code itself first and a place after it`() {
        val de = ShippedAssets.packs.getValue("de").parser("en", ShippedAssets.texts)
        assertEquals("MB" to 0, de.suggestRanked("MB").first().let { it.first.code to it.second })
        assertTrue(de.suggestRanked("Miesbach").first().second <= 1)
        // Codes that exist in several countries are why the search over all countries shows flags.
        val codes = ShippedAssets.packs.values.filter { it.regions.isNotEmpty() }.flatMap { p -> p.regions.map { it.code.uppercase() }.distinct() }
        assertTrue(codes.groupingBy { it }.eachCount().any { it.value > 1 })
    }

    @Test fun `an extra belongs to a shipped country that is no extra itself`() {
        val extras = ShippedAssets.packs.values.filter { it.partOf != null }
        assertEquals(listOf("AX"), extras.map { it.code })
        for (extra in extras) {
            val parent = ShippedAssets.packs.values.single { it.code == extra.partOf }
            assertEquals(null, parent.partOf, extra.code)
        }
        assertEquals("FI", load("ax").toCountry("de").partOf)
    }

    @Test fun `a switched off country takes its extras along and the last one stays on`() {
        val all = ShippedAssets.packs.values.toList()
        assertEquals(all.size, all.enabled(emptySet()).size)
        val withoutFi = all.enabled(setOf("FI")).map { it.code }
        assertTrue("FI" !in withoutFi && "AX" !in withoutFi && "DE" in withoutFi)
        // A damaged setting that switches everything off must not leave the app empty.
        assertEquals(all.size, all.enabled(all.map { it.code }.toSet()).size)
        // The car filters the countries it already read instead of the packs, with the same result.
        assertEquals(withoutFi, all.map { it.toCountry("en", emptyMap()) }.enabled(setOf("FI")).map { it.code })
    }

    @Test fun `codes overlap between countries, so parsers are per country`() {
        val shared = packs.getValue("de").regions.map { it.code }.toSet() intersect
            packs.getValue("ch").regions.map { it.code }.toSet()
        assertTrue("BE" in shared)
    }

    @Test fun `every country has a sample plate and a description and name in every shipped language`() {
        assertEquals(
            listOf("at", "ax", "be", "bg", "ch", "cz", "de", "dk", "ee", "es", "fi", "fr", "hu", "ie", "it", "lt", "lu", "nl", "no", "pl", "pt", "ro", "se", "si", "sk"),
            ShippedAssets.countryCodes,
        )
        for ((name, pack) in ShippedAssets.packs) {
            assertTrue(pack.plate != null && pack.plate.parts.isNotEmpty(), name)
            for (language in listOf("en", "de")) {
                val country = pack.toCountry(language, ShippedAssets.texts)
                assertTrue(country.description.orEmpty().length > 80, "$name $language description")
                assertTrue(country.name.isNotBlank(), "$name $language name")
            }
        }
    }

    @Test fun `every language file only mentions codes and states of the packs`() {
        for ((language, texts) in ShippedAssets.texts) {
            for ((country, t) in texts.countries) {
                val pack = ShippedAssets.packs.values.single { it.code == country }
                val codes = pack.regions.map { it.code }.toSet()
                val states = pack.regions.flatMap { it.states }.toSet()
                assertEquals(emptySet(), t.names.keys - codes, "$language $country names")
                assertEquals(emptySet(), t.states.keys - states, "$language $country states")
                assertEquals(emptySet(), t.sources.keys - pack.sources.map { it.id }.toSet(), "$language $country sources")
            }
        }
    }

    @Test fun `every source of every pack says how old it is`() {
        for (pack in ShippedAssets.packs.values) {
            for (source in pack.toCountry("en").sources) {
                assertTrue(SourceVersion.parse(source.version.orEmpty()) != null, "${pack.code} ${source.id}: ${source.version}")
            }
        }
    }

    @Test fun `what a source is used for is translated for every source in german and kept in english`() {
        for (pack in ShippedAssets.packs.values) {
            val german = pack.toCountry("de", ShippedAssets.texts).sources
            val english = pack.toCountry("en", ShippedAssets.texts).sources
            assertEquals(pack.sources.map { it.id }.toSet(), ShippedAssets.texts.getValue("de").countries[pack.code]?.sources?.keys.orEmpty(), pack.code)
            assertEquals(pack.sources.map { it.covers }, english.map { it.covers }, pack.code)
            german.zip(pack.sources).forEach { (de, own) -> assertTrue(de.covers != own.covers, "${pack.code} ${own.id} still English") }
        }
    }

    @Test fun `English covers the special plates and states of countries whose texts are not English`() {
        // English is the fallback for every other language, so it has to be complete
        for (pack in ShippedAssets.packs.values.filter { it.regions.isNotEmpty() }) {
            val en = ShippedAssets.texts.getValue("en").countries.getValue(pack.code)
            val special = pack.regions.filter { it.special }.map { it.code }
            assertEquals(emptyList(), special.filter { it !in en.names }, "${pack.code} names")
            // a state with a special plate must be translated, or its group would split in English
            val groups = pack.regions.filter { it.special }.flatMap { it.states }.toSet()
            assertEquals(emptyList(), groups.filter { it !in en.states }, "${pack.code} states")
        }
    }

    @Test fun `switzerland and france have special plate series from their own source`() {
        val ch = packs.getValue("ch").regions.filter { it.special }
        val fr = packs.getValue("fr").regions.filter { it.special }
        assertEquals(setOf("M", "CD", "CC", "AT", "U"), ch.map { it.code }.toSet())
        assertEquals(setOf("W", "WW", "CMD", "CD", "C", "K"), fr.map { it.code }.toSet())
        assertTrue(ch.all { it.sources == listOf("wikipedia-ch") } && fr.all { it.sources == listOf("wikipedia-fr") })
    }

    /** Names are compared without titles and small words; two places must not become one by that. */
    @Test fun `no two places of a country share a name only because it is folded`() {
        val merged = ShippedAssets.packs.values.flatMap { p ->
            p.regions.filter { !it.bonus }.groupBy { PlateParser.foldPlace(it.name) }.filter { (_, regions) -> regions.map { PlateParser.foldName(it.name) }.distinct().size > 1 }
                .map { (name, regions) -> "${p.code} $name: " + regions.map { it.code }.sorted().joinToString(" ") }
        }
        // The city beside its district (a choice), and districts the source writes in two ways.
        assertEquals(listOf("DE rostock: BÜZ DBR GÜ HRO LRO ROS TET", "DE neustadt aisch bad windsheim: NEA SEF UFF", "DE neustadt waldnaab: NEW VOH"), merged)
    }

    @Test fun `the search in a list finds a name however it is written`() {
        for ((query, name) in listOf("Frankfurt am Main" to "Frankfurt/Main, Stadt", "Sankt Wen" to "St. Wendel", "St. Wen" to "St. Wendel", "Hansestadt Ro" to "Hansestadt Rostock", "muench" to "München", "zell am" to "Zell am See"))
            assertTrue(PlateParser.isInName(query, name), query)
        assertTrue(!PlateParser.isInName("", "München") && !PlateParser.isInName("Ulm", "München"))
    }
}
