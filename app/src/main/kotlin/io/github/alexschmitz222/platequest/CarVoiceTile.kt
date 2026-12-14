// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * A quick settings tile that shows or hides the voice message for Android Auto without opening the app.
 * Turning it on needs the notification permission; if that is missing, the tile opens the app instead.
 */
class CarVoiceTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val store = AtlasStore(this)
        when {
            store.carVoice -> { store.carVoice = false; CarVoice.disable(this) }
            CarVoice.canNotify(this) -> { store.carVoice = true; CarVoice.enable(this) }
            else -> { openApp(); return }
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = AtlasStore(this).carVoice && CarVoice.canNotify(this)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.car_tile)
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
