// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** The only way data leaves the app: a JSON file the user saves, and can load again. */
object AtlasExport {
    const val FORMAT = "plate-quest-atlas"
    const val VERSION = 1

    fun export(atlas: Atlas): String = Json.write(
        mapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "sightings" to atlas.all.map {
                mapOf("country" to it.countryCode, "region" to it.regionCode,
                    "firstSeen" to it.firstSeenMillis, "count" to it.count,
                    "lastSeen" to it.lastSeenMillis, "note" to it.note,
                    "lat" to it.latitude, "lon" to it.longitude)
            },
        ),
        indent = 2,
    )

    fun import(text: String): Atlas {
        val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("export must be an object")
        if (root["format"] != FORMAT) throw JsonException("not a Plate Quest export")
        val version = (root["version"] as? Double)?.toInt() ?: throw JsonException("missing version")
        if (version > VERSION) throw JsonException("export version $version is newer than this app understands")
        val list = root["sightings"] as? List<*> ?: throw JsonException("missing sightings")
        return Atlas.of(list.map {
            val m = it as? Map<*, *> ?: throw JsonException("sighting must be an object")
            val first = (m["firstSeen"] as? Double)?.toLong() ?: throw JsonException("missing firstSeen")
            Sighting(
                m["country"] as? String ?: throw JsonException("missing country"),
                m["region"] as? String,
                first,
                (m["count"] as? Double)?.toInt()?.takeIf { c -> c >= 1 } ?: throw JsonException("invalid count"),
                (m["lastSeen"] as? Double)?.toLong()?.coerceAtLeast(first) ?: first,
                m["note"] as? String ?: "",
                (m["lat"] as? Double)?.takeIf { _ -> m["lon"] is Double },
                (m["lon"] as? Double)?.takeIf { _ -> m["lat"] is Double },
            )
        })
    }
}
