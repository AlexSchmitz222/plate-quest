// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.CountryAliases
import io.github.alexschmitz222.platequest.core.FormatSearch
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.SpokenResolver

/**
 * A plate entered outside the app's screens (the car's voice reply, an assistant): parse it for a
 * country, store the find. The app picks it up when it is opened again.
 */
object PlateEntry {
    sealed interface Result {
        data class Added(val country: Country, val region: Region, val repeat: Boolean) : Result
        data class CountryAdded(val country: Country) : Result
        /** [nameCountry]: the country is not the one plates are entered for, so an answer has to name it. */
        data class Choose(val country: Country, val candidates: List<Region>, val nameCountry: Boolean) : Result
        /** A question how the plates of a country are built; nothing is stored. */
        data class Guide(val country: Country) : Result
        data class Missing(val input: String) : Result
        data class UnknownCountry(val code: String) : Result
        data object NoPacks : Result
    }

    /**
     * [countryCode] (DE, AT, ...) picks the country; without it the start country is used. A sentence may name another
     * country ("Luxemburg AB 1234") and carry filler words ("Kennzeichen ..."); [source] is only for the voice log.
     */
    fun enter(context: Context, text: String, countryCode: String? = null, source: String = "car"): Result {
        val store = AtlasStore(context)
        val language = appLocale(store.language).language
        val packs = store.loadPacks()
        if (packs.isEmpty()) return Result.NoPacks
        val wanted = countryCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val basePack = if (wanted != null) packs.firstOrNull { it.code == wanted } ?: return Result.UnknownCountry(wanted)
        else packs.firstOrNull { it.code == store.defaultCountry } ?: packs.first()
        val texts = store.loadTexts()
        val now = System.currentTimeMillis()
        val resolution = SpokenResolver.resolve(
            listOf(text), basePack.code, CountryAliases.of(packs, texts), packs.associate { it.code to it.parser(language, texts) },
        ) { code -> packs.first { it.code == code }.regions.isNotEmpty() }
        // A start country without regions is counted for a plate, not for any words.
        val isPlateOfBase = resolution.chosen == null && resolution.ambiguous == null && basePack.regions.isEmpty() && packs.map { it.toCountry(language, texts) }.let { all ->
            resolution.attempts.any { a -> FormatSearch.isPlateOf(all.first { it.code == basePack.code }, a.reading.text, all) }
        }
        store.logVoice(VoiceLogEntry(now, source, listOf(text), if (isPlateOfBase) basePack.code + VoiceLogEntry.WHOLE_COUNTRY else VoiceLogEntry.describe(resolution)))
        val chosen = resolution.chosen
        fun countryOf(code: String) = packs.first { it.code == code }.toCountry(language, texts)
        resolution.question?.let { return Result.Guide(countryOf(it)) }
        // A question about plates that was not understood: no plate, so a start country without regions is not counted either.
        if (resolution.attempts.isEmpty()) return Result.Missing(text)
        if (chosen?.wholeCountry == true || isPlateOfBase) {
            val country = countryOf(chosen?.countryCode ?: basePack.code)
            store.update { it.markCountry(country, now) }
            refresh(context, store, packs, language, texts)
            return Result.CountryAdded(country)
        }
        val match = resolution.match
        if (chosen != null && match != null) {
            val country = countryOf(chosen.countryCode)
            val region = country.regions.first { it.code == match.code }
            var repeat = false
            store.update { atlas -> repeat = atlas.isFound(country.code, region.code); atlas.mark(country, region, now) }
            refresh(context, store, packs, language, texts)
            return Result.Added(country, region, repeat)
        }
        resolution.ambiguous?.let { a ->
            val country = countryOf(a.countryCode)
            val candidates = (a.result as ParseResult.Ambiguous).candidates.mapNotNull { c -> country.regions.firstOrNull { it.code == c.code } }
            return Result.Choose(country, candidates, nameCountry = country.code != basePack.code)
        }
        return Result.Missing(text)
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
        is Result.Choose -> result.candidates.singleOrNull()?.let { r ->
            // With the word for it in front, every code is taken (SentenceTest).
            ctx.getString(R.string.car_choose_one, r.code, r.title, if (result.nameCountry) "${r.code} ${result.country.name}" else r.code)
        } ?: ctx.getString(R.string.car_choose, result.candidates.take(4).joinToString(", ") { it.code })
        is Result.Guide -> result.country.description?.let { ctx.getString(R.string.car_guide, result.country.name, it) } ?: ctx.getString(R.string.car_missing, result.country.name)
        is Result.Missing -> ctx.getString(R.string.car_missing, result.input)
        is Result.UnknownCountry -> ctx.getString(R.string.unknown_country, result.code)
        Result.NoPacks -> ctx.getString(R.string.no_packs)
    }
}
