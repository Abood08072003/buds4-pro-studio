package com.abood.buds4pro.telemetry

import com.abood.buds4pro.data.AudioRouteTarget

enum class WearPlacement(val wireValue: Int, val labelEn: String, val labelAr: String) {
    UNKNOWN(0, "Unknown", "غير معروف"),
    IN_EAR(1, "In ear", "داخل الأذن"),
    OUTSIDE(2, "Outside", "خارج الأذن"),
    IN_CASE(3, "In case", "داخل العلبة");

    companion object {
        fun fromSmep(value: Int): WearPlacement = when (value) {
            1 -> IN_EAR
            2 -> OUTSIDE
            3, 4 -> IN_CASE
            else -> UNKNOWN
        }
    }
}

enum class NoiseModeSnapshot(val wireValue: Int, val labelEn: String, val labelAr: String) {
    OFF(0, "Off", "إيقاف"),
    ANC(1, "Active noise canceling", "إلغاء الضوضاء النشط"),
    AMBIENT(2, "Ambient sound", "الصوت المحيطي"),
    ADAPTIVE(3, "Adaptive", "تكيفي"),
    UNKNOWN(-1, "Unknown", "غير معروف");

    companion object {
        fun fromSmep(value: Int): NoiseModeSnapshot = when (value) {
            0 -> OFF
            1 -> ANC
            2 -> AMBIENT
            3 -> ADAPTIVE
            else -> UNKNOWN
        }
    }
}

enum class TelemetrySource(val labelEn: String, val labelAr: String) {
    NONE("Disconnected", "غير متصل"),
    SMEP_METADATA("Samsung SMEP (Live)", "Samsung SMEP (مباشر)"),
    SMEP_SHIZUKU("Samsung SMEP (Shizuku)", "Samsung SMEP (Shizuku)"),
    HFP_FALLBACK("Bluetooth Basic", "بلوتوث أساسي")
}

data class BudsTelemetryState(
    val isConnected: Boolean = false,
    val deviceName: String = "Galaxy Buds4 Pro",
    val macAddress: String = "",
    val modelName: String = "SM-R640",
    val firmwareVersion: String = "",
    val batteryLeft: Int = -1,
    val batteryRight: Int = -1,
    val batteryCase: Int = -1,
    val wearLeft: WearPlacement = WearPlacement.UNKNOWN,
    val wearRight: WearPlacement = WearPlacement.UNKNOWN,
    val noiseMode: NoiseModeSnapshot = NoiseModeSnapshot.UNKNOWN,
    val activeCodec: String = "SSC • 24-bit • 48.0 kHz",
    val currentRoute: AudioRouteTarget = AudioRouteTarget.EARBUDS,
    val source: TelemetrySource = TelemetrySource.NONE,
    val lastUpdatedMs: Long = 0L
) {
    val isAnyInEar: Boolean
        get() = wearLeft == WearPlacement.IN_EAR || wearRight == WearPlacement.IN_EAR

    val isBothInEar: Boolean
        get() = wearLeft == WearPlacement.IN_EAR && wearRight == WearPlacement.IN_EAR

    val hasValidWearState: Boolean
        get() = wearLeft != WearPlacement.UNKNOWN || wearRight != WearPlacement.UNKNOWN

    val isAnyOutsideCase: Boolean
        get() = wearLeft == WearPlacement.OUTSIDE || wearRight == WearPlacement.OUTSIDE

    val combinedBatteryPercent: Int
        get() = when {
            batteryLeft in 0..100 && batteryRight in 0..100 -> minOf(batteryLeft, batteryRight)
            batteryLeft in 0..100 -> batteryLeft
            batteryRight in 0..100 -> batteryRight
            else -> -1
        }

    val leftRightDelta: Int
        get() = if (batteryLeft in 0..100 && batteryRight in 0..100) {
            kotlin.math.abs(batteryLeft - batteryRight)
        } else {
            0
        }
}
