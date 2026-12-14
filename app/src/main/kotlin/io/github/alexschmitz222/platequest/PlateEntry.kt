// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.Region

/**
 * A plate entered outside the app's screens (the car's voice reply, an assistant): parse it for a
 * country, store the find. The app picks it up when it is opened again.
 */
object PlateEntry {
    sealed interface Result {
        data class Added(val country: Country, val region: Region, val repeat: Boolean) : Result
        data class CountryAdded(val country: Country) : Result
        data class Choose(val country: Country, val candidates: List<Region>) : Result
        data class Missing(val input: String) : Result
        data class UnknownCountry(val code: String) : Result
        data object NoPacks : Result
    }

    /** [countryCode] (DE, AT, ...) picks the country; without it the start country is used. */
    fun enter(context: Context, text: String, countryCode: String? = null): Result {
        val store = AtlasStore(context)
        val language = store.language ?: systemLocale().language
        val packs = store.loadPacks()
        if (packs.isEmpty()) return Result.NoPacks
        val wanted = countryCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val pack = if (wanted != null) packs.firstOrNull { it.code == wanted } ?: return Result.UnknownCountry(wanted)
        else packs.firstOrNull { it.code == store.defaultCountry } ?: packs.first()
        val texts = store.loadTexts()
        val country = pack.toCountry(language, texts)
        val now = System.currentTimeMillis()
        if (!country.hasRegions) {
            store.update { it.markCountry(country, now) }
            refresh(context, store, packs, language, texts)
            return Result.CountryAdded(country)
        }
        return when (val r = pack.parser(language, texts).parse(text)) {
            is ParseResult.Match -> {
                val region = country.regions.first { it.code == r.region.code }
                var repeat = false
                store.update { atlas -> repeat = atlas.isFound(country.code, region.code); atlas.mark(country, region, now) }
                refresh(context, store, packs, language, texts)
                Result.Added(country, region, repeat)
            }
            is ParseResult.Ambiguous -> Result.Choose(country, r.candidates.mapNotNull { c -> country.regions.firstOrNull { it.code == c.code } })
            is ParseResult.NotFound -> Result.Missing(text)
        }
    }

    /** Keeps the widget and the launcher icon up to date when no screen is open. */
    private fun refresh(context: Context, store: AtlasStore, packs: List<io.github.alexschmitz222.platequest.core.CountryPack>, language: String, texts: Map<String, io.github.alexschmitz222.platequest.core.LanguageTexts>) {
        runCatching { PlateWidget.refresh(context, store.load(), packs.map { it.toCountry(language, texts) }) }
    }

    /** One line in the app's language (pass a localized context). */
    fun message(ctx: Context, result: Result): String = when (result) {
        is Result.Added -> {
            val r = result.region
            val details = listOfNotNull(r.stateLabel, r.origin).joinToString(" · ")
            val line = "${r.code}: ${r.name}" + if (details.isEmpty()) "" else " ($details)"
            ctx.getString(if (result.repeat) R.string.car_again else R.string.car_added, line)
        }
        is Result.CountryAdded -> ctx.getString(R.string.car_country, result.country.name)
        is Result.Choose -> ctx.getString(R.string.car_choose, result.candidates.take(4).joinToString(", ") { it.code })
        is Result.Missing -> ctx.getString(R.string.car_missing, result.input)
        is Result.UnknownCountry -> ctx.getString(R.string.unknown_country, result.code)
        Result.NoPacks -> ctx.getString(R.string.no_packs)
    }
}
