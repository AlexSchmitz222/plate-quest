// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.util.Locale

/** Counts as the app writes them: grouped the way [locale] does it ("1.175", "1,175"). Texts in resources use `%,d`. */
object Numbers {
    fun count(value: Int, locale: Locale): String = String.format(locale, "%,d", value)
}
