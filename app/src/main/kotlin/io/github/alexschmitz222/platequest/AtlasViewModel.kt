// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.runtime.mutableIntStateOf
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import io.github.alexschmitz222.platequest.core.AchievementKind
import io.github.alexschmitz222.platequest.core.Achievements
import io.github.alexschmitz222.platequest.core.GoalKind
import io.github.alexschmitz222.platequest.core.Versions
import io.github.alexschmitz222.platequest.core.ChangelogRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import io.github.alexschmitz222.platequest.core.CollectionGoals
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AppLanguages
import io.github.alexschmitz222.platequest.core.AtlasFile
import io.github.alexschmitz222.platequest.core.ImportResult
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Elsewhere
import io.github.alexschmitz222.platequest.core.FormatSearch
import io.github.alexschmitz222.platequest.core.extrasOf
import io.github.alexschmitz222.platequest.core.CountryAliases
import io.github.alexschmitz222.platequest.core.CountryPack
import io.github.alexschmitz222.platequest.core.LanguageTexts
import io.github.alexschmitz222.platequest.core.enabled
import io.github.alexschmitz222.platequest.core.isStorageFull
import io.github.alexschmitz222.platequest.core.main
import io.github.alexschmitz222.platequest.core.startCountry
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.PlateParser
import io.github.alexschmitz222.platequest.core.Region
import java.io.IOException
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

/** A sighting resolved to its country and (unless the country has no regions) region. */
data class RecentFind(val country: Country, val region: Region?, val millis: Long?, val again: Boolean = false)

/** The finds of one day, resolved for display; [date] is null when it is unknown. */
data class DayOfFinds(val date: java.time.LocalDate?, val finds: List<RecentFind>)

/** Something that was reached with the last find: an achievement or a collection goal (what the confetti is for). */
sealed interface Reached {
    data class Achievement(val kind: AchievementKind, val target: Int) : Reached
    data class Goal(val kind: GoalKind, val countryCode: String, val state: String?) : Reached
    data class Badge(val badge: io.github.alexschmitz222.platequest.core.Badge) : Reached
    /** A new rank (index into the rank titles, 1 and up; the first rank is the start). */
    data class Rank(val rank: Int) : Reached
}

/** A stable text for what was reached, to keep a history of it. */
fun Reached.key(): String = when (this) {
    is Reached.Achievement -> "A\t${kind.name}\t$target"
    is Reached.Goal -> "G\t${kind.name}\t$countryCode\t${state.orEmpty()}"
    is Reached.Badge -> "B\t${badge.id}"
    is Reached.Rank -> "R\t$rank"
}

fun parseReached(key: String): Reached? = runCatching {
    val p = key.split('\t')
    when (p[0]) {
        "A" -> Reached.Achievement(AchievementKind.valueOf(p[1]), p[2].toInt())
        "G" -> Reached.Goal(GoalKind.valueOf(p[1]), p[2], p[3].ifEmpty { null })
        "B" -> io.github.alexschmitz222.platequest.core.Badge.of(p[1])?.let { Reached.Badge(it) }
        "R" -> Reached.Rank(p[1].toInt())
        else -> null
    }
}.getOrNull()

/** When (null if unknown) and by which find (country and region code) something was reached. */
data class ReachedInfo(val millis: Long?, val countryCode: String?, val regionCode: String?)

/** One result of the live search over all countries. */
data class Hit(val country: Country, val region: Region)

/** What the entry field last produced. */
sealed interface Outcome {
    /** [isNew]: the first time this code was found (a repeat only raises its count). */
    data class Added(val region: Region, val isNew: Boolean = true) : Outcome
    data class Choose(val options: List<Region>) : Outcome
    data class Missing(val input: String) : Outcome

    /** A whole plate written the way several countries write theirs: the user picks the country. */
    data class ChooseCountry(val countries: List<Country>) : Outcome
}

/** The version whose introduction first asked about the update check as "on by default" (the step UPDATES_ON). */
private const val UPDATE_CHOICE_SINCE = "0.10.0"

class AtlasViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = AtlasStore(app)

    /** What was stored when [atlas] was read; taken before reading, so that a find stored meanwhile is read next. */
    private var readRevision = AtlasStore.revision.value

    // Read while the packs are.
    private val atlasReading = CompletableFuture.supplyAsync { store.load() }
    private val textsReading = CompletableFuture.supplyAsync { store.loadTexts() }

    /** Every shipped pack, also the countries the user turned off (licences, import, the country page). */
    val packs = store.loadAllPacks()
    private val texts = textsReading.join()

    /** Codes of the countries turned off in the settings. */
    var disabledCountries: Set<String> by mutableStateOf(store.disabledCountries); private set

    /** Language chosen in the app, or null for the system language. */
    var language: String? by mutableStateOf(store.language); private set

    /** Every shipped country in the app language, also the ones turned off (licences, import, the country page). */
    val everyCountry: List<Country> get() = countryCache.getOrPut(languageCode()) { packs.map { it.toCountry(languageCode(), texts) } }
    private val countryCache = HashMap<String, List<Country>>()

    /** The countries that are collected: [everyCountry] without those turned off. */
    var countries: List<Country> by mutableStateOf(everyCountry.enabled(disabledCountries)); private set

    private val geoCache = ConcurrentHashMap<String, Lazy<GeoPack?>>()
    private fun geoReading(country: Country): Lazy<GeoPack?> = geoCache.getOrPut(country.code) { lazy { store.loadGeo(country.code) } }

    /** Offline map data of a country, loaded on first use; null if the country has none yet. */
    fun geo(country: Country): GeoPack? = geoReading(country).value

    /** Whether [geo] answers at once. */
    fun isGeoRead(country: Country): Boolean = geoReading(country).isInitialized()

    /** Reads what [geo] needs without holding up the screen. */
    suspend fun readGeo(country: Country) { withContext(Dispatchers.Default) { geo(country) } }

    private val atStart: Atlas? = atlasReading.join()
    var atlas: Atlas by mutableStateOf(atStart ?: Atlas()); private set

    /** What the storage refused, until the user has seen the message about it. */
    enum class StorageTrouble { FULL, NOT_SAVED, NOT_READ }
    var storageTrouble: StorageTrouble? by mutableStateOf(if (atStart == null) StorageTrouble.NOT_READ else null); private set
    fun dismissStorageTrouble() { storageTrouble = null }

    /** False while the finds could not be read: [atlas] then only looks empty, and nothing may be derived from it. */
    private var atlasRead = atStart != null

    /** Takes over what is stored, if anything was since the last time; finds that cannot be read right now stay as they are shown. */
    private fun readAtlas() {
        val revision = AtlasStore.revision.value
        if (atlasRead && revision == readRevision) return
        val stored = store.load()
        if (stored != null) { atlas = stored; atlasRead = true; readRevision = revision } else storageTrouble = StorageTrouble.NOT_READ
    }

    /**
     * Every change of the finds goes through here. False if nothing was stored: the shown finds stay as they are, a message
     * says why, and the caller must not announce anything.
     */
    private inline fun saving(change: () -> Atlas): Boolean =
        try {
            atlas = change()
            atlasRead = true
            true
        } catch (e: IOException) {
            CrashLog.note("save finds", e)
            storageTrouble = if (e.isStorageFull) StorageTrouble.FULL else StorageTrouble.NOT_SAVED
            false
        }

    private fun save(change: (Atlas) -> Atlas): Boolean = saving { store.update(change) }

    /** Set when the file with the finds was damaged (declared after [atlas], whose loading finds out); shown once. */
    var recovery: AtlasFile.Recovery? by mutableStateOf(store.recovery); private set
    fun dismissRecovery() { recovery = null; store.recovery = null }

    fun stats() = Achievements.stats(atlas, countries, System.currentTimeMillis(), defaultCode, bestStreak = store.bestStreak)

    /** The launcher icon follows the rank (declared early: the first refresh below reads it). */
    var rankIcon by mutableStateOf(store.rankIcon); private set

    /** Asks for [writeWidget]; several requests at once are one. */
    private val widgetRequests = Channel<Unit>(Channel.CONFLATED)
    private fun refreshWidget() { widgetRequests.trySend(Unit) }

    /**
     * The widget shows the same numbers as the progress page; refresh it whenever the finds or the language change.
     * Runs beside the screen, one after the other, so that the last request leaves the latest numbers.
     */
    private fun writeWidget() {
        if (!atlasRead) return
        PlateWidget.refresh(app, atlas, countries)
        // The longest streak is kept even if finds are removed later (the stats take the larger value).
        val streak = Achievements.stats(atlas, countries, System.currentTimeMillis(), defaultCode, bestStreak = store.bestStreak).streak
        if (streak > store.bestStreak) store.bestStreak = streak
    }

    /** After an update: the version installed before; the introduction then shows only the steps that are new since. */
    var tourSince: String? by mutableStateOf(null); private set
    /** The releases to show once on the first start after an update; empty otherwise. */
    var whatsNew: List<ChangelogRelease> by mutableStateOf(emptyList()); private set
    fun dismissWhatsNew() { whatsNew = emptyList() }

    private fun announceUpdate() {
        val current = currentVersion()
        val last = store.lastSeenVersion
        if (last == current) return
        store.lastSeenVersion = current
        val existing = atlas.all.isNotEmpty() || !atlasRead
        if (!store.onboarded) {
            // Never saw the introduction (an update from before it existed, e.g. 0.5.x): show all of it once.
            if (existing) onboardingOpen = true
            // A fresh install has nothing to announce.
            else if (last == null) return
        } else if (last != null) {
            // The introduction was seen: a welcome page for the new version, then only the steps that are new in it since.
            tourSince = last
        }
        whatsNew = loadChangelog(app, languageCode())
            .filter { !Versions.isNewer(it.version, current) && (last == null || Versions.isNewer(it.version, last)) }
            .let { if (last == null) it.take(1) else it }
    }
    var outcome: Outcome? by mutableStateOf(null); private set
    /** Result of the last backup action, as a string resource. */
    var notice: Notice? by mutableStateOf(null); private set
    var defaultCode: String? by mutableStateOf(store.defaultCountry); private set
    var themeMode: ThemeMode by mutableStateOf(ThemeMode.of(store.themeMode)); private set
    var dynamicColors: Boolean by mutableStateOf(store.dynamicColors); private set
    private var selectedCode: String? by mutableStateOf(startCode())

    /** The country the app starts on and falls back to. */
    private fun startCode(): String? = countries.startCountryHere(defaultCode)?.code

    /** The country the device's languages point to; the introduction lists it first, the choice stays with the user. */
    val hintedCountry: Country? get() = countries.startCountryHere(home = null)

    // Codes overlap between countries (BE is Beckum and Bern), so each country has its own parser.
    // It knows the names in the app language, in English and as in the pack.
    private var sentences = sentenceReading()
    private val parsers: Map<String, PlateParser> get() = sentences.parsers
    // An extra (Åland) is never selected on its own: it is shown with its parent.
    val selected: Country? get() = countries.firstOrNull { it.code == selectedCode }?.let { c -> c.partOf?.let { p -> countries.firstOrNull { it.code == p } } ?: c }

    /** The countries that stand on their own (chips, cards, totals); [countries] also holds the extras such as Åland. */
    val mainCountries: List<Country> get() = countries.main()

    /** The extras shown with [country] (Åland with Finland). */
    fun extrasOf(country: Country): List<Country> = countries.extrasOf(country)

    /** A country's progress with the finds of its extras added as bonus, as its card shows it. */
    fun progressWithExtras(country: Country): io.github.alexschmitz222.platequest.core.Progress =
        atlas.progress(country).let { p -> p.copy(bonus = p.bonus + extrasOf(country).sumOf { atlas.progress(it).found }) }

    /** The names and codes by which a sentence can name a country ("Luxemburg AB 1234"). */
    private val aliases get() = sentences.aliases

    /** The last sentences that were heard or typed, newest first (the voice check page shows them). */
    var voiceLog: List<VoiceLogEntry> by mutableStateOf(store.voiceLog); private set
    fun clearVoiceLog() { voiceLog = emptyList(); store.voiceLog = emptyList() }

    /** How a sentence is read (without storing anything): for the voice check page and for [enterSpoken]. */
    fun resolveSpoken(alternatives: List<String>, fuzzy: Boolean = true): io.github.alexschmitz222.platequest.core.Resolution =
        io.github.alexschmitz222.platequest.core.SpokenResolver.resolve(alternatives, selected?.code ?: countries.first().code, aliases, parsers, fuzzy) { code ->
            countries.firstOrNull { it.code == code }?.hasRegions == true
        }

    /** Where a plate is from that [resolution] could not find in the countries it asked; null if it did, or if nobody knows it. */
    fun elsewhere(resolution: io.github.alexschmitz222.platequest.core.Resolution, spoken: Boolean = true): Elsewhere? =
        resolution.elsewhere(countries, (selected ?: countries.first()).code, defaultCode, spoken) { parsers.getValue(it.code) }

    private fun logVoice(source: String, heard: List<String>, result: String) {
        store.logVoice(VoiceLogEntry(System.currentTimeMillis(), source, heard, result))
        refreshVoiceLog()
    }

    /** Reads the log again: the car, an assistant or the connection receiver write to it while the app is open. */
    fun refreshVoiceLog() { voiceLog = store.voiceLog }

    private fun sentenceReading() = SentenceReading(packs.enabled(disabledCountries), languageCode(), texts)

    /** What is needed to read an entry, but not to show the first page: made beside it, or when it is first asked for. */
    private class SentenceReading(packs: List<CountryPack>, language: String, texts: Map<String, LanguageTexts>) {
        val parsers: Map<String, PlateParser> by lazy { packs.associate { it.code to it.parser(language, texts) } }
        val aliases: CountryAliases by lazy { CountryAliases.of(packs, texts) }
        fun prepare() { parsers; aliases }
    }

    private fun languageCode() = appLocale(language).language

    /** The language [countries] is in: the system language can change while the app is in the background. */
    private var shownLanguage = languageCode()

    fun chooseLanguage(code: String?) {
        language = code
        store.language = code
        applyLanguage()
    }

    private fun applyLanguage() {
        shownLanguage = languageCode()
        countries = everyCountry.enabled(disabledCountries)
        sentences = sentenceReading()
    }

    /** Every country that can be switched on or off (no extras such as Åland), in the app language, for the countries page. */
    val switchableCountries: List<Country> get() = everyCountry.main()

    fun isCountryOn(country: Country) = country.code !in disabledCountries

    /**
     * Switches collecting a country on or off. Its finds stay stored, hidden and not counted. The last country
     * cannot be turned off; a country that was the start country or the selection falls back to the first one.
     */
    fun setCountryOn(country: Country, on: Boolean) {
        val next = if (on) disabledCountries - country.code else disabledCountries + country.code
        if (packs.filter { it.partOf == null }.all { it.code in next }) return
        store.disabledCountries = next
        applyDisabled(next)
    }

    /** Everything that depends on which countries are on. */
    private fun applyDisabled(codes: Set<String>) {
        disabledCountries = codes
        countries = everyCountry.enabled(codes)
        sentences = sentenceReading()
        if (countries.none { it.code == selectedCode }) selectedCode = startCode()
        outcome = null
        refreshWidget()
    }

    /** The start country; choosing the current one again clears it. */
    fun toggleDefault(country: Country) {
        defaultCode = if (defaultCode == country.code) null else country.code
        store.defaultCountry = defaultCode
    }

    fun select(country: Country) { selectedCode = country.code; outcome = null }

    /** Origins that fit the text typed so far, best first (live search; stores nothing). */
    fun suggest(text: String): List<Region> = selected?.let { parsers.getValue(it.code).suggest(text) }.orEmpty()

    /**
     * The live search over all countries: the selected country first, then strong hits (the code itself, a place that
     * starts with the text) of the others, the home country first. Collisions show up with their flags.
     */
    fun suggestAll(text: String): List<Hit> {
        // The selected country comes first and is never filtered by format.
        val own = selected?.let { sel -> parsers.getValue(sel.code).suggest(text).map { Hit(sel, it) } }.orEmpty()
        if (text.isBlank()) return own
        // A sentence that names a country or carries filler words ("Kennzeichen Luxemburg AB 1234") is read like a spoken one.
        // Only a sentence of several words (a single word is a code or a place for the plain search), and without guessing.
        if (text.trim().split(Regex("\\s+")).size < 2) return suggestAllPlain(text, own)
        val said = resolveSpoken(listOf(text), fuzzy = false)
        val sayingCountry = said.chosen?.takeIf { it.result is ParseResult.Match }?.let { a -> countries.firstOrNull { it.code == a.countryCode } }
        if (sayingCountry != null && said.match != null && own.none { it.country.code == sayingCountry.code && it.region.code == said.match!!.code }) {
            return (listOf(Hit(sayingCountry, said.match!!)) + own).take(8)
        }
        return suggestAllPlain(text, own)
    }

    private fun suggestAllPlain(text: String, own: List<Hit>): List<Hit> {
        val others = countries.filter { it.hasRegions && it.code != selected?.code && fitsWholePlate(it, text) }.flatMap { c ->
            parsers.getValue(c.code).suggestRanked(text, 3).filter { it.second <= 1 }.map { (r, rank) -> Triple(c, r, rank) }
        }.sortedWith(compareBy({ it.third }, { if (it.first.code == defaultCode) 0 else 1 }, { it.first.name }))
        return (own.take(if (others.isEmpty()) 6 else 5) + others.map { Hit(it.first, it.second) }).take(8)
    }

    /**
     * The countries whose plates are written like [text] ("1-ABC-123": Belgium), without those [hits] already name
     * a code of: the selected country first, then the home country, then by name.
     */
    fun formatCountries(text: String, hits: List<Hit> = emptyList()): List<Country> =
        FormatSearch.countries(text, countries, selected?.code, defaultCode, hits.map { it.country.code }.toSet())

    /** The country called [text] ("Italien"): entering it counts or selects that one, so the live search lists it first. */
    fun namedCountries(text: String): List<Country> =
        aliases.byName(io.github.alexschmitz222.platequest.core.SpokenInput.fold(text)).let { codes -> countries.filter { it.code in codes } }

    private fun fitsWholePlate(country: Country, text: String): Boolean =
        FormatSearch.mayRead(country, text, countries) || parsers.getValue(country.code).isCodeWithNumber(text)

    /**
     * Takes a country of [formatCountries]: one without regions is counted as a find at once (the selected country
     * stays, so the next plate can be typed); for one with regions it becomes the selected country, whose code is typed next.
     */
    fun chooseFormatCountry(country: Country) {
        outcome = null
        if (country.hasRegions) select(country) else countWhole(country)
    }

    /** Counts a country without regions and says so, with Undo. */
    private fun countWhole(country: Country) {
        val before = atlas.sighting(country.code, null)
        if (markCountry(country)) countryFound = CountryFound(country, before)
    }

    /** A country just counted through its plate format or its name, with its find as it was before ([before], null if new). */
    data class CountryFound(val country: Country, val before: io.github.alexschmitz222.platequest.core.Sighting?)

    /** The last [CountryFound], for the snackbar with Undo (one tap counts it, so a wrong tap must be easy to take back). */
    var countryFound: CountryFound? by mutableStateOf(null); private set
    fun clearCountryFound() { countryFound = null }
    fun undoCountryFound() {
        val found = countryFound ?: return
        countryFound = null
        if (save { a -> found.before?.let { a.restore(it) } ?: a.unmark(found.country.code, null) }) forgetReachedBy(found.country.code, null)
    }

    /** Takes a hit of [suggestAll]: switches to its country, then adds it. */
    fun chooseHit(hit: Hit) { select(hit.country); choose(hit.region) }

    /** A typed plate, code or place; like a spoken sentence it may carry filler words and a country. */
    fun enter(text: String) { enterHeard(listOf(text), "typed") }

    /**
     * Takes the alternatives of a speech recogniser: each is read without filler words and with a country if one is
     * named ("Kennzeichen Luxemburg AB 1234"); the first that names exactly one origin wins, otherwise the first
     * ambiguous one is offered, otherwise the best guess is "not found".
     */
    fun enterSpoken(candidates: List<String>) { enterHeard(candidates, "voice") }

    /** The country whose plate guide was asked for ("Wie funktionieren Kennzeichen in Österreich?"), until it is opened. */
    var guideRequest: String? by mutableStateOf(null); private set
    fun guideOpened() { guideRequest = null }

    private fun enterHeard(heard: List<String>, source: String) {
        val current = selected ?: return
        val resolution = resolveSpoken(heard, fuzzy = source != "typed")
        val elsewhere = elsewhere(resolution, spoken = source != "typed")
        logVoice(source, heard, VoiceLogEntry.describe(resolution, elsewhere))
        if (resolution.question != null) { outcome = null; guideRequest = resolution.question; return }
        // A question about plates that was not understood is no plate either.
        if (resolution.attempts.isEmpty()) { outcome = Outcome.Missing(heard.firstOrNull().orEmpty()); return }
        // "Österreich": there is nothing to count yet, but the code typed next is one of that country.
        resolution.country?.takeIf { resolution.isOpen }?.let { code -> select(countries.first { it.code == code }); return }
        val chosen = resolution.chosen
        val countryOf = { code: String -> countries.first { it.code == code } }
        outcome = when {
            chosen?.wholeCountry == true -> { countryOf(chosen.countryCode).let { select(it); countWhole(it) }; null }
            resolution.match != null -> {
                val country = countryOf(chosen!!.countryCode)
                if (country.code != current.code) select(country)
                added(country, resolution.match!!)
            }
            resolution.ambiguous != null -> {
                val a = resolution.ambiguous!!
                if (a.countryCode != current.code) select(countryOf(a.countryCode))
                Outcome.Choose((a.result as ParseResult.Ambiguous).candidates)
            }
            else -> taken(elsewhere, resolution.readings.first())
        }
    }

    /** Takes a plate that exactly one country knows, else asks for the country. */
    private fun taken(found: Elsewhere?, text: String): Outcome? = when (found) {
        is Elsewhere.Known -> {
            select(found.country)
            when (val r = found.result) {
                is ParseResult.Match -> added(found.country, r.region)
                is ParseResult.Ambiguous -> Outcome.Choose(r.candidates)
                is ParseResult.NotFound -> Outcome.Missing(r.input)
            }
        }
        is Elsewhere.Written -> {
            val whole = found.wholeCountry
            if (whole != null) { chooseFormatCountry(whole); null } else Outcome.ChooseCountry(found.countries)
        }
        null -> Outcome.Missing(text)
    }

    fun choose(region: Region) {
        val country = selected ?: return
        outcome = added(country, region)
    }

    /** Null if the find could not be stored. */
    private fun added(country: Country, region: Region): Outcome.Added? {
        val isNew = !atlas.isFound(country.code, region.code)
        return if (mark(country, region)) Outcome.Added(region, isNew) else null
    }

    /** A country without regions (NL, BE) is collected as a whole; false if it could not be stored. */
    fun markCountry(country: Country? = selected): Boolean {
        if (country == null) return false
        return celebrate(country.code to null) { save { it.markCountry(country, System.currentTimeMillis()) } }
    }

    /** A new find to announce in a snackbar (with "Details"), until it is gone; [region] opens its detail. */
    data class FoundNotice(val text: String, val countryCode: String, val region: Region)
    var foundNotice: FoundNotice? by mutableStateOf(null); private set
    fun announceFound(notice: FoundNotice) { foundNotice = notice }
    fun clearFoundNotice() { foundNotice = null }

    /** The detail the snackbar's action asks for; the capture page opens its sheet and clears this. */
    var detailRequest: FoundNotice? by mutableStateOf(null); private set
    fun requestDetail(notice: FoundNotice) { detailRequest = notice }
    fun clearDetailRequest() { detailRequest = null }

    /**
     * A find that was just removed, until the Undo snackbar is gone: [label] names it in the message (the code, or the
     * country), [forgotten] are the log entries it had reached, which Undo puts back.
     */
    class RemovedFind(val sighting: io.github.alexschmitz222.platequest.core.Sighting, val label: String, val forgotten: Map<String, ReachedInfo>)
    var removedFind: RemovedFind? by mutableStateOf(null); private set
    fun clearRemoved() { removedFind = null }
    fun undoRemove() {
        val removed = removedFind ?: return
        // Not stored: offered again (as a new object, so that the snackbar comes back), else the find would be gone for good.
        removedFind = if (save { it.restore(removed.sighting) }) null else RemovedFind(removed.sighting, removed.label, removed.forgotten)
        if (removedFind == null) relog(removed.forgotten)
    }

    /** Removes the find of a whole country (or an extra such as Åland), with Undo. */
    fun removeCountry(country: Country) {
        val gone = atlas.sighting(country.code, null) ?: return
        if (!save { it.unmark(country.code, null) }) return
        removedFind = RemovedFind(gone, flag(country.code) + " " + country.name, forgetReachedBy(country.code, null))
    }

    /**
     * Drops from the log what the find [countryCode]/[regionCode] had reached and is no longer reached after it went
     * away: reached again later, it is celebrated and dated anew instead of keeping the time of a mistaken entry.
     * Returns the dropped entries, for an Undo.
     */
    private fun forgetReachedBy(countryCode: String, regionCode: String?): Map<String, ReachedInfo> {
        val still = reachedNow().map { it.key() }.toSet()
        val lost = reachedDetail.filter { (key, info) -> info.countryCode == countryCode && info.regionCode == regionCode && key !in still }
        if (lost.isEmpty()) return lost
        reachedLog = reachedLog - lost.keys
        store.reachedLog = reachedLog
        reachedDetail = reachedDetail - lost.keys
        store.reachedDetail = reachedDetail
        return lost
    }

    /** Puts entries [forgetReachedBy] dropped back into the log, as they were. */
    private fun relog(entries: Map<String, ReachedInfo>) {
        if (entries.isEmpty()) return
        reachedLog = reachedLog + entries.keys.filter { it !in reachedLog }
        store.reachedLog = reachedLog
        reachedDetail = reachedDetail + entries
        store.reachedDetail = reachedDetail
    }

    /**
     * Marks a region as seen or, if it was found already, removes it again (mistaken entry); only the removal has an
     * Undo, because the detail sheet stays open after "Seen" (a snackbar would sit behind it) and offers "Remove".
     */
    fun toggle(region: Region, country: Country? = selected) {
        country ?: return
        if (atlas.isFound(country.code, region.code)) {
            val gone = atlas.sighting(country.code, region.code)
            if (!save { it.unmark(country.code, region.code) }) return
            if (gone != null) removedFind = RemovedFind(gone, region.code, forgetReachedBy(country.code, region.code))
            if ((outcome as? Outcome.Added)?.region == region) outcome = null
        } else mark(country, region)
    }

    /** Bumped whenever a new achievement is reached; the app plays the confetti for it. */
    var celebrations by mutableIntStateOf(0); private set

    /** Bumped for every new plate that is no achievement; the app plays a small confetti for it. */
    var smallCelebrations by mutableIntStateOf(0); private set
    var smallCelebrated = 0

    /** The hidden badges earned so far (ids). */
    var badges by mutableStateOf(store.badges); private set

    /** Every sticker except the hidden "game completed" one is earned. */
    private fun gameComplete(): Boolean =
        goals(stats()).all { it.unlocked } &&
            CollectionGoals.all(atlas, countries).all { it.complete } &&
            mainCountries.all { c -> atlas.progress(c).let { it.total > 0 && it.found >= it.total } } &&
            io.github.alexschmitz222.platequest.core.Badge.entries.filter { it != io.github.alexschmitz222.platequest.core.Badge.COMPLETE }.all { it.id in badges }

    /** Everything that counts as reached right now, to see what a change added. */
    private fun reachedNow(): Set<Reached> =
        goals(stats()).filter { it.unlocked }
            .map { Reached.Achievement(it.kind, it.target) }.toSet() +
            CollectionGoals.all(atlas, countries).filter { it.complete }.map { Reached.Goal(it.kind, it.country.code, stableState(it.country.code, it.state)) } +
            badges.mapNotNull { io.github.alexschmitz222.platequest.core.Badge.of(it) }.map { Reached.Badge(it) } +
            (1..io.github.alexschmitz222.platequest.core.Ranks.of(mainCountries.sumOf { atlas.progress(it).found })).map { Reached.Rank(it) }

    /**
     * The names of the states in every language of the app, by country: any name maps to the English one, which is what the log keeps
     * (the log must not change when the language does). Built from the packs; [shownState] goes the other way for the app language.
     */
    private val stateAliases: Map<String, Map<String, String>> by lazy { packs.associate { pack ->
        val english = pack.toCountry("en", texts).regions
        val map = HashMap<String, String>()
        for (lang in texts.keys + pack.language) pack.toCountry(lang, texts).regions.forEachIndexed { i, r ->
            r.states.forEachIndexed { j, name -> english.getOrNull(i)?.states?.getOrNull(j)?.let { map[name] = it } }
        }
        pack.code to map
    } }
    /** For the sticker book, whose ids carry the shown name. */
    fun stableStateName(country: String, name: String): String = if (name.isEmpty()) "" else stableState(country, name).orEmpty()
    private fun stableState(country: String, name: String?): String? = name?.let { stateAliases[country]?.get(it) ?: it }

    /** The state as shown in the app language, from the stable (English) name the log keeps. */
    fun shownState(country: String, stable: String?): String? {
        stable ?: return null
        val c = countries.firstOrNull { it.code == country } ?: return stable
        val en = packs.firstOrNull { it.code == country }?.toCountry("en", texts)?.regions ?: return stable
        for ((i, r) in en.withIndex()) {
            val j = r.states.indexOf(stable)
            if (j >= 0) c.regions.getOrNull(i)?.states?.getOrNull(j)?.let { return it }
        }
        return stable
    }

    /** A log key from before names were kept in English: the state of a goal is looked up under any language. */
    private fun normaliseKey(key: String): String {
        val p = key.split('\t')
        if (p.size != 4 || p[0] != "G") return key
        return "G\t${p[1]}\t${p[2]}\t${stableState(p[2], p[3].ifEmpty { null }).orEmpty()}"
    }

    /** Chill mode: no day streak (declared before [reachedLog], whose first fill reads it). */
    var chillMode by mutableStateOf(store.chillMode); private set

    /** Everything reached so far, oldest first (the badges page shows the latest). Filled with what is reached on the first start of this feature. */
    var reachedLog: List<String> by mutableStateOf((store.reachedLog ?: reachedNow().map { it.key() }).map(::normaliseKey).distinct().also { store.reachedLog = it }); private set

    /** When and by which find each entry of [reachedLog] was reached; old entries are filled in by [backfillReached]. */
    var reachedDetail: Map<String, ReachedInfo> by mutableStateOf((store.reachedDetail ?: emptyMap()).entries.groupBy({ normaliseKey(it.key) }, { it.value }).mapValues { (_, v) -> v.firstOrNull { it.millis != null } ?: v.first() }); private set

    private fun reachedKeys(a: Atlas, now: Long): Set<String> =
        (goals(Achievements.stats(a, countries, now, defaultCode, bestStreak = 0)).filter { it.unlocked }.map { Reached.Achievement(it.kind, it.target).key() } +
            CollectionGoals.all(a, countries).filter { it.complete }.map { Reached.Goal(it.kind, it.country.code, stableState(it.country.code, it.state)).key() } +
            (1..io.github.alexschmitz222.platequest.core.Ranks.of(mainCountries.sumOf { a.progress(it).found })).map { Reached.Rank(it).key() }).toSet()

    /**
     * Plaques earned before the date was kept: replays the finds in the order they were made; the find that first
     * brings a plaque back is the one that earned it. Hidden stickers cannot be replayed and stay without a date; so does
     * everything once a find without a date is among them, because nobody knows what it had already earned.
     */
    private suspend fun backfillReached() {
        // Plaques that count as reached but were never logged (finds that came in through an import, a restore or an older version) are added to the log.
        var finds: Atlas
        var now: List<String>
        do {
            finds = atlas
            now = withContext(Dispatchers.Default) { reachedNow().map { it.key() } }
            // A find that came or went meanwhile: what was worked out is no longer true.
        } while (finds !== atlas)
        val unlogged = now.filter { it !in reachedLog }
        if (unlogged.isNotEmpty()) { reachedLog = reachedLog + unlogged; store.reachedLog = reachedLog }
        // Once more for the ones that stayed undated before this version: the replay may date them now.
        if (store.reachedBackfill < 2) {
            reachedDetail = reachedDetail.filterValues { it.millis != null }
            store.reachedBackfill = 2
        }
        val missing = reachedLog.filter { it !in reachedDetail }
        if (missing.isEmpty()) return
        val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val finds = atlas.within(countries)
            val dated = finds.all { it.firstSeen != null }
            val result = mutableMapOf<String, ReachedInfo>()
            var seen = emptySet<String>()
            val prefix = ArrayList<io.github.alexschmitz222.platequest.core.Sighting>()
            for (f in finds) {
                prefix += f
                val now = reachedKeys(Atlas.of(prefix), f.firstSeenMillis)
                for (k in now - seen) if (k in missing) result[k] = if (dated) ReachedInfo(f.firstSeenMillis, f.countryCode, f.regionCode) else ReachedInfo(null, null, null)
                seen = seen + now
                if (result.size == missing.size) break
            }
            result
        }
        // What could not be replayed is kept as "date unknown" so that this runs once.
        reachedDetail = reachedDetail + missing.associateWith { found[it] ?: ReachedInfo(null, null, null) }
        store.reachedDetail = reachedDetail
    }

    /** What the last confetti was for; the app shows it in a dialog until it is dismissed. */
    var reached: List<Reached> by mutableStateOf(emptyList()); private set
    fun dismissReached() { reached = emptyList() }

    /** Runs [change] and plays the confetti if it reached a new achievement or goal; false if [change] could not be stored. */
    private fun celebrate(cause: Pair<String, String?>? = null, change: () -> Boolean): Boolean {
        val before = reachedNow()
        if (!change()) return false
        if (gameComplete() && io.github.alexschmitz222.platequest.core.Badge.COMPLETE.id !in badges) { badges = badges + io.github.alexschmitz222.platequest.core.Badge.COMPLETE.id; store.badges = badges }
        // What was reached before (and perhaps lost again by a removal) is not celebrated a second time.
        val added = (reachedNow() - before).filter { it.key() !in reachedLog }.toSet()
        if (added.isNotEmpty()) {
            reachedLog = reachedLog + added.map { it.key() }
            store.reachedLog = reachedLog
            val info = ReachedInfo(System.currentTimeMillis(), cause?.first, cause?.second)
            reachedDetail = reachedDetail + added.associate { it.key() to info }
            store.reachedDetail = reachedDetail
            // What is reached is logged either way (so that switching on later does not celebrate it all at once), but only shown with the game on.
            if (gamification) {
                reached = added.toList()
                celebrations++
                // A new rank gets its own vehicle.
                added.filterIsInstance<Reached.Rank>().maxOfOrNull { it.rank }?.let { startRide(rankVehicle(it, kotlin.random.Random.nextInt(4) == 0).ordinal, sound = vehicleSound) }
            }
        }
        return true
    }

    /** Earns a hidden badge (once); that plays the confetti like an achievement. */
    fun earn(badge: io.github.alexschmitz222.platequest.core.Badge) {
        if (badge.id in badges) return
        celebrate { badges = badges + badge.id; store.badges = badges; true }
    }

    /** Bumped for every ride of the "pit stop" surprise; the app drives a vehicle across the screen. */
    var rides by mutableIntStateOf(0); private set
    var ridePlayed = 0

    /** Which vehicle (index, or null for a random one) and whether it makes a sound, per ride. */
    class RideRequest(val vehicle: Int?, val sound: Boolean)
    val rideRequests = HashMap<Int, RideRequest>()
    fun startRide(vehicle: Int? = null, sound: Boolean = true) {
        rides++
        rideRequests[rides] = RideRequest(vehicle, sound)
        rideRequests.keys.removeAll { it < rides - 20 }
    }

    /** All the vehicles one after the other (the Konami code on the progress page). */
    fun parade() {
        viewModelScope.launch {
            for (i in Vehicle.entries.indices) { startRide(i, sound = true); kotlinx.coroutines.delay(500) }
        }
    }

    /** The confetti already played, so that a rebuilt screen (rotation, language) does not play it again. */
    var celebrated = 0

    private fun mark(country: Country, region: Region): Boolean {
        val isNew = !atlas.isFound(country.code, region.code)
        val before = celebrations
        if (!markNow(country, region)) return false
        if (gamification && isNew && celebrations == before && !region.bonus) smallCelebrations++
        return true
    }

    private fun markNow(country: Country, region: Region): Boolean = celebrate(country.code to region.code) {
        // The place is only looked up for a first sighting and only if the user allowed it.
        val place = if (rememberLocation && !atlas.isFound(country.code, region.code)) LocationHelper.lastKnown(app) else null
        val saved = save { stored ->
            val marked = stored.mark(country, region, System.currentTimeMillis())
            if (place != null && stored.sighting(country.code, region.code) == null) marked.setLocation(country.code, region.code, place.first, place.second)
            else marked
        }
        if (!saved) return@celebrate false
        // A find in the small hours or early in the morning earns a hidden sticker.
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val timeBadge = when (hour) { in 0..4 -> io.github.alexschmitz222.platequest.core.Badge.NIGHT; in 5..6 -> io.github.alexschmitz222.platequest.core.Badge.EARLY; else -> null }
        if (timeBadge != null && timeBadge.id !in badges) { badges = badges + timeBadge.id; store.badges = badges }
        true
    }

    var countryNames by mutableStateOf(store.countryNames); private set
    fun chooseCountryNames(on: Boolean) { countryNames = on; store.countryNames = on }

    var onlineMaps by mutableStateOf(store.onlineMaps); private set

    var celebrationSound by mutableStateOf(store.celebrationSound); private set
    var vehicleSound by mutableStateOf(store.vehicleSound); private set
    fun chooseVehicleSound(on: Boolean) { vehicleSound = on; store.vehicleSound = on }

    /** Chill mode: the day streak (line and stickers) is switched off. */
    fun chooseRankIcon(on: Boolean) { rankIcon = on; store.rankIcon = on; refreshWidget() }
    fun chooseChillMode(on: Boolean) { chillMode = on; store.chillMode = on }

    /** The milestone stickers that count (the streak ones only when chill mode is off). */
    fun goals(stats: io.github.alexschmitz222.platequest.core.Stats) =
        Achievements.all(stats).filter { !chillMode || it.kind != io.github.alexschmitz222.platequest.core.AchievementKind.STREAK }

    var tripMode by mutableStateOf(store.tripMode); private set
    fun chooseTripMode(on: Boolean) { tripMode = on; store.tripMode = on; if (!on) { tripStart = null; store.tripStart = null } }

    /** When the running trip started, or null. */
    var tripStart: Long? by mutableStateOf(store.tripStart); private set
    fun startTrip() { val now = System.currentTimeMillis(); tripStart = now; store.tripStart = now }

    /** The summary shown when a trip ends, until it is dismissed. */
    var tripResult: io.github.alexschmitz222.platequest.core.TripSummary? by mutableStateOf(null); private set
    fun endTrip() {
        tripStart?.let { tripResult = io.github.alexschmitz222.platequest.core.Trips.summary(atlas, countries, it) }
        tripStart = null; store.tripStart = null
    }
    fun dismissTripResult() { tripResult = null }

    fun chooseCelebrationSound(on: Boolean) { celebrationSound = on; store.celebrationSound = on }

    /** False: no ranks, stickers, streaks, confetti or vehicles (finds and statistics stay). Declared before the first use in [celebrate]. */
    var gamification by mutableStateOf(store.gamification); private set
    fun chooseGamification(on: Boolean) { gamification = on; store.gamification = on; if (!on) chooseRankIcon(false) else refreshWidget() }

    var feminine by mutableStateOf(store.feminine.also { Forms.feminine = it }); private set
    fun chooseFeminine(on: Boolean) { feminine = on; store.feminine = on; Forms.feminine = on; refreshWidget() }

    var confetti by mutableStateOf(store.confetti); private set
    fun chooseConfetti(on: Boolean) { confetti = on; store.confetti = on }

    var haptics by mutableStateOf(store.haptics); private set
    fun chooseHaptics(on: Boolean) { haptics = on; store.haptics = on }

    /** Everything under Settings back to the defaults; the finds, stickers and statistics stay. */
    fun resetSettings() {
        chooseLanguage(null)
        defaultCode = null
        chooseTheme(ThemeMode.SYSTEM); chooseDynamicColors(false)
        chooseRememberLocation(false); chooseCarVoice(false); chooseCountryNames(true)
        chooseOnlineMaps(false); chooseCelebrationSound(true); chooseConfetti(true); chooseHaptics(true)
        chooseGamification(true); chooseFeminine(false); chooseRankIcon(false); chooseChillMode(false); chooseVehicleSound(true); chooseTripMode(false)
        store.resetSettings()
        // Read back instead of set: the check is on by default, but a reset is no reason to ask GitHub right away.
        updateCheck = store.updateCheck
        availableUpdate = pendingUpdate()
        voiceLog = store.voiceLog
        applyDisabled(store.disabledCountries)
    }

    var updateCheck by mutableStateOf(store.updateCheck); private set

    /** The newer release the last check found, unless the banner for it was dismissed. */
    var availableUpdate: String? by mutableStateOf(pendingUpdate()); private set

    val version: String get() = currentVersion()
    private fun currentVersion() = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()

    private fun pendingUpdate(): String? =
        store.latestVersion?.takeIf { store.updateCheck && Versions.isNewer(it, currentVersion()) && it != store.dismissedVersion }

    fun chooseUpdateCheck(on: Boolean) {
        updateCheck = on; store.updateCheck = on
        if (on) checkForUpdate() else availableUpdate = null
    }

    /** The result of the last check by hand, shown under the button in the settings. */
    sealed interface UpdateStatus {
        data object None : UpdateStatus
        data object Checking : UpdateStatus
        data object UpToDate : UpdateStatus
        data object Failed : UpdateStatus
        data class Newer(val version: String) : UpdateStatus
    }

    var updateStatus: UpdateStatus by mutableStateOf(UpdateStatus.None); private set

    /** The button "Check for updates now": asks GitHub right away, whether or not the automatic check is on. */
    fun checkUpdateNow() {
        if (updateStatus == UpdateStatus.Checking) return
        updateStatus = UpdateStatus.Checking
        viewModelScope.launch {
            val tag = withContext(Dispatchers.IO) { UpdateCheck.latestTag() }
            updateStatus = when {
                tag == null -> UpdateStatus.Failed
                Versions.isNewer(tag, currentVersion()) -> { store.latestVersion = tag; availableUpdate = pendingUpdate(); UpdateStatus.Newer(tag) }
                else -> UpdateStatus.UpToDate
            }
        }
    }

    fun dismissUpdate() { store.dismissedVersion = availableUpdate; availableUpdate = null }

    /** At every start, if the user turned it on, asks GitHub for the newest release. */
    private fun checkForUpdate() {
        if (!store.updateCheck) return
        viewModelScope.launch {
            val tag = withContext(Dispatchers.IO) { UpdateCheck.latestTag() } ?: return@launch
            store.latestVersion = tag
            availableUpdate = pendingUpdate()
        }
    }

    /** Deletes everything the app stores (finds, places, settings) and closes the app; the next start is a fresh install. */
    fun resetApp() {
        CarVoice.disable(app)
        val manager = app.getSystemService(android.app.ActivityManager::class.java)
        if (!manager.clearApplicationUserData()) store.resetFiles()
    }


    var onboarded by mutableStateOf(store.onboarded); private set

    /** True while the first-start screen is shown on request (settings) as well as on the first start. */
    var onboardingOpen by mutableStateOf(false); private set

    /** Set by an app shortcut ("Say a plate"): the capture page opens the speech recogniser once. */
    var voiceRequested by mutableStateOf(false); private set
    /** Set by sharing text to the app: put into the capture field, nothing is added without a tap. */
    var sharedText by mutableStateOf<String?>(null); private set
    fun requestVoice() { selectCountryWithRegions(); voiceRequested = true }
    fun voiceHandled() { voiceRequested = false }
    fun shareText(text: String) { selectCountryWithRegions(); sharedText = text.trim().take(80).ifEmpty { null } }

    /** A plate from outside the app is read in a country with codes first, chosen like the start country. */
    private fun selectCountryWithRegions() {
        if (selected?.hasRegions == true) return
        val country = countries.filter { it.hasRegions }.startCountryHere(defaultCode) ?: return
        select(country)
    }
    fun sharedTextHandled() { sharedText = null }

    /** The introduction shows the choice about the update check: from now on it stands as the switch says (on by default). */
    fun updateChoiceShown() { if (store.updateChoiceSeen == null) store.updateChoiceSeen = true }

    /**
     * Skipped before the choice about the update check came up: the check stays off until it is switched on in the settings.
     * Only where this introduction has that step; who has been through it with an earlier version keeps what they have.
     */
    private fun settleUpdateCheck() {
        val hasChoice = !store.onboarded || tourSince?.let { Versions.isNewer(UPDATE_CHOICE_SINCE, it) } == true
        if (!hasChoice || store.updateChoiceSeen != null) return
        store.updateChoiceSeen = false
        updateCheck = store.updateCheck
        availableUpdate = pendingUpdate()
    }

    /** The guide "How to use the app" is open on its own: once, after the first introduction. Later it is a page of the settings. */
    var howToOpen by mutableStateOf(store.howToPending); private set
    fun finishHowTo() { howToOpen = false; store.howToPending = false }

    /** Ends the introduction; with [celebrate] ("Let's go!") the confetti plays on the first screen. */
    fun finishOnboarding(celebrate: Boolean = false) {
        settleUpdateCheck()
        if (!store.onboarded) { howToOpen = true; store.howToPending = true }
        onboarded = true; store.onboarded = true; onboardingOpen = false; tourSince = null; whatsNew = emptyList()
        // The home country may be switched off; then the selection, which always is a country that is on, stays.
        if (countries.any { it.code == defaultCode }) selectedCode = defaultCode
        if (celebrate && gamification) celebrations++
    }

    fun repeatOnboarding() { onboardingOpen = true }

    /** Hides the result of the last entry (the big card, "not found", the choice list). */
    fun dismissOutcome() { outcome = null }

    fun chooseOnlineMaps(on: Boolean) { onlineMaps = on; store.onlineMaps = on }

    /** On only while the notifications are allowed too: Android takes the permission away from apps unused for months. */
    var carVoice by mutableStateOf(store.carVoice && CarVoice.canNotify(app)); private set

    fun chooseCarVoice(on: Boolean) {
        carVoice = on; store.carVoice = on
        if (on) CarVoice.enable(app) else CarVoice.disable(app)
    }

    /** Picks up finds that were added while the app was not in front (voice replies from the car). */
    fun reload() {
        readAtlas(); recovery = store.recovery
        carVoice = store.carVoice && CarVoice.canNotify(app); rememberLocation = store.rememberLocation && LocationHelper.hasPermission(app)
        if (languageCode() != shownLanguage) applyLanguage()
    }

    /** On only while the permission is there too: settings that moved to a new device arrive without it. */
    var rememberLocation by mutableStateOf(store.rememberLocation && LocationHelper.hasPermission(app)); private set

    fun chooseRememberLocation(on: Boolean) { rememberLocation = on; store.rememberLocation = on }

    /** Saves the current position for a find that has none yet; false if no position is known. */
    fun saveLocationHere(country: Country, region: Region): Boolean {
        val (lat, lon) = LocationHelper.lastKnown(app) ?: return false
        save { it.setLocation(country.code, region.code, lat, lon) }
        return true
    }

    fun clearLocation(country: Country, region: Region) {
        save { it.setLocation(country.code, region.code, null, null) }
    }

    /** False if the note could not be stored. */
    fun setNote(country: Country, region: Region, note: String): Boolean = save { it.setNote(country.code, region.code, note) }

    /** An export or import is running; its buttons are locked meanwhile. */
    var backupBusy by mutableStateOf(false); private set

    private fun backup(work: suspend () -> Unit) {
        if (backupBusy) return
        backupBusy = true
        viewModelScope.launch { try { work() } finally { backupBusy = false } }
    }

    fun exportTo(uri: Uri) = backup {
        // Finds that only look empty must not replace a good backup.
        val finds = atlas.takeIf { atlasRead }
        val written = finds != null && withContext(Dispatchers.IO) { BackupFile.write(app, uri, finds) }
        notice = Notice(if (written) R.string.export_done else R.string.export_failed)
    }

    /** What the last import did, for the optional detail view. */
    var importReport: ImportReport? by mutableStateOf(null); private set
    fun dismissImportReport() { importReport = null }

    /** Merges a backup into the collection; nothing is lost. Reads this app's backups and other apps' exports. */
    fun importFrom(uri: Uri) = backup {
        val known = everyCountry
        when (val read = withContext(Dispatchers.IO) { BackupFile.read(app, uri, known) }) {
            BackupFile.Read.TooLarge -> notice = Notice(R.string.import_too_large)
            BackupFile.Read.Failed -> notice = Notice(R.string.import_failed)
            is BackupFile.Read.Finds -> {
                val result = read.result
                // Read again afterwards: a find may have been stored between the merge and this line.
                val saved = saving {
                    val merged = withContext(Dispatchers.IO) { store.update { it.merge(result.atlas) } }
                    store.load() ?: merged
                }
                if (saved) { importReport = reportOf(result, known); notice = importNotice(result) }
            }
        }
    }

    private fun reportOf(result: ImportResult, known: List<Country>) = ImportReport(
        result.imported, result.skipped,
        result.atlas.all.groupBy { it.countryCode }.map { (code, list) ->
            val country = known.firstOrNull { it.code == code }
            ImportedCountry(code, country?.name ?: code, list.size, list.map { s -> s.regionCode?.let { r -> country?.regions?.firstOrNull { it.code == r }?.code } ?: s.regionCode.orEmpty() }.filter { it.isNotEmpty() }.sorted())
        }.sortedByDescending { it.finds },
    )

    private fun importNotice(r: ImportResult) = Notice(
        R.plurals.import_count, r.imported, count = r.imported,
        then = r.skipped.takeIf { it.isNotEmpty() }?.let { s ->
            Notice(R.plurals.import_skipped, s.size, s.take(6).joinToString(", "), count = s.size, then = countryOnlyNotice(r))
        } ?: countryOnlyNotice(r),
    )

    private fun countryOnlyNotice(r: ImportResult): Notice? =
        r.countryOnly.takeIf { it.isNotEmpty() }?.let { Notice(R.string.import_country_only, it.joinToString(", ")) }

    fun chooseTheme(mode: ThemeMode) { themeMode = mode; store.themeMode = mode.key }

    fun chooseDynamicColors(on: Boolean) { dynamicColors = on; store.dynamicColors = on }

    /** The latest finds across all countries, newest first. */
    fun recent(limit: Int): List<RecentFind> = atlas.all.asReversed().asSequence().mapNotNull { shown(it, it.firstSeen, again = false) }.take(limit).toList()

    /** All finds by the day they were seen on, newest first. */
    fun findDays(): List<DayOfFinds> = io.github.alexschmitz222.platequest.core.FindDays.of(atlas.within(countries), java.time.ZoneId.systemDefault())
        .map { day -> DayOfFinds(day.date, day.finds.mapNotNull { shown(it.sighting, it.millis, it.again) }) }.filter { it.finds.isNotEmpty() }

    /** How many finds [findDays] lists under today. */
    fun findsToday(): Int = io.github.alexschmitz222.platequest.core.FindDays.seenOn(atlas.within(countries), java.time.LocalDate.now(), java.time.ZoneId.systemDefault())
        .count { shown(it, null, again = false) != null }

    /** A sighting with its country and region; null if its country is switched off or its code is unknown. */
    private fun shown(s: io.github.alexschmitz222.platequest.core.Sighting, millis: Long?, again: Boolean): RecentFind? {
        val country = countries.firstOrNull { it.code == s.countryCode } ?: return null
        val region = country.regions.firstOrNull { it.code == s.regionCode }
        return if (s.regionCode != null && region == null) null else RecentFind(country, region, millis, again)
    }

    fun dismissNotice() { notice = null }
    // Starts last: these run at once (Dispatchers.Main.immediate) and read properties declared above, so every
    // property must exist by now. Keep this block at the end of the class.
    init {
        viewModelScope.launch(Dispatchers.Default) { sentences.prepare() }
        viewModelScope.launch(Dispatchers.Default) { for (request in widgetRequests) writeWidget() }
        viewModelScope.launch { androidx.compose.runtime.snapshotFlow { atlas to countries }.collect { refreshWidget() } }
        // The car's voice reply and an assistant store finds while the app may be open (split screen).
        viewModelScope.launch { AtlasStore.revision.collect { readAtlas() } }
        announceUpdate()
        // The network is asked only once the user has seen the choice: not during the first start or the tour after an update.
        if (store.onboarded && tourSince == null && !onboardingOpen) checkForUpdate()
        if (atlasRead) viewModelScope.launch { backfillReached() }
    }
}

class ImportedCountry(val code: String, val name: String, val finds: Int, val codes: List<String>)
class ImportReport(val imported: Int, val skipped: List<String>, val countries: List<ImportedCountry>)
/** A message: a string resource with its format arguments; with [count] a plurals resource, with [then] a second sentence. */
class Notice(val res: Int, vararg val args: Any, val count: Int? = null, val then: Notice? = null)

/** The locale of everything the app shows (see [AppLanguages.locale]); asks the system itself, not a context the app may have changed. */
fun appLocale(chosen: String?): Locale {
    val system = Resources.getSystem().configuration.locales
    return AppLanguages.locale(chosen, List(system.size()) { system[it] })
}

/**
 * The country to start with here (see [startCountry]): [home], else where the device's languages point to. The regions of
 * the system locales are a hint where the user lives, not the language of any text. App, car and assistant all ask here.
 */
fun List<Country>.startCountryHere(home: String?): Country? {
    val locales = Resources.getSystem().configuration.locales
    @Suppress("UNCHECKED_CAST")
    val byName = java.text.Collator.getInstance() as Comparator<String>
    return startCountry(listOf(home) + List(locales.size()) { locales[it].country }, byName)
}

/** This context with the texts, dates and numbers of the app language. */
fun Context.inAppLanguage(): Context {
    val locale = appLocale(AtlasStore(this).language)
    if (resources.configuration.locales[0] == locale) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
}
