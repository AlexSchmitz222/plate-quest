// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.util.Locale

/**
 * Spelling alphabets as a speech recogniser may deliver them ("Martha Anton" for `MA`).
 * German DIN 5009 and the international (NATO) alphabet; matching ignores case and accepts
 * the common spelling variants ("Aerger" = "Ärger").
 */
object SpellingAlphabet {
    private val words: Map<String, Char> = buildMap {
        val german = "Anton Berta Caesar Cäsar Cesar Dora Emil Friedrich Gustav Heinrich Ida Julius Kaufmann " +
            "Ludwig Martha Nordpol Otto Paula Quelle Richard Samuel Siegfried Schule Theodor Ulrich Viktor " +
            "Wilhelm Xanthippe Ypsilon Zacharias Zeppelin"
        val nato = "Alfa Alpha Bravo Charlie Delta Echo Foxtrot Golf Hotel India Juliet Juliett Kilo Lima " +
            "Mike November Oscar Papa Quebec Romeo Sierra Tango Uniform Victor Whiskey Xray Yankee Zulu"
        for (word in (german + " " + nato).split(' ')) put(key(word), word[0].uppercaseChar())
        for (word in listOf("Ärger", "Aerger")) put(key(word), 'Ä')
        for (word in listOf("Ökonom", "Oekonom")) put(key(word), 'Ö')
        for (word in listOf("Übermut", "Uebermut")) put(key(word), 'Ü')
    }

    /** The letter a spoken word stands for, or `null` if it is not part of an alphabet. */
    fun letterFor(word: String): Char? = words[key(word)]

    private fun key(word: String): String = word.lowercase(Locale.ROOT)
}
