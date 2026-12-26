// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.Resolution

/**
 * One sentence that was heard (all alternatives of the recogniser) and what the app made of it. [result] is stored in
 * English whatever the app language is; the voice check page translates it for display.
 */
data class VoiceLogEntry(val millis: Long, val source: String, val heard: List<String>, val result: String) {
    fun line() = listOf(millis.toString(), source, heard.joinToString("|") { clean(it) }, clean(result)).joinToString("\t")

    companion object {
        const val MAX = 30
        const val NOT_FOUND = "not found"
        const val WHOLE_COUNTRY = " (whole country)"
        const val GUIDE = " (plate guide)"
        private fun clean(text: String) = text.replace('\t', ' ').replace('\n', ' ').replace('|', '/')
        fun parse(line: String): VoiceLogEntry? {
            val p = line.split('\t')
            if (p.size < 4) return null
            return VoiceLogEntry(p[0].toLongOrNull() ?: return null, p[1], p[2].split('|').filter { it.isNotEmpty() }, p[3])
        }

        /** A short result text for the log and, translated, for the check page. */
        fun describe(resolution: Resolution): String {
            val chosen = resolution.chosen
            val ambiguous = resolution.ambiguous
            return when {
                resolution.question != null -> resolution.question + GUIDE
                chosen?.wholeCountry == true -> chosen.countryCode + WHOLE_COUNTRY
                resolution.match != null -> "${chosen?.countryCode} ${resolution.match?.code} ${resolution.match?.name}"
                ambiguous != null -> "? " + (ambiguous.result as ParseResult.Ambiguous).candidates.take(4).joinToString(", ") { it.code }
                else -> NOT_FOUND
            }
        }
    }
}
