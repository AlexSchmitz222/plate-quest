// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant

/** What an import found: the sightings [atlas] it could map, and what it had to leave out. */
data class ImportResult(val atlas: Atlas, val imported: Int, val skipped: List<String>)

/** Reads a backup of this app or an export of another plate collecting app. */
object AtlasImport {
    private const val LEIFHACKS = "leifhacks.license_plate.collection"

    /** Detects the format; throws [JsonException] if the text is none of the known ones. */
    fun read(text: String, countries: List<Country>): ImportResult {
        val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("export must be an object")
        return when (root["format"]) {
            AtlasExport.FORMAT -> AtlasExport.import(text).let { ImportResult(it, it.all.size, emptyList()) }
            LEIFHACKS -> fromLeifhacks(root, countries)
            else -> throw JsonException("unknown backup format")
        }
    }

    /**
     * The "License Plate Collection" export: items of type `code` (countryCode, code) and
     * `country` (plateCountryCode). Codes this app does not know are reported, not guessed.
     */
    private fun fromLeifhacks(root: Map<*, *>, countries: List<Country>): ImportResult {
        val items = root["items"] as? List<*> ?: throw JsonException("missing items")
        val sightings = mutableListOf<Sighting>()
        val skipped = mutableListOf<String>()
        for (raw in items) {
            val item = raw as? Map<*, *> ?: continue
            val countryCode: String?
            val regionCode: String?
            val label: String
            when (item["type"]) {
                "code" -> { countryCode = item["countryCode"] as? String; regionCode = item["code"] as? String; label = "$countryCode $regionCode" }
                "country" -> { countryCode = item["plateCountryCode"] as? String; regionCode = null; label = countryCode ?: "?" }
                else -> continue
            }
            val country = countries.firstOrNull { it.code.equals(countryCode, ignoreCase = true) }
            val region = if (regionCode == null) null else country?.regions?.firstOrNull { it.code.equals(regionCode, ignoreCase = true) }
            val known = country != null && if (regionCode == null) !country.hasRegions else region != null
            if (!known) { skipped += label.trim(); continue }
            val first = instant(item["createdAt"]) ?: instant(item["lastSeenAt"]) ?: 0L
            val last = instant(item["lastSeenAt"]) ?: first
            val count = ((item["seenCount"] as? Double)?.toInt() ?: 1).coerceAtLeast(1)
            // The newest observation that has a place gives the place (rounded like the app's own).
            val place = (item["observations"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
                .filter { it["lat"] is Double && it["lng"] is Double }
                .maxByOrNull { instant(it["observedAt"]) ?: 0L }
            val lat = (place?.get("lat") as? Double)?.let { Math.round(it * 100) / 100.0 }
            val lon = (place?.get("lng") as? Double)?.let { Math.round(it * 100) / 100.0 }
            sightings += Sighting(country!!.code, region?.code, first, count, maxOf(first, last), latitude = lat, longitude = lon)
        }
        // The same code twice in one file keeps the sum of the counts and the widest dates.
        val merged = sightings.groupBy { it.countryCode to it.regionCode }.values.map { group ->
            group.reduce { a, b ->
                Sighting(a.countryCode, a.regionCode, minOf(a.firstSeenMillis, b.firstSeenMillis), a.count + b.count,
                    maxOf(a.lastSeenMillis, b.lastSeenMillis),
                    latitude = a.latitude ?: b.latitude, longitude = if (a.latitude != null) a.longitude else b.longitude)
            }
        }
        return ImportResult(Atlas.of(merged), merged.size, skipped)
    }

    private fun instant(value: Any?): Long? = (value as? String)?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
}
