package com.abood.buds4pro.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BluetoothConnectionReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val name = runCatching { device?.name.orEmpty() }.getOrDefault("")
        val isBuds = name.contains("Buds", ignoreCase = true)

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (isBuds) {
                    BudsForegroundService.startAndConnect(
                        context = context,
                        mac = device?.address,
                        showPopup = true,
                        fromForegroundUi = false
                    )
                }
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                if (isBuds) {
                    BudsForegroundService.disconnectIfRunning(context)
                }
            }
        }
    }
}
