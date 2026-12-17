// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * The raw data of one country, as stored in `assets/countries/<code>/pack.json` (the offline map is
 * `shapes.json` next to it):
 * `{"code":"DE","language":"de","name":"Deutschland","source":"...","license":"...",
 *   "plate":{...},"states":{"bayern":"Bayern","nationwide":"Bundesweit"},"regions":[{"code":"MB","name":"Miesbach"},{"code":"AL","name":"Altena","retired":true},
 *   {"code":"Y","name":"Bundeswehr","special":true}]}`.
 * Everything in the pack is in the country's own [language]; texts for other app languages come from
 * [LanguageTexts], so adding a language does not touch the packs. A region may carry `"state"` (one)
 * or `"states"` (a list, for codes shared by several states) and `"origin"` (see [Region]). States are
 * referred to by a stable key (`bayern`, `nationwide`); [stateNames] gives each key its name in the
 * pack's language, and the language files translate by the same key. [plate] is the sample plate
 * ([PlateSample]); [plateKinds] are the kinds of plates of the country with their look, by a stable id (the language
 * files hold their texts by the same id). [regions] may be empty (NL, BE). [formats] are the ways a whole plate
 * is written (`"formats": {"patterns": ["#-@@@-###"], "src": ["plate-formats"]}`, see [PlateFormat]), for the search
 * by format; their sources are named like a region's.
 */
data class CountryPack(
    val code: String,
    val language: String,
    val name: String,
    val sources: List<Source>,
    val license: String,
    val regions: List<Region>,
    val plate: PlateSample? = null,
    val stateNames: Map<String, String> = emptyMap(),
    /** Where the code sits on the plate (`"layout"` in the pack: start, second-character, after-number). */
    val layout: PlateLayout = PlateLayout.START,
    /** The country this one is shown with and counted under (`"partOf"` in the pack; Åland: FI). */
    val partOf: String? = null,
    val plateKinds: List<PlateKind> = emptyList(),
    val formats: List<PlateFormat> = emptyList(),
    val formatSources: List<String> = emptyList(),
) {
    /** A parser for this country's plates over [searchRegions]. */
    fun parser(language: String, texts: Map<String, LanguageTexts>): PlateParser =
        PlateParser(searchRegions(language, texts), layout, formats)

    /**
     * The regions a parser should search: the names in [language] first (what the app shows), then
     * English, then the pack's own, so that input in any of them is understood.
     */
    fun searchRegions(language: String, texts: Map<String, LanguageTexts>): List<Region> =
        toCountry(language, texts).regions + toCountry("en", texts).regions + regions

    /**
     * The country in the app [language]: name, description, region and state names come from the texts of
     * that language, else from English, else from the pack itself (so do what the sources are used for). A country shows its own language
     * as written in the pack (plus any text the language file adds, such as the description).
     */
    fun toCountry(language: String, texts: Map<String, LanguageTexts> = emptyMap()): Country {
        val own = language == this.language
        val chain = (if (own) listOf(language) else listOf(language, "en")).mapNotNull { texts[it]?.countries?.get(code) }
        val names = chain.map { it.names }
        val states = chain.map { it.states }
        fun <T> first(get: (CountryTexts) -> T?): T? = chain.firstNotNullOfOrNull(get)
        val translated = regions.map { r ->
            r.copy(
                name = names.firstNotNullOfOrNull { it[r.code] } ?: r.name,
                states = r.states.map { key -> states.firstNotNullOfOrNull { it[key] } ?: stateNames[key] ?: key },
            )
        }
        val shown = sources.map { s ->
            fun part(get: (SourceText) -> String?) = chain.firstNotNullOfOrNull { t -> t.sources[s.id]?.let(get) }
            s.copy(
                covers = part { it.covers } ?: s.covers, name = part { it.name } ?: s.name,
                license = part { it.license } ?: s.license, version = part { it.version } ?: s.version,
            )
        }
        return Country(code, first { it.name } ?: name, translated, first { it.description }, plate, shown, plateTypes(chain), partOf, first { it.outline }, formats)
    }

    /** The kinds of plates with the first text found for each: the app language, then English. */
    private fun plateTypes(chain: List<CountryTexts>): List<PlateType> = plateKinds.mapNotNull { kind ->
        chain.firstNotNullOfOrNull { it.kinds[kind.id] }?.let { PlateType(kind, it.title, it.text) }
    }

    companion object {
        fun parse(text: String): CountryPack {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("pack must be an object")
            fun string(map: Map<*, *>, key: String): String =
                (map[key] as? String)?.takeIf { it.isNotBlank() } ?: throw JsonException("missing \"$key\"")
            fun states(r: Map<*, *>): List<String> {
                val list = (r["states"] as? List<*>)?.map { it as? String ?: throw JsonException("invalid states") }
                    ?: listOfNotNull(r["state"] as? String)
                return list.filter { it.isNotBlank() }.distinct()
            }
            fun strings(value: Any?, what: String) = (value as? List<*> ?: emptyList<Any?>())
                .map { it as? String ?: throw JsonException("invalid $what") }
            val sources = (root["sources"] as? List<*> ?: emptyList<Any?>()).map {
                val m = it as? Map<*, *> ?: throw JsonException("source must be an object")
                Source(
                    string(m, "id"), string(m, "name"), string(m, "license"), string(m, "covers"),
                    (m["url"] as? String)?.takeIf { u -> u.isNotBlank() }, (m["version"] as? String)?.takeIf { v -> v.isNotBlank() },
                )
            }
            if (sources.map { it.id }.toSet().size != sources.size) throw JsonException("duplicate source ids")
            val defaultSources = strings(root["defaultSources"], "defaultSources").ifEmpty { listOfNotNull(sources.firstOrNull()?.id) }
            val regions = (root["regions"] as? List<*> ?: emptyList<Any?>()).map {
                val r = it as? Map<*, *> ?: throw JsonException("region must be an object")
                Region(
                    string(r, "code"), string(r, "name"), r["retired"] == true, r["special"] == true,
                    states(r),
                    (r["origin"] as? String)?.takeIf { it.isNotBlank() },
                    if (r["src"] == null) defaultSources else strings(r["src"], "src"),
                )
            }
            val stateNames = (root["states"] as? Map<*, *>).orEmpty().entries
                .associate { (k, v) -> k as String to (v as? String ?: throw JsonException("invalid state name")) }
            val unknown = regions.flatMap { it.states }.toSet() - stateNames.keys
            if (unknown.isNotEmpty()) throw JsonException("states without a name: ${unknown.joinToString()}")
            val formats = root["formats"]?.let { it as? Map<*, *> ?: throw JsonException("formats must be an object") }
            val formatSources = strings(formats?.get("src"), "format sources")
            if (formats != null && formatSources.isEmpty()) throw JsonException("formats need their sources (\"src\")")
            val unknownSources = (regions.flatMap { it.sources } + defaultSources + formatSources).toSet() - sources.map { it.id }.toSet()
            if (unknownSources.isNotEmpty()) throw JsonException("unknown sources: ${unknownSources.joinToString()}")
            if (sources.isEmpty() && regions.isNotEmpty()) throw JsonException("a pack with regions needs sources")
            val dup = regions.groupBy { it.code }.filterValues { it.size > 1 }.keys
            if (dup.isNotEmpty()) throw JsonException("duplicate region codes: ${dup.joinToString()}")
            return CountryPack(
                string(root, "code"), string(root, "language"), string(root, "name"), sources,
                string(root, "license"), regions, (root["plate"] as? Map<*, *>)?.let(::plate), stateNames,
                PlateLayout.of(root["layout"] as? String),
                (root["partOf"] as? String)?.takeIf { it.isNotBlank() },
                (root["plateKinds"] as? List<*> ?: emptyList<Any?>()).map(::plateKind).also { kinds ->
                    if (kinds.map { it.id }.toSet().size != kinds.size) throw JsonException("duplicate plate kind ids")
                },
                strings(formats?.get("patterns"), "formats").map(::PlateFormat), formatSources,
            )
        }

        private fun plateKind(value: Any?): PlateKind {
            val m = value as? Map<*, *> ?: throw JsonException("plate kind must be an object")
            fun string(key: String) = (m[key] as? String)?.takeIf { it.isNotBlank() }
            fun colour(key: String) = string(key)?.also { if (!Regex("#[0-9a-fA-F]{6}").matches(it)) throw JsonException("plate kind $key must be #rrggbb") }
            return PlateKind(
                string("id") ?: throw JsonException("plate kind without id"),
                colour("background"), colour("ink"), colour("stripe"), m["suffix"] as? String, string("sample"),
                m["noEu"] == true, string("prefix"),
            )
        }

        private fun plate(map: Map<*, *>): PlateSample {
            fun string(key: String) = (map[key] as? String)?.takeIf { it.isNotBlank() }
            // Colours are drawn as they are, so only "#rrggbb" is accepted.
            fun colour(key: String) = string(key)?.takeIf { Regex("#[0-9a-fA-F]{6}").matches(it) }
                ?: throw JsonException("plate needs a $key colour as #rrggbb")
            val parts = (map["parts"] as? List<*> ?: throw JsonException("plate needs parts")).map {
                val p = it as? Map<*, *> ?: throw JsonException("plate part must be an object")
                val kind = when (p["type"] as? String ?: "text") {
                    "text" -> PlatePart.Kind.TEXT
                    "seals" -> PlatePart.Kind.SEALS
                    "crest" -> PlatePart.Kind.CREST
                    else -> throw JsonException("unknown plate part")
                }
                PlatePart(kind, p["text"] as? String ?: "", p["collected"] == true, p["joined"] == true)
            }
            return PlateSample(
                colour("background"),
                colour("ink"),
                string("eu"), parts, string("territorial"), map["stars"] != false,
            )
        }
    }
}
