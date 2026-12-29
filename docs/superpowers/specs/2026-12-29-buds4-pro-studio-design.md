# Buds4 Pro Studio — Full Design Specification

**Date:** 2026-12-29
**Launcher Name:** `Buds4 Pro`
**Package ID:** `com.abood.buds4pro`
**GitHub Repository:** `https://github.com/Abood08072003/buds4-pro-studio` (Public, MIT License)
**Target Primary Device:** Samsung Galaxy S21 Ultra (`SM-G998U`, One UI 7.0 / Android 15) paired with **Samsung Galaxy Buds4 Pro** (`8C:A3:EC:12:F3:FA`) — and compatible with any Android 11+ (API 30–35) phone.

---

## 1. Intent & Why

Samsung's official `Buds Unite Manager` (`com.samsung.accessory.budsunitemgr`) artificially hides or limits Galaxy Buds4 Pro capabilities on older Samsung phones like the Galaxy S21 Ultra (One UI 7.0), including:
- **Head Gestures** (`MSG_ID_HEAD_GESTURE` / `0xE7`), which the earbuds firmware natively supports over RFCOMM but Samsung gates behind `isSupportUI8` / One UI 8.5.
- **Quick Panel / System Integration** (One UI 8.0 / 8.5 native controls).
- **Full Touch/Pinch Remapping** (Samsung restricts Single/Double/Triple pinch and Swipe to fixed media actions, and limits Pinch & Hold to a small preset list).
- **Custom Direct Voice Commands** (Samsung's on-bud DSP keyword engine only supports 8 fixed commands; users cannot add custom Arabic or English voice commands).

The user wants a **standalone, open-source Android app** whose UI is **visually indistinguishable from the official One UI 7 Galaxy Buds4 Pro interface**, includes **every official control & screen**, unlocks **every firmware-supported hidden capability**, adds **full touch remapping + smart in-ear custom voice commands**, preserves the official Samsung app (with a 1-tap Shizuku/ADB pause/restore toggle to avoid RFCOMM conflicts), and ships as a clean **Public GitHub Release APK**.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
1. **Pixel-Authentic One UI 7 UI (Jetpack Compose):**
   - Pure OLED dark background (`#010101`), One UI 7 dark card surfaces (`#17171A`, `26.dp` corner radius), light theme (`#F1F1F3` background, `#FCFCFF` cards), One UI 7 accent blue (`#3E91FF`), One UI switches, collapsing large header (`"Abdulrahman Sultan's Buds4 Pro"` or connected device name), circular 4-button Noise Control bar (`Off | Ambient sound | Adaptive | Active noise canceling`), and clean original vector/Canvas Buds4 Pro hero render with radial glow.
   - Full **English & Arabic (RTL)** support matching One UI typography and spacing.
2. **100% Real Buds4 Pro RFCOMM Protocol Engine:**
   - Direct standard Android Bluetooth RFCOMM socket to UUID `B4A9D6A0-B2E3-4E40-976D-A69F167EA895` (with fallback to `2E73A4AD-332D-41FC-90E2-16BEF06523F2` / standard SPP `00001101-...` for diagnostics).
   - Verified `0xFD` SOM / 16-bit LE header (10-bit length + response/fragment flags) / 1-byte `msgId` / payload / CRC16-CCITT (init `0x0000`, poly `0x1021`, LE) / `0xDD` EOM framing.
   - Live real-time state sync: Left/Right/Case battery %, wear status (in-ear / out-of-ear / in-case), noise control mode, ANC & Ambient intensity sliders, equalizer preset + 9-band custom EQ, Voice/Siren Detect, Gaming Mode, 360 Audio / Head Tracking, Side-tone, Fit Test, Neck Stretch, Find My Earbuds (Ring L/R), and **Head Gestures (`0xE7`)**.
3. **Complete Feature Parity with Official `budsunitemgr` Screens:**
   - Home Screen (Hero render, L/R/Case battery, Noise Controls 4-mode selector, ANC & Ambient level sliders, Auto switch to ambient sound, Media controls card, Pinch & hold controls Left/Right, Call controls, Head gestures card, Voice controls / Voice commands, Sound quality and effects, Earbud fit test, Accessibility / Hearing enhancements, Advanced features / Labs / Gaming mode, Find My Earbuds, About earbuds + Live Audio Codec diagnostic pill showing `SSC 24-bit/48kHz`).
4. **Power-User Upgrades Seamlessly Integrated into the Official UI:**
   - **Unlocked Native Head Gestures (`0xE7`):** Verified in `budsunitemgr` (`r9.B` & `ir4`): sending `0xE7` (1-byte bitfield: bit0=active, bit1=mode, bit2=registration) arms the earbuds' hardware IMU gesture detector, and the buds emit `0xE7` (`0` = Positive/Nod, `1` = Negative/Shake) directly over RFCOMM without blindly triggering HFP. `HeadGestureActionHandler` handles cellular calls (`TelecomManager`), VoIP calls like WhatsApp/Telegram & Clock alarms (`NotificationListenerService` notification actions), interactive Nod/Shake tutorial, and custom triggers.
   - **Full Touch & Pinch Control Engine:**
     - **Pinch & Hold (Left/Right):** Verified in `budsunitemgr` (`0x92` `SET_TOUCHPAD_OPTION` + `0x93` `TOUCHPAD_OTHER_OPTION`): setting a bud to Custom emits a raw RFCOMM `0x93` event straight to our app — **zero `ROLE_ASSISTANT` / Bixby / Gemini hijacking**.
     - **Single / Double / Triple Pinch & Swipe:** Remappable inside `Media controls` via optional `TouchRemapAccessibilityService` + `MediaSession` key interception (when set to `Default`, passes through untouched).
   - **Smart In-Ear Custom Voice Commands (Zero Audio Ducking):** Embedded natively inside the exact One UI `Voice commands` screen alongside Samsung's built-in on-bud `0x64` toggle & fixed commands. Lets users **add, edit, delete, and test custom Arabic/English phrases** mapped to any earbud/phone action. Uses **`AudioRecord` (`VOICE_RECOGNITION` on the phone mic — ZERO `requestAudioFocus`, ZERO Bluetooth HFP/SCO switch)** so `SSC 24-bit/48kHz` music plays at **100% volume with zero ducking or interruption**, active strictly while at least one earbud is worn in-ear (gated by live RFCOMM wear state, paused during calls). Runs local VAD + lightweight on-device offline recognizer (downloadable Sherpa-ONNX Arabic/English tiny model or on-device speech matching) so both Arabic and English custom phrases work smoothly over playing music.
   - **Dynamic Hardware-Aware Capability Gating:** Features requiring newer Bluetooth hardware/HAL (`24-bit/96kHz SSC-UHQ`, `LE Audio / Auracast`, `Super Clear Call 16kHz SWB`) are **dynamically detected at runtime** (checking `BluetoothAdapter.isLeAudioSupported()`, device model/One UI capability, and Shizuku `dumpsys bluetooth_manager` codec info). On Galaxy S21 Ultra (BT 5.2 / One UI 7), they appear visibly disabled with a clear hardware explanation; on a supported Galaxy S23+/S24+/S25+/S26+ device, **they automatically unlock and function**.
   - **System Integration (Official Samsung Experience + One UI 8.5 Replacement):** Quick Settings Tile (1-tap ANC/Ambient/Adaptive/Off + live battery), One UI 7 Home Screen Widget, and **Case-Open & Connect Pop-up Overlay** (hardware-filtered low-power BLE scan for Samsung `0x0075` manufacturer packets + Bluetooth ACL connect trigger, rendered via `WindowManager` overlay with `SYSTEM_ALERT_WINDOW`, plus a toggle to avoid colliding with Samsung Nearby Device Scanning).
   - **Official App Coexistence Manager:** Inside `App settings`, a clean 1-tap toggle to **Pause/Freeze** or **Restore** `com.samsung.accessory.budsunitemgr` via Shizuku (`pm disable-user` / `pm enable`) so there is never an RFCOMM socket clash, without uninstalling Samsung's app.

### Non-Goals (Hardware / OS Impossibilities on S21 Ultra — Auto-Unlocked on Supported Devices)
- **24-bit / 96kHz SSC-UHQ on BT 5.2 / S21 Ultra:** Blocked by S21 Ultra's Bluetooth HAL & radio (capped at `24-bit / 48kHz`); dynamically enabled when running on S23+ / supported HAL.
- **LE Audio / Auracast on BT 5.2 / S21 Ultra:** Blocked by S21 Ultra's Bluetooth 5.2 hardware; dynamically enabled when `BluetoothAdapter.isLeAudioSupported()` reports supported.
- **Flashing custom firmware or modifying Samsung's signed `.bin` on-bud DSP keyword files:** Unsafe and cryptographically signed by Samsung.
- **Copying copyrighted Samsung binary images/animations into the public repo:** All icons, earbud renders, and gesture illustrations will be cleanly authored original Compose Vectors/Canvas art.

### Anti-Goals (What Would Make This a Failure)
- Looking like a generic Material 3 purple app instead of One UI 7.
- Fake/mock toggles that don't actually send/receive RFCOMM frames to the real Buds4 Pro (`8C:A3:EC:12:F3:FA`).
- Battery drain from continuous microphone listening when the earbuds are NOT worn in-ear.
- Breaking or deleting Samsung's official Galaxy Wearable / Buds Unite Manager.
- Publishing uncompiled code or failing to produce a verified, installable signed APK + GitHub Release.

---

## 3. Architectural Approaches Considered

| Approach | Description | Trade-offs | Decision |
| :--- | :--- | :--- | :--- |
| **1. Native Kotlin + Jetpack Compose + Direct RFCOMM + Smart Services** | Clean-room MIT Android app communicating directly over `B4A9D6A0-...` RFCOMM, One UI 7 Compose UI, Accessibility/MediaButton touch interceptor, In-Ear gated SpeechRecognizer, QS Tile + Widget + Shizuku coexistence toggle. | Requires full Android SDK/Gradle build setup; delivers 100% real hardware control, unlocks Head Gestures, indistinguishable One UI 7 UX, safe for Public GitHub Release. | **Selected (Approved by User)** |
| **2. Companion Wrapper alongside `budsunitemgr`** | No direct RFCOMM; only intercepts media buttons & adds widgets. | Cannot unlock Head Gestures, ANC/EQ/Fit Test, or read battery/wear state (Samsung providers are `SIGNATURE`-protected). | Rejected |
| **3. Binary-Patching Official `budsunitemgr.apk`** | Decompile/patch `isSupportUI8` and re-sign Samsung's APK. | Breaks Samsung signature & Wearable integration; cannot legally publish patched proprietary APK on Public GitHub. | Rejected |

---

## 4. Technical Architecture & Module Breakdown

```
app/src/main/java/com/abood/buds4pro/
├── BudsApplication.kt                 # Singleton DI container & NotificationChannels
├── protocol/
│   ├── BudsCrc16.kt                   # Verified CRC16-CCITT (init=0x0000, poly=0x1021, LE)
│   ├── BudsPacket.kt                  # 0xFD SOM / 16-bit LE hdr / msgId / payload / CRC / 0xDD EOM
│   ├── BudsMsgIds.kt                  # Verified Buds4 Pro hex IDs (0x60, 0x61, 0x78, 0x83, 0x84, 0x86, 0x87, 0x90, 0x92, 0xE7, 0x64, 0x7A, 0xDE, 0x8B, 0x6F, 0x6C, 0xAF, 0xDA, 0xC9, 0x9E, 0xA0, 0xA1, 0x6A, 0x8F, 0x82)
│   ├── BudsState.kt                   # Immutable StateFlow model for all live earbud telemetry & settings
│   ├── BudsProtocolParser.kt          # Parses ExtendedStatus, StatusUpdate, HeadGesture, Touch, FitTest, NoiseControl frames
│   ├── BudsProtocolEncoder.kt         # Builds exact Buds4 Pro command frames
│   └── BudsRfcommClient.kt            # Coroutine RFCOMM socket client (UUID B4A9D6A0-...) with auto-reconnect & thread-safe write queue
├── service/
│   ├── BudsForegroundService.kt       # Persistent low-priority connection manager + wear-state watcher + BLE 0x0075 case-open filter + Shizuku codec reader
│   ├── TouchRemapAccessibilityService.kt # Optional AccessibilityService intercepting Media/AVRCP key events (Single/Double/Triple pinch & volume swipe)
│   ├── BudsNotificationListenerService.kt # Handles VoIP call answer/decline (WhatsApp/Telegram) & Clock alarm dismiss for Head Gestures + Read Notifications Aloud
│   ├── SmartVoiceCommandEngine.kt     # Zero-ducking raw AudioRecord (no AudioFocus, no SCO) + local VAD + offline Sherpa-ONNX/fuzzy Arabic+English phrase matcher active strictly while in-ear
│   ├── HeadGestureActionHandler.kt    # Handles RFCOMM 0xE7 nod/shake events (cellular calls via TelecomManager, VoIP/alarms via NotificationListener, custom actions)
│   ├── BudsActionExecutor.kt          # Unified action runner (RFCOMM commands, TTS battery announce, launch app, media, flashlight, Gaming Mode, ANC cycle)
│   ├── BudsQuickSettingsTile.kt       # Android TileService (1-tap ANC/Ambient/Adaptive/Off + live battery subtitle)
│   ├── DeviceCapabilityDetector.kt    # Runtime check for BT 5.3+/LE Audio/Auracast/SSC-UHQ support (auto-unlocks on S23+/supported devices, explains cleanly on S21 Ultra)
│   └── OfficialAppCoexistence.kt      # Shizuku / rish helper to freeze (`pm disable-user`) or restore (`pm enable`) com.samsung.accessory.budsunitemgr safely
├── data/
│   ├── BudsPreferencesRepository.kt   # DataStore/SharedPreferences for custom touch maps, custom voice commands (JSON), theme, pop-up & automation rules
│   └── CustomModels.kt                # CustomTouchRule, CustomVoiceCommand, BudsAction sealed hierarchy
├── widget/
│   └── BudsControlWidgetProvider.kt   # One UI 7 styled Home Screen widget (L/R/Case battery + 4-mode noise control bar)
└── ui/
    ├── theme/
    │   └── OneUiTheme.kt              # Exact One UI 7 Dark (#010101 / #17171A / #3E91FF) & Light (#F1F1F3 / #FCFCFF) tokens & typography
    ├── components/
    │   ├── OneUiComponents.kt         # Collapsing OneUiHeader, OneUiCard, OneUiSwitchRow, OneUiNavRow, OneUiSliderRow, OneUiDivider
    │   ├── Buds4ProArtwork.kt         # Original high-craft Compose Canvas render of Galaxy Buds4 Pro (brushed metallic stems, radial glow, animated pinch guide, head nod/shake guide)
    │   └── NoiseControlBar.kt         # Pixel-accurate 4-circle selector (Off / Ambient / Adaptive / ANC) with active white/blue halo & connecting bar
    ├── screens/
    │   ├── HomeScreen.kt              # Exact match to official Buds4 Pro main screen + live codec pill + quick unlock cards
    │   ├── NoiseControlDetailScreen.kt # ANC/Ambient intensity sliders + Auto switch to ambient sound (Voice detect + Siren detect) + One-earbud ANC
    │   ├── MediaControlsScreen.kt     # Official Media controls UI + expandable Full Custom Touch Remapper (Single/Double/Triple/Swipe)
    │   ├── PinchAndHoldScreen.kt      # Left & Right Pinch & Hold official options + Custom Actions + App Picker
    │   ├── HeadGesturesScreen.kt      # Unlocked Head Gestures toggle + Call/Alarm/Assistant mapping + interactive Nod/Shake live test
    │   ├── VoiceCommandsScreen.kt     # Exact official Voice commands screen (On/Off, Language, Built-in Arabic/English commands) + Custom Voice Commands manager (Add/Edit/Delete + Smart In-Ear toggle)
    │   ├── SoundQualityScreen.kt      # Equalizer presets + 9-Band Custom EQ + 360 Audio & Head Tracking + Adjust sound to fit + Boost dialogue + Loudness normalization + Codec diagnostic
    │   ├── CallControlsScreen.kt      # Ambient during calls (Sidetone) + In-ear call routing + Super clear call flag + Pinch call controls
    │   ├── AccessibilityScreen.kt     # Hearing enhancements + Left/Right balance + Amplify ambient sound + Neck stretch reminder
    │   ├── AdvancedFeaturesScreen.kt  # Gaming Mode + In-ear detection (pause on remove) + Seamless connection + Earbud fit test + Find My Earbuds (Ring L/R)
    │   ├── AppSettingsScreen.kt       # Official app freeze/restore toggle (Shizuku), Accessibility & Voice permissions status, Pop-up toggle, Protocol Inspector (raw hex monitor), About Buds4 Pro
    │   └── PopupOverlayActivity.kt    # Translucent One UI 7 bottom sheet pop-up when earbuds connect
    └── MainActivity.kt                # Single-activity Compose NavHost with One UI slide transitions & runtime permission flow
```

---

## 5. Key Data Flows & Edge-Case Handling

1. **RFCOMM Connection & Conflict Prevention:**
   - On launch or Bluetooth ACL connect for a paired Galaxy Buds device (matching name containing `Buds4` or advertised UUID `B4A9D6A0-...`), `BudsForegroundService` opens the RFCOMM socket and sends an initial status query (`0x60` / `0x61`).
   - If `com.samsung.accessory.budsunitemgr` currently holds the RFCOMM socket and `socket.connect()` throws `IOException`, the UI displays a clear non-intrusive One UI banner offering a 1-tap **"Pause Official Plugin (Shizuku)"** action (or manual Bluetooth reconnect guidance if Shizuku isn't granted) and retries automatically.
2. **Smart In-Ear Custom Voice Commands (Zero Audio Ducking over Playing Music):**
   - `SmartVoiceCommandEngine` subscribes to `BudsState.wearState` (left/right in-ear flags from RFCOMM) and `AudioManager.mode`.
   - Runs **ONLY** when: `customVoiceEnabled == true` AND `(leftInEar || rightInEar)` AND `not in active phone call`.
   - Captures audio via **raw `AudioRecord` (`VOICE_RECOGNITION`) on the phone microphone** with **ZERO `requestAudioFocus()` and ZERO Bluetooth SCO/HFP switch**, so Spotify/YouTube/Apple Music keeps playing at **100% volume in 24-bit/48kHz SSC with zero ducking, zero pause, and zero Android beep chimes**.
   - Applies lightweight RMS/ZCR Voice Activity Detection (VAD) and feeds spoken segments to a local on-device offline recognizer (downloadable tiny Sherpa-ONNX / Vosk Arabic+English model, plus instant MFCC/template matching for custom recorded commands as zero-download fallback!) with normalized fuzzy Arabic matching (`أ/إ/آ -> ا`, `ة -> ه`, stripping diacritics).
   - Releases `AudioRecord` immediately when earbuds leave the ears or enter the case.
3. **Full Touch Remapping:**
   - **Pinch & Hold (Left/Right):** Configured natively on firmware via `0x92` (`SET_TOUCHPAD_OPTION`). Selecting "Custom Action" triggers raw RFCOMM `0x93` (`TOUCHPAD_OTHER_OPTION`) straight to our app with zero `ROLE_ASSISTANT` / Bixby / Gemini hijacking.
   - **Single / Double / Triple Pinch & Swipe:** Intercepted cleanly when `TouchRemapAccessibilityService` / `MediaSession` remapping is enabled; if set to `Default`, passes through untouched with zero latency.
4. **Case-Open & Connect Pop-up (Official Samsung Experience):**
   - Uses hardware-filtered `SCAN_MODE_LOW_POWER` BLE scanning strictly for Samsung manufacturer ID `0x0075` (matching the paired Buds4 Pro address/device model) AND Bluetooth ACL connect events to display a smooth One UI 7 bottom-sheet overlay (`WindowManager` via `SYSTEM_ALERT_WINDOW`) showing live Buds4 Pro artwork, L/R/Case battery, and quick ANC toggles. Includes an App Settings switch so users can disable it if using Samsung's native Nearby Device pop-up.
5. **Protocol Safety & Transparency:**
   - Includes a **Live Protocol Diagnostics** screen (hidden cleanly under `About > Protocol Inspector`) showing exact TX/RX hex frames and CRC verification so any newly observed Buds4 Pro firmware response byte can be verified live on your actual Buds4 Pro (`8C:A3:EC:12:F3:FA`).

---

## 6. Build, Verification & GitHub Release Plan

1. **Toolchain Setup on Android ARM64:**
   - Install `openjdk-17` and `gradle` / `aapt2` via `pkg`, plus minimal Android SDK (`platforms;android-35`, `build-tools;35.0.0`) via `android-cli` / `sdkmanager` (with ARM64-compatible `aapt2` override in `gradle.properties` so Gradle compiles natively on Android ARM64 without x86 emulation!).
2. **Automated Tests + On-Device Real Hardware Verification:**
   - Unit tests (`./gradlew testDebugUnitTest`) covering `BudsCrc16`, `BudsPacket` round-trip framing/unframing, `BudsProtocolParser`, `BudsProtocolEncoder` (including `0xE7` Head Gestures & `0x78` Noise Controls), and Arabic fuzzy voice command normalization.
   - Build signed release APK (`./gradlew assembleRelease`), install on the Galaxy S21 Ultra via `rish -c "pm install -r ..."`, launch on **Virtual Display** and real device, verify live RFCOMM connection to `8C:A3:EC:12:F3:FA`, verify real battery/ANC/EQ/Head Gesture packet exchange, and capture UI verification screenshots.
3. **GitHub Public Repo & Release:**
   - Initialize git repo, add MIT `LICENSE` and rich bilingual `README.md` (with architecture & feature matrix), create public repo `Abood08072003/buds4-pro-studio`, push `main`, tag `v1.0.0`, and publish a GitHub Release attaching the signed `Buds4ProStudio-v1.0.0.apk`.

---

## 7. Open Items Left to the Builder
- Exact Gradle/AGP/Compose BOM versions compatible with `openjdk-17` on ARM64 Linux (`AGP 8.7.x`, `Kotlin 2.0.21`, `Compose BOM 2024.12.01`, `compileSdk 35`, `minSdk 30`).
- Exact byte offsets inside `0x60`/`0x61` Extended Status for Buds4 Pro (to be verified directly from `budsunitemgr.apk` `r9.B` bytecode during Phase 1 of implementation and tested live against the user's Buds4 Pro).
- Zero-ducking continuous voice architecture: raw `AudioRecord` (`VOICE_RECOGNITION`, no `AudioFocus`, no Bluetooth SCO) + lightweight energy/ZCR VAD + local acoustic DTW/MFCC voice-sample enrollment (works immediately offline for ANY Arabic/English custom phrase with 0 MB downloads and 0 audio ducking!) plus optional on-device Sherpa-ONNX text-phrase model download for typed phrases without recording.
