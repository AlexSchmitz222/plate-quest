// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import io.github.alexschmitz222.platequest.core.ShippedReading.countries
import io.github.alexschmitz222.platequest.core.ShippedReading.isStored
import io.github.alexschmitz222.platequest.core.ShippedReading.packs
import io.github.alexschmitz222.platequest.core.ShippedReading.read
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sentences made from the packs, not thought up: every code with its own place, every place in every form, plates
 * written like every format with every country selected, roads, borders and spelling. A new pack is tested by itself.
 */
class PlateDataTest {
    private class Case(val said: String, val selected: String, val expected: String) {
        val found by lazy { read(said, selected) }
        override fun toString() = "$selected: $said → $found, not $expected"
    }

    /** Fails with some of the [cases] that are not [right]. */
    private fun check(cases: List<Case>, right: (Case) -> Boolean) {
        assertTrue(cases.isNotEmpty())
        val wrong = cases.parallelStream().filter { !right(it) }.toList()
        assertEquals(emptyList(), wrong.take(20), "${wrong.size} of ${cases.size}")
    }

    private val regional = packs.filter { it.regions.isNotEmpty() }
    private val selectable = packs.filter { it.partOf == null }
    private val germany = regional.first { it.code == "DE" }

    /** What people call the place: each district of a shared code, without what stands behind a comma or in brackets. */
    private fun names(r: Region) =
        (r.name.split('/').map { it.substringBefore(',').substringBefore('(').substringBefore(" – ").trim() } + listOfNotNull(r.origin)).filter { it.isNotEmpty() }.distinct()

    private fun fits(country: String, text: String) = countries.first { it.code == country }.matchesFormat(text)

    @Test fun `every code beside its own place is that code`() {
        val forms = listOf(
            "%c %n", "%c ist %n", "%c für %n", "%c steht für %n", "%c %n gesehen", "%c in %n gesehen", "Kennzeichen %c %n", "Das Kennzeichen ist %c, %n", "Da vorne steht %c %n", "%n %c", "I saw %c %n",
        )
        // LK and SK are also short for Landkreis and Stadtkreis; A and I are words ("I was in Innsbruck").
        val unsure = setOf("LK", "SK", "A", "I")
        val cases = regional.flatMap { p -> p.regions.filter { !it.special && it.code !in unsure }.flatMap { r -> names(r).flatMap { n -> forms.map { f ->
            Case(f.replace("%c", r.code).replace("%n", n), p.code, "${p.code} ${r.code}")
        } } } }
        // One district is named after another one's code: "Main-Taunus-Kreis in Frankfurt Main-Höchst".
        check(cases) { it.found == it.expected || !isStored(it.found) && " in Frankfurt" in it.said }
    }

    @Test fun `with another country selected it is found there, or not at all`() {
        val cases = regional.flatMap { p -> val away = if (p.code == "DE") "AT" else "DE"
            p.regions.filter { !it.special }.flatMap { r -> listOf("%c %n", "%n %c").map { f -> Case(f.replace("%c", r.code).replace("%n", names(r)[0]), away, "${p.code} ${r.code}") } } }
        // Neunkirchen (NK) is in both.
        check(cases) { it.found == it.expected || !isStored(it.found) || "Neunkirchen" in it.said }
    }

    @Test fun `every place counts in a sentence as it does alone`() {
        val forms = listOf("Kennzeichen %n", "Das Kennzeichen ist %n", "Das Auto da vorne hat das Kennzeichen %n", "The plate is %n")
        val names = regional.flatMap { p -> p.regions.filter { !it.bonus }.flatMap { r -> names(r).map { p.code to it } } }.distinct().filter { it.second != "Land" }
        // These are everyday words too ("Das Kennzeichen ist eure Sache"): offered.
        val words = setOf("Eure", "Lot", "Nord", "Var")
        check(names.flatMap { (country, n) -> val alone = read(n, country); forms.map { Case(it.replace("%n", n), country, if (n in words && it != forms[0]) alone.replace(" ", "? ") else alone) } }) { it.found == it.expected }
    }

    @Test fun `a place that is only talked about is not stored`() {
        val forms = listOf(
            "Welches Kennzeichen hat %n", "Which plate has %n", "What plate does %n have", "%n hat ein neues Kennzeichen", "%n has a new plate", "Was ist das Kennzeichen von %n", "Wie heißt das Kennzeichen von %n",
            "Welches Kennzeichen gehört zu %n", "Gibt es ein Kennzeichen für %n", "Kennt jemand das Kennzeichen von %n", "Ich war gestern in %n", "Wir fahren nach %n", "%n ist schön", "Der Zug nach %n hat Verspätung",
            "In %n habe ich ein Kennzeichen gesehen", "Das Kennzeichen habe ich in %n gesehen", "Das Kennzeichen wurde in %n gestohlen", "I lost my plate in %n", "We are going to %n", "Das Auto steht in %n", "The car is in %n",
        )
        fun places(pack: CountryPack) = pack.regions.filter { !it.bonus }.map { names(it)[0] }.filter { n -> n.all { it.isLetter() } }.distinct()
        val german = places(germany).map { "DE" to it }
        assertTrue(german.size > 100)
        // Also where another country is selected: then the place is looked up elsewhere.
        val away = regional.flatMap { p -> places(p).filterIndexed { n, _ -> n % 5 == 0 }.flatMap { n -> listOf("DE", "AT", "FR", "NL").minus(p.code).map { it to n } } }
        check(forms.flatMap { f -> (german + away).map { (selected, n) -> Case(f.replace("%n", n), selected, "nothing") } }) { !isStored(it.found) }
    }

    @Test fun `a road is no plate, and hides none`() {
        val roads = listOf("A 8", "A 100", "B 12", "B 304", "L 1140", "K 5", "S 8", "U 6", "E 45", "A8", "B12")
        val without = listOf(
            "Auf der %r habe ich ein Kennzeichen gesehen", "Das Kennzeichen habe ich auf der %r gesehen", "The plate was on the %r", "Auf der %r ist Stau", "Stau auf der %r", "Das Kennzeichen auf der %r", "Ein Kennzeichen an der %r",
            "On the %r I saw a plate", "Die %r ist gesperrt", "Das Auto mit dem Kennzeichen fuhr auf der %r", "Das Kennzeichen lag neben der %r", "Wir nehmen die %r",
        )
        check(without.flatMap { f -> roads.flatMap { r -> selectable.map { Case(f.replace("%r", r), it.code, "nothing") } } }) { !isStored(it.found) }
        val with = listOf("Auf der %r habe ich das Kennzeichen M AB 123 gesehen", "Das Kennzeichen M AB 123 habe ich auf der %r gesehen", "On the %r I saw the plate M AB 123", "Auf der %r fuhr M AB 123 vor mir")
        check(with.flatMap { f -> roads.map { Case(f.replace("%r", it), "DE", "DE M") } }) { it.found == it.expected }
    }

    @Test fun `a country on the way does not decide whose plate it is`() {
        val forms = listOf(
            "An der Grenze zu %o habe ich das Kennzeichen %p gesehen", "Kurz vor %o %p gesehen", "In der Nähe von %o steht %p", "Richtung %o %p", "Richtung %o fährt %p", "Auf dem Weg nach %o %p gesehen", "Hinter %o %p gesehen",
            "Bei %o habe ich %p gesehen", "%p kurz vor %o", "%p Richtung %o", "Zwischen Deutschland und %o fuhr %p", "Near %o I saw %p", "At the border to %o I saw the plate %p", "In %o steht %p", "Das Auto in %o hat das Kennzeichen %p",
        )
        val plates = mapOf("DE" to "M AB 123", "AT" to "KG 123 AB", "CH" to "ZH 123456", "PL" to "WI 255RY", "RO" to "CJ 12 ABC", "SI" to "LJ 898-KP", "CZ" to "1A2 3456", "IE" to "241-D-12345", "BG" to "CA 1234 AB")
        // In Italy "KG 123 AB" may be a plate of Italy.
        val cases = plates.flatMap { (country, plate) -> val alone = read(plate, country)
            selectable.filter { it.code != country && !fits(it.code, plate) }.flatMap { o -> forms.map { f -> Case(f.replace("%o", countries.first { it.code == o.code }.name).replace("%p", plate), country, alone) } } }
        check(cases) { it.found == it.expected }
    }

    @Test fun `any word is an example of its first letter`() {
        val words = "Bus Tor Tag Rad Eis Dog Man Bed New Berta Haus Hund Baum Auto Apfel Igel Kind Kuh Licht Mutter Nase Ofen Pferd Regen Sonne Tisch Uhr Vater Wasser Zug Bär Fisch Gans Not Ohr Rat See Tee War Wal apple boy cat fox king sun zebra"
        check(words.split(' ').flatMap { w -> val letter = w.take(1).uppercase(); val alone = read(letter); val both = read("M$letter 12")
            listOf("$letter wie $w", "$letter as in $w", "$letter for $w", "Kennzeichen $letter wie $w").map { Case(it, "DE", alone) } + listOf("M wie Martha $letter wie $w 12", "M as in man $letter as in $w 12").map { Case(it, "DE", both) }
        }) { it.found == it.expected }
        check(listOf("I like it", "I like ice cream", "I like the car", "I like Ina", "A for effort", "So wie immer").map { Case(it, "DE", "nothing") }) { !isStored(it.found) }
    }

    /** A plate written like [pattern], always the same for a [seed]. */
    private fun plate(pattern: String, seed: Int): String {
        var next = seed
        fun one(from: String): Char { next = (next * 7 + 5) % 1009; return from[next % from.length] }
        return Regex("([@#])(?:\\{(\\d),(\\d)\\})?").replace(pattern) { m ->
            val (kind, least, most) = m.destructured
            (1..(if (least.isEmpty()) 1 else (if (seed % 2 == 0) most else least).toInt())).map { one(if (kind == "@") "ABCDEFGHJKLMNPRSTUVWXYZ" else "123456789") }.joinToString("")
        }
    }

    private class Plate(val country: String, val text: String, code: String?) {
        val reading = country + (code?.let { " $it" } ?: "")
    }

    /** Plates written like the formats of the pack, with a real code where such a plate shows one. */
    private fun plates(pack: CountryPack): List<Plate> = pack.formats.flatMap { f -> (1..12).map { n ->
        val text = plate(f.pattern, n * 37)
        val codes = pack.regions.filter { !it.bonus }.map { it.code }
        if (codes.isEmpty() || pack.code == "FR" && '-' in f.pattern || pack.code == "CZ" && f.pattern[0] == '@') return@map Plate(pack.code, text, null)
        codes.indices.map { codes[(it + n * 31) % codes.size] }.firstNotNullOf { c ->
            val plate = when (pack.code) {
                "FR" -> text.substringBeforeLast(' ') + " " + c
                "CZ" -> text[0] + c + text.drop(2)
                "IE" -> text.split('-').let { "${it[0]}-$c-${it[2]}" }
                else -> c + text.dropWhile { it.isLetter() }
            }
            Plate(pack.code, plate, c).takeIf { f.matches(plate) }
        }
    } }

    /**
     * Plates that show no code but look as if they did: they begin with the code of another country, and a single letter
     * at the end is the one of a country.
     */
    private fun misleading(pack: CountryPack): List<Plate> {
        val codes = regional.flatMap { it.regions }.filter { !it.bonus }.map { it.code }.distinct()
        return if (pack.regions.isNotEmpty()) emptyList() else plates(pack).mapIndexedNotNull { n, p ->
            val head = p.text.takeWhile { it.isLetter() }
            val code = codes.filter { it.length == head.length && it.all { c -> c.isLetter() } }.let { if (it.isEmpty()) return@mapIndexedNotNull null else it[n * 31 % it.size] }
            val rest = p.text.drop(head.length)
            val end = if (Regex(".*[ -]\\p{L}").matches(rest)) rest.dropLast(1) + "DABFLIPSE"[n % 9] else rest
            Plate(pack.code, code + end, null)
        }
    }

    @Test fun `a plate of every format is its country's, a choice, or one of a country that writes it alike`() {
        val all = selectable.flatMap { plates(it) + misleading(it) }
        assertTrue(all.size > 700)
        val cases = all.flatMap { p -> selectable.map { Case(p.text, it.code, p.reading) } }
        check(cases.filter { it.selected == it.expected.take(2) }) { it.found == it.expected || !isStored(it.found) && it.selected in it.found }
        // The selected country comes first, also where the plate is only nearly written like its own.
        check(cases.filter { it.selected != it.expected.take(2) }) { !isStored(it.found) || it.found == it.expected || it.found.take(2) == it.selected || fits(it.found.take(2), it.said) }
        val said = all.flatMap { p -> listOf(p.country, "DE", "AT", "FR", "NL").distinct().flatMap { s -> val alone = read(p.text, s); listOf("Da vorne steht das Kennzeichen %p", "Auf der Autobahn fuhr %p vor mir").map { Case(it.replace("%p", p.text), s, alone) } } }
        check(said) { it.found == it.expected || !isStored(it.found) }
    }

    /**
     * "SAB 12" is written like a Finnish plate and "B 1234" like one of Luxembourg, but both begin with a code of Germany.
     * Only where that country is selected itself it may count at once.
     */
    @Test fun `a code with a number is never stored as a country that only writes its plates like that`() {
        class Said(val country: String, val case: Case)
        // Czechia and Ireland have their codes inside the plate, so "T 1234" is none of theirs.
        val coded = regional.filter { it.code !in setOf("CZ", "IE") }.flatMap { p -> p.regions.filter { r -> r.code.all { it.isLetter() } }.map { p to it } }
        val forms = listOf("%c 12", "%c 1234")
        val typed = coded.flatMap { (p, r) -> forms.map { p.code to it.replace("%c", r.code) } }
        val sentences = coded.filter { (p, r) -> p == germany && !r.bonus }.flatMap { (p, r) -> listOf("%c 123", "Da vorne steht das Kennzeichen %c 12").map { p.code to it.replace("%c", r.code) } }
        val cases = (typed + sentences).flatMap { (country, text) -> selectable.map { Said(country, Case(text, it.code, "$country or a question")) } }
        assertTrue(cases.size > 100_000)
        val wrong = cases.parallelStream().filter { s ->
            val found = s.case.found
            val isCode = ' ' in found && '?' !in found
            // The letter of Luxembourg itself, and a plate of the selected country, need no question.
            !(isCode || found == s.case.selected || found.startsWith(s.case.selected + "?") || '?' in found && s.country in found.split(' ', '?'))
        }.toList()
        assertEquals(emptyList(), wrong.take(20).map { it.case }, "${wrong.size} of ${cases.size}")
    }

    @Test fun `a code with a number asks for the country, letters that are no code do not`() {
        for (spoken in listOf(true, false)) {
            assertEquals("? DE FI", read("SAB 12", "NL", spoken))
            assertEquals("? DE FI CH", read("WUE 12", "NL", spoken), "WÜ without its umlaut")
            assertTrue(read("L 1234", "NL", spoken).let { it.startsWith("? ") && "DE" in it && "LU" in it }, "Leipzig, Linz or Luxembourg")
            assertEquals("FI", read("SAB 12", "FI", spoken))
            assertEquals("LU", read("B 1234", "LU", spoken))
            assertEquals("FI", read("XQX 12", "NL", spoken))
        }
    }
}
