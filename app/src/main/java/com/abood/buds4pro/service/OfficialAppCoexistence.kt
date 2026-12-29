package com.abood.buds4pro.service

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.abood.buds4pro.data.AudioRouteTarget
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

enum class ShizukuStatus {
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    AUTHORIZED
}

/**
 * Manages peaceful coexistence with Samsung's official Buds Unite Manager (com.samsung.accessory.budsunitemgr)
 * via the official Rikka Shizuku Android Binder API (dev.rikka.shizuku:api + provider),
 * reads live A2DP codec telemetry with strict process timeouts,
 * and applies safe public-API wear-based audio routing.
 */
object OfficialAppCoexistence {
    private const val TAG = "OfficialCoexistence"
    const val OFFICIAL_BUDS_PKG = "com.samsung.accessory.budsunitemgr"
    const val SHIZUKU_PERMISSION_REQUEST_CODE = 4099
    private const val SHELL_TIMEOUT_SECONDS = 4L

    fun getShizukuStatus(): ShizukuStatus {
        return try {
            if (!Shizuku.pingBinder()) {
                ShizukuStatus.NOT_RUNNING
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                ShizukuStatus.AUTHORIZED
            } else {
                ShizukuStatus.PERMISSION_REQUIRED
            }
        } catch (_: Throwable) {
            ShizukuStatus.NOT_RUNNING
        }
    }

    fun formatShizukuStatus(status: ShizukuStatus, isArabic: Boolean): String = when (status) {
        ShizukuStatus.AUTHORIZED ->
            if (isArabic) "Shizuku متصل ومصرّح به" else "Shizuku connected & authorized"
        ShizukuStatus.PERMISSION_REQUIRED ->
            if (isArabic) "Shizuku يعمل — اضغط لمنح الصلاحية" else "Shizuku running — tap to grant permission"
        ShizukuStatus.NOT_RUNNING ->
            if (isArabic) "افتح تطبيق Shizuku وفعّل الخدمة أولاً" else "Start Shizuku service first"
    }

    fun requestShizukuPermission(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) return false
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
            if (Shizuku.isPreV11()) return false
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            true
        } catch (e: Throwable) {
            Log.w(TAG, "requestShizukuPermission failed: ${e.message}")
            false
        }
    }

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
     * Freezes or restores Samsung's official Buds Unite plugin via official Shizuku Binder API.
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
     * Reads live active Bluetooth A2DP codec from dumpsys bluetooth_manager via Shizuku.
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
     * Applies wear-based audio routing using safe Android public AudioManager APIs only.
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
        // 1. Primary path: Official Shizuku Android Binder API (works in any standard Android app!)
        val shizukuStatus = getShizukuStatus()
        if (shizukuStatus == ShizukuStatus.AUTHORIZED) {
            runShizukuProcess(command)?.let { return it }
        } else if (shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
            return false to "Shizuku permission required"
        }

        // 2. Fallback: root `su` if device is rooted
        var proc: Process? = null
        try {
            proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            val finished = proc.waitFor(SHELL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (finished) {
                val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
                if (proc.exitValue() == 0) return true to out
            } else {
                proc.destroyForcibly()
            }
        } catch (_: Exception) {
            proc?.destroyForcibly()
        }

        return false to if (shizukuStatus == ShizukuStatus.NOT_RUNNING) {
            "Shizuku service is not running"
        } else {
            "Shizuku not authorized"
        }
    }

    private fun runShizukuProcess(command: String): Pair<Boolean, String>? {
        var proc: Process? = null
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val finished = proc.waitFor(SHELL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return false to "Shizuku command timed out"
            }
            val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
            val err = BufferedReader(InputStreamReader(proc.errorStream)).use { it.readText().trim() }
            val code = proc.exitValue()
            if (code == 0) {
                true to out
            } else {
                false to (err.ifBlank { out }.ifBlank { "Exit code $code" })
            }
        } catch (e: Throwable) {
            proc?.destroyForcibly()
            Log.w(TAG, "Shizuku.newProcess failed: ${e.message}")
            null
        }
    }
}
