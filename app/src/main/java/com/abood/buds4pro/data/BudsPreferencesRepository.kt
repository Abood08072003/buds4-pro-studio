package com.abood.buds4pro.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Every companion feature has an independent master ON/OFF toggle so the user
 * controls exactly what runs alongside Samsung's official Buds4 Pro app.
 */
data class AppSettingsState(
    // 1. Battery & Usage Tracker
    val batteryTrackingEnabled: Boolean = true,

    // 2. Auto Wear-Based Audio Routing
    val autoRouteAudioByWear: Boolean = false,
    val routeMediaAudioByWear: Boolean = true,
    val routeCallAudioByWear: Boolean = true,

    // 3. Touch Controls Remap
    val touchRemapEnabled: Boolean = true,
    val touchMappings: Map<GestureSlot, BudsAction> = emptyMap(),

    // 4. Zero-Ducking Smart In-Ear Custom Voice Commands
    val smartInEarVoiceEnabled: Boolean = false,
    val customVoiceCommands: List<CustomVoiceCommand> = defaultStarterCommands(),

    // 5. Smart Battery Alerts & Health
    val batteryAlertsEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val fullChargeAlertEnabled: Boolean = true,
    val imbalanceAlertEnabled: Boolean = true,
    val speakBatteryAlerts: Boolean = true,

    // 6. Per-App Smart Volume Profiles
    val perAppProfilesEnabled: Boolean = false,
    val perAppVolumeRules: List<PerAppVolumeRule> = defaultPerAppRules(),

    // 7. Smart Arabic/English Notification Reader (In-Ear Only)
    val notificationReaderEnabled: Boolean = false,
    val notificationReaderPackages: Set<String> = defaultReaderPackages(),

    // 8. Anti-Loss Disconnect Alert
    val antiLossAlertEnabled: Boolean = false,
    val lastDisconnectTimestampMs: Long = 0L,
    val lastDisconnectSummary: String = "",

    // Device identity
    val lastPairedMac: String = "",
    val lastDeviceName: String = "Galaxy Buds4 Pro"
) {
    companion object {
        fun defaultStarterCommands(): List<CustomVoiceCommand> = listOf(
            CustomVoiceCommand(
                id = "starter-battery",
                phrase = "نسبة البطارية",
                languageTag = "ar",
                action = BudsAction.SpeakBattery,
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-speaker",
                phrase = "حول الصوت",
                languageTag = "ar",
                action = BudsAction.SwitchAudioOutput,
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-next",
                phrase = "المقطع التالي",
                languageTag = "ar",
                action = BudsAction.MediaNext,
                enabled = true
            ),
            CustomVoiceCommand(
                id = "starter-flash",
                phrase = "شغل الكشاف",
                languageTag = "ar",
                action = BudsAction.ToggleFlashlight,
                enabled = true
            )
        )

        fun defaultPerAppRules(): List<PerAppVolumeRule> = listOf(
            PerAppVolumeRule("com.google.android.youtube", "YouTube", 65, true),
            PerAppVolumeRule("com.tencent.ig", "PUBG MOBILE", 80, true),
            PerAppVolumeRule("com.spotify.music", "Spotify", 60, true)
        )

        fun defaultReaderPackages(): Set<String> = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.samsung.android.messaging",
            "com.google.android.apps.messaging"
        )
    }
}

class BudsPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("buds4pro_companion_v2", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadFromPrefs())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    private fun loadFromPrefs(): AppSettingsState {
        val touchJson = prefs.getString(KEY_TOUCH_MAP, "") ?: ""
        val voiceJson = prefs.getString(KEY_VOICE_CMDS, null)
        val rulesJson = prefs.getString(KEY_PER_APP_RULES, null)
        val readerPkgs = prefs.getStringSet(KEY_READER_PKGS, null)

        return AppSettingsState(
            batteryTrackingEnabled = prefs.getBoolean(KEY_BATTERY_TRACKING, true),
            autoRouteAudioByWear = prefs.getBoolean(KEY_AUTO_WEAR_AUDIO, false),
            routeMediaAudioByWear = prefs.getBoolean(KEY_ROUTE_MEDIA, true),
            routeCallAudioByWear = prefs.getBoolean(KEY_ROUTE_CALLS, true),
            touchRemapEnabled = prefs.getBoolean(KEY_TOUCH_REMAP_ENABLED, true),
            touchMappings = CustomModelsSerializer.decodeTouchMap(touchJson),
            smartInEarVoiceEnabled = prefs.getBoolean(KEY_SMART_VOICE, false),
            customVoiceCommands = if (voiceJson == null) {
                AppSettingsState.defaultStarterCommands()
            } else {
                CustomModelsSerializer.decodeVoiceCommands(voiceJson)
            },
            batteryAlertsEnabled = prefs.getBoolean(KEY_BATTERY_ALERTS, true),
            lowBatteryThreshold = prefs.getInt(KEY_LOW_BAT_THRESHOLD, 20).coerceIn(10, 40),
            fullChargeAlertEnabled = prefs.getBoolean(KEY_FULL_CHARGE_ALERT, true),
            imbalanceAlertEnabled = prefs.getBoolean(KEY_IMBALANCE_ALERT, true),
            speakBatteryAlerts = prefs.getBoolean(KEY_SPEAK_BAT_ALERTS, true),
            perAppProfilesEnabled = prefs.getBoolean(KEY_PER_APP_ENABLED, false),
            perAppVolumeRules = if (rulesJson == null) {
                AppSettingsState.defaultPerAppRules()
            } else {
                CustomModelsSerializer.decodePerAppRules(rulesJson)
            },
            notificationReaderEnabled = prefs.getBoolean(KEY_READER_ENABLED, false),
            notificationReaderPackages = readerPkgs?.toSet() ?: AppSettingsState.defaultReaderPackages(),
            antiLossAlertEnabled = prefs.getBoolean(KEY_ANTILOSS_ENABLED, false),
            lastDisconnectTimestampMs = prefs.getLong(KEY_LAST_DISCONNECT_MS, 0L),
            lastDisconnectSummary = prefs.getString(KEY_LAST_DISCONNECT_SUMMARY, "") ?: "",
            lastPairedMac = prefs.getString(KEY_LAST_MAC, "") ?: "",
            lastDeviceName = prefs.getString(KEY_LAST_NAME, "Galaxy Buds4 Pro") ?: "Galaxy Buds4 Pro"
        )
    }

    fun setBatteryTrackingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_TRACKING, enabled).apply()
        _settings.update { it.copy(batteryTrackingEnabled = enabled) }
    }

    fun setAutoRouteAudioByWear(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_WEAR_AUDIO, enabled).apply()
        _settings.update { it.copy(autoRouteAudioByWear = enabled) }
    }

    fun setWearAudioRouteOptions(media: Boolean, calls: Boolean) {
        prefs.edit().putBoolean(KEY_ROUTE_MEDIA, media).putBoolean(KEY_ROUTE_CALLS, calls).apply()
        _settings.update { it.copy(routeMediaAudioByWear = media, routeCallAudioByWear = calls) }
    }

    fun setTouchRemapEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TOUCH_REMAP_ENABLED, enabled).apply()
        _settings.update { it.copy(touchRemapEnabled = enabled) }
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

    fun setSmartInEarVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_VOICE, enabled).apply()
        _settings.update { it.copy(smartInEarVoiceEnabled = enabled) }
    }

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

    fun setBatteryAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_ALERTS, enabled).apply()
        _settings.update { it.copy(batteryAlertsEnabled = enabled) }
    }

    fun setBatteryAlertOptions(
        lowThreshold: Int = _settings.value.lowBatteryThreshold,
        fullCharge: Boolean = _settings.value.fullChargeAlertEnabled,
        imbalance: Boolean = _settings.value.imbalanceAlertEnabled,
        speak: Boolean = _settings.value.speakBatteryAlerts
    ) {
        val clamped = lowThreshold.coerceIn(10, 40)
        prefs.edit()
            .putInt(KEY_LOW_BAT_THRESHOLD, clamped)
            .putBoolean(KEY_FULL_CHARGE_ALERT, fullCharge)
            .putBoolean(KEY_IMBALANCE_ALERT, imbalance)
            .putBoolean(KEY_SPEAK_BAT_ALERTS, speak)
            .apply()
        _settings.update {
            it.copy(
                lowBatteryThreshold = clamped,
                fullChargeAlertEnabled = fullCharge,
                imbalanceAlertEnabled = imbalance,
                speakBatteryAlerts = speak
            )
        }
    }

    fun setPerAppProfilesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PER_APP_ENABLED, enabled).apply()
        _settings.update { it.copy(perAppProfilesEnabled = enabled) }
    }

    fun upsertPerAppRule(rule: PerAppVolumeRule) {
        _settings.update { cur ->
            val list = cur.perAppVolumeRules.toMutableList()
            val idx = list.indexOfFirst { it.packageName == rule.packageName }
            if (idx >= 0) list[idx] = rule else list.add(0, rule)
            prefs.edit().putString(KEY_PER_APP_RULES, CustomModelsSerializer.encodePerAppRules(list)).apply()
            cur.copy(perAppVolumeRules = list)
        }
    }

    fun deletePerAppRule(packageName: String) {
        _settings.update { cur ->
            val list = cur.perAppVolumeRules.filterNot { it.packageName == packageName }
            prefs.edit().putString(KEY_PER_APP_RULES, CustomModelsSerializer.encodePerAppRules(list)).apply()
            cur.copy(perAppVolumeRules = list)
        }
    }

    fun setNotificationReaderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_READER_ENABLED, enabled).apply()
        _settings.update { it.copy(notificationReaderEnabled = enabled) }
    }

    fun toggleNotificationReaderPackage(packageName: String) {
        _settings.update { cur ->
            val next = cur.notificationReaderPackages.toMutableSet()
            if (!next.add(packageName)) next.remove(packageName)
            prefs.edit().putStringSet(KEY_READER_PKGS, next).apply()
            cur.copy(notificationReaderPackages = next)
        }
    }

    fun setAntiLossAlertEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANTILOSS_ENABLED, enabled).apply()
        _settings.update { it.copy(antiLossAlertEnabled = enabled) }
    }

    fun recordDisconnectEvent(timestampMs: Long, summary: String) {
        prefs.edit()
            .putLong(KEY_LAST_DISCONNECT_MS, timestampMs)
            .putString(KEY_LAST_DISCONNECT_SUMMARY, summary)
            .apply()
        _settings.update {
            it.copy(lastDisconnectTimestampMs = timestampMs, lastDisconnectSummary = summary)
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
        private const val KEY_BATTERY_TRACKING = "battery_tracking_enabled"
        private const val KEY_AUTO_WEAR_AUDIO = "auto_wear_audio_routing"
        private const val KEY_ROUTE_MEDIA = "route_media_audio"
        private const val KEY_ROUTE_CALLS = "route_call_audio"
        private const val KEY_TOUCH_REMAP_ENABLED = "touch_remap_enabled"
        private const val KEY_TOUCH_MAP = "touch_map_v2"
        private const val KEY_SMART_VOICE = "smart_voice_enabled"
        private const val KEY_VOICE_CMDS = "voice_cmds_v2"
        private const val KEY_BATTERY_ALERTS = "battery_alerts_enabled"
        private const val KEY_LOW_BAT_THRESHOLD = "low_bat_threshold"
        private const val KEY_FULL_CHARGE_ALERT = "full_charge_alert"
        private const val KEY_IMBALANCE_ALERT = "imbalance_alert"
        private const val KEY_SPEAK_BAT_ALERTS = "speak_bat_alerts"
        private const val KEY_PER_APP_ENABLED = "per_app_profiles_enabled"
        private const val KEY_PER_APP_RULES = "per_app_rules_v2"
        private const val KEY_READER_ENABLED = "notif_reader_enabled"
        private const val KEY_READER_PKGS = "notif_reader_pkgs"
        private const val KEY_ANTILOSS_ENABLED = "antiloss_enabled"
        private const val KEY_LAST_DISCONNECT_MS = "last_disconnect_ms"
        private const val KEY_LAST_DISCONNECT_SUMMARY = "last_disconnect_summary"
        private const val KEY_LAST_MAC = "last_paired_mac"
        private const val KEY_LAST_NAME = "last_device_name"
    }
}
