// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.Normalizer
import java.util.Locale

/**
 * Words that stand for a letter when a code is spelled ("Martha Anton" for `MA`): the German, Austrian, Swiss and
 * international alphabets and common first names, because hardly anybody knows an alphabet by heart. A recogniser
 * writes a name as it likes, so words are compared by their sound ([key]) and longer ones may be one letter off.
 *
 * No word may be a plate code or a place of a pack ("Leo" is Leonberg); a test checks that. City names of the 2022
 * alphabet are left out for that reason, [PlateParser.parseInitials] reads those.
 */
object SpellingAlphabet {
    // Declared first: the tables below are built with them.
    private const val FUZZY_LENGTH = 6
    private const val MIN_WORD = 3
    /** Countries nearly called like a name ("Angela"). */
    private val COUNTRIES = setOf("angola")

    private val SILENT_H = Regex("([aeiou])h(?![aeiou])")
    private val HARD_C = Regex("c(?!h|e|i)")
    private val DOUBLED = Regex("(.)\\1+")

    private const val ALPHABETS =
        "Anton Anna Berta Bertha Caesar Cäsar Charlotte Dora Daniel Emil Friedrich Gustav Heinrich Ida Julius Jakob Kaufmann Konrad Kaiser " +
            "Ludwig Leopold Martha Marie Nordpol Niklaus Otto Paula Peter Quelle Richard Rosa Samuel Siegfried Schule Sophie Theodor Ulrich Viktor " +
            "Wilhelm Xanthippe Xaver Ypsilon Zacharias Zeppelin " +
            "Alfa Alpha Bravo Charlie Delta Echo Foxtrot Golf Hotel India Juliet Kilo Lima " +
            "Mike November Oscar Papa Quebec Romeo Sierra Tango Uniform Victor Whiskey Xray Yankee Zulu"

    private const val FIRST_NAMES =
        "Albert Alexander Alfred Andrea Andreas Angela Anja Annika Antonia Armin Arthur August Barbara Bastian Beate Benjamin Bernd Bernhard Bianca Birgit Björn Brigitte Bruno " +
            "Carina Carl Carla Carmen Carolin Christa Christian Christina Christine Christoph Clara Claudia Claus Clemens Cornelia " +
            "David Dennis Detlef Diana Dieter Dietmar Dirk Dominik Doris Dorothea Eberhard Edgar Edith Eduard Elena Elias Elisabeth Elke Emilia Emma Erich Erika Ernst Esther Eugen " +
            "Fabian Felix Ferdinand Finn Florian Frank Franz Franziska Frieda Fritz Gabriel Gabriele Georg Gerald Gerda Gerhard Gertrud Gisela Gregor Greta Günther Gudrun " +
            "Hanna Hannes Hans Harald Hartmut Heike Heinz Helena Helga Helmut Herbert Hermann Holger Horst Hubert Hugo Ingeborg Ingo Ingrid Irene Iris Isabel Isabella " +
            "Jana Janina Jasmin Jennifer Jessica Joachim Johann Johanna Johannes Jonas Jonathan Josef Judith Julia Julian Jürgen Karin Karl Karla Karolin Katharina Katja Katrin Kerstin Kevin Kilian Klara Klaus Kurt " +
            "Larissa Laura Leonie Lena Leonhard Linda Lisa Lothar Louisa Lukas Lydia Magdalena Manfred Manuela Marcel Marco Margarete Maria Marianne Marion Marius Markus Martin Martina Matthias Maximilian Melanie Michael Michaela Monika Moritz " +
            "Nadine Natalie Nathalie Nico Nicole Niklas Nina Nora Norbert Olaf Oliver Olivia Ottilie Ottokar Pascal Patricia Patrick Paul Pauline Petra Philipp " +
            "Quentin Quirin Quasimodo Rainer Ralf Raphael Rebecca Regina Reinhard Renate Robert Robin Roland Rolf Roman Rudolf Rüdiger Ruth " +
            "Sabine Sabrina Samantha Sandra Sarah Sebastian Silke Silvia Simon Simone Sonja Stefan Stefanie Susanne Svenja Tamara Tanja Teresa Thea Thomas Thorsten Tobias Trude " +
            "Udo Ulrike Ursula Valentin Valentina Vanessa Vera Veronika Viktoria Vincent Volker Waldemar Walter Waltraud Werner Wilhelmine Willi Winfried Wolfgang " +
            "Xenia Yannick Yasmin Yvonne Zenzi Zoe"

    /** The letter each sound stands for. */
    private val letters: Map<String, Char> = buildMap {
        for (word in "$ALPHABETS $FIRST_NAMES".split(' ')) putIfAbsent(key(word), word[0].uppercaseChar())
        // An umlaut sounds like its plain spelling, so these are listed by themselves.
        for ((word, letter) in listOf("Ärger" to 'Ä', "Ökonom" to 'Ö', "Übermut" to 'Ü', "Übel" to 'Ü')) put(key(word), letter)
    }

    private val longWords: Map<Char, List<String>> = letters.keys.filter { it.length >= FUZZY_LENGTH }.groupBy { it[0] }

    /** Every word listed, for the test that none of them is a code or a place. */
    val words: List<String> = "$ALPHABETS $FIRST_NAMES".split(' ')

    /** Whether [word] sounds exactly like a word of the list, not only nearly. */
    fun isListed(word: String): Boolean = word.length >= MIN_WORD && key(word) in letters

    /** The letter a spoken word stands for, or `null` if it is not part of an alphabet and no known name. */
    fun letterFor(word: String): Char? {
        // One or two letters are letters of a plate: "M ZO 123" is no "Zoe", although both sound like "zo".
        if (word.length < MIN_WORD) return null
        val key = key(word)
        if (key.length < 2) return null
        letters[key]?.let { return it }
        if (key.length < FUZZY_LENGTH || key in COUNTRIES) return null
        return longWords[key[0]].orEmpty().filter { PlateParser.editDistance(key, it, 1) <= 1 }.mapNotNull { letters[it] }.distinct().singleOrNull()
    }

    /**
     * How a name sounds, roughly: "Ulrich" and "Ullrich", "Sophie" and "Sofie", "Viktor" and "Victor", "Walter" and
     * "Walther" are the same. The first letter keeps C and K apart ("Carl", "Karl"): it is the one that counts.
     */
    internal fun key(word: String): String {
        val plain = Normalizer.normalize(
            word.lowercase(Locale.ROOT).replace("ß", "ss").replace("ä", "e").replace("ae", "e").replace("oe", "o").replace("ue", "u"), Normalizer.Form.NFD,
        ).filter { it.isLetter() }
        val sound = plain.replace("ph", "f").replace("th", "t").replace("dt", "t").replace("ck", "k").replace("tz", "z")
            .replace("ie", "i").replace('y', 'i').replace(SILENT_H, "$1")
        val hard = if (sound.isEmpty()) sound else sound[0] + sound.drop(1).replace(HARD_C, "k")
        return hard.replace(DOUBLED, "$1")
    }
}
