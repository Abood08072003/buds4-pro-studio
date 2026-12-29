package com.abood.buds4pro.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.GestureSlot

/**
 * Optional AccessibilityService allowing users to remap Single Pinch (PLAY/PAUSE),
 * Double Pinch (NEXT), Triple Pinch (PREVIOUS), and Volume Swipe keys to any BudsAction.
 * Passes events through untouched when mapped to BudsAction.Default.
 */
class TouchRemapAccessibilityService : AccessibilityService() {
    companion object {
        private const val TAG = "TouchRemapA11y"
        @Volatile
        var isServiceRunning: Boolean = false
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        Log.i(TAG, "TouchRemapAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Key event filtering only
    }

    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return false
        if (!app.rfcomm.state.value.isConnected) return false

        val slot = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> GestureSlot.SINGLE_PINCH
            KeyEvent.KEYCODE_MEDIA_NEXT -> GestureSlot.DOUBLE_PINCH
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> GestureSlot.TRIPLE_PINCH
            else -> null
        } ?: return false

        val mapped = app.preferences.getActionForSlot(slot)
        if (mapped is BudsAction.Default) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            Log.i(TAG, "Intercepted $slot -> ${mapped.key}")
            app.actionExecutor.execute(mapped)
        }
        return true
    }

    override fun onDestroy() {
        isServiceRunning = false
        super.onDestroy()
    }
}
