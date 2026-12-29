package com.abood.buds4pro.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.widget.BudsControlWidgetProvider

/**
 * Triggers Companion telemetry refresh when Galaxy Buds4 Pro connects or disconnects.
 * Never opens RFCOMM or displays conflicting popups over Samsung's official app.
 */
class BluetoothConnectionReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val savedMac = app.preferences.settings.value.lastPairedMac
        val isBuds = name.contains("Buds4", ignoreCase = true) ||
            name.contains("Buds 4", ignoreCase = true) ||
            (savedMac.isNotBlank() && savedMac.equals(device.address, ignoreCase = true))

        if (!isBuds) return

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                app.preferences.saveLastDevice(device.address, name.ifBlank { "Galaxy Buds4 Pro" })
                BudsForegroundService.start(context, fromForegroundUi = false)
                app.smepMonitor.refreshAsync(includeHistory = true)
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                app.smepMonitor.refreshAsync(includeHistory = false)
                BudsControlWidgetProvider.requestUpdate(context)
            }
        }
    }
}
