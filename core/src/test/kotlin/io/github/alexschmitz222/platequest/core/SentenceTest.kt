// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import io.github.alexschmitz222.platequest.core.ShippedReading.countries
import io.github.alexschmitz222.platequest.core.ShippedReading.packs
import io.github.alexschmitz222.platequest.core.ShippedReading.parsers
import io.github.alexschmitz222.platequest.core.ShippedReading.read
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What the app makes of whole sentences ([ShippedReading] explains the results). Sentences made from the packs are in
 * [PlateDataTest].
 */
class SentenceTest {
    private fun check(vararg expected: Pair<String, String>, selected: String = "DE") {
        val wrong = expected.flatMap { (said, found) -> listOf(true, false).map { Triple(said, found, read(said, selected, it)) } }.filter { it.second != it.third }
        assertEquals(emptyList(), wrong.distinct())
    }

    @Test fun `a plate in front of the word for it`() = check(
        "M ist das Kennzeichen in München" to "DE M", "HH ist das Kennzeichen in Hamburg" to "DE HH", "MB war das Kennzeichen am Auto" to "DE MB",
        "MB Kennzeichen vom roten Auto" to "DE MB", "MB plate on the red car" to "DE MB", "MB habe ich als Kennzeichen da vorne gesehen" to "DE MB",
        "M AB 123 steht auf dem Kennzeichen da vorne" to "DE M", "Da ist ein MB Kennzeichen" to "DE MB", "Auf dem Parkplatz steht MB als Kennzeichen" to "DE MB", "M ist das Kennzeichen von München" to "DE M",
        "ZH ist das Kennzeichen vom Auto da vorne" to "CH ZH",
    )

    @Test fun `a plate behind the word for it, wherever the car is`() = check(
        "Das Kennzeichen da vorne ist M AB 123" to "DE M", "Das Kennzeichen in Hamburg ist HH" to "DE HH", "Um 12 Uhr habe ich das Kennzeichen M AB 123 gesehen" to "DE M",
        "Da vorne auf der A 8 ein Auto mit dem Kennzeichen M AB 123" to "DE M", "Kennzeichen Miesbach da vorne" to "DE MB", "Kennzeichen MB 12 am roten Auto" to "DE MB",
        "In Hamburg ist das Kennzeichen München" to "DE? M MU MUC", "So ist das Kennzeichen München" to "DE? M MU MUC", "Wo ist das Kennzeichen München" to "DE? M MU MUC",
        "Kennzeichen OF" to "DE OF", "Kennzeichen da" to "DE DA", "Kennzeichen Zell am See" to "AT ZE", "Das Kennzeichen ist Kehl" to "DE KEL",
    )

    @Test fun `a plate without the word for it`() = check(
        "Da vorne steht M AB 123" to "DE M", "Auf der Autobahn fuhr HH AB 1234 vor mir" to "DE HH", "Ich habe MB 12 gesehen" to "DE MB", "MB 12 da vorne" to "DE MB",
        "Ich habe Miesbach gesehen" to "DE MB", "I saw MB" to "DE MB", "Da vorne steht MB 12" to "DE MB", "in ab 123" to "DE IN", "Da vorne steht ein M AB 123" to "DE M",
        // Only offered: a code alone may be a shop, a code with a number a road or a car, a name the driver.
        "MB da vorne" to "DE? MB", "Auf dem Parkplatz sah ich MB 12" to "DE? MB", "Das ist ein SLK 200" to "DE? SLK S SL", "Das ist Essen" to "DE? E",
        "F AB 123 CD 75" to "FR 75", "S ABC 123" to "AT S", "1-1" to "DE 1-1",
    )

    @Test fun `a part of a plate is never taken for one`() {
        check("Kennzeichen CJ 12 ABC" to "RO CJ", "Da vorne steht CJ 12 ABC" to "RO CJ", "Kennzeichen W 1234 AB gesehen" to "AT W")
        check("Da vorne steht SAW AB 12" to "DE SAW", "Kennzeichen IS AB 12 gesehen" to "DE IS", selected = "AT")
        check("Kennzeichen VW Golf" to "-", "MB 12" to "? DE SI FI CH", "Kennzeichen Qqqqqq 12" to "-", "Kennzeichen 75" to "FR 75", selected = "FR")
    }

    @Test fun `where the car is, is not where its plate is from`() {
        check(
            "Das Auto in Österreich hat das Kennzeichen M AB 123" to "DE M", "Das Auto hier in Holland hat das Kennzeichen M AB 123" to "DE M",
            "Das Auto in Österreich hat das Kennzeichen W 1234" to "AT W", "Das Auto hier in Holland hat das Kennzeichen AB 123 C" to "NL",
            "Innsbruck Land Österreich" to "AT IL",
        )
        check("Das Auto hier in Deutschland hat das Kennzeichen ZH 1234" to "CH ZH", "Das Auto aus Deutschland hat das Kennzeichen M AB 123" to "DE M", selected = "CH")
    }

    @Test fun `the findings of the review of 0_15_4`() {
        check(
            "An der Grenze zu Holland habe ich das Kennzeichen M AB 123 gesehen" to "DE M", "Kurz vor Belgien M AB 123 gesehen" to "DE M", "HH Hamburg" to "DE HH", "HH wie Hamburg" to "DE HH", "MB ist Miesbach" to "DE MB", "B Berlin" to "DE B",
            "Auf der A 8 habe ich ein Kennzeichen gesehen" to "-", "Welches Kennzeichen hat Miesbach" to "DE? MB", "Berlin hat ein neues Kennzeichen" to "DE? B", "Which plate has Ulm" to "DE? UL",
            "Das Kennzeichen ist Hamburg" to "DE HH", "Das Auto da vorne hat das Kennzeichen Bremen" to "DE HB", "I saw Hamburg" to "DE HH", "M as in man" to "DE M", "B wie Bus" to "DE B", "M wie Martha B wie Bus 12" to "DE MB",
            // Bucharest, or a plate with a wish in Bregenz; but never the "123 ABC" of Belgium.
            "B 123 ABC" to "? AT RO", "LX-UR-09" to "? DE NL AT",
        )
        // Leipzig or Linz, not Luxembourg; Lucerne, because the codes of the selected country come first.
        check("L AB 1234" to "? AT DE", "LU AB 1234" to "CH LU", "DE M AB 123" to "DE M", selected = "CH")
        check("Paris 75" to "FR 75", "Département 75" to "FR 75", "SH-123-Z" to "? NL AT", "AB 123 CD 2 A" to "FR 2A", "1234 AB 7 5" to "FR 75", "AX-81-69" to "? NL PT CZ", selected = "FR")
        check("ZH-219-D" to "? AT NL", "Da vorne steht ZH-219-X" to "? AT NL", "Da fuhr M AB 123 D vor mir" to "DE M", selected = "AT")
        // A new French plate shows no code, so an Austrian one that fits does not decide.
        check("GS-516-KF" to "? FR IT SK SI AT", "LJ-123-AB" to "? FR IT SK SI AT", selected = "FR")
        check("A 3816 S" to "? ES AT", "C 3613 L" to "? ES AT", "D M AB 123" to "DE M", selected = "ES")
        // The country is said: nothing is left to ask but the place.
        check("AB-123-CD Frankreich" to "? FR", "Frankreich AB-123-CD" to "? FR", "AB-123-CD Italien" to "IT", "Kurz vor Frankreich AB-123-CD gesehen" to "? FR IT SK SI AT", "B 123 ABC Rumänien" to "RO B")
        // The doubt stays where another country knows the place.
        check("Which plate has Ulm" to "DE? UL", "Berlin hat ein neues Kennzeichen" to "DE? B", "Hat das Auto das Kennzeichen M AB 123" to "DE M", selected = "AT")
        check("CBR 7C" to "PL CBR", "KR 12AC" to "PL? KR", selected = "PL")
        check("LJ A1-23B" to "SI LJ", selected = "SI")
        // A place of another country, not one that nearly sounds like it (Aurich).
        check("Zürich" to "CH ZH", "Kennzeichen Zürich" to "CH ZH", "Euskirchen" to "DE EU")
        check("Euskirchen" to "DE EU", "Kennzeichen BD 4 AB 12" to "AT? BD", selected = "AT")
        // Typed "Paris 75" is no German plate PAR-IS 75 either.
        check("Paris 75" to "FR 75", "Département 75" to "FR 75", "AB-123-CD 75" to "FR 75")
    }

    @Test fun `letters without a gap are cut where that gives a whole plate`() {
        check(
            "Siegfried Anton Berta 12" to "DE S", "SAB12" to "DE S", "Hotel Hotel Alpha Bravo 12" to "DE HH", "Martha Otto Siegfried AB 12" to "DE MOS", "Martha Berta 12" to "DE MB",
            // Two ways to cut: asked.
            "Martha Anton Berta 123" to "DE? M MA", "mike alpha bravo 123" to "DE? M MA", "MAB123" to "DE? M MA", "Kennzeichen MAB123" to "DE? M MA",
            // With a gap behind it the code may be meant as well, as in "MB 12".
            "MAB 123" to "DE? MAB M MA", "SAB 12" to "DE? SAB S", "MB 12" to "DE MB",
        )
        check("KRA 12345" to "PL KRA", selected = "PL")
    }

    @Test fun `a country alone is counted or chosen, diplomats only where the text says so`() {
        for (pack in packs) for (name in listOfNotNull(pack.name, ShippedAssets.texts["de"]?.countries?.get(pack.code)?.name, ShippedAssets.texts["en"]?.countries?.get(pack.code)?.name).distinct()) {
            val found = if (pack.regions.isEmpty()) pack.code else "? ${pack.code}"
            check(name to found, "Kennzeichen $name" to found, "$name bitte" to found)
        }
        check(
            "Italien" to "IT", "Netherlands" to "NL", "Kennzeichen Italien" to "IT", "Neuer Fund Italien" to "IT", "Österreich" to "? AT",
            "Diplomat Italien" to "DE 0-65", "Diplomaten Italien" to "DE 0-65", "Diplomatenkennzeichen USA" to "DE 0-17", "Botschaft Italien" to "DE 0-65", "0-65" to "DE 0-65", "0 65-123" to "DE 0-65",
            // The code is what stands on the plate, so it says it as well.
            "0-17 USA" to "DE 0-17", "0-65 Italien" to "DE 0-65", "Diplomat Angola" to "DE 0-12", "Diplomatenauto aus der Türkei" to "DE 0-137", "Diplomatenauto aus den USA" to "DE 0-17",
            // No country of the app, and nothing says that diplomats are meant.
            "China" to "-", "Türkei" to "-", "USA" to "-", "Das ist Italien" to "-", "Aus Italien" to "-", "Nach Italien" to "-",
        )
    }

    @Test fun `the name of a country never finds its diplomats without a word for them`() {
        val diplomats = packs.first { it.code == "DE" }.regions.filter { it.special && it.name.startsWith("Diplomaten: ") }
        assertTrue(diplomats.size > 200, "${diplomats.size}")
        val found = diplomats.map { it.name.removePrefix("Diplomaten: ") }.distinct().flatMap { listOf(it, "Kennzeichen $it", "Ein Auto aus $it") }.associateWith { read(it) }
        assertEquals(emptyMap(), found.filterValues { "0-" in it })
        // Organisations have codes in capitals in their names ("UN"), countries have none to store.
        assertEquals(emptyMap(), found.filter { (said, read) -> read.startsWith("DE ") && said.split(PlateParser.TOKEN_SPLIT).none { it.length > 1 && it == it.uppercase() } })
        // Nor is a country a name that is nearly called like it ("Angela"); "Sierra" and "Ökonom" are words of an alphabet.
        val words = diplomats.flatMap { it.name.removePrefix("Diplomaten: ").split(PlateParser.TOKEN_SPLIT) }.filter { it.length > 3 }.distinct()
        assertEquals(setOf("Sierra", "Ökonomie"), words.filter { SpellingAlphabet.letterFor(it) != null }.toSet())
    }

    @Test fun `places as people write them`() {
        check(
            "Rostock" to "DE? HRO LRO ROS BÜZ DBR GÜ TET", "Hansestadt Rostock" to "DE HRO", "Landkreis Rostock" to "DE? LRO ROS BÜZ DBR GÜ TET", "Frankfurt am Main" to "DE F", "Frankfurt/Main" to "DE F",
            "Frankfurt" to "DE? F FF", "Frankfurt an der Oder" to "DE FF", "Frankfurt Oder" to "DE FF", "Sankt Wendel" to "DE WND", "St. Wendel" to "DE WND", "St. Goar" to "DE GOA", "Sankt Pölten" to "AT P", "Sankt Gallen" to "CH SG",
            "Landeshauptstadt Stuttgart" to "DE S", "Universitätsstadt Tübingen" to "DE TÜ", "Halle an der Saale" to "DE HAL", "Hanau am Main" to "DE HU", "Kennzeichen Frankfurt am Main" to "DE F",
        )
    }

    @Test fun `a place with the rest of its plate`() {
        check(
            "München AB 123" to "DE M", "Rosenheim A 12" to "DE RO", "Hamburg XY 12" to "DE HH", "hamburg xy 12" to "DE HH", "Kennzeichen München AB 123" to "DE M", "Frankfurt am Main AB 12" to "DE F",
            "Frankfurt AB 12" to "DE? F FF", "Wien AB 123" to "AT W", "Hamburg 12" to "-", "Berlin ab 12" to "DE? B", "Hamburg um 12" to "DE? HH", "Côte-d'Or 21" to "FR 21",
        )
        check("München AB 123" to "DE M", selected = "AT")
    }

    @Test fun `codes without their umlaut and numbers in words`() {
        check(
            "toel ab 12" to "DE TÖL", "TOEL AB 12" to "DE TÖL", "Kennzeichen wue ab 123" to "DE WÜ", "ue ab 12" to "DE UE", "M A B eins zwei drei" to "DE M", "HH XY neunundneunzig" to "DE HH",
            "Martha Berta eins zwei" to "DE MB", "M AB twenty three" to "DE M",
        )
        assertEquals(emptyList(), listOf("Golf drei", "Um drei", "Gleis drei", "VW eins", "Tue das nicht").filter { ShippedReading.isStored(read(it)) })
    }

    @Test fun `a sentence that asks for an entry`() = check(
        "Schreib M AB 123 auf" to "DE M", "Schreib Miesbach auf" to "DE MB", "Schreib mal MB auf" to "DE MB", "Trag Hamburg ein" to "DE HH", "Trag bitte M AB 123 ein" to "DE M", "Speichere MB" to "DE MB",
        "Füge Hamburg hinzu" to "DE HH", "Füge Kiel zur Sammlung hinzu" to "DE KI", "Neuer Fund HH" to "DE HH", "Neuer Fund: Miesbach" to "DE MB", "Add HH" to "DE HH", "Add MB to my list" to "DE MB",
        "Save Hamburg" to "DE HH", "I spotted MB" to "DE MB", "New find MB" to "DE MB", "Add 5" to "-", "Fund" to "-",
    )

    @Test fun `where something is said to be from`() = check(
        "Vor uns fährt ein Auto aus Stuttgart" to "DE S", "I just saw a plate from Berlin" to "DE B", "Auf der Autobahn fuhr ein rotes Auto aus Kiel vor mir" to "DE KI", "Da ist ein Auto aus dem Kreis Miesbach" to "DE MB",
        "Ich habe gerade ein Auto aus Frankfurt am Main gesehen" to "DE F", "Ein Auto aus Wien" to "AT W", "Kennzeichen M AB 123 aus Hamburg" to "DE M",
        // No word for a car or a plate, or something else is told about it: only offered. People are not from a plate.
        "Da ist einer aus Hamburg" to "DE? HH", "Ich habe ein Auto aus Hamburg" to "DE? HH", "Unser Auto aus Stuttgart ist kaputt" to "DE? S", "Tante Erna kommt aus Hamburg" to "-", "Kein Auto aus Hamburg" to "-",
        "Dresdner Kennzeichen" to "DE DD", "Ein Hamburger Kennzeichen" to "DE HH", "Ein Stuttgarter Auto" to "DE S", "Münchner Kennzeichen" to "DE? M MU MUC", "Wiener Kennzeichen" to "AT W", "Zürcher Kennzeichen" to "CH ZH",
        "Ein Hamburger" to "-", "Ein leerer Wagen" to "-",
        // Countries in the same forms.
        "Ein Auto aus Norwegen" to "NO", "Das Auto aus Holland da vorne" to "NL", "Kennzeichen aus Luxemburg" to "LU", "Das Kennzeichen ist aus Holland" to "NL", "A car from Belgium" to "BE", "Ein Auto aus Polen" to "? PL",
        "Norwegisches Kennzeichen" to "NO", "Dutch plate" to "NL", "Schweizer Kennzeichen aus Bern" to "CH BE", "Österreichisches Kennzeichen W 1234" to "AT W",
        // A make of car, a question, no car.
        "Ein italienisches Auto" to "-", "Ist das Auto aus Italien" to "-", "Kein Kennzeichen aus Holland" to "-",
    )

    @Test fun `every place in the new forms is found or offered`() {
        val places = packs.filter { it.regions.isNotEmpty() }.flatMap { p -> p.regions.filter { !it.bonus && PlateParser.foldPlace(it.name).let { n -> !OrdinaryWords.isPlace(n) && n !in OrdinaryWords } }.map { p.code to it } }
        val forms = listOf("Da vorne fährt ein Auto aus %s", "Trag %s ein", "I saw a plate from %s")
        val wrong = places.parallelStream().map { (country, r) ->
            val name = r.name.substringBefore('/').substringBefore(',').substringBefore('(').substringBefore(" – ").trim()
            val alone = read(name, country)
            forms.filter { form -> read(form.format(name), country).let { found -> found != alone && found.replace("? ", " ") != alone } }.map { "$country: " + it.format(name) }
        }.toList().flatten()
        assertEquals(emptyList(), wrong)
    }

    /** What belongs to a sentence must not hide a code: in capitals it counts in the new forms too. */
    @Test fun `no word around a plate is a place, and those that are codes are found in capitals`() {
        val words = with(SpokenInput) { listOf(VEHICLES, ENTRY, WITH_ENTRY, SEEN, SOMEONE, SCENE, POLITE, NOT, FROM_PLACE) }.flatten().distinct()
        assertEquals(emptyList(), words.filter { w -> packs.any { p -> p.regions.any { r -> PlateParser.foldPlace(r.name) == w || r.origin?.let(PlateParser::foldPlace) == w } } })
        val codes = words.map { it.uppercase() }.filter { w -> packs.first { it.code == "DE" }.regions.any { it.code == w } }
        assertTrue(codes.size > 5, "$codes")
        assertEquals(emptyList(), codes.flatMap { c -> listOf("Füge $c hinzu", "Neuer Fund $c", "Trag $c ein", "Kennzeichen $c", "Speichere $c AB 12").map { it to "DE $c" } }.filter { (said, found) -> read(said) != found }.map { it.first to read(it.first) })
    }

    @Test fun `a place that sounds like a name is a place`() {
        check("Angola" to "-", "Kennzeichen Angola" to "-", "Diplomat Angola" to "DE 0-12")
        assertEquals("DE A", read("Angela 12"))
    }

    @Test fun `a country without regions is found in a sentence by how its plates are written`() {
        check("Da vorne steht 1-ABC-123" to "BE", "Da steht ein BMW 320" to "-", "Um 12 Uhr fahren wir" to "-", selected = "BE")
        val belgium = countries.first { it.code == "BE" }
        for ((text, isPlate) in mapOf("1-ABC-123" to true, "Um 12 Uhr fahren wir" to false, "Hallo" to false, "M AB 123" to false))
            assertEquals(isPlate, FormatSearch.isPlateOf(belgium, text, countries), text)
    }

    @Test fun `no everyday sentence stores anything, whichever country is selected`() {
        val stored = EVERYDAY.trim().lines().parallelStream().map { said ->
            packs.map { Triple(it.code, said, read(said, it.code)) } +
                listOf("DE", "AT", "PL", "BE").flatMap { listOf(Triple(it, said.lowercase(), read(said.lowercase(), it)), Triple(it, said, read(said, it, spoken = false))) }
        }.toList().flatten().filter { (_, _, found) -> found != "-" && '?' !in found }
        assertEquals(emptyList(), stored)
    }

    @Test fun `every code is found by itself, with a number and in sentences`() {
        val forms = listOf("%s", "Kennzeichen %s", "Das Kennzeichen ist %s", "%s ist das Kennzeichen", "%s AB 12", "Kennzeichen %s AB 12 gesehen", "Da vorne steht %s AB 12", "Das Auto da vorne hat das Kennzeichen %s AB 12")
        val codes = packs.first { it.code == "DE" }.regions.filter { !it.special }.map { it.code }
        assertTrue(codes.size > 700)
        assertEquals(emptyList(), codes.flatMap { code -> forms.map { it.format(code) to "DE $code" } }.filter { (said, found) -> read(said) != found }.map { it.first })
    }

    /** What the reply to a single unsure hit tells to say (`car_choose_one`), however the speech recognition writes it. */
    @Test fun `every code of the selected country counts with the word for it in front`() {
        val wrong = packs.flatMap { p -> p.regions.flatMap { r -> listOf("Kennzeichen", "plate").flatMap { listOf("$it ${r.code}", "$it ${r.code.lowercase()}") }.map { Triple(p.code, r.code, it) } } }
            .filter { (country, code, said) -> read(said, country) != "$country $code" }
        assertEquals(emptyList(), wrong)
    }

    /** The same from another country: a few codes are words that belong to its name ("IN Deutschland"), but none is taken for another code. */
    @Test fun `a code with its country behind it is never taken for another one`() {
        val read = packs.flatMap { p ->
            val name = countries.first { it.code == p.code }.name
            p.regions.map { r -> Triple("Kennzeichen ${r.code} $name", "${p.code} ${r.code}", read("Kennzeichen ${r.code} $name", if (p.code == "DE") "AT" else "DE")) }
        }.filter { (_, expected, found) -> expected != found }
        assertEquals(emptyList(), read.filter { (_, _, found) -> found != "-" && '?' !in found })
        assertTrue(read.size < 12, "$read")
    }

    @Test fun `every name of a place finds the place or offers it`() {
        val wrong = packs.flatMap { p -> p.regions.flatMap { r -> listOfNotNull(r.name, r.origin).flatMap { listOf(it, "Kennzeichen $it") }.map { Triple(p.code, r.code, it) } } }
            // Nobody says the years some names have; and a name may belong to two codes, of which the current one counts.
            .filter { (_, _, said) -> said.none { it.isDigit() } }
            .filter { (country, code, said) -> read(said, country).let { found -> !found.startsWith("$country $code") && !found.startsWith("$country? ") } }
            .filter { (country, code, said) -> parsers.getValue(country).parse(said.removePrefix("Kennzeichen ")).let { r -> r !is ParseResult.Match || r.region.code == code } }
        assertEquals(emptyList(), wrong)
    }

    private companion object {
        const val EVERYDAY = """
Da vorne steht ein Auto
Da hinten kommt der Bus
In München war ich schon
In Hamburg regnet es
So ein schönes Auto
So ist das eben
Um acht fahren wir los
Um 12 Uhr fahren wir los
Am Montag wieder
Am 3. Mai fahren wir nach Berlin
Es regnet heute
Es ist 12 Uhr
An der Ampel links
An der nächsten Kreuzung rechts
Im Auto ist es warm
Ab morgen habe ich Urlaub
Ab 18 Uhr ist geschlossen
Wo ist das Auto
Wo steht das Auto
Was für ein Auto
Wer fährt da
Wie weit ist es noch
Wir sind gleich da
Ich bin gleich da
Ich bin in Köln
Bin ich blöd
Ist das ein Kennzeichen
Hast du das gesehen
Hast du das Auto gesehen
Das war knapp
Das war ein BMW
Das war ein roter BMW
Das ist ein BMW 320
Das ist ein VW Golf
Das ist ein Golf 7
Das ist ein Audi A 4
Da steht ein Audi A4
Da fährt ein Mercedes SL 500
Da steht ein SL 500
Da steht ein Porsche GT 3
Da vorne ist die A 8
Stau auf der A 8
Stau auf der A8 bei Ulm
Wir fahren auf der B 12
Wir fahren die B 12 entlang
Auf der B 12 kam mir ein Auto entgegen
Auf der A 9 ist Stau
Noch 5 km bis Ulm
Noch 12 km
Tempo 30
Hier ist Tempo 30
Die Ampel ist rot
Das Auto ist rot
Das Auto ist alt
Das ist gut
Das ist mir egal
Das ist neu
Das ist so
Das ist es
Das war es
Ja
Ja genau
Nein
Ja so ist es
Na gut
Na ja
Los geht es
Mach mal das Radio an
Mach das Licht aus
Wie wird das Wetter
Wie wird das Wetter in Hamburg
Wie spät ist es
Ruf Mama an
Ruf bitte Paul an
Paul kommt um 12
Anna und Paul sind da
Das ist Paul
Das ist Anna
Das sind Anna und Paul
Hallo
Hallo Paul
Guten Morgen
Guten Tag
Gute Nacht
Danke
Danke schön
Bitte sehr
Bis morgen
Bis bald
Bis 12 Uhr
Mir ist kalt
Mir ist es zu warm
Ich will nach Hause
Ich will ein Eis
Ich habe Hunger
Ich habe keine Lust
Ich habe das nicht gesehen
Ich sehe nichts
Ich sehe da nichts
Ich sehe ein Auto
Ich sehe zwei Autos
Ich sehe 3 Autos
Ich sehe da vorne ein rotes Auto
Hier steht nichts
Hier ist nichts
Da ist nichts
Da ist es
Da war es
Da war ich schon
Da war ein Auto
Dort steht es
Das Essen ist fertig
Das Auto kostet 5000 Euro
Das Auto hat 150 PS
Das Auto hat 1000 ccm
Das Auto ist 12 Jahre alt
Das Auto ist von 2012
Das war 2012
Heute ist der 3. Oktober
Es sind 25 Grad
Es sind noch 100 km
Die WM 2026 wird toll
Das ist die U 3
Die S 8 kommt gleich
Der ICE 123 hat Verspätung
Der RE 7 fällt aus
Wir treffen uns um 8
Wir sehen uns um 12
Ich komme um 5
Ich bin 12
Ich bin 12 Jahre alt
Er ist 5
Ich fahre nach Österreich
Ich fahre morgen nach Holland
Ich war in Luxemburg
Ich war 2026 in Luxemburg
Wir waren 2 Wochen in Österreich
Da ist ein Auto aus Polen
Das Auto kommt aus Frankreich
In Österreich gibt es Berge
In der Schweiz ist alles teuer
Belgien hat 11 Millionen Einwohner
Polen gegen Deutschland 2 zu 1
Deutschland gegen Österreich
Das Kennzeichen ist abgefallen
Das Kennzeichen fehlt
Das Kennzeichen ist weg
Das Kennzeichen ist rot
Das Kennzeichen ist neu
Das Kennzeichen ist alt
Das Kennzeichen ist ab
Das Kennzeichen ist nicht da
Das Kennzeichen ist nicht lesbar
Das Kennzeichen ist schmutzig
Das Kennzeichen da vorne ist rot
Das Kennzeichen da kenne ich nicht
Das Kennzeichen kann ich nicht lesen
Das Kennzeichen habe ich nicht gesehen
Das Kennzeichen habe ich vergessen
Das Kennzeichen hatte ich schon
Das Kennzeichen kenne ich schon
Das Kennzeichen von Paul ist weg
Das Kennzeichen am Auto ist weg
Das Kennzeichen vom Auto da vorne ist schön
Das Kennzeichen ist aus Österreich
Das Kennzeichen kommt aus Polen
Da ist ein Kennzeichen
Da vorne ist ein Kennzeichen
Da vorne ist ein rotes Kennzeichen
Da ist ein altes Kennzeichen
Da ist ein EU Kennzeichen
Wo ist das Kennzeichen
Was ist das für ein Kennzeichen
Was für ein Kennzeichen ist das
So ein Kennzeichen habe ich noch nie gesehen
So ein schönes Kennzeichen
Ein H Kennzeichen
Das Auto hat ein H Kennzeichen
Das Auto hat ein E Kennzeichen
Das Auto hat kein Kennzeichen
Das Auto ohne Kennzeichen
Ich habe heute 12 Kennzeichen gesehen
Heute 5 Kennzeichen gefunden
Ich habe ein neues Kennzeichen
Neues Kennzeichen
Um 12 Uhr habe ich das Kennzeichen gesehen
Am Montag bekomme ich mein Kennzeichen
Im Winter ist das Kennzeichen schmutzig
Kennzeichen
Ein Kennzeichen mit 3 Buchstaben
Kennzeichen mit Umlaut
Welches Kennzeichen hat München
Welches Kennzeichen ist das
There is a car
There is a red car over there
This is a car
It is a car
I am here
I have no idea
I see a car
I see it
I see 3 cars
I saw it
I saw a red car
I was in Berlin
I was there
I like it
It is raining
It is 5
It is so hot
Is it far
Is this new
In the car
In 5 minutes
At 8 we go home
On the way home
On my way
As far as I know
As soon as possible
We are here
We go home at 5
We saw 3 cars
He is here
He is my son
She has a new car
My car is red
My new car
My son is 5
Let us go
Let me see
Go home
Go to sleep
No way
No idea
Oh no
Oh my god
Oh wow
OK go on
Yes
Yes it is
Hello
Hi there
Thank you
Thanks a lot
Good morning
How are you
How far is it
How old is it
What is it
What is that
What a car
Who is that
Why not
Call me at 5
Call mom
Turn on the radio
Turn left
The car is in the garage
The car is old
The car is new
The car has 150 hp
The sun is hot
The light is red
The plate is gone
The plate is new
The plate is red
The plate is on the car
The plate is not there
There is no plate
Where is the plate
What is the plate
What a nice plate
I have a new plate
I saw 3 plates today
I lost my plate
Is it a plate
a new plate
An old plate
On the plate is food
By the way
By 5 we are home
Do it
Do you see it
Me too
It was red
It was me
A car
A red car
A bus
A 5 minute walk
I am from Austria
I went to Holland in 2012
The car from Poland is red
Das ist ein VW
Das NRW Kennzeichen
I saw 75
Wo war 12
Da stehen 2 rote Autos
Das war um 12
Da vorne ist die Polizei
Tante Erna kommt aus Hamburg
Mein Onkel ist aus Stuttgart
Meine Freundin kommt aus Frankfurt am Main
Paul aus Berlin hat angerufen
Der Zug aus Hamburg hat Verspätung
Der Brief aus Miesbach ist da
Die Leute aus Köln feiern gern
Ich komme aus Dresden
Er ist ein Münchner
Ein Hamburger mit Pommes
Zwei Hamburger bitte
Ein Hamburger kostet 5 Euro
Ein Berliner mit Zucker
Wiener Würstchen für 3 Euro
Frankfurter Würstchen
Das ist ein italienisches Auto
Er fährt einen schwedischen Wagen
Der Käse aus Holland schmeckt gut
Wir fahren nach Italien
Im Urlaub waren wir in Norwegen
Italien ist schön
Holland ist flach
Unser Auto aus Stuttgart ist kaputt
Mein Auto kommt aus Italien
Am 24. Dezember kommt Oma
Am zweiten Mai geht es los
Im Jahr 2025 war das anders
Der Termin ist am 12. März um 9 Uhr
Seit 1998 wohne ich in Rosenheim
Wir treffen uns am 3. in Hamburg
Es ist zehn nach acht
In acht Tagen ist Ostern
Um drei holt mich Anna ab
Eins zwei drei los
Noch zwei Kilometer
Wir sind zu dritt
Bei Rosenheim ist auf der A 8 Stau
Die A 96 ist gesperrt
Hinter München wird die A 9 dreispurig
Nimm die B 2 bis Weilheim
Die Ausfahrt 57 ist zu
Der Liter kostet 1,79
Der Diesel kostet heute 1 Euro 65
Das macht 12 Euro 50
Drei Kaffee für 9 Euro
Das Ticket nach Berlin kostet 49 Euro
Schreib Mama eine Nachricht
Schreib das auf
Trag den Müll raus
Speichere das
Füge Salz hinzu
Notiere den Termin am Montag
Schreib Milch auf den Zettel
Neuer Versuch
My aunt is from Hamburg
She is from Italy
The train from Berlin is late
The letter from Paris is here
I am from Stuttgart
Save me a seat
Add some salt
Add two eggs
It costs 5 dollars
One two three go
See you on May 5
We met in 2019
Ein Auto aus zweiter Hand
Das Auto aus der Werbung
Ein Wagen aus Holz
Der Wagen aus München hat gewonnen
Ich habe ein Auto aus Stuttgart gekauft
Ich habe ein Auto aus Hamburg
I have a car from Berlin
I bought a car from Hamburg
Mein Auto ist aus Köln
Wir haben ein Auto aus Italien
Ein Auto aus Italien kostet viel
Kein Auto aus Hamburg
Das Auto kommt nicht aus Hamburg
Ein Mann aus Bremen
Einer aus Bremen hat angerufen
Einer aus Dresden
Eine aus Dresden
One from Paris
Italien gegen Spanien
Italien spielt heute
Spanien 2 Italien 1
Essen aus Italien
Wein aus Italien
Urlaub in Italien
Urlaub Italien
Nach Italien
In Italien
Aus Italien
Das ist Italien
Hier ist Italien
Holland in Not
Neuer Wagen
Neuer Wagen aus Italien
Neues Auto
Neuer Versuch bitte
Neuer Fund
Neuer Fund heute
Schreib Paul auf
Schreib Paul eine Nachricht
Schreib an Hamburg
Trag das ein
Trag mich ein
Trag dich in die Liste ein
Trag es in den Kalender ein
Add it to the list
Add me to the list
Add Paul to the list
Save it
Save my place
Save the date
Collect my things
Speichere die Datei
Speichere Paul
Füge es zur Liste hinzu
Füge Paul hinzu
Notiere 12 Eier
Notier dir das
Add 3 eggs
Save 20 euros
Speichere 12
Trag 8 Stunden ein
Schreib 5 Euro auf
Trag 12 Uhr ein
Der alte Wagen
Alter Wagen
Roter Wagen
Weiter Wagen
Mancher Wagen
Ein halber Wagen
Dieser Wagen
Unser Wagen
Großer Wagen
Kleiner Wagen
Schneller Wagen
Langer Wagen
Leerer Wagen
Teurer Wagen
Sieger Auto
Das andere Auto
Welcher Wagen
Hamburger bestellen
Ein Hamburger im Auto
Berliner Mauer
Frankfurter Buch
Tor eins
Gleis drei
Gate two
Paul drei Äpfel
Golf drei
Golf zwei
BMW drei
VW eins
Anna ist drei
Anna eins
A one way street
Track one
Um eins
Ab drei
Es ist eins
In zwei Tagen
Tag eins
Teil zwei
Kapitel drei
Platz eins
Ich nehme eins
Bus acht
Linie acht
Die A acht
Auf der A acht ist Stau
Stau auf der B zwölf
Rosenheim 12 Uhr
Hamburg um 12
Stau München A 8
Bei München auf der A 9
Berlin am 3. Mai
Hamburg am Montag
Köln in 5 Minuten
Köln 5 km
Bremen 1 zu 0
Bayern München 3
München am 5. Mai
Ulm an 12 Uhr 10
Kassel ab 12 Uhr 30
Berlin ab 12
Hamburg an 12
Paul um 12
Anna am 12. Mai
Martha hat 12 Euro
Otto ist 50
Anton und Berta
Anton Berta 3 Uhr
Was tue ich
Tue das nicht
True story
Tue es
Fund
Deutsches Auto
Ein deutscher Wagen
Deutsche Autos sind gut
Ein französischer Wagen
A French car
French toast
Swiss cheese
Polish my car
Polnische Wurst
Das norwegische Auto ist weg
Dänisches Bettenlager
Spanische Fliege
Norwegischer Lachs
Italienisches Restaurant
Ein leerer Wagen
Kannst du mir das aufschreiben
Der Fund war 100 Jahre alt
Fund des Tages
Add a comment
Add water
Save energy
Save up
I spotted a mistake
I spotted a bird
I spotted Paul
I spotted you
Eintrag 5
Eintrag löschen
Letzten Eintrag löschen
Collect 200 dollars
Neuer Eintrag im Kalender
Neuer Eintrag um 12 Uhr
Neuer Fund in Ägypten
Neuer Fund in Köln
Schreib mir
Schreib dir das auf
Schreib nach Berlin
Schreib in Berlin
Trag die Einkäufe rein
Trag Sorge dafür
Speichere als PDF
Speichere unter A
Der Fund aus Hamburg ist alt
Das Auto kommt aus der Garage
Das Auto kommt aus der Werkstatt
The car from work
The car from next door
Ein Taxi nach Berlin
Ein Auto aus Papier
Auto Italien
Kennzeichen Holland war es nicht
Das Kennzeichen ist nicht aus Italien
Kein Kennzeichen aus Holland
Ist das Auto aus Italien
Ist das Kennzeichen aus Italien?
Woher kommt das Auto
Rot wie Rostock
Seit eins
Hotel eins
Zimmer drei
Kilo zwei
Zwei Kilo
Papa ist da
Mike und Charlie um 5
Victor ist 30
Emma 5 Jahre
Max drei
Hans Peter 50 Jahre
Karl Heinz ist 70
Otto Normal 1
Ludwig der 2
BMW 118
BMW118
Terminal zwei
Kreis eins
Berliner Auto Messe
Frankfurter Auto Ausstellung
Bremer Stadtmusikanten
"""
    }
}
