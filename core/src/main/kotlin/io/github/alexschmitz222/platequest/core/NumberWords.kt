// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** Numbers said as words, German and English, folded with [SpokenInput.fold]: a recogniser may write "eins zwei drei" or "zwölf". */
internal object NumberWords {
    private val GERMAN_UNITS = mapOf(
        "null" to 0, "eins" to 1, "zwei" to 2, "zwo" to 2, "drei" to 3, "vier" to 4, "funf" to 5, "fuenf" to 5, "sechs" to 6, "sieben" to 7, "acht" to 8, "neun" to 9,
    )
    private val GERMAN_TEENS = mapOf(
        "zehn" to 10, "elf" to 11, "zwolf" to 12, "zwoelf" to 12, "dreizehn" to 13, "vierzehn" to 14, "funfzehn" to 15, "fuenfzehn" to 15, "sechzehn" to 16, "siebzehn" to 17,
        "achtzehn" to 18, "neunzehn" to 19,
    )
    private val GERMAN_TENS = mapOf(
        "zwanzig" to 20, "dreissig" to 30, "vierzig" to 40, "funfzig" to 50, "fuenfzig" to 50, "sechzig" to 60, "siebzig" to 70, "achtzig" to 80, "neunzig" to 90,
    )
    private val ENGLISH = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    ).withIndex().associate { (value, word) -> word to value }
    private val ENGLISH_TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety").withIndex().associate { (i, word) -> word to 20 + 10 * i }

    /** The number at the start of the folded [words] and how many of them it takes ("twenty", "three" is 23, two words); null if there is none. */
    fun at(words: List<String>): Pair<Int, Int>? {
        val first = words.firstOrNull() ?: return null
        ENGLISH_TENS[first]?.let { tens ->
            val unit = words.getOrNull(1)?.let { ENGLISH[it] }?.takeIf { it in 1..9 }
            return if (unit == null) tens to 1 else tens + unit to 2
        }
        return (ENGLISH[first] ?: german(first))?.let { it to 1 }
    }

    private fun german(word: String): Int? = parts(word, "tausend", ::belowThousand) ?: belowThousand(word)

    private fun belowThousand(word: String): Int? = parts(word, "hundert", ::belowHundred) ?: belowHundred(word)

    /** "zweihundertdrei": the number in front of [unit] (one if there is none), and what is [below] it behind. */
    private fun parts(word: String, unit: String, below: (String) -> Int?): Int? {
        if (unit !in word) return null
        val times = word.substringBefore(unit).let { if (it.isEmpty() || it == "ein") 1 else GERMAN_UNITS[it] ?: return null }
        val rest = word.substringAfter(unit).removePrefix("und")
        return times * (if (unit == "tausend") 1000 else 100) + if (rest.isEmpty()) 0 else below(rest) ?: return null
    }

    private fun belowHundred(word: String): Int? {
        (GERMAN_UNITS[word] ?: GERMAN_TEENS[word] ?: GERMAN_TENS[word])?.let { return it }
        val tens = GERMAN_TENS[word.substringAfter("und", "")] ?: return null
        val unit = word.substringBefore("und").let { if (it == "ein") 1 else GERMAN_UNITS[it] } ?: return null
        return tens + unit
    }
}
