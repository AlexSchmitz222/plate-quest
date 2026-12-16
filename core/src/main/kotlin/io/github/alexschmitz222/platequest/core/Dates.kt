// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** One way to write a date everywhere in the app: the medium form of the app's language ("16 Dec 2026"). */
object Dates {
    fun date(millis: Long, locale: Locale): String = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))

    fun dateTime(millis: Long, locale: Locale): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(millis))

    /** How long ago something happened, while that is short enough to say so; older things show their date. */
    sealed interface Age {
        data object JustNow : Age
        data class Minutes(val count: Int) : Age
        data class Hours(val count: Int) : Age
    }

    /** "Just now" for the first minute, minutes for the first hour, hours for the first day, then null. */
    fun age(millis: Long, now: Long): Age? {
        val elapsed = (now - millis).coerceAtLeast(0)
        return when {
            elapsed < MINUTE -> Age.JustNow
            elapsed < HOUR -> Age.Minutes((elapsed / MINUTE).toInt())
            elapsed < DAY -> Age.Hours((elapsed / HOUR).toInt())
            else -> null
        }
    }

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
}
