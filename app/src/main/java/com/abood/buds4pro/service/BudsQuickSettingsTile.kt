package com.abood.buds4pro.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.AudioRouteTarget

/**
 * One UI Quick Settings Tile for Buds4 Pro+ Companion.
 * Shows live battery + audio route target, and switches between Buds4 Pro / Phone Speaker on tap!
 */
class BudsQuickSettingsTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return
        if (!app.smepMonitor.state.value.isConnected) {
            OfficialAppCoexistence.openOfficialBudsApp(this)
            return
        }
        val next = app.audioRouter.toggleManualRoute()
        app.smepMonitor.updateCurrentRoute(next)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = runCatching { BudsApplication.instance }.getOrNull()
        val state = app?.smepMonitor?.state?.value
        if (state == null || !state.isConnected) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Buds4 Pro+"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Disconnected"
            }
        } else {
            val isSpeaker = state.currentRoute == AudioRouteTarget.PHONE_SPEAKER
            tile.state = if (isSpeaker) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            val bat = if (state.combinedBatteryPercent >= 0) " ${state.combinedBatteryPercent}%" else ""
            tile.label = "Buds4 Pro$bat"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isSpeaker) "Phone speaker" else "Buds audio"
            }
        }
        tile.updateTile()
    }
}
