// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant
import java.time.ZoneId

/** Days in a row with a find. Nothing here ever "breaks": the longest run is kept, the current one is only shown. */
object Streaks {
    /** The days (as epoch days in [zone]) on which something was found or seen again. */
    fun days(sightings: List<Sighting>, zone: ZoneId): Set<Long> =
        sightings.flatMap { listOfNotNull(it.firstSeen, it.lastSeen) }
            .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }.toSet()

    /** The longest run of consecutive days. */
    fun longest(days: Set<Long>): Int {
        var best = 0
        for (d in days) {
            if (d - 1 in days) continue
            var n = 1
            while (d + n in days) n++
            best = maxOf(best, n)
        }
        return best
    }

    /** The run that ends today or yesterday (so that it is still "alive" in the evening before the first find of the day); 0 if there is none. */
    fun current(days: Set<Long>, today: Long): Int {
        var d = when {
            today in days -> today
            today - 1 in days -> today - 1
            else -> return 0
        }
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }
}

/** What a trip brought: finds counted from its start. */
data class TripSummary(val newOrigins: Int, val newCountries: Int, val seenAgain: Int)

object Trips {
    /** Only the finds in [countries] count; an extra (Åland) is no country of its own, it stands for its parent. */
    fun summary(atlas: Atlas, countries: List<Country>, startMillis: Long): TripSummary {
        val countryOf = countries.associate { it.code to (it.partOf ?: it.code) }
        val all = atlas.within(countries)
        val before = all.filter { it.firstSeenMillis < startMillis }.map { countryOf[it.countryCode] }.toSet()
        val during = all.filter { it.firstSeenMillis >= startMillis }
        return TripSummary(
            newOrigins = during.size,
            newCountries = during.map { countryOf[it.countryCode] }.toSet().count { it !in before },
            seenAgain = all.count { it.firstSeenMillis < startMillis && it.lastSeenMillis >= startMillis },
        )
    }
}
