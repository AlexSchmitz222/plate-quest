// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * One spotted origin. [regionCode] is `null` for a country without regions. [note] is free text of
 * the user (e.g. where the plate was seen); empty if there is none. [firstSeenMillis] is 0 when the date is
 * unknown (an import that names none); [lastSeenMillis] may still be known then, from a later sighting.
 */
data class Sighting(
    val countryCode: String,
    val regionCode: String?,
    val firstSeenMillis: Long,
    val count: Int = 1,
    val lastSeenMillis: Long = firstSeenMillis,
    val note: String = "",
    /** Where it was first seen, rounded to about a kilometre; only if the user allowed it. */
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    val hasLocation: Boolean get() = latitude != null && longitude != null

    /** When it was first and last seen, or null if that is unknown. */
    val firstSeen: Long? get() = firstSeenMillis.takeIf { it > 0 }
    val lastSeen: Long? get() = lastSeenMillis.takeIf { it > 0 }

    companion object {
        /** Counting stops here: nobody sees a plate more often, and an overflow would make the stored collection unreadable. */
        const val MAX_COUNT = 1_000_000

        /** The earlier of two first-seen dates; an unknown one (0) never beats a known one. */
        fun earliest(a: Long, b: Long): Long = if (a <= 0) b else if (b <= 0) a else minOf(a, b)
    }
}

/**
 * Collected versus collectable within one country. [bonus] counts found retired and special
 * codes, which are not part of [total].
 */
data class Progress(val found: Int, val total: Int, val bonus: Int = 0) {
    val fraction: Double get() = if (total == 0) 0.0 else found.toDouble() / total
    val complete: Boolean get() = total > 0 && found == total
}

/** Immutable set of sightings. Every change returns a new collection. */
class Atlas private constructor(private val sightings: Map<Pair<String, String?>, Sighting>) {
    constructor() : this(emptyMap())

    val all: List<Sighting> get() = sightings.values.sortedBy { it.firstSeenMillis }

    /** The sightings in [countries], oldest first: those of a country that is switched off are left out. */
    fun within(countries: List<Country>): List<Sighting> {
        val codes = countries.map { it.code }.toSet()
        return all.filter { it.countryCode in codes }
    }

    /** Records a sighting of [region]; a repeat only raises the count and keeps the first date. */
    fun mark(country: Country, region: Region, nowMillis: Long): Atlas {
        require(region in country.regions) { "${region.code} is not part of ${country.code}" }
        return add(country.code, region.code, nowMillis)
    }

    /** Records a sighting of a country without regions. */
    fun markCountry(country: Country, nowMillis: Long): Atlas {
        require(!country.hasRegions) { "${country.code} has regions, mark one of them" }
        return add(country.code, null, nowMillis)
    }

    /** Removes a sighting, e.g. after a mistaken entry. */
    fun unmark(countryCode: String, regionCode: String?): Atlas =
        Atlas(sightings - (countryCode to regionCode))

    /** Puts a removed [sighting] back exactly as it was (count, dates, note, place); used by "Undo". */
    fun restore(sighting: Sighting): Atlas =
        Atlas(sightings + ((sighting.countryCode to sighting.regionCode) to sighting))

    /** Sets the note of a found region; a blank note clears it. Does nothing if it is not found. */
    fun setNote(countryCode: String, regionCode: String?, note: String): Atlas {
        val key = countryCode to regionCode
        val old = sightings[key] ?: return this
        return Atlas(sightings + (key to old.copy(note = note.trim())))
    }

    /** Stores where a found region was seen, or clears it with `null`. Does nothing if it is not found. */
    fun setLocation(countryCode: String, regionCode: String?, latitude: Double?, longitude: Double?): Atlas {
        val key = countryCode to regionCode
        val old = sightings[key] ?: return this
        val place = latitude != null && longitude != null
        return Atlas(sightings + (key to old.copy(latitude = if (place) latitude else null, longitude = if (place) longitude else null)))
    }

    fun sighting(countryCode: String, regionCode: String?): Sighting? = sightings[countryCode to regionCode]

    fun isFound(countryCode: String, regionCode: String?): Boolean = (countryCode to regionCode) in sightings

    fun progress(country: Country): Progress {
        if (!country.hasRegions) return Progress(if (isFound(country.code, null)) 1 else 0, 1)
        val (bonus, active) = country.regions.partition { it.bonus }
        return Progress(
            active.count { isFound(country.code, it.code) },
            active.size,
            bonus.count { isFound(country.code, it.code) },
        )
    }

    /** Current regions of [country] not found yet, in pack order. Bonus codes are never "missing". */
    fun missing(country: Country): List<Region> =
        country.regions.filterNot { it.bonus || isFound(country.code, it.code) }

    /**
     * Combines two collections without losing anything: every sighting of either side stays, the
     * earlier first-seen date and the higher count win. Used when importing a backup.
     */
    fun merge(other: Atlas): Atlas {
        val result = sightings.toMutableMap()
        for ((key, theirs) in other.sightings) {
            val mine = result[key]
            result[key] = if (mine == null) theirs else mine.copy(
                firstSeenMillis = Sighting.earliest(mine.firstSeenMillis, theirs.firstSeenMillis),
                count = maxOf(mine.count, theirs.count),
                lastSeenMillis = maxOf(mine.lastSeenMillis, theirs.lastSeenMillis),
                note = mine.note.ifBlank { theirs.note },
                latitude = if (mine.hasLocation) mine.latitude else theirs.latitude,
                longitude = if (mine.hasLocation) mine.longitude else theirs.longitude,
            )
        }
        return Atlas(result)
    }

    private fun add(countryCode: String, regionCode: String?, nowMillis: Long): Atlas {
        val key = countryCode to regionCode
        val old = sightings[key]
        val next = old?.copy(count = minOf(old.count, Sighting.MAX_COUNT - 1) + 1, lastSeenMillis = maxOf(old.lastSeenMillis, nowMillis)) ?: Sighting(countryCode, regionCode, nowMillis)
        return Atlas(sightings + (key to next))
    }

    companion object {
        fun of(sightings: List<Sighting>): Atlas =
            Atlas(sightings.associateBy { it.countryCode to it.regionCode })
    }
}
