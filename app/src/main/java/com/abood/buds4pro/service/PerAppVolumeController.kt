package com.abood.buds4pro.service

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.abood.buds4pro.data.BudsPreferencesRepository
import kotlin.math.roundToInt

/**
 * Toggleable Per-App Smart Volume Profiles controller.
 *
 * Applies saved Bluetooth media volume automatically when a profiled foreground app opens
 * while Buds4 Pro are connected, and restores the user's prior volume upon leaving that app
 * (unless the user manually adjusted volume while inside it).
 */
class PerAppVolumeController(
    private val context: Context,
    private val prefs: BudsPreferencesRepository
) {
    companion object {
        private const val TAG = "PerAppVolume"
    }

    private var activeRulePackage: String? = null
    private var appliedVolumeIndex: Int = -1
    private var savedPriorVolumeIndex: Int = -1

    fun onForegroundAppChanged(packageName: String, isBudsConnected: Boolean) {
        if (packageName.isBlank()) return
        val cfg = prefs.settings.value
        if (!cfg.perAppProfilesEnabled || !isBudsConnected) {
            activeRulePackage = null
            return
        }

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)

        val matchedRule = cfg.perAppVolumeRules.firstOrNull {
            it.enabled && it.packageName.equals(packageName, ignoreCase = true)
        }

        if (matchedRule != null) {
            if (activeRulePackage == matchedRule.packageName) return
            if (activeRulePackage == null) {
                savedPriorVolumeIndex = curVol
            }
            val targetIdx = ((matchedRule.volumePercent / 100.0) * maxVol).roundToInt().coerceIn(0, maxVol)
            runCatching {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
            }
            activeRulePackage = matchedRule.packageName
            appliedVolumeIndex = targetIdx
            Log.i(TAG, "Applied volume ${matchedRule.volumePercent}% ($targetIdx/$maxVol) for ${matchedRule.appLabel}")
        } else if (activeRulePackage != null) {
            // Restore prior volume only if the user did not manually override it inside the profiled app
            if (savedPriorVolumeIndex in 0..maxVol && curVol == appliedVolumeIndex) {
                runCatching {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, savedPriorVolumeIndex, 0)
                }
                Log.i(TAG, "Restored prior volume $savedPriorVolumeIndex/$maxVol after leaving $activeRulePackage")
            }
            activeRulePackage = null
            appliedVolumeIndex = -1
            savedPriorVolumeIndex = -1
        }
    }
}
