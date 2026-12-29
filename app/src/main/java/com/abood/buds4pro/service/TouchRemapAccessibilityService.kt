package com.abood.buds4pro.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.GestureSlot

/**
 * Companion AccessibilityService powering three zero-conflict features alongside Samsung's official app:
 *   1. Custom Touch / Pinch & Swipe Remapping (when touchRemapEnabled is ON)
 *   2. Per-App Smart Volume Profiles (reacts immediately to TYPE_WINDOW_STATE_CHANGED)
 *   3. Accurate foreground app attribution for the One UI 7 "Usage by apps and features" battery chart
 */
class TouchRemapAccessibilityService : AccessibilityService() {
    companion object {
        private const val TAG = "CompanionA11y"
        @Volatile
        var isServiceRunning: Boolean = false
            private set

        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.sec.android.app.launcher",
            "com.samsung.android.honeyboard",
            "com.google.android.inputmethod.latin",
            "android"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        Log.i(TAG, "Companion AccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.isBlank() || pkg in IGNORED_PACKAGES) return

        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return
        val connected = app.smepMonitor.state.value.isConnected

        // Update foreground app for Per-App Battery Usage tracking
        val label = resolveAppLabel(pkg)
        app.smepMonitor.currentForegroundAppPkg = pkg
        app.smepMonitor.currentForegroundAppLabel = label

        // Apply Per-App Smart Volume Profiles if enabled
        app.perAppVolume.onForegroundAppChanged(pkg, connected)
    }

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return false
        if (!app.preferences.settings.value.touchRemapEnabled) return false
        if (!app.smepMonitor.state.value.isConnected) return false

        val slot = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> GestureSlot.SINGLE_PINCH
            KeyEvent.KEYCODE_MEDIA_NEXT -> GestureSlot.DOUBLE_PINCH
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> GestureSlot.TRIPLE_PINCH
            KeyEvent.KEYCODE_VOLUME_UP -> GestureSlot.SWIPE_UP
            KeyEvent.KEYCODE_VOLUME_DOWN -> GestureSlot.SWIPE_DOWN
            else -> null
        } ?: return false

        val mapped = app.preferences.getActionForSlot(slot)
        if (mapped is BudsAction.Default) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            Log.i(TAG, "Remapped $slot -> ${mapped.key}")
            app.actionExecutor.execute(mapped)
        }
        return true
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName.substringAfterLast('.'))
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceRunning = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        super.onDestroy()
    }
}
