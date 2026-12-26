// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What an import found: the sightings [atlas] it could map, and what it had to leave out. */
/** [countryOnly] names countries with regions that the file only ticked as a whole: they count through their codes, so there is nothing to import. */
data class ImportResult(val atlas: Atlas, val imported: Int, val skipped: List<String>, val countryOnly: List<String> = emptyList())

/** One find as another app wrote it, before it is matched to a code of this app. */
private class Found(
    val countryCode: String?, val regionCode: String?, val first: Long?, val last: Long? = null,
    val count: Int = 1, val latitude: Double? = null, val longitude: Double? = null, val label: String, val note: String = "",
)

/** Reads a backup of this app or an export of another plate collecting app. */
object AtlasImport {
    private const val LEIFHACKS = "leifhacks.license_plate.collection"

    /**
     * 1980-01-01, the earliest date an import takes. One limit for written dates and numbers, so that whatever comes in
     * survives an export; a smaller number is no time in milliseconds but something like the year 2025 or 202503011200.
     */
    private const val EARLIEST = 315_532_800_000L

    /** The distinguishing signs on the oval international sticker (D, A, F ...), as the "Kennzeichen" app lists countries. */
    private val SIGNS = mapOf(
        "D" to "DE", "A" to "AT", "CH" to "CH", "F" to "FR", "CZ" to "CZ", "RO" to "RO", "BG" to "BG", "IRL" to "IE",
        "NL" to "NL", "B" to "BE", "I" to "IT", "E" to "ES", "P" to "PT", "H" to "HU", "DK" to "DK", "S" to "SE",
        "FIN" to "FI", "L" to "LU", "LT" to "LT", "EST" to "EE", "N" to "NO", "SK" to "SK", "PL" to "PL", "SLO" to "SI",
    )

    /** Detects the format; throws [JsonException] if the text is none of the known ones. */
    fun read(text: String, countries: List<Country>): ImportResult {
        val body = text.removePrefix("\uFEFF").trimStart()
        if (!body.startsWith("{")) return resolve(fromCsv(body), countries)
        val root = Json.parse(body) as? Map<*, *> ?: throw JsonException("export must be an object")
        return when {
            root["format"] == AtlasExport.FORMAT -> fromOwn(root).let { (found, broken) ->
                resolve(found, countries).let { it.copy(skipped = broken + it.skipped) }
            }
            root["format"] == LEIFHACKS -> resolve(fromLeifhacks(root), countries)
            root["statuses"] is List<*> -> resolve(fromKennzeichenJson(root), countries)
            else -> throw JsonException("unknown backup format")
        }
    }

    /**
     * This app's format ([AtlasExport]), read more forgivingly than the stored collection, because people also write such
     * files themselves (`docs/import-format.md`): dates may be written like "2025-03-01", `count` and the dates may be
     * left out. Returns the finds and the labels of the entries that cannot be read.
     */
    private fun fromOwn(root: Map<*, *>): Pair<List<Found>, List<String>> {
        val version = (root["version"] as? Double)?.toInt() ?: throw JsonException("missing version")
        if (version > AtlasExport.VERSION) throw JsonException("export version $version is newer than this app understands")
        val list = root["sightings"] as? List<*> ?: throw JsonException("missing sightings")
        val found = mutableListOf<Found>()
        val broken = mutableListOf<String>()
        for (raw in list) {
            val entry = raw as? Map<*, *>
            val country = entry?.get("country") as? String
            if (entry == null || country == null) { broken += "? ${written(entry?.get("region") ?: raw)}"; continue }
            // A number is taken as it is written (75 is "75"); whatever else is no code ends up in the list of the skipped.
            val region = entry["region"]?.let(::written)?.trim()?.ifEmpty { null }
            val label = if (region == null) country else "$country $region"
            val count = entry["count"] ?: 1.0
            val dates = listOf(entry["firstSeen"], entry["lastSeen"])
            val bad = dates.firstOrNull { it != null && it != "" && date(it) == null }
            if (bad != null) { broken += "$label (${written(bad)})"; continue }
            if (count !is Double || count % 1 != 0.0 || count < 1) { broken += "$label (×${written(count)})"; continue }
            val placed = entry["lat"] is Double && entry["lon"] is Double
            found += Found(
                country.trim(), region, date(dates[0]), date(dates[1])?.takeIf { it > 0 }, count.toInt(),
                if (placed) entry["lat"] as Double else null, if (placed) entry["lon"] as Double else null,
                label, entry["note"] as? String ?: "",
            )
        }
        return found to broken
    }

    /** A JSON value as it stands in the file, a text without its quotes. */
    private fun written(value: Any?): String = value as? String ?: Json.write(value)

    /**
     * A date of this app's format: milliseconds or seconds (0 = unknown) or a written date; null if there is none or it
     * is not one. A number that is no time counts as unknown and does not cost the find: 0.15.1 stored such numbers, so
     * a backup may hold them.
     */
    private fun date(value: Any?): Long? = if (value is Double) instant(value.toLong().toString()) ?: 0L else instant(value)

    /**
     * The "License Plate Collection" export: items of type `code` (countryCode, code) and
     * `country` (plateCountryCode).
     */
    private fun fromLeifhacks(root: Map<*, *>): List<Found> {
        val items = root["items"] as? List<*> ?: throw JsonException("missing items")
        return items.mapNotNull { raw ->
            val item = raw as? Map<*, *> ?: return@mapNotNull null
            val countryCode: String?
            val regionCode: String?
            val label: String
            when (item["type"]) {
                "code" -> { countryCode = item["countryCode"] as? String; regionCode = item["code"] as? String; label = "$countryCode $regionCode" }
                "country" -> { countryCode = item["plateCountryCode"] as? String; regionCode = null; label = countryCode ?: "?" }
                else -> return@mapNotNull null
            }
            val first = instant(item["createdAt"]) ?: instant(item["lastSeenAt"])
            // The newest observation that has a place gives the place.
            val place = (item["observations"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
                .filter { it["lat"] is Double && it["lng"] is Double }
                .maxByOrNull { instant(it["observedAt"]) ?: 0L }
            Found(countryCode, regionCode, first, instant(item["lastSeenAt"]), ((item["seenCount"] as? Double)?.toInt() ?: 1),
                place?.get("lat") as? Double, place?.get("lng") as? Double, label.trim())
        }
    }

    /**
     * The "Kennzeichen" app's JSON backup: `statuses` with a `plateId` like `de_B_Berlin` (country, code, name) or
     * `int_D_Germany` (a country sign), `isSeen` and `seenDate` in milliseconds.
     */
    private fun fromKennzeichenJson(root: Map<*, *>): List<Found> =
        (root["statuses"] as List<*>).mapNotNull { raw ->
            val status = raw as? Map<*, *> ?: return@mapNotNull null
            if (status["isSeen"] != true) return@mapNotNull null
            val parts = (status["plateId"] as? String)?.split('_') ?: return@mapNotNull null
            if (parts.size < 2) return@mapNotNull null
            kennzeichen(parts[0], parts[1], (status["seenDate"] as? Double)?.toLong()?.takeIf { it > 0 })
        }

    /** A find of the "Kennzeichen" app; `int` is the country list (a sign such as D), anything else a code of that country. */
    private fun kennzeichen(country: String, code: String, seen: Long?): Found =
        if (country.equals("int", ignoreCase = true)) Found(SIGNS[code.uppercase()] ?: code, null, seen, label = code)
        else Found(country, code, seen, label = "$country $code")

    /**
     * CSV exports with a header row: "Kennzeichen" (`code,city,country,type,seenDate,plateId`) and
     * "Kennzeichenrallye" (`country,code,region,state,first_seen,sightings,...`). Other columns are ignored.
     */
    private fun fromCsv(text: String): List<Found> {
        val rows = parseCsv(text)
        val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: throw JsonException("empty file")
        fun column(vararg names: String) = names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } }
        val country = column("country")
        val code = column("code")
        if (country == null || code == null) throw JsonException("unknown backup format")
        val seen = column("seendate", "first_seen")
        val count = column("sightings")
        val type = column("type")
        return rows.drop(1).filter { it.size > maxOf(country, code) }.map { row ->
            val c = row[country].trim()
            val first = seen?.let { row.getOrNull(it) }?.let { instant(it.trim()) }
            if (type != null) kennzeichen(c, row[code].trim(), first)
            else Found(c, row[code].trim(), first, count = count?.let { row.getOrNull(it)?.trim()?.toIntOrNull() } ?: 1, label = "$c ${row[code].trim()}")
        }
    }

    /** Comma separated values with quotes ("a, b", "say ""hi"""); lines may end in \n or \r\n; empty lines are dropped. */
    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endRow() { row += cell.toString(); cell.clear(); if (row.any { it.isNotBlank() }) rows += row; row = mutableListOf() }
        while (i < text.length) {
            val ch = text[i]
            when {
                quoted && ch == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                !quoted && ch == ',' -> { row += cell.toString(); cell.clear() }
                !quoted && ch == '\n' -> endRow()
                !quoted && ch == '\r' -> Unit
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    /** Matches the finds to codes of this app; what is unknown is reported, not guessed. */
    private fun resolve(found: List<Found>, countries: List<Country>): ImportResult {
        val sightings = mutableListOf<Sighting>()
        val skipped = mutableListOf<String>()
        val countryOnly = mutableListOf<String>()
        for (f in found) {
            val country = countries.firstOrNull { it.code.equals(f.countryCode, ignoreCase = true) }
            val region = if (f.regionCode == null) null else country?.regions?.firstOrNull { it.code.equals(f.regionCode, ignoreCase = true) }
            val known = country != null && if (f.regionCode == null) !country.hasRegions else region != null
            if (country != null && f.regionCode == null && country.hasRegions) { if (country.name !in countryOnly) countryOnly += country.name; continue }
            if (!known) { skipped += f.label; continue }
            // 0 is "date unknown" (see Sighting): the find counts, no date is made up for it.
            val first = f.first ?: f.last ?: 0L
            val last = f.last ?: first
            // The place is rounded like the app's own.
            val lat = f.latitude?.let { Math.round(it * 100) / 100.0 }
            val lon = f.longitude?.let { Math.round(it * 100) / 100.0 }
            sightings += Sighting(country.code, region?.code, first, f.count.coerceIn(1, Sighting.MAX_COUNT), maxOf(first, last), f.note, lat, lon)
        }
        // The same code twice in one file keeps the sum of the counts and the widest dates.
        val merged = sightings.groupBy { it.countryCode to it.regionCode }.values.map { group ->
            group.reduce { a, b ->
                Sighting(a.countryCode, a.regionCode, Sighting.earliest(a.firstSeenMillis, b.firstSeenMillis), (a.count + b.count).coerceAtMost(Sighting.MAX_COUNT),
                    maxOf(a.lastSeenMillis, b.lastSeenMillis), a.note.ifBlank { b.note },
                    latitude = a.latitude ?: b.latitude, longitude = if (a.latitude != null) a.longitude else b.longitude)
            }
        }
        return ImportResult(Atlas.of(merged), merged.size, skipped, countryOnly)
    }

    /**
     * A date as other apps write it, in milliseconds: with a time zone, without one (then the device's), a day alone
     * ("2025-03-01", "01.03.2025") or a number of seconds or milliseconds. Null if it is none of these or before [EARLIEST].
     */
    private fun instant(value: Any?): Long? {
        val text = (value as? String)?.trim()?.ifEmpty { null } ?: return null
        val zone = ZoneId.systemDefault()
        val iso = text.replaceFirst(' ', 'T')
        val readers = listOf<() -> Instant>(
            { Instant.parse(iso) },
            { OffsetDateTime.parse(iso).toInstant() },
            { LocalDateTime.parse(iso).atZone(zone).toInstant() },
            { LocalDate.parse(text).atStartOfDay(zone).toInstant() },
            { LocalDate.parse(text, GERMAN_DAY).atStartOfDay(zone).toInstant() },
            { text.toLong().let { n -> if (text.length > 10) Instant.ofEpochMilli(n) else Instant.ofEpochSecond(n) }.also { require(text.length >= 9) } },
        )
        return readers.firstNotNullOfOrNull { runCatching { it().toEpochMilli() }.getOrNull() }?.takeIf { it >= EARLIEST }
    }

    private val GERMAN_DAY = DateTimeFormatter.ofPattern("d.M.yyyy")
}
