// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import androidx.core.content.edit
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AtlasFile
import io.github.alexschmitz222.platequest.core.CountryPack
import io.github.alexschmitz222.platequest.core.enabled
import io.github.alexschmitz222.platequest.core.LanguageTexts
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.Setting
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.DataInputStream
import java.io.IOException
import java.util.stream.Collectors

/** Android side of persistence: the atlas lives as its own JSON export in app-private storage. */
class AtlasStore(private val context: Context) {
    companion object {
        private val lock = Any()

        /** Counts the writes in this process; the app reloads when another writer (car, assistant) stored a find. */
        val revision = MutableStateFlow(0)
    }

    private val file = AtlasFile(context.filesDir)

    /**
     * The stored finds; a damaged file is replaced by the state before it, which [recovery] remembers for a message.
     * Null if they cannot be read right now ([AtlasFile.load]).
     */
    fun load(): Atlas? = synchronized(lock) { file.load({ CrashLog.note("load finds", it) }) { recovery = it } }

    /** What became of a damaged file, until the user has seen the message about it. */
    var recovery: AtlasFile.Recovery?
        get() = preferences.getString("atlas_recovery", null)?.let { name -> AtlasFile.Recovery.entries.firstOrNull { it.name == name } }
        set(value) = preferences.edit { putString("atlas_recovery", value?.name) }

    /**
     * Reads the stored atlas, changes it and writes it back as one step. The app, the car's voice reply and
     * an assistant all write through here, so none of them overwrites a find another one just stored.
     * An [IOException] says that nothing was stored (a full storage) and the old finds are still there.
     */
    @Throws(IOException::class)
    fun update(change: (Atlas) -> Atlas): Atlas = synchronized(lock) {
        file.update({ recovery = it }, change).also { revision.value++ }
    }

    /**
     * All country packs shipped as `assets/countries/<code>/pack.json`, also the ones the user turned off. Read side by
     * side: one after the other they were the longest part of the start.
     */
    fun loadAllPacks(): List<CountryPack> =
        context.assets.list("countries").orEmpty().sorted().parallelStream().map { dir ->
            CountryPack.parse(readAsset("countries/$dir/pack.json"))
        }.collect(Collectors.toList())

    /** The packs the user collects: all of them except the countries turned off in the settings. */
    fun loadPacks(): List<CountryPack> = loadAllPacks().enabled(disabledCountries)

    /** Codes of the countries the user does not want to collect; their finds stay stored but are hidden and not counted. */
    var disabledCountries: Set<String>
        get() = preferences.getStringSet("disabled_countries", null).orEmpty().toSet()
        set(value) = preferences.edit { putStringSet("disabled_countries", value) }

    /** The texts of every language, from `assets/texts/<language>.json`, by language. */
    fun loadTexts(): Map<String, LanguageTexts> =
        context.assets.list("texts").orEmpty().filter { it.endsWith(".json") }.map { name ->
            LanguageTexts.parse(readAsset("texts/$name"))
        }.associateBy { it.language }

    /** Offline map data of a country (`assets/countries/<code>/shapes.json`), or null if there is none yet. */
    fun loadGeo(countryCode: String): GeoPack? = runCatching {
        GeoPack.parse(readAsset("countries/${countryCode.lowercase()}/shapes.json"))
    }.getOrNull()

    /**
     * Reads the file in one go: every single read takes a lock that the screen needs for its texts too, and `readBytes`
     * reads in many small steps.
     */
    private fun readAsset(path: String): String = context.assets.open(path).use { stream ->
        // An asset knows its whole length from the start.
        ByteArray(stream.available()).also { DataInputStream(stream).readFully(it) }.decodeToString()
    }

    /** Code of the country shown at start, or null if the user has not chosen one. */
    var defaultCountry: String?
        get() = preferences.getString("default_country", null)
        set(value) = preferences.edit { putString("default_country", value) }

    /** Fallback for a reset the system refused: removes the find files and the settings by hand. */
    fun resetFiles() = synchronized(lock) {
        file.delete()
        java.io.File(context.filesDir, "crashes").deleteRecursively()
        preferences.edit(commit = true) { clear() }
        revision.value++
    }

    private val preferences get() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Language chosen in the app (`de`, `en`), or null for the system language. */
    var language: String?
        get() = preferences.getString("language", null)
        set(value) = preferences.edit { putString("language", value) }

    /** `system`, `light` or `dark`. */
    var themeMode: String
        get() = preferences.getString("theme", "system") ?: "system"
        set(value) = preferences.edit { putString("theme", value) }

    /** Use the colours of the wallpaper (Android 12 and newer) instead of the app's own palette. */
    var dynamicColors: Boolean
        get() = preferences.getBoolean("dynamic", false)
        set(value) = preferences.edit { putBoolean("dynamic", value) }

    /** Remember roughly where a find was made. Off unless the user turns it on. */
    var rememberLocation: Boolean
        get() = preferences.getBoolean("remember_location", false)
        set(value) = preferences.edit { putBoolean("remember_location", value) }

    /** Show the voice reply notification for Android Auto. */
    var carVoice: Boolean
        get() = preferences.getBoolean("car_voice", false)
        set(value) = preferences.edit { putBoolean("car_voice", value) }

    /** Country chips show the full name (true, the default) or the code (DE, BE, ...). */
    var countryNames: Boolean
        get() = preferences.getBoolean("country_names", true)
        set(value) = preferences.edit { putBoolean("country_names", value) }

    /** True while the voice message on screen belongs to a drive (put there by the connection, or by hand in the car) and goes away with it. */
    var carAutoShown: Boolean
        get() = preferences.getBoolean("car_auto_shown", false)
        set(value) = preferences.edit { putBoolean("car_auto_shown", value) }

    /** Show a map of saved places from the OpenStreetMap tile server (needs the internet). */
    var onlineMaps: Boolean
        get() = preferences.getBoolean("online_maps", false)
        set(value) = preferences.edit { putBoolean("online_maps", value) }

    /** Play a short sound with the confetti (also skipped when the phone is silent or on vibrate). */
    var celebrationSound: Boolean
        get() = preferences.getBoolean("celebration_sound", true)
        set(value) = preferences.edit { putBoolean("celebration_sound", value) }

    /** Feminine forms of the rank names (German). */
    var feminine: Boolean
        get() = preferences.getBoolean("feminine", false)
        set(value) = preferences.edit { putBoolean("feminine", value) }

    /** The last sentences that were entered by voice or typed (heard, read as, result), newest first, for the voice check page. */
    /** Adds one line to the log; the app, the car and the receiver all write through here, one at a time, from what is stored. */
    fun logVoice(entry: VoiceLogEntry) = synchronized(VoiceLogLock) { voiceLog = listOf(entry) + voiceLog }

    var voiceLog: List<VoiceLogEntry>
        get() = preferences.getString("voice_log", "").orEmpty().lines().mapNotNull { VoiceLogEntry.parse(it) }
        set(value) = preferences.edit { putString("voice_log", value.take(VoiceLogEntry.MAX).joinToString("\n") { it.line() }) }

    /** The version of the dating of old plaques that ran last (1: the first, 2: also plaques that were never logged, and the undated ones again). */
    var reachedBackfill: Int
        get() = preferences.getInt("reached_backfill", 0)
        set(value) = preferences.edit { putInt("reached_backfill", value) }

    /** Ranks, achievements, stickers, streaks, confetti and the rank vehicles; off leaves a plain collection. */
    var gamification: Boolean
        get() = preferences.getBoolean("gamification", true)
        set(value) = preferences.edit { putBoolean("gamification", value) }

    /** Confetti for new finds and achievements. */
    var confetti: Boolean
        get() = preferences.getBoolean("confetti", true)
        set(value) = preferences.edit { putBoolean("confetti", value) }

    /** Short vibrations as feedback (a saved find, the parade). */
    var haptics: Boolean
        get() = preferences.getBoolean("haptics", true)
        set(value) = preferences.edit { putBoolean("haptics", value) }

    /** Back to the defaults for everything under Settings; finds, stickers and statistics stay. */
    fun resetSettings() = synchronized(lock) {
        val keys = Setting.entries.map { it.key } + listOf("voice_log", "trip_start")
        preferences.edit(commit = true) { keys.forEach { remove(it) } }
    }

    /**
     * Ask GitHub at every start whether a newer release exists (needs the internet). On by default since 0.10.0, but off for
     * who skipped the introduction before it came to this choice.
     */
    var updateCheck: Boolean
        get() = preferences.getBoolean("update_check", updateChoiceSeen ?: true)
        set(value) = preferences.edit { putBoolean("update_check", value) }

    /**
     * Whether the introduction had shown the choice about the update check when it ended; null while it is not decided and for
     * installs from before this was kept. Not part of [resetSettings]: a reset must not turn on what was never shown.
     */
    var updateChoiceSeen: Boolean?
        get() = if (preferences.contains("update_choice_seen")) preferences.getBoolean("update_choice_seen", true) else null
        set(value) = preferences.edit { if (value == null) remove("update_choice_seen") else putBoolean("update_choice_seen", value) }

    /** The newest release found by the last check, and the one the user dismissed the banner for. */
    var latestVersion: String?
        get() = preferences.getString("latest_version", null)
        set(value) = preferences.edit { putString("latest_version", value) }

    var dismissedVersion: String?
        get() = preferences.getString("dismissed_version", null)
        set(value) = preferences.edit { putString("dismissed_version", value) }

    /** The version that was running when the app was last started; null before the first start with this feature. */
    var lastSeenVersion: String?
        get() = preferences.getString("last_seen_version", null)
        set(value) = preferences.edit { putString("last_seen_version", value) }

    /** Ids of the hidden badges that were earned, oldest first ([io.github.alexschmitz222.platequest.core.Badge]). */
    var badges: List<String>
        get() = preferences.getString("badges_ordered", "").orEmpty().split(',').filter { it.isNotEmpty() }
        set(value) = preferences.edit { putString("badges_ordered", value.joinToString(",")) }

    /** What the home-screen widget shows: rank, count and what is missing for the next rank (written by the app). */
    var widgetLines: List<String>
        get() = (preferences.getString("widget_lines", null) ?: "").split('\n')
        set(value) = preferences.edit { putString("widget_lines", value.joinToString("\n")) }

    /** The longest day streak so far (kept when finds are removed or the dates of a find move on). */
    var bestStreak: Int
        get() = preferences.getInt("best_streak", 0)
        set(value) = preferences.edit { putInt("best_streak", value) }

    /** The launcher icon follows the rank. */
    var rankIcon: Boolean
        get() = preferences.getBoolean("rank_icon", false)
        set(value) = preferences.edit { putBoolean("rank_icon", value) }

    /** Chill mode: no day streak (neither the line nor its stickers). */
    var chillMode: Boolean
        get() = preferences.getBoolean("chill_mode", false)
        set(value) = preferences.edit { putBoolean("chill_mode", value) }

    /** Play the engine or siren sound of the surprise vehicles. */
    var vehicleSound: Boolean
        get() = preferences.getBoolean("vehicle_sound", true)
        set(value) = preferences.edit { putBoolean("vehicle_sound", value) }

    /** The trip mode (a start button and a summary on the capture page) is switched on. */
    var tripMode: Boolean
        get() = preferences.getBoolean("trip_mode", false)
        set(value) = preferences.edit { putBoolean("trip_mode", value) }

    /** When the running trip started, or null. */
    var tripStart: Long?
        get() = preferences.getLong("trip_start", -1L).takeIf { it >= 0 }
        set(value) = preferences.edit { if (value == null) remove("trip_start") else putLong("trip_start", value) }

    /** Keys of everything that was reached (badges), oldest first; null before this was recorded. */
    /** When and by which find each thing in [reachedLog] was reached: lines `millis TAB country TAB region TAB key`. */
    var reachedDetail: Map<String, ReachedInfo>?
        get() = preferences.getString("reached_detail", null)?.split('\n')?.filter { it.isNotEmpty() }?.mapNotNull { line ->
            val p = line.split('\t', limit = 4)
            if (p.size < 4) null else p[3] to ReachedInfo(p[0].toLongOrNull()?.takeIf { it > 0 }, p[1].ifEmpty { null }, p[2].ifEmpty { null })
        }?.toMap()
        set(value) = preferences.edit { putString("reached_detail", value?.entries?.joinToString("\n") { (k, v) -> "${v.millis ?: ""}\t${v.countryCode.orEmpty()}\t${v.regionCode.orEmpty()}\t$k" }) }

    var reachedLog: List<String>?
        get() = preferences.getString("reached_log", null)?.split('\n')?.filter { it.isNotEmpty() }
        set(value) = preferences.edit { putString("reached_log", value?.joinToString("\n")) }

    /** The guide "How to use the app" is still to be shown after the first introduction (kept, in case the app is closed in between). */
    var howToPending: Boolean
        get() = preferences.getBoolean("how_to_pending", false)
        set(value) = preferences.edit { putBoolean("how_to_pending", value) }

    /** The first-start screen was shown. */
    var onboarded: Boolean
        get() = preferences.getBoolean("onboarded", false)
        set(value) = preferences.edit { putBoolean("onboarded", value) }
}

/** One writer at a time for the voice log. */
private object VoiceLogLock
