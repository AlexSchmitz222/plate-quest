// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * How old a source's data is. A pack writes it into [Source.version] as one of a few English phrases, so that the app can
 * say it in its own language and a refreshed pack needs no new translation. [value] is what follows the phrase.
 */
data class SourceVersion(val kind: Kind, val value: String = "") {
    enum class Kind(val phrase: String, val values: String) {
        /** The day a script fetched the data. */
        RETRIEVED("retrieved", DAY),
        /** The day somebody compared the data with the source. */
        CHECKED("checked", DAY),
        /** The edition the source states itself: a day or a year. */
        STATUS("status", "$DAY|\\d{4}"),
        /** A revision of a Wikipedia article. */
        REVISION("revision", "\\d+"),
        NOT_RECORDED("date not recorded", ""),
    }

    /** [value] as a date, null where it is a year, a revision number or nothing. */
    val day: LocalDate? get() = if (value.matches(Regex(DAY))) LocalDate.parse(value) else null

    companion object {
        private const val DAY = "\\d{4}-\\d{2}-\\d{2}"

        /** Null for any other text, also for a day that does not exist. */
        fun parse(text: String): SourceVersion? = Kind.entries.firstNotNullOfOrNull { kind ->
            val value = if (kind.values.isEmpty()) {
                "".takeIf { text == kind.phrase }
            } else {
                text.removePrefix(kind.phrase + " ").takeIf { it != text && it.matches(Regex(kind.values)) }
            }
            value?.let { SourceVersion(kind, it) }
        }?.takeIf {
            try {
                it.day
                true
            } catch (_: DateTimeParseException) {
                false
            }
        }
    }
}
