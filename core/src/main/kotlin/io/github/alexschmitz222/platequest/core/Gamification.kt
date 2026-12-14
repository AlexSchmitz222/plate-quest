// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** Hidden badges that are earned by finding a small surprise. Stored by [id]; the texts live in the app. */
enum class Badge(val id: String) {
    /** A plate with a word on it was typed into the search. */
    POET("poet"),

    /** The version line was tapped five times. */
    RALLY("rally"),

    /** Every other sticker, hidden ones included, is earned ("game completed"). */
    COMPLETE("complete"),

    /** A find between midnight and five in the morning. */
    NIGHT("night"),

    /** A find between five and seven in the morning. */
    EARLY("early"),
    ;

    companion object {
        fun of(id: String): Badge? = entries.firstOrNull { it.id == id }
    }
}

/** The player's title, derived from the number of found origins (nothing is stored). */
object Ranks {
    /** The number of finds each rank starts at; the app has a title for every index. */
    val thresholds = listOf(0, 10, 50, 100, 250, 500, 1000)

    fun of(found: Int): Int = thresholds.indexOfLast { found >= it }.coerceAtLeast(0)

    /** Finds still missing for the next rank, or null at the top. */
    fun missing(found: Int): Int? = thresholds.getOrNull(of(found) + 1)?.minus(found)
}


/** Special inputs of the search that answer with a joke. The app maps the key to a text. */
object Quips {
    private val keys = listOf("ABC", "AB1234", "SOS", "WTF", "42")

    /** Inputs that only make sense in one country (the plate codes of its cities): key, country. */
    private val local = listOf("M" to "DE", "HH" to "DE", "F" to "DE", "B" to "DE")

    /** The index into the texts of what was typed (spaces, dashes and case ignored), or null. */
    fun keyFor(input: String, countryCode: String? = null): Int? {
        val clean = input.filter { it.isLetterOrDigit() }.uppercase()
        keys.indexOf(clean).takeIf { it >= 0 }?.let { return it }
        val i = local.indexOfFirst { it.first == clean && it.second == countryCode }
        return if (i >= 0) keys.size + i else null
    }

    val count: Int get() = keys.size + local.size

    /** Only the odd inputs count as finding the hidden sticker; the city codes are real plates and just get a joke. */
    fun isOdd(index: Int): Boolean = index < keys.size
}
