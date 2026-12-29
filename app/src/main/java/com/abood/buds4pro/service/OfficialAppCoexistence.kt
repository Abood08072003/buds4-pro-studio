package com.abood.buds4pro.service

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.abood.buds4pro.data.AudioRouteTarget
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Manages peaceful coexistence with Samsung's official Buds Unite Manager (com.samsung.accessory.budsunitemgr)
 * without uninstalling it, reads live A2DP codec telemetry when shell/Shizuku is available,
 * and assists with automatic wear-based audio routing (Buds <-> Phone Speaker).
 */
object OfficialAppCoexistence {
    private const val TAG = "OfficialCoexistence"
    const val OFFICIAL_BUDS_PKG = "com.samsung.accessory.budsunitemgr"

    fun isOfficialAppInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(OFFICIAL_BUDS_PKG, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isOfficialAppDisabled(context: Context): Boolean {
        return try {
            val state = context.packageManager.getApplicationEnabledSetting(OFFICIAL_BUDS_PKG)
            state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Attempts to freeze/restore Samsung's official Buds Unite plugin via available rish/Shizuku binary.
     * Never uninstalls the official app — reversible with 1 tap.
     */
    fun setOfficialAppFrozen(frozen: Boolean): Pair<Boolean, String> {
        val cmd = if (frozen) {
            "pm disable-user --user 0 $OFFICIAL_BUDS_PKG"
        } else {
            "pm enable $OFFICIAL_BUDS_PKG"
        }
        return runElevatedShell(cmd)
    }

    /**
     * Reads live Bluetooth A2DP codec (e.g., SSC 48.0 kHz / 24-bit) from dumpsys bluetooth_manager
     * when elevated shell/Shizuku is available.
     */
    fun readLiveA2dpCodec(): String? {
        val (ok, output) = runElevatedShell("dumpsys bluetooth_manager | grep -iE 'Codec:|Sample Rate:|Bits Per Sample:' | head -n 6")
        if (!ok || output.isBlank()) return null
        val codec = Regex("SSC|LDAC|AAC|SBC|aptX", RegexOption.IGNORE_CASE).find(output)?.value?.uppercase()
        val rate = Regex("(44\\.1|48\\.0|88\\.2|96\\.0)\\s*kHz", RegexOption.IGNORE_CASE).find(output)?.value
        val bits = Regex("(16|24|32)\\s*bit", RegexOption.IGNORE_CASE).find(output)?.value
        return listOfNotNull(codec, bits, rate).joinToString(" • ").ifBlank { null }
    }

    /**
     * Applies wear-based audio routing:
     * - Communication/Call audio: Android 12+ AudioManager.setCommunicationDevice() (no root needed)
     * - Media audio: attempts Bluetooth A2DP speaker switch via AudioManager + optional elevated routing
     */
    fun applyWearAudioRoute(context: Context, target: AudioRouteTarget, macAddress: String): Boolean {
        if (target == AudioRouteTarget.NO_CHANGE) return false
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = audioManager.availableCommunicationDevices
                if (target == AudioRouteTarget.PHONE_SPEAKER) {
                    val speaker = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) {
                        audioManager.setCommunicationDevice(speaker)
                    }
                    audioManager.isSpeakerphoneOn = true
                    // Also request system media output shift to built-in speaker if Shizuku/rish is available
                    runElevatedShell("cmd media_session volume --show >/dev/null 2>&1; service call audio 38 i32 2 i32 1 >/dev/null 2>&1 || true")
                } else {
                    audioManager.clearCommunicationDevice()
                    audioManager.isSpeakerphoneOn = false
                    val btDevice = devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (btDevice != null) {
                        audioManager.setCommunicationDevice(btDevice)
                    }
                    runElevatedShell("service call audio 38 i32 2 i32 0 >/dev/null 2>&1 || true")
                }
            } else {
                audioManager.isSpeakerphoneOn = (target == AudioRouteTarget.PHONE_SPEAKER)
            }
            Log.i(TAG, "Applied wear audio route: $target (mac=$macAddress)")
            true
        } catch (e: Exception) {
            Log.w(TAG, "applyWearAudioRoute failed: ${e.message}")
            false
        }
    }

    private fun runElevatedShell(command: String): Pair<Boolean, String> {
        val candidates = listOf(
            arrayOf("rish", "-c", command),
            arrayOf("su", "-c", command)
        )
        for (argv in candidates) {
            try {
                val proc = ProcessBuilder(*argv).redirectErrorStream(true).start()
                val out = BufferedReader(InputStreamReader(proc.inputStream)).readText().trim()
                val code = proc.waitFor()
                if (code == 0) return true to out
            } catch (_: Exception) {
                // try next
            }
        }
        return false to "Shizuku / rish not available"
    }
}
