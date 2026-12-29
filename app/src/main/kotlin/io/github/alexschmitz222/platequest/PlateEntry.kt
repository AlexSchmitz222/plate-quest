// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.CountryAliases
import io.github.alexschmitz222.platequest.core.Elsewhere
import io.github.alexschmitz222.platequest.core.FormatSearch
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.SpokenResolver
import io.github.alexschmitz222.platequest.core.isStorageFull
import java.io.IOException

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
        /** Several countries write their plates like this one, or know its code. */
        data class ChooseCountry(val countries: List<Country>) : Result
        /** A plate of a country whose new plates show no code (France): the place has to be said. */
        data class NoCode(val country: Country) : Result
        /** Only a country with regions was said ("Österreich"): the code or the place is still to be named. */
        data class OnlyCountry(val country: Country) : Result
        /** A question how the plates of a country are built; nothing is stored. */
        data class Guide(val country: Country) : Result
        data class Missing(val input: String) : Result
        data class UnknownCountry(val code: String) : Result
        data object NoPacks : Result
        /** The plate was understood, but the storage took nothing; [full]: because no space is left. */
        data class NotSaved(val full: Boolean) : Result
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
        val texts = store.loadTexts()
        val countries by lazy { packs.map { it.toCountry(language, texts) } }
        val basePack = if (wanted != null) packs.firstOrNull { it.code == wanted } ?: return Result.UnknownCountry(wanted)
        else countries.startCountryHere(store.defaultCountry)?.code.let { start -> packs.firstOrNull { it.code == start } } ?: return Result.NoPacks
        val now = System.currentTimeMillis()
        val parsers = packs.associate { it.code to it.parser(language, texts) }
        val resolution = SpokenResolver.resolve(listOf(text), basePack.code, CountryAliases.of(packs, texts), parsers) { code -> packs.first { it.code == code }.regions.isNotEmpty() }
        fun countryOf(code: String) = countries.first { it.code == code }
        // The same look into the other countries as in the capture field.
        val elsewhere = resolution.elsewhere(countries, basePack.code, store.defaultCountry, spoken = true) { parsers.getValue(it.code) }
        // A start country without regions is counted for a plate, not for any words.
        val isPlateOfBase = resolution.isOpen && elsewhere == null && basePack.regions.isEmpty() &&
            resolution.readings.any { FormatSearch.isPlateOf(countryOf(basePack.code), it, countries) }
        store.logVoice(VoiceLogEntry(now, source, listOf(text), if (isPlateOfBase) basePack.code + VoiceLogEntry.WHOLE_COUNTRY else VoiceLogEntry.describe(resolution, elsewhere)))
        val chosen = resolution.chosen
        resolution.question?.let { return Result.Guide(countryOf(it)) }
        // A question about plates that was not understood: no plate, so a start country without regions is not counted either.
        if (resolution.attempts.isEmpty()) return Result.Missing(text)
        fun added(country: Country): Result {
            try {
                store.update { it.markCountry(country, now) }
            } catch (e: IOException) {
                return notSaved(e)
            }
            refresh(context, store, packs, language, texts)
            return Result.CountryAdded(country)
        }
        fun taken(country: Country, result: ParseResult?): Result = when (result) {
            is ParseResult.Match -> {
                val region = country.regions.first { it.code == result.region.code }
                var repeat = false
                try {
                    store.update { atlas -> repeat = atlas.isFound(country.code, region.code); atlas.mark(country, region, now) }
                } catch (e: IOException) {
                    return notSaved(e)
                }
                refresh(context, store, packs, language, texts)
                Result.Added(country, region, repeat)
            }
            is ParseResult.Ambiguous -> {
                val candidates = result.candidates.mapNotNull { c -> country.regions.firstOrNull { it.code == c.code } }
                Result.Choose(country, candidates, nameCountry = country.code != basePack.code)
            }
            else -> Result.Missing(text)
        }
        if (isPlateOfBase) return added(countryOf(basePack.code))
        if (chosen?.wholeCountry == true) return added(countryOf(chosen.countryCode))
        (chosen ?: resolution.ambiguous)?.let { return taken(countryOf(it.countryCode), it.result) }
        resolution.country?.let { return Result.OnlyCountry(countryOf(it)) }
        return when (elsewhere) {
            is Elsewhere.Known -> taken(elsewhere.country, elsewhere.result)
            is Elsewhere.Written -> {
                // A country that was said is not asked for again.
                val said = resolution.named + listOfNotNull(wanted)
                val country = elsewhere.countries.firstOrNull { it.code in said } ?: elsewhere.countries.singleOrNull()
                when {
                    country == null -> Result.ChooseCountry(elsewhere.countries)
                    !country.hasRegions -> added(country)
                    resolution.readings.any(parsers.getValue(country.code)::mayBeWithoutCode) -> Result.NoCode(country)
                    // Written like its plates, but it has no such code.
                    else -> Result.Missing(text)
                }
            }
            null -> Result.Missing(text)
        }
    }

    private fun notSaved(error: IOException): Result {
        CrashLog.note("save find", error)
        return Result.NotSaved(error.isStorageFull)
    }

    /** Keeps the widget and the launcher icon up to date when no screen is open. */
    private fun refresh(context: Context, store: AtlasStore, packs: List<io.github.alexschmitz222.platequest.core.CountryPack>, language: String, texts: Map<String, io.github.alexschmitz222.platequest.core.LanguageTexts>) {
        runCatching { PlateWidget.refresh(context, store.load() ?: return, packs.map { it.toCountry(language, texts) }) }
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
        is Result.ChooseCountry -> ctx.getString(R.string.car_choose_country, result.countries.take(4).joinToString(", ") { it.name })
        is Result.NoCode -> ctx.getString(R.string.car_no_code, result.country.name)
        is Result.OnlyCountry -> ctx.getString(R.string.car_only_country, result.country.name)
        is Result.Guide -> result.country.description?.let { ctx.getString(R.string.car_guide, result.country.name, it) } ?: ctx.getString(R.string.car_missing, result.country.name)
        is Result.Missing -> ctx.getString(R.string.car_missing, result.input)
        is Result.UnknownCountry -> ctx.getString(R.string.unknown_country, result.code)
        Result.NoPacks -> ctx.getString(R.string.no_packs)
        is Result.NotSaved -> ctx.getString(if (result.full) R.string.car_not_saved_full else R.string.car_not_saved)
    }
}
