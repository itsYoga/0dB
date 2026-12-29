package com.zerodb.audio.system

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.zerodb.audio.ZeroDbApplication

/**
 * Quick Settings Panel Tile #1: One-tap system-wide Parametric EQ toggle (`0dB PEQ`).
 * Works immediately without opening the app and displays the active headphone profile as subtitle.
 */
class ZeroDbPeqTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val controller = (application as? ZeroDbApplication)?.container?.audioController ?: return
        controller.togglePeqEnabled()
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val s = (application as? ZeroDbApplication)?.container?.audioController?.state?.value ?: return

        tile.label = "0dB PEQ"
        tile.state = if (s.peqEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (s.peqEnabled) s.activeProfileName else "Off"
        }
        tile.updateTile()
    }
}
