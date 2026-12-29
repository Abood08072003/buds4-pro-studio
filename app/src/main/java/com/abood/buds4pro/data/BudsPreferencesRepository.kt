package com.abood.buds4pro.data

import android.content.Context
import android.content.SharedPreferences
import com.abood.buds4pro.protocol.NoiseControlMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettingsState(
    val touchMappings: Map<GestureSlot, BudsAction> = emptyMap(),
    val customVoiceCommands: List<CustomVoiceCommand> = defaultStarterCommands(),
    val smartInEarVoiceEnabled: Boolean = false,
    val autoRouteAudioByWear: Boolean = false,
    val popupOverlayEnabled: Boolean = true,
    val bleCaseOpenScanEnabled: Boolean = true,
    val readNotificationsAloud: Boolean = false,
    val lastPairedMac: String = "",
    val lastDeviceName: String = "Galaxy Buds4 Pro",
    val headGestureAnswerCalls: Boolean = true,
    val headGestureVoipAndAlarms: Boolean = true
) {
    companion object {
        fun defaultStarterCommands(): List<CustomVoiceCommand> = listOf(
            CustomVoiceCommand(
                id = "starter-anc",
                phrase = "شغل العزل",
                languageTag = "ar",
                action = BudsAction.SetNoiseControl(NoiseControlMode.ANC),
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-ambient",
                phrase = "الصوت المحيطي",
                languageTag = "ar",
                action = BudsAction.SetNoiseControl(NoiseControlMode.AMBIENT),
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-adaptive",
                phrase = "الوضع التكيفي",
                languageTag = "ar",
                action = BudsAction.SetNoiseControl(NoiseControlMode.ADAPTIVE),
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-gaming",
                phrase = "وضع الألعاب",
                languageTag = "ar",
                action = BudsAction.ToggleGamingMode,
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-battery",
                phrase = "نسبة البطارية",
                languageTag = "ar",
                action = BudsAction.SpeakBattery,
                enabled = true
            )
        )
    }
}

class BudsPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("buds4pro_studio_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadFromPrefs())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    private fun loadFromPrefs(): AppSettingsState {
        val touchJson = prefs.getString(KEY_TOUCH_MAP, "") ?: ""
        val voiceJson = prefs.getString(KEY_VOICE_CMDS, null)
        val commands = if (voiceJson == null) {
            AppSettingsState.defaultStarterCommands()
        } else {
            CustomModelsSerializer.decodeVoiceCommands(voiceJson)
        }
        return AppSettingsState(
            touchMappings = CustomModelsSerializer.decodeTouchMap(touchJson),
            customVoiceCommands = commands,
            smartInEarVoiceEnabled = prefs.getBoolean(KEY_SMART_VOICE, false),
            autoRouteAudioByWear = prefs.getBoolean(KEY_AUTO_WEAR_AUDIO, false),
            popupOverlayEnabled = prefs.getBoolean(KEY_POPUP_ENABLED, true),
            bleCaseOpenScanEnabled = prefs.getBoolean(KEY_BLE_SCAN_ENABLED, true),
            readNotificationsAloud = prefs.getBoolean(KEY_READ_NOTIFS, false),
            lastPairedMac = prefs.getString(KEY_LAST_MAC, "") ?: "",
            lastDeviceName = prefs.getString(KEY_LAST_NAME, "Galaxy Buds4 Pro") ?: "Galaxy Buds4 Pro",
            headGestureAnswerCalls = prefs.getBoolean(KEY_HEAD_CALLS, true),
            headGestureVoipAndAlarms = prefs.getBoolean(KEY_HEAD_VOIP, true)
        )
    }

    fun setTouchAction(slot: GestureSlot, action: BudsAction) {
        _settings.update { cur ->
            val updated = cur.touchMappings.toMutableMap().apply {
                if (action is BudsAction.Default) remove(slot) else put(slot, action)
            }
            prefs.edit().putString(KEY_TOUCH_MAP, CustomModelsSerializer.encodeTouchMap(updated)).apply()
            cur.copy(touchMappings = updated)
        }
    }

    fun getActionForSlot(slot: GestureSlot): BudsAction =
        _settings.value.touchMappings[slot] ?: BudsAction.Default

    fun upsertVoiceCommand(command: CustomVoiceCommand) {
        _settings.update { cur ->
            val list = cur.customVoiceCommands.toMutableList()
            val idx = list.indexOfFirst { it.id == command.id }
            if (idx >= 0) list[idx] = command else list.add(0, command)
            prefs.edit().putString(KEY_VOICE_CMDS, CustomModelsSerializer.encodeVoiceCommands(list)).apply()
            cur.copy(customVoiceCommands = list)
        }
    }

    fun deleteVoiceCommand(id: String) {
        _settings.update { cur ->
            val list = cur.customVoiceCommands.filterNot { it.id == id }
            prefs.edit().putString(KEY_VOICE_CMDS, CustomModelsSerializer.encodeVoiceCommands(list)).apply()
            cur.copy(customVoiceCommands = list)
        }
    }

    fun setSmartInEarVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_VOICE, enabled).apply()
        _settings.update { it.copy(smartInEarVoiceEnabled = enabled) }
    }

    fun setAutoRouteAudioByWear(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_WEAR_AUDIO, enabled).apply()
        _settings.update { it.copy(autoRouteAudioByWear = enabled) }
    }

    fun setPopupOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POPUP_ENABLED, enabled).apply()
        _settings.update { it.copy(popupOverlayEnabled = enabled) }
    }

    fun setBleCaseOpenScanEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLE_SCAN_ENABLED, enabled).apply()
        _settings.update { it.copy(bleCaseOpenScanEnabled = enabled) }
    }

    fun setReadNotificationsAloud(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_READ_NOTIFS, enabled).apply()
        _settings.update { it.copy(readNotificationsAloud = enabled) }
    }

    fun setHeadGestureOptions(answerCalls: Boolean, voipAndAlarms: Boolean) {
        prefs.edit()
            .putBoolean(KEY_HEAD_CALLS, answerCalls)
            .putBoolean(KEY_HEAD_VOIP, voipAndAlarms)
            .apply()
        _settings.update {
            it.copy(headGestureAnswerCalls = answerCalls, headGestureVoipAndAlarms = voipAndAlarms)
        }
    }

    fun saveLastDevice(mac: String, name: String) {
        prefs.edit()
            .putString(KEY_LAST_MAC, mac)
            .putString(KEY_LAST_NAME, name)
            .apply()
        _settings.update { it.copy(lastPairedMac = mac, lastDeviceName = name) }
    }

    companion object {
        private const val KEY_TOUCH_MAP = "touch_map_v1"
        private const val KEY_VOICE_CMDS = "voice_cmds_v1"
        private const val KEY_SMART_VOICE = "smart_voice_enabled"
        private const val KEY_AUTO_WEAR_AUDIO = "auto_wear_audio_routing"
        private const val KEY_POPUP_ENABLED = "popup_overlay_enabled"
        private const val KEY_BLE_SCAN_ENABLED = "ble_case_scan_enabled"
        private const val KEY_READ_NOTIFS = "read_notifs_aloud"
        private const val KEY_LAST_MAC = "last_paired_mac"
        private const val KEY_LAST_NAME = "last_device_name"
        private const val KEY_HEAD_CALLS = "head_gesture_calls"
        private const val KEY_HEAD_VOIP = "head_gesture_voip"
    }
}
