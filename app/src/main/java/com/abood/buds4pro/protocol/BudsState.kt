package com.abood.buds4pro.protocol

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    CONFLICT_WITH_OFFICIAL_APP
}

enum class NoiseControlMode(val wireValue: Byte) {
    OFF(0x00),
    ANC(0x01),
    AMBIENT(0x02),
    ADAPTIVE(0x03);

    companion object {
        fun fromWire(value: Int): NoiseControlMode =
            entries.firstOrNull { it.wireValue.toInt() == value } ?: OFF
    }
}

enum class WearState(val wireValue: Int) {
    UNKNOWN(0),
    IN_EAR(1),
    OUTSIDE(2),
    IN_OPEN_CASE(3),
    IN_CLOSED_CASE(4);

    companion object {
        fun fromWire(value: Int): WearState =
            entries.firstOrNull { it.wireValue == value } ?: UNKNOWN
    }
}

enum class EqualizerPreset(val wireValue: Byte, val labelEn: String, val labelAr: String) {
    BALANCED(0, "Balanced", "متوازن"),
    BASS_BOOST(1, "Bass boost", "تعزيز الجهير"),
    SMOOTH(2, "Smooth", "ناعم"),
    DYNAMIC(3, "Dynamic", "ديناميكي"),
    CLEAR(4, "Clear", "واضح"),
    TREBLE_BOOST(5, "Treble boost", "تعزيز الترددات العالية"),
    CUSTOM(6, "Custom", "مخصص");

    companion object {
        fun fromWire(value: Int): EqualizerPreset =
            entries.firstOrNull { it.wireValue.toInt() == value } ?: BALANCED
    }
}

enum class PinchHoldPreset(val wireValue: Byte, val labelEn: String, val labelAr: String) {
    SWITCH_NOISE_CONTROLS(0x02, "Switch noise controls", "تبديل التحكم بالضوضاء"),
    VOICE_ASSISTANT(0x01, "Bixby / Assistant", "بيكسبي / المساعد الصوتي"),
    VOLUME(0x03, "Volume", "مستوى الصوت"),
    CUSTOM_ACTION(0x05, "Custom action", "إجراء مخصص");

    companion object {
        fun fromWire(value: Int): PinchHoldPreset =
            entries.firstOrNull { it.wireValue.toInt() == value } ?: SWITCH_NOISE_CONTROLS
    }
}

enum class FitTestResult(val labelEn: String, val labelAr: String) {
    NONE("Not tested", "لم يُختبر"),
    TESTING("Testing…", "جارٍ الاختبار…"),
    GOOD_FIT("Good fit", "ملاءمة جيدة"),
    POOR_FIT("Adjust earbud", "عدّل وضعية السماعة")
}

data class ProtocolLogEntry(
    val timestampMs: Long,
    val direction: String, // "TX" or "RX"
    val msgIdHex: String,
    val hex: String
)

data class BudsState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val deviceName: String = "Galaxy Buds4 Pro",
    val macAddress: String = "",
    val batteryLeft: Int = -1,
    val batteryRight: Int = -1,
    val batteryCase: Int = -1,
    val chargingLeft: Boolean = false,
    val chargingRight: Boolean = false,
    val chargingCase: Boolean = false,
    val wearLeft: WearState = WearState.UNKNOWN,
    val wearRight: WearState = WearState.UNKNOWN,
    val noiseControlMode: NoiseControlMode = NoiseControlMode.OFF,
    val ancLevel: Int = 4, // 0..4 (5 steps)
    val ambientLevel: Int = 2, // 0..4 (5 steps)
    val adaptiveResponseLevel: Int = 2,
    val voiceDetectEnabled: Boolean = false,
    val voiceDetectTimeoutSec: Int = 10,
    val sirenDetectEnabled: Boolean = false,
    val ancWithOneEarbud: Boolean = false,
    val mediaControlsEnabled: Boolean = true,
    val pinchHoldLeftEnabled: Boolean = true,
    val pinchHoldRightEnabled: Boolean = true,
    val pinchHoldLeft: PinchHoldPreset = PinchHoldPreset.SWITCH_NOISE_CONTROLS,
    val pinchHoldRight: PinchHoldPreset = PinchHoldPreset.VOICE_ASSISTANT,
    val headGestureEnabled: Boolean = false,
    val headGestureMode: Int = 0,
    val headGestureRegistered: Boolean = true,
    val lastHeadGesturePositive: Boolean? = null,
    val lastHeadGestureTimestamp: Long = 0L,
    val builtInVoiceCommandsEnabled: Boolean = true,
    val voiceCommandLanguage: String = "العربية (الفصحى)",
    val eqPreset: EqualizerPreset = EqualizerPreset.BALANCED,
    val customEqBands: List<Int> = List(9) { 0 }, // -10..+10 dB across 63Hz..16kHz
    val adjustSoundToFit: Boolean = true,
    val boostDialogue: Boolean = false,
    val loudnessNormalization: Boolean = false,
    val audio360Enabled: Boolean = false,
    val headTrackingEnabled: Boolean = false,
    val gamingModeEnabled: Boolean = false,
    val sidetoneEnabled: Boolean = false,
    val inEarCallRouting: Boolean = true,
    val superClearCallEnabled: Boolean = false,
    val pauseMediaWhenRemoved: Boolean = true,
    val seamlessConnection: Boolean = true,
    val neckStretchEnabled: Boolean = false,
    val hearingEnhancementsEnabled: Boolean = false,
    val soundBalance: Int = 0, // -16..+16
    val fitTestLeft: FitTestResult = FitTestResult.NONE,
    val fitTestRight: FitTestResult = FitTestResult.NONE,
    val findMyBudsActive: Boolean = false,
    val findMyBudsMuteLeft: Boolean = false,
    val findMyBudsMuteRight: Boolean = false,
    val firmwareVersion: String = "—",
    val leftSerial: String = "—",
    val rightSerial: String = "—",
    val caseSerial: String = "—",
    val protocolLogs: List<ProtocolLogEntry> = emptyList()
) {
    val isConnected: Boolean get() = connectionState == ConnectionState.CONNECTED
    val isAnyBudInEar: Boolean get() = wearLeft == WearState.IN_EAR || wearRight == WearState.IN_EAR
}

sealed class BudsEvent {
    data class HeadGesture(val positive: Boolean) : BudsEvent()
    data class TouchAndHoldCustom(val side: Int, val stateOption: Int) : BudsEvent()
    data object ExtendedStatusNeedsAck : BudsEvent()
}
