package com.abood.buds4pro.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.protocol.NoiseControlMode

/**
 * One UI 8.5 Quick Panel replacement:
 * 1-tap Quick Settings Tile cycling Off -> ANC -> Ambient -> Adaptive
 * with live L/R battery subtitle.
 */
class BudsQuickSettingsTile : TileService() {
    companion object {
        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, BudsQuickSettingsTile::class.java))
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = BudsApplication.instance
        if (!app.rfcomm.state.value.isConnected) {
            BudsForegroundService.startAndConnect(this)
        } else {
            app.actionExecutor.execute(BudsAction.CycleNoiseControl)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val st = BudsApplication.instance.rfcomm.state.value
        tile.label = "Buds4 Pro"
        val modeLabel = when (st.noiseControlMode) {
            NoiseControlMode.OFF -> "Off"
            NoiseControlMode.ANC -> "ANC"
            NoiseControlMode.AMBIENT -> "Ambient"
            NoiseControlMode.ADAPTIVE -> "Adaptive"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (st.isConnected && st.batteryLeft >= 0) {
                "$modeLabel • ${st.batteryLeft}%/${st.batteryRight}%"
            } else if (st.isConnected) {
                modeLabel
            } else {
                "Tap to connect"
            }
        }
        tile.state = when {
            !st.isConnected -> Tile.STATE_INACTIVE
            st.noiseControlMode == NoiseControlMode.OFF -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }
}
