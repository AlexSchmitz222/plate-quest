// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** The launcher icon: the standard one, or (with "Rank as app icon") one per rank, switched through activity aliases. */
object LauncherIcon {
    private val aliases = listOf("MainActivity") + List(7) { "IconRank$it" }

    /** Shows the icon of [rank], or the standard one when [rank] is null. Nothing is touched when it is already shown. */
    fun apply(context: Context, rank: Int?) {
        val wanted = if (rank == null) "MainActivity" else "IconRank${rank.coerceIn(0, 6)}"
        val manager = context.packageManager
        fun component(name: String) = ComponentName(context.packageName, "io.github.alexschmitz222.platequest.$name")
        fun enabled(name: String) = manager.getComponentEnabledSetting(component(name)).let {
            if (it == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) name == "MainActivity" else it == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        if (aliases.all { enabled(it) == (it == wanted) }) return
        // Switch the wanted one on first, so there is always an icon.
        manager.setComponentEnabledSetting(component(wanted), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        aliases.filter { it != wanted }.forEach {
            manager.setComponentEnabledSetting(component(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
