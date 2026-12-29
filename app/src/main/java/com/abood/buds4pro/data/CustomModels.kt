package com.abood.buds4pro.data

import org.json.JSONArray
import org.json.JSONObject

enum class GestureSlot(val labelEn: String, val labelAr: String) {
    SINGLE_PINCH("Single pinch", "ضغطة واحدة"),
    DOUBLE_PINCH("Double pinch", "ضغطتان"),
    TRIPLE_PINCH("Triple pinch", "ثلاث ضغطات"),
    SWIPE_UP("Swipe up", "السحب للأعلى"),
    SWIPE_DOWN("Swipe down", "السحب للأسفل")
}

sealed class BudsAction(val key: String, val labelEn: String, val labelAr: String) {
    data object Default : BudsAction("default", "Default (Official)", "الافتراضي (الرسمي)")
    data object SpeakBattery : BudsAction("speak_battery", "Speak battery status", "قراءة نسبة البطارية")
    data object SwitchAudioOutput : BudsAction("switch_audio_output", "Switch Buds / Phone speaker", "تبديل صوت السماعة / الهاتف")
    data object ToggleAutoWearAudio : BudsAction("toggle_wear_audio", "Toggle Auto Wear Audio Routing", "تبديل التبديل التلقائي للصوت")
    data object OpenOfficialBudsApp : BudsAction("open_official", "Open Official Buds4 Pro App", "فتح تطبيق سامسونج الرسمي")
    data object MediaPlayPause : BudsAction("media_play_pause", "Play / Pause media", "تشغيل / إيقاف الوسائط")
    data object MediaNext : BudsAction("media_next", "Next track", "المقطع التالي")
    data object MediaPrevious : BudsAction("media_prev", "Previous track", "المقطع السابق")
    data object VolumeUp : BudsAction("vol_up", "Volume up", "رفع الصوت")
    data object VolumeDown : BudsAction("vol_down", "Volume down", "خفض الصوت")
    data object ToggleFlashlight : BudsAction("flashlight", "Toggle Flashlight", "تشغيل / إطفاء الكشاف")
    data object AnswerOrEndCall : BudsAction("call_answer_end", "Answer / End call", "الرد / إنهاء المكالمة")
    data object DeclineCall : BudsAction("call_decline", "Decline call", "رفض المكالمة")
    data object DismissAlarm : BudsAction("dismiss_alarm", "Dismiss alarm", "إيقاف المنبه")
    data class LaunchApp(val packageName: String, val appLabel: String) :
        BudsAction("launch_app", "Open $appLabel", "فتح $appLabel")

    companion object {
        fun standardPresets(): List<BudsAction> = listOf(
            Default,
            SpeakBattery,
            SwitchAudioOutput,
            ToggleAutoWearAudio,
            OpenOfficialBudsApp,
            MediaPlayPause,
            MediaNext,
            MediaPrevious,
            VolumeUp,
            VolumeDown,
            ToggleFlashlight,
            AnswerOrEndCall,
            DeclineCall,
            DismissAlarm
        )
    }
}

data class CustomVoiceCommand(
    val id: String,
    val phrase: String,
    val languageTag: String = "ar",
    val action: BudsAction,
    val enabled: Boolean = true,
    val voiceTemplates: List<List<FloatArray>> = emptyList()
)

data class PerAppVolumeRule(
    val packageName: String,
    val appLabel: String,
    val volumePercent: Int, // 0..100
    val enabled: Boolean = true
)

enum class AudioRouteTarget {
    EARBUDS,
    PHONE_SPEAKER,
    NO_CHANGE
}

object WearAudioRoutePolicy {
    fun decide(
        autoRouteEnabled: Boolean,
        leftInEar: Boolean,
        rightInEar: Boolean,
        isConnected: Boolean
    ): AudioRouteTarget {
        if (!autoRouteEnabled || !isConnected) return AudioRouteTarget.NO_CHANGE
        return if (leftInEar || rightInEar) {
            AudioRouteTarget.EARBUDS
        } else {
            AudioRouteTarget.PHONE_SPEAKER
        }
    }
}

object CustomModelsSerializer {

    fun encodeAction(action: BudsAction): JSONObject {
        val obj = JSONObject()
        when (action) {
            is BudsAction.LaunchApp -> {
                obj.put("type", "launch_app")
                obj.put("pkg", action.packageName)
                obj.put("label", action.appLabel)
            }
            else -> obj.put("type", action.key)
        }
        return obj
    }

    fun decodeAction(obj: JSONObject?): BudsAction {
        if (obj == null) return BudsAction.Default
        return when (obj.optString("type", "default")) {
            "speak_battery" -> BudsAction.SpeakBattery
            "switch_audio_output" -> BudsAction.SwitchAudioOutput
            "toggle_wear_audio" -> BudsAction.ToggleAutoWearAudio
            "open_official" -> BudsAction.OpenOfficialBudsApp
            "media_play_pause" -> BudsAction.MediaPlayPause
            "media_next" -> BudsAction.MediaNext
            "media_prev" -> BudsAction.MediaPrevious
            "vol_up" -> BudsAction.VolumeUp
            "vol_down" -> BudsAction.VolumeDown
            "flashlight" -> BudsAction.ToggleFlashlight
            "call_answer_end" -> BudsAction.AnswerOrEndCall
            "call_decline" -> BudsAction.DeclineCall
            "dismiss_alarm" -> BudsAction.DismissAlarm
            "launch_app" -> BudsAction.LaunchApp(
                obj.optString("pkg", ""),
                obj.optString("label", "App")
            )
            else -> BudsAction.Default
        }
    }

    fun encodeTouchMap(map: Map<GestureSlot, BudsAction>): String {
        val root = JSONObject()
        for ((slot, action) in map) {
            root.put(slot.name, encodeAction(action))
        }
        return root.toString()
    }

    fun decodeTouchMap(json: String): Map<GestureSlot, BudsAction> {
        if (json.isBlank()) return emptyMap()
        val result = mutableMapOf<GestureSlot, BudsAction>()
        runCatching {
            val root = JSONObject(json)
            for (slot in GestureSlot.entries) {
                if (root.has(slot.name)) {
                    result[slot] = decodeAction(root.optJSONObject(slot.name))
                }
            }
        }
        return result
    }

    fun encodeVoiceCommands(commands: List<CustomVoiceCommand>): String {
        val arr = JSONArray()
        for (cmd in commands) {
            val obj = JSONObject()
            obj.put("id", cmd.id)
            obj.put("phrase", cmd.phrase)
            obj.put("lang", cmd.languageTag)
            obj.put("enabled", cmd.enabled)
            obj.put("action", encodeAction(cmd.action))
            val templatesArr = JSONArray()
            for (tmpl in cmd.voiceTemplates) {
                val frameArr = JSONArray()
                for (vec in tmpl) {
                    val vArr = JSONArray()
                    for (f in vec) vArr.put(f.toDouble())
                    frameArr.put(vArr)
                }
                templatesArr.put(frameArr)
            }
            obj.put("templates", templatesArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeVoiceCommands(json: String): List<CustomVoiceCommand> {
        if (json.isBlank()) return emptyList()
        val list = mutableListOf<CustomVoiceCommand>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                runCatching {
                    val obj = arr.getJSONObject(i)
                    val templates = mutableListOf<List<FloatArray>>()
                    val tArr = obj.optJSONArray("templates")
                    if (tArr != null) {
                        for (t in 0 until tArr.length()) {
                            val fArr = tArr.getJSONArray(t)
                            val frames = mutableListOf<FloatArray>()
                            for (f in 0 until fArr.length()) {
                                val vArr = fArr.getJSONArray(f)
                                val vec = FloatArray(vArr.length()) { k -> vArr.getDouble(k).toFloat() }
                                frames += vec
                            }
                            templates += frames
                        }
                    }
                    list += CustomVoiceCommand(
                        id = obj.getString("id"),
                        phrase = obj.getString("phrase"),
                        languageTag = obj.optString("lang", "ar"),
                        action = decodeAction(obj.optJSONObject("action")),
                        enabled = obj.optBoolean("enabled", true),
                        voiceTemplates = templates
                    )
                }
            }
        }
        return list
    }

    fun encodePerAppRules(rules: List<PerAppVolumeRule>): String {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(
                JSONObject()
                    .put("pkg", r.packageName)
                    .put("lbl", r.appLabel)
                    .put("vol", r.volumePercent)
                    .put("en", r.enabled)
            )
        }
        return arr.toString()
    }

    fun decodePerAppRules(json: String): List<PerAppVolumeRule> {
        if (json.isBlank()) return emptyList()
        val list = mutableListOf<PerAppVolumeRule>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                runCatching {
                    val o = arr.getJSONObject(i)
                    list += PerAppVolumeRule(
                        packageName = o.getString("pkg"),
                        appLabel = o.optString("lbl", o.getString("pkg")),
                        volumePercent = o.optInt("vol", 60).coerceIn(0, 100),
                        enabled = o.optBoolean("en", true)
                    )
                }
            }
        }
        return list
    }
}
