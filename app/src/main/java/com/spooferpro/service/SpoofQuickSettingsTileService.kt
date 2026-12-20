package com.spooferpro.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.spooferpro.MainActivity
import com.spooferpro.model.SpoofMode

class SpoofQuickSettingsTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (MockLocationService.isActive.value) {
            val mode = MockLocationService.currentMode.value
            val action =
                if (mode != null && mode != SpoofMode.STATIC) {
                    MockLocationService.ACTION_TOGGLE_PAUSE
                } else {
                    MockLocationService.ACTION_STOP
                }
            try {
                startService(Intent(this, MockLocationService::class.java).apply { this.action = action })
            } catch (_: Exception) {
            }
            refreshTile()
        } else {
            openApp()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi =
                PendingIntent.getActivity(
                    this,
                    42,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = MockLocationService.isActive.value
        val paused = MockLocationService.isPaused.value
        val mode = MockLocationService.currentMode.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "SpooferPro"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle =
                when {
                    !active -> "Tap to open"
                    paused -> "Paused (tap resume)"
                    mode == SpoofMode.STATIC -> "Static (tap stop)"
                    mode != null -> "${mode.name.lowercase().replaceFirstChar { it.uppercase() }} (tap pause)"
                    else -> "Active"
                }
        }
        tile.updateTile()
    }
}
