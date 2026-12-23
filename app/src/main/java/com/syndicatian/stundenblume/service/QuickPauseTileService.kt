package com.syndicatian.stundenblume.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.syndicatian.stundenblume.R
import com.syndicatian.stundenblume.engine.AppIconController

/**
 * Notification-shade Quick Settings Tile for instant banking / anti-cheat compatibility.
 */
class QuickPauseTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(isActive = TimesaverAccessibilityService.isRunning.value)
    }

    override fun onClick() {
        super.onClick()
        if (TimesaverAccessibilityService.isRunning.value) {
            val disabled = TimesaverAccessibilityService.requestDisableSelf()
            if (disabled) {
                updateTile(isActive = false)
                AppIconController.syncIcon(applicationContext, nothingBlocked = true)
                Toast.makeText(
                    applicationContext,
                    R.string.toast_paused_for_banking,
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            openAccessibilitySettings()
        }
    }

    private fun updateTile(isActive: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (isActive) R.string.tile_subtitle_active else R.string.tile_subtitle_paused
            )
        }
        tile.updateTile()
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            try {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, QuickPauseTileService::class.java)
                )
            } catch (_: Exception) {
                // Tile may not yet be added by the user; safe to ignore.
            }
        }
    }
}
