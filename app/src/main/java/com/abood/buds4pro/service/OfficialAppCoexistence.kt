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
import java.util.concurrent.TimeUnit

/**
 * Manages peaceful coexistence with Samsung's official Buds Unite Manager (com.samsung.accessory.budsunitemgr)
 * without uninstalling it, reads live A2DP codec telemetry with strict process timeouts,
 * and applies safe public-API wear-based audio routing (no unsafe private Binder transaction IDs).
 */
object OfficialAppCoexistence {
    private const val TAG = "OfficialCoexistence"
    const val OFFICIAL_BUDS_PKG = "com.samsung.accessory.budsunitemgr"
    private const val SHELL_TIMEOUT_SECONDS = 3L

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
     * Reads live active Bluetooth A2DP codec from dumpsys bluetooth_manager when shell/Shizuku is available.
     */
    fun readLiveA2dpCodec(): String? {
        val (ok, output) = runElevatedShell("dumpsys bluetooth_manager | grep -iA 8 'mCurrentCodecConfig' | head -n 12")
        if (!ok || output.isBlank()) return null
        val codec = Regex("SSC|LDAC|AAC|SBC|aptX", RegexOption.IGNORE_CASE).find(output)?.value?.uppercase()
        val rate = Regex("(44\\.1|48\\.0|88\\.2|96\\.0)\\s*kHz|44100|48000|96000", RegexOption.IGNORE_CASE).find(output)?.value
            ?.replace("48000", "48.0 kHz")
            ?.replace("96000", "96.0 kHz")
            ?.replace("44100", "44.1 kHz")
        val bits = Regex("(16|24|32)\\s*bit|BITS_PER_SAMPLE_(16|24|32)", RegexOption.IGNORE_CASE).find(output)?.value
            ?.replace("BITS_PER_SAMPLE_", "", ignoreCase = true)
            ?.let { if (it.contains("bit", ignoreCase = true)) it else "$it-bit" }
        return listOfNotNull(codec, bits, rate).joinToString(" • ").ifBlank { null }
    }

    /**
     * Applies wear-based audio routing using safe Android public AudioManager APIs only
     * (never invokes hardcoded system_server Binder transaction IDs):
     * - Communication/Call audio: Android 12+ AudioManager.setCommunicationDevice()
     * - Built-in speaker preference when earbuds are removed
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
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                } else {
                    audioManager.clearCommunicationDevice()
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    val btDevice = devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (btDevice != null) {
                        audioManager.setCommunicationDevice(btDevice)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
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
            var proc: Process? = null
            try {
                proc = ProcessBuilder(*argv).redirectErrorStream(true).start()
                val finished = proc.waitFor(SHELL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    continue
                }
                val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
                if (proc.exitValue() == 0) return true to out
            } catch (_: Exception) {
                proc?.destroyForcibly()
            }
        }
        return false to "Shizuku / rish not available"
    }
}
