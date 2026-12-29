// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The launcher icon: the standard one, or (with "Rank as app icon") one per rank, switched through activity aliases.
 * Android closes an activity whose alias is switched off, so nothing is switched while the app is in front.
 */
object LauncherIcon {
    private var inFront = false
    /** The icon wanted while the app was in front. */
    private var waiting: String? = null

    /** The app comes to the front: from now on [apply] waits. */
    @Synchronized fun hold() { inFront = true }

    /** The user left the app: switches to the icon that was wanted meanwhile. */
    @Synchronized fun release(context: Context) {
        inFront = false
        waiting?.let { switchTo(context, it) }
        waiting = null
    }

    private val aliases = listOf("MainActivity") + List(7) { "IconRank$it" }

    /** Shows the icon of [rank], or the standard one when [rank] is null; while the app is in front once it is left. */
    @Synchronized fun apply(context: Context, rank: Int?) {
        val wanted = if (rank == null) "MainActivity" else "IconRank${rank.coerceIn(0, 6)}"
        if (inFront) waiting = wanted else switchTo(context, wanted)
    }

    /** Nothing is touched when [wanted] is already shown. */
    private fun switchTo(context: Context, wanted: String) {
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
