// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File

/** The packs and language files the app ships, read from `app/src/main/assets` for the tests. */
object ShippedAssets {
    private val root = File("../app/src/main/assets")

    val countryCodes: List<String> = root.resolve("countries").list().orEmpty().sorted()
    val packs: Map<String, CountryPack> = countryCodes.associateWith {
        CountryPack.parse(root.resolve("countries/$it/pack.json").readText())
    }
    val texts: Map<String, LanguageTexts> = root.resolve("texts").listFiles().orEmpty().filter { it.extension == "json" }
        .map { LanguageTexts.parse(it.readText()) }.associateBy { it.language }
}
