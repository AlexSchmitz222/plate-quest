// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * A country pack as stored in the JSON assets:
 * `{"code":"DE","name":{"en":"Germany","de":"Deutschland"},"source":"...","license":"...",
 *   "regions":[{"code":"MB","name":"Miesbach"},{"code":"AL","name":"Altena","retired":true},{"code":"Y","name":"Bundeswehr","special":true}]}`;
 * a region may also carry `"state"` (one) or `"states"` (a list, for codes shared by several states)
 * and `"origin"` (see [Region]).
 * [name] maps a language tag to the country name; [regions] may be empty or omitted.
 * The region texts are in the language of the country; an optional
 * `"translations":{"en":{"names":{"BD":"Federal bodies"},"states":{"Bundesweit":"Nationwide"}}}`
 * gives other languages the names of regions (by code) and states.
 * `"description":{"en":"...","de":"..."}` explains how a plate of the country is built.
 */
data class CountryPack(
    val code: String,
    val names: Map<String, String>,
    val source: String,
    val license: String,
    val regions: List<Region>,
    val translations: Map<String, Translation> = emptyMap(),
    val descriptions: Map<String, String> = emptyMap(),
) {
    /** Texts of one language: region names by code, state names by their original name. */
    data class Translation(val names: Map<String, String>, val states: Map<String, String>)

    /** The name in [language], else English, else the code. */
    fun displayName(language: String): String = names[language] ?: names["en"] ?: code

    fun toCountry(language: String): Country {
        val description = descriptions[language] ?: descriptions["en"]
        val t = translations[language] ?: return Country(code, displayName(language), regions, description)
        val translated = regions.map { r ->
            r.copy(name = t.names[r.code] ?: r.name, states = r.states.map { t.states[it] ?: it })
        }
        return Country(code, displayName(language), translated, description)
    }

    companion object {
        fun parse(text: String): CountryPack {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("pack must be an object")
            fun string(map: Map<*, *>, key: String): String =
                (map[key] as? String)?.takeIf { it.isNotBlank() } ?: throw JsonException("missing \"$key\"")
            val names = (root["name"] as? Map<*, *>)?.entries
                ?.associate { (k, v) -> k as String to (v as? String ?: throw JsonException("invalid name")) }
                ?: throw JsonException("missing \"name\"")
            fun states(r: Map<*, *>): List<String> {
                val list = (r["states"] as? List<*>)?.map { it as? String ?: throw JsonException("invalid states") }
                    ?: listOfNotNull(r["state"] as? String)
                return list.filter { it.isNotBlank() }.distinct()
            }
            val regions = (root["regions"] as? List<*> ?: emptyList<Any?>()).map {
                val r = it as? Map<*, *> ?: throw JsonException("region must be an object")
                Region(
                    string(r, "code"), string(r, "name"), r["retired"] == true, r["special"] == true,
                    states(r),
                    (r["origin"] as? String)?.takeIf { it.isNotBlank() },
                )
            }
            val dup = regions.groupBy { it.code }.filterValues { it.size > 1 }.keys
            if (dup.isNotEmpty()) throw JsonException("duplicate region codes: ${dup.joinToString()}")
            fun strings(value: Any?): Map<String, String> = (value as? Map<*, *>).orEmpty().entries
                .associate { (k, v) -> k as String to (v as? String ?: throw JsonException("invalid translation")) }
            val translations = (root["translations"] as? Map<*, *>).orEmpty().entries.associate { (language, value) ->
                val map = value as? Map<*, *> ?: throw JsonException("invalid translations")
                language as String to Translation(strings(map["names"]), strings(map["states"]))
            }
            return CountryPack(string(root, "code"), names, string(root, "source"), string(root, "license"), regions, translations, strings(root["description"]))
        }
    }
}
