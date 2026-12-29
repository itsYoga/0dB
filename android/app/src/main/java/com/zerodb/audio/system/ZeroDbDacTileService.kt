package com.zerodb.audio.system

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.zerodb.audio.MainActivity
import com.zerodb.audio.ZeroDbApplication

/**
 * Quick Settings Panel Tile #2: One-tap USB-C DAC 0 dB hardware gain unlock (`0dB DAC`).
 * - If USB & RECORD_AUDIO permissions are already granted, unlocks directly in the background.
 * - If one-time permission is still required, collapses the shade safely via
 *   `startActivityAndCollapse(PendingIntent)` (Android 14+ / API 34+ compliant) into MainActivity.
 */
class ZeroDbDacTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val controller = (application as? ZeroDbApplication)?.container?.audioController
        controller?.refreshConnectedUsbDac()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val controller = (application as? ZeroDbApplication)?.container?.audioController ?: return
        controller.refreshConnectedUsbDac()
        val s = controller.state.value
        if (!s.usbConnected) {
            syncTileUi()
            return
        }

        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMicPerm && controller.hasUsbPermission()) {
            controller.proceedWithDacUnlock()
            syncTileUi()
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_AUTO_UNLOCK_DAC, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                1042,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val s = (application as? ZeroDbApplication)?.container?.audioController?.state?.value ?: return

        tile.label = "0dB DAC"
        when {
            !s.usbConnected -> {
                tile.state = Tile.STATE_UNAVAILABLE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "No USB DAC"
                }
            }
            s.isUnlockingDac -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Unlocking…"
                }
            }
            s.dacUnlockedZeroDb -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "0.0 dB"
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Tap to 0 dB"
                }
            }
        }
        tile.updateTile()
    }
}
