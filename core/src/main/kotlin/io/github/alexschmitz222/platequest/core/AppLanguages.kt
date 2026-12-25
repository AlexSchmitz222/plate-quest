// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.util.Locale

/** The languages the app is translated into, and which one it shows. */
object AppLanguages {
    /** One entry per `values*` folder. A file in `assets/texts` alone is no translation: `fr.json` only has country names, to recognise them. */
    val SHIPPED = listOf("de", "en")

    /**
     * The locale of everything that is shown (texts, country names, dates, numbers): the language [chosen] in the app,
     * else the first of the [system] languages the app is translated into (with its region), else English. Android picks
     * the string resources the same way, so a French phone gets one language and not French names in English sentences.
     */
    fun locale(chosen: String?, system: List<Locale>): Locale =
        chosen?.takeIf { it in SHIPPED }?.let(Locale::forLanguageTag)
            ?: system.firstOrNull { it.language in SHIPPED }
            ?: Locale.ENGLISH
}
