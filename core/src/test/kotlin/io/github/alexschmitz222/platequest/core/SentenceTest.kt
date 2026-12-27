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
        "MB da vorne" to "DE? MB", "Auf dem Parkplatz sah ich MB 12" to "DE? MB", "Das ist ein SLK 200" to "DE? SLK", "Das ist Essen" to "DE? E",
        "F AB 123 CD 75" to "FR 75", "S ABC 123" to "AT S", "1-1" to "DE 1-1",
    )

    @Test fun `a part of a plate is never taken for one`() {
        check("Kennzeichen CJ 12 ABC" to "RO CJ", "Da vorne steht CJ 12 ABC" to "RO CJ", "Kennzeichen W 1234 AB gesehen" to "AT W")
        check("Da vorne steht SAW AB 12" to "DE SAW", "Kennzeichen IS AB 12 gesehen" to "DE IS", selected = "AT")
        check("Kennzeichen VW Golf" to "-", "MB 12" to "? FI CH", "Kennzeichen Qqqqqq 12" to "-", "Kennzeichen 75" to "FR 75", selected = "FR")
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

    @Test fun `a place that sounds like a name is a place`() {
        check("Angola" to "DE 0-12", "Kennzeichen Angola" to "DE 0-12")
        assertEquals("DE A", read("Angela 12"))
    }

    @Test fun `a country without regions is found in a sentence by how its plates are written`() {
        check("Da vorne steht 1-ABC-123" to "BE", "Da steht ein BMW 320" to "-", "Um 12 Uhr fahren wir" to "-", selected = "BE")
        val belgium = countries.first { it.code == "BE" }
        for ((text, isPlate) in mapOf("1-ABC-123" to true, "Um 12 Uhr fahren wir" to false, "Hallo" to false, "M AB 123" to false))
            assertEquals(isPlate, FormatSearch.isPlateOf(belgium, text, countries), text)
    }

    @Test fun `no everyday sentence stores anything, whichever country is selected`() {
        val stored = EVERYDAY.trim().lines().flatMap { said ->
            packs.map { Triple(it.code, said, read(said, it.code)) } +
                listOf("DE", "AT", "PL", "BE").flatMap { listOf(Triple(it, said.lowercase(), read(said.lowercase(), it)), Triple(it, said, read(said, it, spoken = false))) }
        }.filter { (_, _, found) -> found != "-" && '?' !in found }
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
Ein Auto aus Holland
Da ist ein Auto aus Polen
Das Auto aus Holland da vorne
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
Das Kennzeichen ist aus Holland
Das Kennzeichen kommt aus Polen
Kennzeichen aus Luxemburg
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
A car from Belgium
The car from Poland is red
Das ist ein VW
Das NRW Kennzeichen
I saw 75
Wo war 12
Da stehen 2 rote Autos
Das war um 12
Da vorne ist die Polizei
"""
    }
}
