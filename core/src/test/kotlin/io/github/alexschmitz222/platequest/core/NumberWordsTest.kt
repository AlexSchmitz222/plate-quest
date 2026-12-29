// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberWordsTest {
    private fun at(text: String) = NumberWords.at(SpokenInput.fold(text).split(' '))

    @Test fun `german numbers`() {
        for ((said, value) in mapOf("null" to 0, "eins" to 1, "fünf" to 5, "fuenf" to 5, "zwölf" to 12, "siebzehn" to 17, "dreißig" to 30, "einundzwanzig" to 21, "neunundneunzig" to 99,
            "hundert" to 100, "hundertdreiundzwanzig" to 123, "zweihundertundeins" to 201, "tausend" to 1000, "neuntausendneunhundertneunundneunzig" to 9999))
            assertEquals(value to 1, at(said), said)
    }
    @Test fun `english numbers`() {
        assertEquals(7 to 1, at("seven")); assertEquals(13 to 1, at("thirteen")); assertEquals(23 to 2, at("twenty three")); assertEquals(20 to 1, at("twenty HH"))
    }
    @Test fun `other words are none`() { for (word in listOf("", "ein", "Hund", "hundertmal", "undzwanzig", "tausendundeine", "twentyone")) assertNull(at(word), word) }
}
