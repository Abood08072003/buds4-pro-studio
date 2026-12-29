package com.abood.buds4pro.service

import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build

data class DeviceCapabilities(
    val modelName: String,
    val oneUiVersion: Int,
    val supportsUhq96k: Boolean,
    val uhqReason: String,
    val supportsLeAudioAuracast: Boolean,
    val leAudioReason: String,
    val supportsSuperWideband: Boolean,
    val activeCodecLabel: String = "SSC • 24-bit / 48 kHz"
)

/**
 * Dynamically detects whether the current host phone supports hardware-gated Buds4 Pro features
 * (SSC-UHQ 24-bit/96kHz, LE Audio / Auracast, 16kHz Super Wideband).
 * On Galaxy S21 Ultra (BT 5.2) these show disabled with a clear hardware explanation;
 * on Galaxy S23/S24/S25/S26+ or LE Audio-capable devices, they automatically unlock!
 */
object DeviceCapabilityDetector {

    private val UHQ_CAPABLE_PREFIXES = listOf(
        "SM-S91", // S23 series
        "SM-S92", // S24 series
        "SM-S93", // S25 series
        "SM-S94", // S26 series
        "SM-F94", "SM-F73", // Fold5 / Flip5
        "SM-F95", "SM-F74", // Fold6 / Flip6
        "SM-F96", "SM-F75", // Fold7 / Flip7
        "SM-X71", "SM-X81", "SM-X91", // Tab S9
        "SM-X82", "SM-X92" // Tab S10+
    )

    fun detect(context: Context, liveCodecLabel: String? = null): DeviceCapabilities {
        val model = Build.MODEL.orEmpty().uppercase()
        val oneUi = readOneUiVersion()
        val leAudioSupported = checkLeAudioSupported(context)
        val base = evaluate(model, oneUi, leAudioSupported)
        return if (!liveCodecLabel.isNullOrBlank()) {
            base.copy(activeCodecLabel = liveCodecLabel)
        } else {
            base
        }
    }

    fun evaluate(model: String, oneUiVersion: Int, leAudioSupported: Boolean): DeviceCapabilities {
        val upper = model.uppercase()
        val isUhqHardware = UHQ_CAPABLE_PREFIXES.any { upper.startsWith(it) }
        val supportsUhq = isUhqHardware && (oneUiVersion >= 60101 || oneUiVersion == 0)

        val uhqReason = if (supportsUhq) {
            "Supported on $upper (24-bit / 96 kHz SSC-UHQ)"
        } else {
            "Requires Galaxy S23+ / BT 5.3+ hardware ($upper max: 24-bit / 48 kHz SSC)"
        }

        val leReason = if (leAudioSupported) {
            "Bluetooth LE Audio & Auracast supported on this device"
        } else {
            "Requires Bluetooth 5.3+ LE Audio radio hardware ($upper has Bluetooth 5.2)"
        }

        val defaultCodec = if (supportsUhq) "SSC-UHQ • 24-bit / 96 kHz" else "SSC • 24-bit / 48 kHz"
        return DeviceCapabilities(
            modelName = upper,
            oneUiVersion = oneUiVersion,
            supportsUhq96k = supportsUhq,
            uhqReason = uhqReason,
            supportsLeAudioAuracast = leAudioSupported,
            leAudioReason = leReason,
            supportsSuperWideband = supportsUhq || leAudioSupported,
            activeCodecLabel = defaultCodec
        )
    }

    private fun readOneUiVersion(): Int {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val getInt = clazz.getMethod("getInt", String::class.java, Int::class.javaPrimitiveType)
            getInt.invoke(null, "ro.build.version.oneui", 0) as? Int ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun checkLeAudioSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter ?: return false
            adapter.isLeAudioSupported == BluetoothStatusCodes.FEATURE_SUPPORTED
        } catch (_: Exception) {
            false
        }
    }
}
