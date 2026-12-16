// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * All texts of one app language, as stored in `assets/i18n/<language>.json`:
 * `{"language":"en","countries":{"DE":{"name":"Germany","description":"...",
 *   "names":{"BD":"Federal bodies"},"states":{"nationwide":"Nationwide"}}}}`.
 * Every entry is optional; what is missing falls back to English and then to the pack's own text
 * (see [CountryPack.toCountry]). A new language is one new file, no pack changes.
 */
data class LanguageTexts(val language: String, val countries: Map<String, CountryTexts>) {
    companion object {
        fun parse(text: String): LanguageTexts {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("texts must be an object")
            val language = (root["language"] as? String)?.takeIf { it.isNotBlank() } ?: throw JsonException("missing \"language\"")
            fun strings(value: Any?): Map<String, String> = (value as? Map<*, *>).orEmpty().entries
                .associate { (k, v) -> k as String to (v as? String ?: throw JsonException("invalid text")) }
            val countries = (root["countries"] as? Map<*, *>).orEmpty().entries.associate { (code, value) ->
                val map = value as? Map<*, *> ?: throw JsonException("invalid country texts")
                code as String to CountryTexts(
                    (map["name"] as? String)?.takeIf { it.isNotBlank() },
                    (map["description"] as? String)?.takeIf { it.isNotBlank() },
                    strings(map["names"]), strings(map["states"]),
                    (map["types"] as? List<*>).orEmpty().map { t ->
                        val m = t as? Map<*, *> ?: throw JsonException("invalid plate type")
                        PlateType(
                            m["title"] as? String ?: throw JsonException("plate type without title"), m["text"] as? String ?: throw JsonException("plate type without text"),
                            m["bg"] as? String, m["ink"] as? String, m["stripe"] as? String, m["sfx"] as? String, m["sample"] as? String, m["noeu"] as? Boolean ?: false,
                        )
                    },
                )
            }
            return LanguageTexts(language, countries)
        }
    }
}

/** Texts of one country in one language: its name, the plate description, region names by code, state names. */
data class CountryTexts(
    val name: String? = null,
    val description: String? = null,
    val names: Map<String, String> = emptyMap(),
    val states: Map<String, String> = emptyMap(),
    val types: List<PlateType> = emptyList(),
)

/** A kind of plate of a country (electric, seasonal, historic, ...) with a short explanation. */
data class PlateType(
    val title: String, val text: String,
    /** Colours (`#RRGGBB`) of a plate of this kind, null where it looks like the standard plate; [stripe] is a bar at the right edge. */
    val background: String? = null, val ink: String? = null, val stripe: String? = null,
    /** Characters after the serial of the sample plate (E, H, the months of a seasonal plate); a leading space leaves a gap. */
    val suffix: String? = null,
    /** The text of the sample plate where this kind looks different (a code such as EA or CD-12-34); null keeps the standard text. */
    val sample: String? = null,
    /** True where this kind has no blue European strip. */
    val noEu: Boolean = false,
)
