package com.abood.buds4pro.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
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
 * Companion coexistence helper for Samsung's official Buds Unite Manager
 * (`com.samsung.accessory.budsunitemgr`) and optional read-only Shizuku telemetry
 * (`dev.rikka.shizuku:api` + `provider`).
 *
 * In v2.0 Companion mode, Samsung's official app stays 100% enabled and handles core
 * earbud RFCOMM controls; this helper opens it in 1 tap and optionally reads live SMEP
 * history & codec info via Shizuku.
 */
object OfficialAppCoexistence {
    private const val TAG = "OfficialCoexistence"
    const val OFFICIAL_BUDS_PKG = "com.samsung.accessory.budsunitemgr"
    const val GALAXY_WEARABLE_PKG = "com.samsung.android.app.watchmanager"
    const val SHIZUKU_PERMISSION_REQUEST_CODE = 4099
    private const val SHELL_TIMEOUT_SECONDS = 5L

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
            if (isArabic) "Shizuku متصل ومصرّح به (قراءة SMEP التاريخية مفعّلة)" else "Shizuku authorized (SMEP history sync active)"
        ShizukuStatus.PERMISSION_REQUIRED ->
            if (isArabic) "Shizuku يعمل — اضغط لمنح الصلاحية" else "Shizuku running — tap to grant permission"
        ShizukuStatus.NOT_RUNNING ->
            if (isArabic) "اختياري: افتح Shizuku لمزامنة سجل البطارية الكامل" else "Optional: start Shizuku for full SMEP history sync"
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

    /**
     * Opens Samsung's official Buds4 Pro screen directly (or Galaxy Wearable as fallback).
     */
    fun openOfficialBudsApp(context: Context): Boolean {
        val pm = context.packageManager
        val candidates = listOf(
            Intent().setClassName(
                OFFICIAL_BUDS_PKG,
                "com.samsung.accessory.hearablemgr.budsplugin.ui.HomeScreenActivity"
            ),
            pm.getLaunchIntentForPackage(OFFICIAL_BUDS_PKG),
            pm.getLaunchIntentForPackage(GALAXY_WEARABLE_PKG)
        ).filterNotNull()

        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun readLiveA2dpCodec(): String? {
        val (ok, output) = runShellReadOnly("dumpsys bluetooth_manager | grep -iA 8 'mCurrentCodecConfig' | head -n 12")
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

    fun runShellReadOnly(command: String): Pair<Boolean, String> {
        val shizukuStatus = getShizukuStatus()
        if (shizukuStatus != ShizukuStatus.AUTHORIZED) {
            return false to "Shizuku not authorized"
        }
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
            val code = proc.exitValue()
            (code == 0) to out
        } catch (e: Throwable) {
            proc?.destroyForcibly()
            Log.w(TAG, "Shizuku.newProcess failed: ${e.message}")
            false to (e.message ?: "Shizuku error")
        }
    }
}
