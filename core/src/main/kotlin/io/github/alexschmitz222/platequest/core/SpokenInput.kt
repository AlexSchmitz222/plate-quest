// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.Normalizer
import java.util.Locale

/** What a part of a sentence is read as: a plate text, with the country when the sentence named one. */
data class Spoken(val countryCode: String?, val text: String)

/**
 * The names a country can be called (in every language of the app, as in its pack, a few spoken
 * variants) and its codes (ISO and the letters of the European strip), folded for comparison.
 */
class CountryAliases(private val names: Map<String, Set<String>>, private val codes: Map<String, Set<String>>, private val adjectives: Map<String, String> = emptyMap()) {
    /** The country [folded] is the adjective of ("norwegisches", "Swiss"). */
    fun byAdjective(folded: String): String? = adjectives[folded]
    fun byName(folded: String): Set<String> = names[folded].orEmpty()
    fun byCode(folded: String): Set<String> = codes[folded].orEmpty()

    companion object {
        /** Spoken variants that no language file lists. */
        private val EXTRA = mapOf(
            "NL" to listOf("holland", "nederland", "niederlande", "niederlanden", "pays-bas"),
            "CZ" to listOf("czech republic", "tschechische republik", "tschechischen republik", "tschechei", "cesko", "ceska republika"),
            "DE" to listOf("deutschland", "germany", "allemagne", "bundesrepublik"),
            "AT" to listOf("oesterreich", "osterreich", "austria"),
            "CH" to listOf("schweiz", "suisse", "svizzera", "switzerland"),
            "LU" to listOf("luxemburg", "luxembourg", "letzebuerg"),
            "IE" to listOf("irland", "ireland", "eire"),
            "ES" to listOf("spanien", "espana", "espagne", "spain"),
            "GR" to listOf("griechenland", "greece"),
        )

        /** What comes from a country is called, folded: German (without its ending), then English. */
        private val ADJECTIVES = mapOf(
            "AT" to ("osterreichisch" to "austrian"), "BE" to ("belgisch" to "belgian"), "BG" to ("bulgarisch" to "bulgarian"), "CH" to ("schweizer" to "swiss"),
            "CZ" to ("tschechisch" to "czech"), "DE" to ("deutsch" to "german"), "DK" to ("danisch" to "danish"), "EE" to ("estnisch" to "estonian"), "ES" to ("spanisch" to "spanish"),
            "FI" to ("finnisch" to "finnish"), "FR" to ("franzosisch" to "french"), "HU" to ("ungarisch" to "hungarian"), "IE" to ("irisch" to "irish"), "IT" to ("italienisch" to "italian"),
            "LT" to ("litauisch" to "lithuanian"), "LU" to ("luxemburgisch" to "luxembourgish"), "NL" to ("niederlandisch" to "dutch"), "NO" to ("norwegisch" to "norwegian"),
            "PL" to ("polnisch" to "polish"), "PT" to ("portugiesisch" to "portuguese"), "RO" to ("rumanisch" to "romanian"), "SE" to ("schwedisch" to "swedish"),
            "SI" to ("slowenisch" to "slovenian"), "SK" to ("slowakisch" to "slovak"),
        )
        private val ENDINGS = listOf("", "e", "er", "es", "en", "em")

        fun of(packs: Collection<CountryPack>, texts: Map<String, LanguageTexts>): CountryAliases {
            val names = HashMap<String, MutableSet<String>>()
            val codes = HashMap<String, MutableSet<String>>()
            fun name(alias: String?, code: String) { alias?.let { SpokenInput.fold(it) }?.takeIf { it.length >= 3 }?.let { names.getOrPut(it) { mutableSetOf() } += code } }
            fun code(alias: String?, code: String) { alias?.let { SpokenInput.fold(it) }?.takeIf { it.isNotEmpty() }?.let { codes.getOrPut(it) { mutableSetOf() } += code } }
            for (pack in packs) {
                name(pack.name, pack.code)
                texts.values.forEach { name(it.countries[pack.code]?.name, pack.code) }
                EXTRA[pack.code]?.forEach { name(it, pack.code) }
                code(pack.code, pack.code)
                code(pack.plate?.euLetters, pack.code)
            }
            val adjectives = packs.flatMap { p -> ADJECTIVES[p.code]?.let { (german, english) -> ENDINGS.map { german + it } + english }.orEmpty().map { it to p.code } }.toMap() +
                // "Holländisch" is said more often than "niederländisch".
                if (packs.any { it.code == "NL" }) ENDINGS.map { "hollandisch$it" to "NL" } else emptyList()
            return CountryAliases(names, codes, adjectives)
        }
    }
}

/** The words around a plate in a sentence, and the questions about plates. [Sentence] finds the plate between them. */
object SpokenInput {
    /** Words in front of or behind the plate that are no part of it. */
    internal val FILLER = setOf(
        // German
        "kennzeichen", "autokennzeichen", "nummernschild", "nummer", "kfz", "auto", "wagen", "fahrzeug", "das", "der", "die", "ein", "eine", "einen",
        "ist", "war", "bitte", "von", "fuer", "mit", "dem", "zeichen", "also", "und", "hier", "gerade", "gesehen", "ich", "sehe", "habe",
        "einem", "neues", "noch", "kurzel", "kuerzel", "ortskurzel", "ortskennzeichen", "buchstabiert", "buchstabiere", "buchstabieren", "buchstabe", "buchstaben",
        // English
        "plate", "plates", "licence", "license", "number", "registration", "car", "the", "an", "is", "its", "for", "of", "with", "please", "just", "saw", "seen", "see", "got", "have",
        "another", "code", "letter", "letters", "spell", "spelled", "spelt", "spelling",
        // French, Spanish, Italian, Dutch
        "plaque", "immatriculation", "numero", "voiture", "les", "une", "est", "pour", "matricula", "placa", "coche", "targa", "macchina", "kenteken", "nummerbord", "auto",
    )

    /** Filler only in front of the plate: behind it they belong to a name ("Innsbruck Land"). */
    internal val FILLER_IN_FRONT = setOf("land", "staat", "ort", "country", "town")

    /** Words that announce the plate. */
    internal val PLATE_WORDS = setOf(
        "kennzeichen", "autokennzeichen", "nummernschild", "kurzel", "kuerzel", "ortskurzel", "ortskennzeichen", "buchstabiert", "buchstabiere",
        "plate", "spelled", "spelt", "plaque", "matricula", "targa", "kenteken",
    )

    /** Words for what has a plate. */
    internal val VEHICLES = setOf(
        "auto", "autos", "wagen", "fahrzeug", "kfz", "pkw", "lkw", "laster", "lastwagen", "transporter", "motorrad", "wohnmobil", "taxi", "car", "vehicle", "truck", "lorry", "van", "motorcycle", "motorbike",
        "voiture", "coche", "macchina",
    )

    /** Words that ask for an entry: "Schreib ... auf", "Trag ... ein", "Neuer Fund ...", "Add ...". */
    internal val ENTRY = setOf(
        "schreib", "schreibe", "notier", "notiere", "trag", "trage", "speicher", "speichere", "speichern", "fug", "fuge", "fueg", "fuege", "erfass", "erfasse", "erfassen", "eintragen", "fund", "eintrag",
        "hinzufugen", "hinzufuegen", "aufschreiben", "notieren", "add", "save", "spotted", "found", "collect",
    )

    /** What belongs to them and is no part of the plate ("Füge HH zur Sammlung hinzu", "Add HH to my list"). */
    internal val WITH_ENTRY = setOf(
        "auf", "ein", "hinzu", "dazu", "neuer", "neuen", "zu", "zur", "meiner", "liste", "sammlung", "als", "i", "new", "find", "to", "my", "list", "collection", "down", "mal", "doch", "kannst", "du", "can", "you",
    )

    /** That a plate or a car was seen. */
    internal val SEEN = setOf("gesehen", "sehe", "sah", "entdeckt", "entdecke", "saw", "seen", "see", "spotted")

    /** A car from there was not seen. */
    internal val NOT = setOf("kein", "keine", "keinen", "nicht", "nie", "ohne", "no", "not", "never", "without")

    /** What may stand beside a country that is all there is ("Italien bitte", "Italien gesehen"). */
    internal val POLITE = setOf("bitte", "please", "gesehen", "seen")

    /** Somebody or something: "Da ist einer aus Hamburg". */
    internal val SOMEONE = setOf("einer", "einen", "eins", "one")

    /** Where a car is seen, and how it looks: says nothing about its plate ("Auf der Autobahn fuhr ein rotes Auto aus Kiel"). */
    internal val SCENE = setOf(
        "am", "im", "an", "in", "auf", "on", "at", "den", "dem", "des", "my", "autobahn", "landstrasse", "strasse", "ampel", "parkplatz", "rastplatz", "tankstelle", "motorway", "highway", "street", "road", "parked", "driving",
        "rotes", "rote", "roter", "rot", "blaues", "blauer", "blau", "schwarzes", "schwarzer", "schwarz", "weisses", "weisser", "weiss", "grunes", "gruner", "grun", "graues", "grauer", "grau", "gelbes", "gelber", "gelb", "silbernes",
        "weisse", "schwarze", "blaue", "grune", "graue", "gelbe", "dieses", "dieser", "diese", "this", "vorhin", "soeben", "hab",
        "red", "blue", "black", "white", "green", "grey", "gray", "yellow", "silver", "i", "we", "wir", "me", "us", "front", "uber",
    )

    /** Words that announce spelling. */
    private val SPELLING_WORDS = setOf("buchstabiert", "buchstabiere", "buchstabieren", "buchstabe", "buchstaben", "spell", "spelled", "spelt", "spelling")

    /** Words in front of a country that say where the car is ("in Luxemburg")... */
    internal val IN_COUNTRY = setOf("in", "im", "en", "au", "durch", "through", "von", "of")

    /** ...or that it was seen on the way there ("Richtung Holland", "kurz vor Belgien"), which says nothing about its plate... */
    internal val NEAR_COUNTRY = setOf(
        "nach", "vor", "hinter", "zu", "zur", "zum", "bei", "nahe", "neben", "richtung", "gen", "gegen", "bis", "ab", "uber", "ueber", "an", "und", "oder", "zwischen", "grenze", "grenzt",
        "near", "to", "towards", "toward", "before", "behind", "past", "beyond", "via", "by", "at", "and", "or", "between", "border", "around",
    )

    /** ...and where its plate is from ("from Austria"). */
    internal val FROM_COUNTRY = setOf("aus", "from", "de", "uit", "z")

    /** The same in front of a place ("ein Auto aus Stuttgart"). */
    internal val FROM_PLACE = setOf("aus", "from")

    /** Words between those and the country ("aus dem Land Österreich", "in the country Austria"). */
    internal val COUNTRY_WORDS = setOf("land", "staat", "country", "dem", "der", "den", "die", "the", "les")

    /** "MB is the plate ...", "the plate over there is MB". */
    internal val IS = setOf("ist", "war", "is", "was", "lautet", "lautete", "heisst")

    /** Words that tie a plate to the word for it: "MB als Kennzeichen", "MB steht auf dem Kennzeichen", "the plate says MB". */
    internal val LINKS = IS + setOf("als", "as", "hat", "hatte", "has", "had", "steht", "stand", "auf", "on", "says", "said", "reads")

    /** Whose plate it is: "Berlin hat ein neues Kennzeichen", "Which plate has Ulm". */
    internal val OWNS = setOf("hat", "hatte", "haben", "has", "had", "have")

    /** How a question begins; "Welches Kennzeichen hat Ulm" has not seen a plate. */
    internal val ASKS = setOf(
        "welches", "welche", "welcher", "welchem", "was", "wie", "wo", "woher", "wofur", "wofuer", "wozu", "wer", "wem", "gibt", "kennt", "kennst", "weiss", "weisst",
        "which", "what", "whats", "where", "who", "whose", "how", "does", "do", "can", "could",
    )

    /** In front of the number of a road or a line: "auf der A 8", "die S 3", "on the M 25". A plate is no "die". */
    internal val IN_FRONT_OF_ROAD = setOf("der", "die", "the", "auf", "on")

    /** "M wie Martha", "M for Mike", "M as in Mike". */
    internal val LIKE = setOf("wie", "for", "like", "comme")

    /** What says that a letter stands for something: "I steht für Innsbruck". */
    internal val MEANS = setOf("wie", "fur", "fuer", "for", "steht", "stands", "bedeutet", "means")

    /** Between a code and its place: "HH steht für Hamburg", "MB aus Miesbach". */
    internal val BEFORE_PLACE = LIKE + MEANS + setOf("aus", "in", "bei", "from", "at", "gehort", "gehoert", "zu", "to")

    /** "Ein GT 3", "die A 8": a car or a road, not a plate. */
    internal val ARTICLES = setOf("ein", "eine", "einen", "einem", "einer", "der", "die", "a", "an", "un", "une")

    /** Words that only say where and when a car was seen ("MB da vorne", "eben W 12 gesehen"). */
    internal val AROUND = setOf(
        "da", "dort", "hier", "vorne", "vorn", "hinten", "druben", "drueben", "oben", "unten", "vor", "hinter", "neben", "mir", "uns", "links", "rechts", "steht", "stand", "fahrt", "faehrt", "fuhr",
        "kommt", "parkt", "eben", "jetzt", "heute", "gestern", "schon", "wieder", "there", "here", "over", "now", "today", "yesterday", "again", "ahead", "behind",
    )

    /** What makes a sentence about plates a question on how they are built. */
    private val QUESTION = setOf("wie", "how", "erklare", "erklaere", "explain", "comment")
    private val BUILT = setOf(
        "funktionieren", "funktioniert", "aufgebaut", "aufbau", "aussehen", "sehen", "sieht", "gehen", "work", "works", "built", "look", "structured", "erklare", "erklaere", "explain", "fonctionnent",
    )
    private val SMALL_WORDS = setOf("do", "does", "are", "sind", "werden", "denn", "eigentlich", "aus", "auf", "me", "mir", "how", "les", "a", "un")
    private val ANY_PLATE = setOf("kennzeichen", "autokennzeichen", "nummernschild", "nummernschilder", "plate", "plates", "plaques")

    /** Lower case, no diacritics (ö is o and oe both reachable through the aliases), no punctuation: one space between the words. */
    fun fold(text: String): String {
        val plain = Normalizer.normalize(text.lowercase(Locale.ROOT).replace("ß", "ss").replace("æ", "ae"), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return plain.split(TOKEN_SPLIT).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Whether the sentence says that it spells the code. */
    fun announcesSpelling(input: String): Boolean = fold(input).split(' ').any { it in SPELLING_WORDS }

    /** Whether the sentence asks how plates are built. One with digits is a plate, whatever is said around it. */
    fun isPlateQuestion(input: String): Boolean {
        val words = fold(input).split(' ')
        return words.none { w -> w.any { it.isDigit() } } && words.any { it in QUESTION } && words.any { it in BUILT } && words.any { it in ANY_PLATE }
    }

    /**
     * The country a question like "Wie funktionieren Kennzeichen in Österreich?" is about, [selected] if it names
     * none. Null if it is no such question or has words that are not understood ("in Atlantis"): maybe a country
     * the app does not have, which must not be answered with another one.
     */
    fun plateQuestion(input: String, selected: String, aliases: CountryAliases): String? {
        if (!isPlateQuestion(input)) return null
        val words = fold(input).split(' ')
        return countryIn(words, aliases) ?: selected.takeIf { words.all { it in QUESTION || it in BUILT || it in ANY_PLATE || it in FILLER || it in SMALL_WORDS } }
    }

    /** The only country named anywhere in the folded [words], or null. */
    private fun countryIn(words: List<String>, aliases: CountryAliases): String? {
        for (n in 3 downTo 1) words.windowed(n).map { aliases.byName(it.joinToString(" ")) }.filter { it.size == 1 }.flatten().distinct().let { if (it.isNotEmpty()) return it.singleOrNull() }
        return null
    }

    internal val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
}
