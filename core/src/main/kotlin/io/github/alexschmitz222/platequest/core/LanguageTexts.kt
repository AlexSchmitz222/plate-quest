// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * All texts of one app language, as stored in `assets/texts/<language>.json`:
 * `{"language":"en","countries":{"DE":{"name":"Germany","description":"...",
 *   "names":{"BD":"Federal bodies"},"states":{"nationwide":"Nationwide"},
 *   "plateKinds":{"diplomatic":{"title":"Diplomatic","text":"..."}},
 *   "sources":{"kba":"What this source is used for"} or {"kba":{"covers","name","license","version"}},
 *   "outline":"Where the shapes come from"}}}`.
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
                    (map["plateKinds"] as? Map<*, *>).orEmpty().entries.associate { (id, t) ->
                        val m = t as? Map<*, *> ?: throw JsonException("invalid plate kind")
                        id as String to KindText(
                            m["title"] as? String ?: throw JsonException("plate kind without title"),
                            m["text"] as? String ?: throw JsonException("plate kind without text"),
                        )
                    },
                    (map["sources"] as? Map<*, *>).orEmpty().entries.associate { (id, t) ->
                        id as String to when (t) {
                            is String -> SourceText(covers = t)
                            is Map<*, *> -> SourceText(t["covers"] as? String, t["name"] as? String, t["license"] as? String, t["version"] as? String)
                            else -> throw JsonException("invalid source text")
                        }
                    },
                    (map["outline"] as? String)?.takeIf { it.isNotBlank() },
                )
            }
            return LanguageTexts(language, countries)
        }
    }
}

/**
 * Texts of one country in one language: its name, the plate description, region names by code, state names, plate kinds
 * by id, and by source id what a source is used for (the pack's `covers`, which is English).
 */
data class CountryTexts(
    val name: String? = null,
    val description: String? = null,
    val names: Map<String, String> = emptyMap(),
    val states: Map<String, String> = emptyMap(),
    val kinds: Map<String, KindText> = emptyMap(),
    val sources: Map<String, SourceText> = emptyMap(),
    /** Where the map shapes come from, in this language (the shapes file's attribution is English). */
    val outline: String? = null,
)

/** The parts of a [Source] that are words, in one language; a missing part keeps the pack's text. */
data class SourceText(val covers: String? = null, val name: String? = null, val license: String? = null, val version: String? = null)

/** The name and the explanation of one [PlateKind] in one language. */
data class KindText(val title: String, val text: String)
