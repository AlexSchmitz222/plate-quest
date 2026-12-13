// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * A country pack as stored in the JSON assets:
 * `{"code":"DE","name":{"en":"Germany","de":"Deutschland"},"source":"...","license":"...",
 *   "regions":[{"code":"MB","name":"Miesbach"},{"code":"AL","name":"Altena","retired":true},{"code":"Y","name":"Bundeswehr","special":true}]}`;
 * a region may also carry `"state"` and `"origin"` (see [Region]).
 * [name] maps a language tag to the country name; [regions] may be empty or omitted.
 */
data class CountryPack(
    val code: String,
    val names: Map<String, String>,
    val source: String,
    val license: String,
    val regions: List<Region>,
) {
    /** The name in [language], else English, else the code. */
    fun displayName(language: String): String = names[language] ?: names["en"] ?: code

    fun toCountry(language: String) = Country(code, displayName(language), regions)

    companion object {
        fun parse(text: String): CountryPack {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("pack must be an object")
            fun string(map: Map<*, *>, key: String): String =
                (map[key] as? String)?.takeIf { it.isNotBlank() } ?: throw JsonException("missing \"$key\"")
            val names = (root["name"] as? Map<*, *>)?.entries
                ?.associate { (k, v) -> k as String to (v as? String ?: throw JsonException("invalid name")) }
                ?: throw JsonException("missing \"name\"")
            val regions = (root["regions"] as? List<*> ?: emptyList<Any?>()).map {
                val r = it as? Map<*, *> ?: throw JsonException("region must be an object")
                Region(
                    string(r, "code"), string(r, "name"), r["retired"] == true, r["special"] == true,
                    (r["state"] as? String)?.takeIf { it.isNotBlank() },
                    (r["origin"] as? String)?.takeIf { it.isNotBlank() },
                )
            }
            val dup = regions.groupBy { it.code }.filterValues { it.size > 1 }.keys
            if (dup.isNotEmpty()) throw JsonException("duplicate region codes: ${dup.joinToString()}")
            return CountryPack(string(root, "code"), names, string(root, "source"), string(root, "license"), regions)
        }
    }
}
