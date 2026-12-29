package com.abood.buds4pro.protocol

/**
 * Verified Samsung Galaxy Buds4 Pro RFCOMM message IDs and UUIDs
 * observed from official Galaxy Buds4 Pro protocol frames.
 */
object BudsMsgIds {
    const val RFCOMM_UUID_BUDS4 = "B4A9D6A0-B2E3-4E40-976D-A69F167EA895"
    const val RFCOMM_UUID_LEGACY = "2E73A4AD-332D-41FC-90E2-16BEF06523F2"
    const val RFCOMM_UUID_SPP = "00001101-0000-1000-8000-00805F9B34FB"

    const val SOM: Byte = 0xFD.toByte()
    const val EOM: Byte = 0xDD.toByte()

    // Core Status & Info
    const val DEBUG_VERSION: Byte = 0x22
    const val FEATURE_INFO: Byte = 0x26
    const val DEBUG_SERIAL_NUMBER: Byte = 0x29
    const val STATUS_UPDATED: Byte = 0x60
    const val EXTENDED_STATUS_UPDATED: Byte = 0x61
    const val CRADLE_SERIAL_NUMBER: Byte = 0x68
    const val MANAGER_INFO: Byte = 0x88.toByte()
    const val MULTIPOINT_INFO: Byte = 0x76

    // Noise Control & Ambient
    const val NOISE_CONTROLS_UPDATE: Byte = 0x77
    const val NOISE_CONTROLS: Byte = 0x78
    const val SET_AMBIENT_MODE: Byte = 0x80.toByte()
    const val NOISE_REDUCTION_LEVEL: Byte = 0x83.toByte()
    const val AMBIENT_SOUND_LEVEL: Byte = 0x84.toByte()
    const val SET_NOISE_REDUCTION: Byte = 0x98.toByte()
    const val ADAPTIVE_RESPONSE_LEVEL: Byte = 0x49
    const val DETECT_CONVERSATIONS: Byte = 0x7A
    const val DETECT_CONVERSATIONS_DURATION: Byte = 0x7B
    const val SET_SIREN_DETECT: Byte = 0xDE.toByte()
    const val SET_ANC_WITH_ONE_EARBUD: Byte = 0x6F

    // Touch, Pinch & Head Gestures
    const val LOCK_TOUCHPAD: Byte = 0x90.toByte()
    const val SET_TOUCHPAD_OPTION: Byte = 0x92.toByte()
    const val TOUCH_AND_HOLD_EVENT: Byte = 0x93.toByte()
    const val HEAD_GESTURE: Byte = 0xE7.toByte()

    // Voice Commands & Wake-Up
    const val SET_HOT_COMMAND: Byte = 0x64
    const val SET_VOICE_WAKE_UP: Byte = 0x97.toByte()

    // Sound Quality, EQ, Calls & Accessibility
    const val EXTRA_CLEAR_SOUND_CALL: Byte = 0x48
    const val SET_BOOST_LOUDNESS: Byte = 0x6A
    const val PAUSE_MEDIA_WHEN_ONE_REMOVED: Byte = 0x6C
    const val IN_EAR_CALL_ROUTING: Byte = 0x6E
    const val CUSTOMIZE_SOUND: Byte = 0x82.toByte()
    const val EQUALIZER: Byte = 0x86.toByte()
    const val GAME_MODE: Byte = 0x87.toByte()
    const val PAUSE_MEDIA_EXT: Byte = 0x8A.toByte()
    const val SET_SIDETONE: Byte = 0x8B.toByte()
    const val HEARING_ENHANCEMENTS: Byte = 0x8F.toByte()
    const val FIT_TEST_RESULT: Byte = 0x9E.toByte()
    const val FIND_MY_EARBUDS_START: Byte = 0xA0.toByte()
    const val FIND_MY_EARBUDS_STOP: Byte = 0xA1.toByte()
    const val MUTE_EARBUD: Byte = 0xA2.toByte()
    const val SEAMLESS_CONNECTION: Byte = 0xAF.toByte()
    const val SET_HA_WDRC: Byte = 0xB8.toByte()
    const val NECK_STRETCH: Byte = 0xC9.toByte()
    const val ADAPTIVE_EQ_CONTROL: Byte = 0xDA.toByte()
    const val SET_CUSTOM_EQUALIZER: Byte = 0x85.toByte()
}
