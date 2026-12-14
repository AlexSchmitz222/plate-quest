// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AtlasExport
import io.github.alexschmitz222.platequest.core.CountryPack
import io.github.alexschmitz222.platequest.core.LanguageTexts
import io.github.alexschmitz222.platequest.core.GeoPack
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/** Android side of persistence: the atlas lives as its own JSON export in app-private storage. */
class AtlasStore(private val context: Context) {
    companion object {
        private val lock = Any()

        /** Counts the writes in this process; the app reloads when another writer (car, assistant) stored a find. */
        val revision = MutableStateFlow(0)
    }

    private val file get() = File(context.filesDir, "atlas.json")

    fun load(): Atlas = synchronized(lock) { if (file.exists()) AtlasExport.import(file.readText()) else Atlas() }

    /**
     * Reads the stored atlas, changes it and writes it back as one step. The app, the car's voice reply and
     * an assistant all write through here, so none of them overwrites a find another one just stored.
     */
    fun update(change: (Atlas) -> Atlas): Atlas = synchronized(lock) {
        val atlas = change(load())
        val tmp = File.createTempFile("atlas", ".tmp", context.filesDir)
        try {
            tmp.writeText(AtlasExport.export(atlas))
            check(tmp.renameTo(file)) { "could not replace atlas.json" }
        } finally {
            tmp.delete()
        }
        revision.value++
        atlas
    }

    /** All country packs shipped as `assets/countries/<code>/pack.json`. */
    fun loadPacks(): List<CountryPack> =
        context.assets.list("countries").orEmpty().sorted().map { dir ->
            context.assets.open("countries/$dir/pack.json").use { CountryPack.parse(it.readBytes().decodeToString()) }
        }

    /** The texts of every language, from `assets/i18n/<language>.json`, by language. */
    fun loadTexts(): Map<String, LanguageTexts> =
        context.assets.list("i18n").orEmpty().filter { it.endsWith(".json") }.map { name ->
            context.assets.open("i18n/$name").use { LanguageTexts.parse(it.readBytes().decodeToString()) }
        }.associateBy { it.language }

    /** Offline map data of a country (`assets/countries/<code>/geo.json`), or null if there is none yet. */
    fun loadGeo(countryCode: String): GeoPack? = runCatching {
        context.assets.open("countries/${countryCode.lowercase()}/geo.json").use { GeoPack.parse(it.readBytes().decodeToString()) }
    }.getOrNull()

    /** Code of the country shown at start, or null if the user has not chosen one. */
    var defaultCountry: String?
        get() = preferences.getString("default_country", null)
        set(value) = preferences.edit().putString("default_country", value).apply()

    /** Fallback for a reset the system refused: removes the find file and the settings by hand. */
    fun resetFiles() = synchronized(lock) {
        file.delete()
        preferences.edit().clear().commit()
        revision.value++
    }

    private val preferences get() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Language chosen in the app (`de`, `en`), or null for the system language. */
    var language: String?
        get() = preferences.getString("language", null)
        set(value) = preferences.edit().putString("language", value).apply()

    /** `system`, `light` or `dark`. */
    var themeMode: String
        get() = preferences.getString("theme", "system") ?: "system"
        set(value) = preferences.edit().putString("theme", value).apply()

    /** Use the colours of the wallpaper (Android 12 and newer) instead of the app's own palette. */
    var dynamicColors: Boolean
        get() = preferences.getBoolean("dynamic", false)
        set(value) = preferences.edit().putBoolean("dynamic", value).apply()

    /** Remember roughly where a find was made. Off unless the user turns it on. */
    var rememberLocation: Boolean
        get() = preferences.getBoolean("remember_location", false)
        set(value) = preferences.edit().putBoolean("remember_location", value).apply()

    /** Show the voice reply notification for Android Auto. */
    var carVoice: Boolean
        get() = preferences.getBoolean("car_voice", false)
        set(value) = preferences.edit().putBoolean("car_voice", value).apply()

    /** Country chips show the full name (true, the default) or the code (DE, BE, ...). */
    var countryNames: Boolean
        get() = preferences.getBoolean("country_names", true)
        set(value) = preferences.edit().putBoolean("country_names", value).apply()

    /** True while the voice message on screen was put there by the Android Auto connection (not by hand). */
    var carAutoShown: Boolean
        get() = preferences.getBoolean("car_auto_shown", false)
        set(value) = preferences.edit().putBoolean("car_auto_shown", value).apply()

    /** Show a map of saved places from the OpenStreetMap tile server (needs the internet). */
    var onlineMaps: Boolean
        get() = preferences.getBoolean("online_maps", false)
        set(value) = preferences.edit().putBoolean("online_maps", value).apply()

    /** Play a short sound with the confetti (also skipped when the phone is silent or on vibrate). */
    var celebrationSound: Boolean
        get() = preferences.getBoolean("celebration_sound", true)
        set(value) = preferences.edit().putBoolean("celebration_sound", value).apply()

    /** Ask GitHub at every start whether a newer release exists (needs the internet; off by default). */
    var updateCheck: Boolean
        get() = preferences.getBoolean("update_check", false)
        set(value) = preferences.edit().putBoolean("update_check", value).apply()


    /** The newest release found by the last check, and the one the user dismissed the banner for. */
    var latestVersion: String?
        get() = preferences.getString("latest_version", null)
        set(value) = preferences.edit().putString("latest_version", value).apply()

    var dismissedVersion: String?
        get() = preferences.getString("dismissed_version", null)
        set(value) = preferences.edit().putString("dismissed_version", value).apply()

    /** The version that was running when the app was last started; null before the first start with this feature. */
    var lastSeenVersion: String?
        get() = preferences.getString("last_seen_version", null)
        set(value) = preferences.edit().putString("last_seen_version", value).apply()

    /** The first-start screen was shown. */
    var onboarded: Boolean
        get() = preferences.getBoolean("onboarded", false)
        set(value) = preferences.edit().putBoolean("onboarded", value).apply()
}
