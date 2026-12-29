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
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                val name = runCatching { device?.name.orEmpty() }.getOrDefault("")
                if (name.contains("Buds", ignoreCase = true)) {
                    BudsForegroundService.startAndConnect(context, device?.address, showPopup = true)
                }
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                BudsForegroundService.startAndConnect(context, showPopup = false)
            }
        }
    }
}
