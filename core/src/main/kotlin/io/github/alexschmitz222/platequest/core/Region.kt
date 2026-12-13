// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * One collectable origin on a licence plate, e.g. the code `MB` for Miesbach.
 * A [retired] code is no longer issued but still seen on old vehicles: it is recognised and can
 * be collected, but does not count towards the progress of its country.
 */
data class Region(val code: String, val name: String, val retired: Boolean = false)
