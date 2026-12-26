// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A find on a day it was seen, at [millis] (null: unknown); [again] if it had been found before that day. */
data class DayFind(val sighting: Sighting, val millis: Long?, val again: Boolean)

/** Everything seen on one day, the latest first; [date] is null for finds whose date is unknown. */
data class FindDay(val date: LocalDate?, val finds: List<DayFind>)

/**
 * The finds sorted by day. A [Sighting] knows when it was first and last seen, not the days in between, so a find
 * stands under one or two days: the one it was found on and, if that is a later one, the one it was last seen on.
 * An unknown first date (an import without dates) does not hide the day it was seen again.
 */
object FindDays {
    fun of(sightings: List<Sighting>, zone: ZoneId): List<FindDay> {
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return sightings.flatMap { s ->
            val first = s.firstSeen
            val last = s.lastSeen
            listOfNotNull(
                DayFind(s, first, again = false),
                last?.takeIf { first == null || day(it) > day(first) }?.let { DayFind(s, it, again = true) },
            )
        }.groupBy { f -> f.millis?.let(::day) }
            .map { (date, finds) -> FindDay(date, finds.sortedByDescending { it.millis ?: 0 }) }
            .sortedWith(compareByDescending(nullsFirst()) { it.date })
    }
}
