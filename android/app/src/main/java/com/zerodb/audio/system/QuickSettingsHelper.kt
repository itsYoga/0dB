package com.zerodb.audio.system

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.Toast
import com.zerodb.audio.R

/**
 * Helper for Android 13–16 Quick Settings Tile management:
 * - One-tap programmatic pin via `StatusBarManager.requestAddTileService`
 * - Instant state refresh across both `0dB PEQ` and `0dB DAC` tiles
 */
object QuickSettingsHelper {

    fun requestTileRefresh(context: Context) {
        val app = context.applicationContext
        try {
            TileService.requestListeningState(app, ComponentName(app, ZeroDbPeqTileService::class.java))
            TileService.requestListeningState(app, ComponentName(app, ZeroDbDacTileService::class.java))
        } catch (_: Exception) {
        }
    }

    fun requestAddPeqTile(context: Context) {
        requestAddTile(
            context = context,
            serviceClass = ZeroDbPeqTileService::class.java,
            label = "0dB PEQ",
            iconRes = R.drawable.ic_tile_peq,
        )
    }

    fun requestAddDacTile(context: Context) {
        requestAddTile(
            context = context,
            serviceClass = ZeroDbDacTileService::class.java,
            label = "0dB DAC",
            iconRes = R.drawable.ic_tile_dac,
        )
    }

    private fun requestAddTile(
        context: Context,
        serviceClass: Class<out TileService>,
        label: String,
        iconRes: Int,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(
                context,
                "Edit your Quick Settings panel to add the \"$label\" tile",
                Toast.LENGTH_LONG,
            ).show()
            return
        }

        val sbm = context.getSystemService(StatusBarManager::class.java) ?: return
        try {
            sbm.requestAddTileService(
                ComponentName(context, serviceClass),
                label,
                Icon.createWithResource(context, iconRes),
                context.mainExecutor,
            ) { resultCode ->
                val msg = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "$label added to Quick Settings"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "$label is already in Quick Settings"
                    else -> null
                }
                if (msg != null) {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Open Quick Settings edit menu to add \"$label\"",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
