package com.pocketlock.app

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile — same shade as Airplane / Hotspot — toggles touch lock on/off.
 */
class LockTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            openOverlayPermission()
            return
        }

        if (LockOverlayService.isRunning) {
            LockOverlayService.unlock(this)
            // State broadcast will refresh the tile; update immediately for snappy feedback.
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                subtitle = getString(R.string.tile_subtitle_off)
                updateTile()
            }
        } else {
            LockOverlayService.start(this)
            qsTile?.apply {
                state = Tile.STATE_ACTIVE
                subtitle = getString(R.string.tile_subtitle_on)
                updateTile()
            }
        }
    }

    private fun openOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val locked = LockOverlayService.isRunning
        tile.label = getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_lock)
        tile.state = if (locked) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (locked) R.string.tile_subtitle_on else R.string.tile_subtitle_off
            )
        }
        tile.updateTile()
    }

    companion object {
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, LockTileService::class.java)
                )
            } catch (_: Exception) {
                // Tile may not be added yet — that's fine.
            }
        }
    }
}
