// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AtlasExport
import io.github.alexschmitz222.platequest.core.CountryPack
import io.github.alexschmitz222.platequest.core.LanguageTexts
import io.github.alexschmitz222.platequest.core.GeoPack
import java.io.File

/** Android side of persistence: the atlas lives as its own JSON export in app-private storage. */
class AtlasStore(private val context: Context) {
    private val file get() = File(context.filesDir, "atlas.json")

    fun load(): Atlas = if (file.exists()) AtlasExport.import(file.readText()) else Atlas()

    fun save(atlas: Atlas) {
        val tmp = File(context.filesDir, "atlas.json.tmp")
        tmp.writeText(AtlasExport.export(atlas))
        check(tmp.renameTo(file)) { "could not replace atlas.json" }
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

    /** Show a map of saved places from the OpenStreetMap tile server (needs the internet). */
    var onlineMaps: Boolean
        get() = preferences.getBoolean("online_maps", false)
        set(value) = preferences.edit().putBoolean("online_maps", value).apply()

    /** The first-start screen was shown. */
    var onboarded: Boolean
        get() = preferences.getBoolean("onboarded", false)
        set(value) = preferences.edit().putBoolean("onboarded", value).apply()
}
