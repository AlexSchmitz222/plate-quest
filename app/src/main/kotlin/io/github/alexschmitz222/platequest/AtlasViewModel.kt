// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Application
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
import kotlinx.coroutines.withContext
import io.github.alexschmitz222.platequest.core.CollectionGoals
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AtlasExport
import io.github.alexschmitz222.platequest.core.AtlasImport
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.PlateParser
import io.github.alexschmitz222.platequest.core.Region
import java.util.Locale

/** A sighting resolved to its country and (unless the country has no regions) region. */
data class RecentFind(val country: Country, val region: Region?, val millis: Long)

/** Something that was reached with the last find: an achievement or a collection goal (what the confetti is for). */
sealed interface Reached {
    data class Achievement(val kind: AchievementKind, val target: Int) : Reached
    data class Goal(val kind: GoalKind, val countryCode: String, val state: String?) : Reached
}

/** What the entry field last produced. */
sealed interface Outcome {
    data class Added(val region: Region) : Outcome
    data class Choose(val options: List<Region>) : Outcome
    data class Missing(val input: String) : Outcome
}

class AtlasViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = AtlasStore(app)
    val packs = store.loadPacks()
    private val texts = store.loadTexts()

    /** Language chosen in the app, or null for the system language. */
    var language: String? by mutableStateOf(store.language); private set
    var countries: List<Country> by mutableStateOf(packs.map { it.toCountry(languageCode(), texts) }); private set

    private val geoCache = mutableMapOf<String, GeoPack?>()

    /** Offline map data of a country, loaded on first use; null if the country has none yet. */
    fun geo(country: Country): GeoPack? = geoCache.getOrPut(country.code) { store.loadGeo(country.code) }

    var atlas: Atlas by mutableStateOf(store.load()); private set

    init {
        // The car's voice reply and an assistant store finds while the app may be open (split screen).
        viewModelScope.launch { AtlasStore.revision.collect { atlas = store.load() } }
        checkForUpdate()
    }
    /** The releases to show once on the first start after an update; empty otherwise. */
    var whatsNew: List<ChangelogRelease> by mutableStateOf(emptyList()); private set
    fun dismissWhatsNew() { whatsNew = emptyList() }
    init { announceUpdate() }

    private fun announceUpdate() {
        val current = currentVersion()
        val last = store.lastSeenVersion
        if (last == current) return
        store.lastSeenVersion = current
        // A fresh install has nothing to announce; an update from before this feature has no stored version.
        if (last == null && !store.onboarded) return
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
    private var selectedCode: String? by mutableStateOf(defaultCode ?: countries.firstOrNull()?.code)
    // Codes overlap between countries (BE is Beckum and Bern), so each country has its own parser.
    // It knows the names in the app language, in English and as in the pack.
    private var parsers: Map<String, PlateParser> = buildParsers()
    val selected: Country? get() = countries.firstOrNull { it.code == selectedCode }

    private fun buildParsers() = packs.associate { it.code to it.parser(languageCode(), texts) }

    private fun languageCode() = language ?: systemLocale().language

    fun chooseLanguage(code: String?) {
        language = code
        store.language = code
        countries = packs.map { it.toCountry(languageCode(), texts) }
        parsers = buildParsers()
    }

    /** The start country; choosing the current one again clears it. */
    fun toggleDefault(country: Country) {
        defaultCode = if (defaultCode == country.code) null else country.code
        store.defaultCountry = defaultCode
    }

    fun select(country: Country) { selectedCode = country.code; outcome = null }

    /** Origins that fit the text typed so far, best first (live search; stores nothing). */
    fun suggest(text: String): List<Region> = selected?.let { parsers.getValue(it.code).suggest(text) }.orEmpty()

    fun enter(text: String) {
        val country = selected ?: return
        outcome = when (val r = parsers.getValue(country.code).parse(text)) {
            is ParseResult.Match -> { mark(country, r.region); Outcome.Added(r.region) }
            is ParseResult.Ambiguous -> Outcome.Choose(r.candidates)
            is ParseResult.NotFound -> Outcome.Missing(r.input)
        }
    }

    /**
     * Takes the alternatives of a speech recogniser: the first one that names exactly one origin
     * wins, otherwise the first ambiguous one is offered, otherwise the best guess is "not found".
     */
    fun enterSpoken(candidates: List<String>) {
        val country = selected ?: return
        val parser = parsers.getValue(country.code)
        val results = candidates.map { it to parser.parse(it) }
        val match = results.firstNotNullOfOrNull { (_, r) -> r as? ParseResult.Match }
        val ambiguous = results.firstNotNullOfOrNull { (_, r) -> r as? ParseResult.Ambiguous }
        outcome = when {
            match != null -> { mark(country, match.region); Outcome.Added(match.region) }
            ambiguous != null -> Outcome.Choose(ambiguous.candidates)
            else -> Outcome.Missing(candidates.firstOrNull().orEmpty())
        }
    }

    fun choose(region: Region) {
        val country = selected ?: return
        mark(country, region); outcome = Outcome.Added(region)
    }

    /** A country without regions (NL, BE) is collected as a whole. */
    fun markCountry() {
        val country = selected ?: return
        celebrate { atlas = store.update { it.markCountry(country, System.currentTimeMillis()) } }
    }

    /** Marks a region as seen or, if it was found already, removes it again (mistaken entry). */
    fun toggle(region: Region, country: Country? = selected) {
        country ?: return
        if (atlas.isFound(country.code, region.code)) {
            atlas = store.update { it.unmark(country.code, region.code) }
            if ((outcome as? Outcome.Added)?.region == region) outcome = null
        } else mark(country, region)
    }

    /** Bumped whenever a new achievement is reached; the app plays the confetti for it. */
    var celebrations by mutableStateOf(0); private set

    /** Everything that counts as reached right now, to see what a change added. */
    private fun reachedNow(): Set<Reached> =
        Achievements.all(Achievements.stats(atlas, countries, System.currentTimeMillis(), defaultCode)).filter { it.unlocked }
            .map { Reached.Achievement(it.kind, it.target) }.toSet() +
            CollectionGoals.all(atlas, countries).filter { it.complete }.map { Reached.Goal(it.kind, it.country.code, it.state) }

    /** What the last confetti was for; the app shows it in a dialog until it is dismissed. */
    var reached: List<Reached> by mutableStateOf(emptyList()); private set
    fun dismissReached() { reached = emptyList() }

    /** Runs [change] and plays the confetti if it reached a new achievement or goal. */
    private fun celebrate(change: () -> Unit) {
        val before = reachedNow()
        change()
        val added = reachedNow() - before
        if (added.isNotEmpty()) {
            reached = added.toList()
            celebrations++
        }
    }

    /** The confetti already played, so that a rebuilt screen (rotation, language) does not play it again. */
    var celebrated = 0

    private fun mark(country: Country, region: Region) = celebrate {
        // The place is only looked up for a first sighting and only if the user allowed it.
        val place = if (rememberLocation && !atlas.isFound(country.code, region.code)) LocationHelper.lastKnown(app) else null
        atlas = store.update { stored ->
            val marked = stored.mark(country, region, System.currentTimeMillis())
            if (place != null && stored.sighting(country.code, region.code) == null) marked.setLocation(country.code, region.code, place.first, place.second)
            else marked
        }
    }

    var countryNames by mutableStateOf(store.countryNames); private set
    fun chooseCountryNames(on: Boolean) { countryNames = on; store.countryNames = on }

    var onlineMaps by mutableStateOf(store.onlineMaps); private set

    var celebrationSound by mutableStateOf(store.celebrationSound); private set
    fun chooseCelebrationSound(on: Boolean) { celebrationSound = on; store.celebrationSound = on }

    var updateCheck by mutableStateOf(store.updateCheck); private set

    /** The newer release the last check found, unless the banner for it was dismissed. */
    var availableUpdate: String? by mutableStateOf(pendingUpdate()); private set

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

    /** A plate needs a country with regions (the capture field is only there): the home country, else the first. */
    private fun selectCountryWithRegions() {
        if (selected?.hasRegions == true) return
        val country = countries.firstOrNull { it.code == defaultCode && it.hasRegions } ?: countries.firstOrNull { it.hasRegions } ?: return
        select(country)
    }
    fun sharedTextHandled() { sharedText = null }

    fun finishOnboarding() {
        onboarded = true; store.onboarded = true; onboardingOpen = false
        defaultCode?.let { selectedCode = it }
    }

    fun repeatOnboarding() { onboardingOpen = true }

    /** Hides the result of the last entry (the big card, "not found", the choice list). */
    fun dismissOutcome() { outcome = null }

    fun chooseOnlineMaps(on: Boolean) { onlineMaps = on; store.onlineMaps = on }

    var carVoice by mutableStateOf(store.carVoice); private set

    /** Shows the voice message now, by hand. */
    fun showCarMessage() = CarVoice.enable(app)

    fun chooseCarVoice(on: Boolean) {
        carVoice = on; store.carVoice = on
        if (on) CarVoice.enable(app) else CarVoice.disable(app)
    }

    /** Picks up finds that were added while the app was not in front (voice replies from the car). */
    fun reload() { atlas = store.load(); carVoice = store.carVoice }

    var rememberLocation by mutableStateOf(store.rememberLocation); private set

    fun chooseRememberLocation(on: Boolean) { rememberLocation = on; store.rememberLocation = on }

    /** Saves the current position for a find that has none yet; false if no position is known. */
    fun saveLocationHere(country: Country, region: Region): Boolean {
        val (lat, lon) = LocationHelper.lastKnown(app) ?: return false
        atlas = store.update { it.setLocation(country.code, region.code, lat, lon) }
        return true
    }

    fun clearLocation(country: Country, region: Region) {
        atlas = store.update { it.setLocation(country.code, region.code, null, null) }
    }

    fun setNote(country: Country, region: Region, note: String) {
        atlas = store.update { it.setNote(country.code, region.code, note) }
    }

    fun exportTo(uri: Uri) {
        notice = runCatching {
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(AtlasExport.export(atlas).toByteArray()) }
        }.fold({ Notice(R.string.export_done) }, { Notice(R.string.export_failed) })
    }

    /** Merges a backup into the collection; nothing is lost. Reads this app's backups and other apps' exports. */
    fun importFrom(uri: Uri) {
        notice = runCatching {
            val text = app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            val result = AtlasImport.read(text, countries.ifEmpty { packs.map { it.toCountry(languageCode(), texts) } })
            atlas = store.update { it.merge(result.atlas) }
            result
        }.fold({ r ->
            if (r.skipped.isEmpty()) Notice(R.string.import_count, r.imported)
            else Notice(R.string.import_count_skipped, r.imported, r.skipped.size, r.skipped.take(6).joinToString(", "))
        }, { Notice(R.string.import_failed) })
    }

    fun chooseTheme(mode: ThemeMode) { themeMode = mode; store.themeMode = mode.key }

    fun chooseDynamicColors(on: Boolean) { dynamicColors = on; store.dynamicColors = on }

    /** The latest finds across all countries, newest first. */
    fun recent(limit: Int): List<RecentFind> = atlas.all.asReversed().mapNotNull { s ->
        val country = countries.firstOrNull { it.code == s.countryCode } ?: return@mapNotNull null
        val region = country.regions.firstOrNull { it.code == s.regionCode }
        if (s.regionCode != null && region == null) null else RecentFind(country, region, s.firstSeenMillis)
    }.take(limit)

    fun dismissNotice() { notice = null }
}

/** A message for a snackbar: a string resource with its format arguments. */
class Notice(val res: Int, vararg val args: Any)

/** The system language, whatever the app currently forces on its own context. */
fun systemLocale(): Locale = Resources.getSystem().configuration.locales[0]
