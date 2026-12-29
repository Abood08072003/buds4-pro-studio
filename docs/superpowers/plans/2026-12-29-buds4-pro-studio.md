# Buds4 Pro Studio Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a pixel-authentic One UI 7 open-source Android app (`Buds4 Pro`, `com.abood.buds4pro`) that speaks Galaxy Buds4 Pro's native Bluetooth RFCOMM protocol (`B4A9D6A0-B2E3-4E40-976D-A69F167EA895`), replicates every official screen, unlocks firmware-level Head Gestures (`0xE7`), adds full touch/pinch remapping (`0x92`/`0x93` + Accessibility) and zero-ducking in-ear custom voice commands (`AudioRecord` + MFCC/DTW), supports Shizuku coexistence with `com.samsung.accessory.budsunitemgr`, and ships as a signed GitHub Release APK (`Abood08072003/buds4-pro-studio`).

**Architecture:** Single-module Android Kotlin + Jetpack Compose app (`compileSdk 35`, `minSdk 30`) structured into cleanly decoupled `protocol/`, `data/`, `service/`, `widget/`, and `ui/` layers. A persistent `BudsForegroundService` owns the single RFCOMM connection, wear-state gating, BLE `0x0075` case-open pop-up detection, and zero-ducking voice listener, publishing an immutable `StateFlow<BudsState>` consumed by Compose screens, Quick Settings Tile, and Home Widget.

**Tech Stack:** Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Jetpack Compose BOM 2024.12.01, Material 3, Coroutines, Navigation Compose, Android Bluetooth Classic RFCOMM + BLE ScanFilter, `AudioRecord`, `AccessibilityService`, `NotificationListenerService`, `TileService`, Shizuku/rish CLI bridge, JUnit 4 + Kotlin Test.

**Spec:** `/data/user/0/com.agy/files/.gemini/antigravity-app/scratch/buds4-pro-studio/docs/superpowers/specs/2026-12-29-buds4-pro-studio-design.md`

## Global Constraints

- Launcher label MUST be `Buds4 Pro`; package ID MUST be `com.abood.buds4pro`; repository MUST be `Public` MIT at `https://github.com/Abood08072003/buds4-pro-studio`.
- UI MUST match One UI 7 Dark OLED (`#010101` background, `#17171A` cards with `26.dp` corners, `#3E91FF` accent) and Light (`#F1F1F3` / `#FCFCFF`) with full English and Arabic (`values-ar`) RTL support.
- Zero copyrighted Samsung binary assets in the public repo — all Buds4 Pro artwork, icons, and gesture animations MUST be original Jetpack Compose Canvas/Vector drawings.
- RFCOMM socket MUST connect to `B4A9D6A0-B2E3-4E40-976D-A69F167EA895` using `0xFD` SOM / 16-bit LE header / `msgId` / payload / CRC16-CCITT (`init=0x0000`, `poly=0x1021`, LE) / `0xDD` EOM.
- Custom Voice Commands MUST use raw `AudioRecord` (`VOICE_RECOGNITION`) with ZERO `requestAudioFocus()` and ZERO Bluetooth SCO switching so `SSC 24-bit/48kHz` media never ducks or degrades, and MUST run strictly while at least one bud is worn in-ear and not in an active phone call.
- Hardware-gated features (`UHQ 96kHz`, `LE Audio / Auracast`, `16kHz SWB`) MUST be dynamically detected at runtime (disabled with clear hardware reason on S21 Ultra / BT 5.2, auto-unlocked on supported S23+ / BT 5.3+ hardware).
- **Auto Wear-Based Audio Routing (Toggleable):** When enabled, automatically routes media & call audio to **Galaxy Buds4 Pro** while worn (`leftInEar || rightInEar`) and switches audio back to the **Phone Speaker** when both earbuds are removed (`!leftInEar && !rightInEar`), using Android 12+ `AudioManager.setCommunicationDevice` + A2DP active-device/Media Output routing (with Shizuku fallback if needed for One UI 7 media routing).
- Never delete or modify `com.samsung.accessory.budsunitemgr`; only offer optional reversible Shizuku freeze (`pm disable-user`) and restore (`pm enable`).
- Build natively on Android ARM64 (`openjdk-17`, `gradle`, ARM64 `aapt2` override in `gradle.properties`).

## Review Focus

1. **Fragmented / noisy RFCOMM byte streams:** Partial packet reads across multiple `InputStream.read()` calls, leading garbage bytes before `0xFD`, or corrupted CRC bytes must resynchronize cleanly without crashing or desyncing subsequent packets. (Pinned in Task 2)
2. **Short/unexpected firmware payloads on `0x60`/`0x61` or `0xE7`:** Different Buds4 Pro firmware revisions may vary payload length; parsers must bounds-check before every `ByteBuffer.get()` and ignore unknown `msgId` values gracefully. (Pinned in Task 2)
3. **Zero-ducking voice matcher false positives in silence or background music:** `AcousticMatcher` must reject low-energy noise/silence frames and unrelated speech above the DTW distance threshold, and `SmartVoiceCommandEngine` must immediately stop recording when `wearState` leaves in-ear or `inCall == true`. (Pinned in Task 4)
4. **Arabic phrase normalization edge cases:** Diacritics (تشكيل), Hamza variants (`أ/إ/آ`), Ta Marbuta (`ة/ه`), and Alef Maksura (`ى/ي`) must normalize identically so custom commands match reliably. (Pinned in Task 3)
5. **Non-Shizuku & denied-permission graceful degradation:** If the user denies `SYSTEM_ALERT_WINDOW`, `RECORD_AUDIO`, Accessibility, NotificationListener, or doesn't grant Shizuku, the app must remain fully usable for all RFCOMM controls and clearly show permission cards instead of crashing. (Pinned in Tasks 3 & 5)

---

### Task 1: Android ARM64 Build Toolchain Setup & Project Scaffold

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `app/build.gradle.kts`
- Create: `app/proguard-rules.pro`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/abood/buds4pro/BudsApplication.kt`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values-ar/strings.xml`
- Create: `app/src/main/res/values/themes.xml`
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml`
- Create: `app/src/main/res/drawable/ic_launcher_background.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `app/src/main/res/xml/accessibility_service_config.xml`
- Create: `app/src/main/res/xml/buds_widget_info.xml`
- Create: `LICENSE` (MIT)
- Create: `.gitignore`

**Interfaces:**
- Produces: Compilable Gradle Android project (`com.abood.buds4pro`, `compileSdk 35`, `minSdk 30`, `targetSdk 35`) with Compose, Navigation, Coroutines, JUnit 4, and ARM64-compatible `aapt2` configured.

- [ ] **Step 1: Install ARM64 Android build dependencies (`openjdk-17`, `gradle`, `aapt2`, minimal Android SDK `platforms;android-35` & `build-tools;35.0.0`)**

Run `pkg update && pkg install openjdk-17 gradle aapt2` and install `platforms;android-35` + `build-tools;35.0.0` via `android-cli` (or Google commandlinetools) into `$HOME/android-sdk`, writing `local.properties` (`sdk.dir=...`) and `android.aapt2FromMavenOverride=$PREFIX/bin/aapt2` in `gradle.properties`.

- [ ] **Step 2: Verify Java, Gradle, AAPT2, and Android SDK platform-35 jar exist**

Run: `java -version && gradle -v && aapt2 version && ls "$HOME/android-sdk/platforms/android-35/android.jar"`
Expected: All four print valid versions and `android.jar` exists.

- [ ] **Step 3: Initialize Git repository and write Gradle build files, Manifest, XML configs, resources, and `BudsApplication.kt`**

Configure `app/build.gradle.kts` with Kotlin 2.0.21, Compose plugin, Compose BOM `2024.12.01`, `navigation-compose`, `material-icons-extended`, `kotlinx-coroutines-android`, `junit:junit:4.13.2`, and release signing keystore config (`keystore/release.jks` generated locally with `keytool`, excluded from git). Declare all required permissions (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE`, `VIBRATE`) and service/widget/tile components in `AndroidManifest.xml`.

- [ ] **Step 4: Run baseline Gradle build check**

Run: `gradle :app:testDebugUnitTest --no-daemon`
Expected: `BUILD SUCCESSFUL` with 0 errors.

- [ ] **Step 5: Commit scaffold**

```bash
git add .gitignore LICENSE settings.gradle.kts build.gradle.kts gradle.properties app/
git commit -m "chore: scaffold Buds4 Pro Studio Android Compose project"
```

---

### Task 2: Verified Galaxy Buds4 Pro RFCOMM Protocol Engine

**Files:**
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsCrc16.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsPacket.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsMsgIds.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsState.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsProtocolParser.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsProtocolEncoder.kt`
- Create: `app/src/main/java/com/abood/buds4pro/protocol/BudsRfcommClient.kt`
- Test: `app/src/test/java/com/abood/buds4pro/protocol/BudsProtocolTest.kt`

**Interfaces:**
- Produces:
  - `BudsCrc16.compute(data: ByteArray, offset: Int = 0, length: Int = data.size): Int`
  - `BudsPacket(msgId: Byte, payload: ByteArray, isResponse: Boolean = false, isFragment: Boolean = false)` with `toBytes(): ByteArray` and `BudsPacketStreamDecoder.feed(chunk: ByteArray): List<BudsPacket>`
  - `BudsState` immutable data class (connectionState, deviceName, macAddress, batteryLeft, batteryRight, batteryCase, wearLeft, wearRight, noiseControlMode, ancLevel, ambientLevel, adaptiveResponseLevel, voiceDetectEnabled, voiceDetectTimeoutSec, sirenDetectEnabled, ancWithOneEarbud, mediaControlsEnabled, pinchHoldLeft, pinchHoldRight, headGestureEnabled, headGestureMode, headGestureRegistered, lastHeadGestureEvent, builtInVoiceCommandsEnabled, eqPreset, customEqBands, adjustSoundToFit, boostDialogue, loudnessNormalization, audio360Enabled, headTrackingEnabled, gamingModeEnabled, sidetoneEnabled, inEarCallRouting, pauseMediaWhenRemoved, seamlessConnection, neckStretchEnabled, fitTestLeft, fitTestRight, findMyBudsActive, leftSerial, rightSerial, firmwareVersion, rawLog)
  - `BudsProtocolParser.parse(packet: BudsPacket, current: BudsState): ParseResult` (returns updated `BudsState` + optional `BudsEvent`: `HeadGesture(positive: Boolean)`, `TouchAndHoldCustom(side: Int, stateOption: Int)`, `ExtendedStatusNeedsAck`)
  - `BudsProtocolEncoder` functions: `extendedStatusAck(oneUi8Plus: Boolean = true)`, `requestVersion()`, `requestSerialNumbers()`, `requestCradleSerial()`, `requestFeatureInfo()`, `setManagerInfo(sdkInt: Int)`, `setNoiseControl(mode: NoiseControlMode)`, `setAncLevel(level: Int)`, `setAmbientLevel(level: Int)`, `setAdaptiveResponseLevel(level: Int)`, `setVoiceDetect(enabled: Boolean)`, `setVoiceDetectTimeout(seconds: Int)`, `setSirenDetect(enabled: Boolean)`, `setAncWithOneEarbud(enabled: Boolean)`, `setLockTouchpad(locked: Boolean)`, `setTouchpadOption(left: Int, right: Int)`, `setHeadGesture(active: Boolean, mode: Int = 0, registered: Boolean = true)`, `setHotCommand(enabled: Boolean)`, `setEqualizerPreset(preset: Int)`, `setCustomEqualizer(bands9: List<Int>)`, `setGamingMode(enabled: Boolean)`, `setSidetone(enabled: Boolean)`, `setInEarCallRouting(enabled: Boolean)`, `setPauseMediaWhenRemoved(enabled: Boolean)`, `setSeamlessConnection(enabled: Boolean)`, `setAdjustSoundToFit(enabled: Boolean)`, `setBoostLoudness(boostDialogue: Boolean, loudnessNorm: Boolean)`, `setNeckStretch(enabled: Boolean)`, `setHearingEnhancements(enabled: Boolean, balance: Int)`, `startFitTest()`, `setFindMyEarbuds(active: Boolean, muteLeft: Boolean = false, muteRight: Boolean = false)`
  - `BudsRfcommClient` with `state: StateFlow<BudsState>`, `events: SharedFlow<BudsEvent>`, `connect(device: BluetoothDevice)`, `disconnect()`, `send(packet: BudsPacket): Boolean`

- [ ] **Step 1: Write failing unit tests in `BudsProtocolTest.kt`**

Cover:
1. `testCrc16KnownVector` (verifying `init=0x0000`, `poly=0x1021` CCITT table).
2. `testPacketRoundTripFraming` (`0xFD` SOM, 16-bit LE length+flags, `msgId`, payload, LE CRC16, `0xDD` EOM, including `isResponse=true` bit `0x10` and `isFragment=true` bit `0x20`).
3. `testStreamDecoderHandlesSplitReadsLeadingGarbageAndBadCrc` (Review Focus #1).
4. `testHeadGestureEncodeDecode` (`0xE7` bitfield encoding `active|mode|reg` matching `Lir4`, and decoding incoming `0xE7` byte `0 -> Positive`, `1 -> Negative`).
5. `testTouchAndHoldCustom0x93Event` (decoding `0x93` side/stateOption into `BudsEvent.TouchAndHoldCustom`).
6. `testNoiseControlAndEqAndHotCommandEncodeDecode` (`0x78`, `0x83`, `0x84`, `0x86`, `0x64`, `0x87`, `0x7A`, `0xDE`).
7. `testShortPayloadAndUnknownMsgIdDoNotCrash` (Review Focus #2).

- [ ] **Step 2: Run tests to verify they fail**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.protocol.BudsProtocolTest" --no-daemon`
Expected: FAIL (classes not defined yet).

- [ ] **Step 3: Implement `BudsCrc16`, `BudsPacket`, `BudsMsgIds`, `BudsState`, `BudsProtocolParser`, `BudsProtocolEncoder`, and `BudsRfcommClient`**

Verify exact `0x60`/`0x61` battery & wear-status offsets directly against `budsunitemgr.apk` (`fr4`/`er4`) before writing parser code, with defensive bounds checks on every `ByteBuffer` read. Implement `BudsRfcommClient` using UUID `B4A9D6A0-B2E3-4E40-976D-A69F167EA895` with automatic `ExtendedStatus` ACK + info handshake (`0x61` ACK, `0x22`, `0x29`, `0x68`, `0x88`).

- [ ] **Step 4: Run protocol unit tests and confirm 100% pass**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.protocol.BudsProtocolTest" --no-daemon`
Expected: PASS (all protocol tests green).

- [ ] **Step 5: Commit protocol layer**

```bash
git add app/src/main/java/com/abood/buds4pro/protocol/ app/src/test/java/com/abood/buds4pro/protocol/
git commit -m "feat(protocol): implement verified Galaxy Buds4 Pro RFCOMM engine"
```

---

### Task 3: Preferences, Custom Action Models, Dynamic Capabilities & Shizuku Coexistence

**Files:**
- Create: `app/src/main/java/com/abood/buds4pro/data/CustomModels.kt`
- Create: `app/src/main/java/com/abood/buds4pro/data/ArabicNormalizer.kt`
- Create: `app/src/main/java/com/abood/buds4pro/data/BudsPreferencesRepository.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/DeviceCapabilityDetector.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/OfficialAppCoexistence.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/BudsActionExecutor.kt`
- Test: `app/src/test/java/com/abood/buds4pro/data/CustomModelsAndCapabilitiesTest.kt`

**Interfaces:**
- Consumes: `BudsRfcommClient`, `BudsProtocolEncoder`, `BudsState`.
- Produces:
  - `BudsAction` sealed class (`Default`, `CycleNoiseControl`, `SetNoiseControl(mode)`, `ToggleGamingMode`, `ToggleVoiceDetect`, `SpeakBattery`, `MediaPlayPause`, `MediaNext`, `MediaPrevious`, `VolumeUp`, `VolumeDown`, `TriggerVoiceCommand`, `LaunchApp(packageName, label)`, `ToggleFlashlight`, `AnswerOrEndCall`, `DeclineCall`, `DismissAlarm`, `ToggleHeadGestures`)
  - `GestureSlot` enum (`SINGLE_PINCH`, `DOUBLE_PINCH`, `TRIPLE_PINCH`, `SWIPE_UP`, `SWIPE_DOWN`, `PINCH_HOLD_LEFT`, `PINCH_HOLD_RIGHT`, `HEAD_NOD_YES`, `HEAD_SHAKE_NO`)
  - `CustomVoiceCommand(id: String, phrase: String, languageTag: String, action: BudsAction, enabled: Boolean, voiceTemplates: List<List<FloatArray>> = emptyList())`
  - `ArabicNormalizer.normalize(input: String): String`
  - `BudsPreferencesRepository` (`StateFlow` for touch mappings, custom voice commands, smart voice enabled, popup enabled, dark/system theme, last paired MAC)
  - `DeviceCapabilities(supportsUhq96k: Boolean, uhqReason: String, supportsLeAudioAuracast: Boolean, leAudioReason: String, supportsSuperWideband: Boolean, activeCodecLabel: String)` via `DeviceCapabilityDetector.detect(context)` + optional Shizuku live codec query
  - `OfficialAppCoexistence` (`isOfficialAppFrozen()`, `setOfficialAppFrozen(frozen: Boolean)`, `isShizukuAvailable()`, `readLiveA2dpCodecViaShell()`)
  - `BudsActionExecutor.execute(action: BudsAction)`

- [ ] **Step 1: Write failing unit tests in `CustomModelsAndCapabilitiesTest.kt`**

Cover:
1. `testArabicNormalizationHandlesHamzaTaMarbutaDiacritics` (Review Focus #4: `"أَوْقِف الموسيقى"` == `"اوقف الموسيقي"`).
2. `testCustomTouchAndVoiceJsonRoundTrip` (serialization/deserialization of `GestureSlot -> BudsAction` and `CustomVoiceCommand` with MFCC templates).
3. `testDynamicCapabilityGatingS21UltraVsS23Plus` (verifying `SM-G998U` / BT 5.2 / `leAudio=false` gates UHQ 96kHz & Auracast with clear reason, while `SM-S918B` / One UI 6.1.1+ / `leAudio=true` unlocks them automatically).
4. `testMissingPermissionsFallbackGracefully` (Review Focus #5: capability detector & coexistence helper return safe degraded status without throwing).

- [ ] **Step 2: Run tests to verify failure**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.data.CustomModelsAndCapabilitiesTest" --no-daemon`
Expected: FAIL.

- [ ] **Step 3: Implement `CustomModels`, `ArabicNormalizer`, `BudsPreferencesRepository`, `DeviceCapabilityDetector`, `OfficialAppCoexistence`, and `BudsActionExecutor`**

Use Android built-in `org.json` + `SharedPreferences` (zero heavy serialization plugin bloat), safe `BluetoothAdapter.isLeAudioSupported()` check on API 33+, `CameraManager` flashlight toggle, `AudioManager` media key dispatch, Android `TextToSpeech` (Arabic/English battery readout), and Shizuku/shell helper cleanly handling unavailable Shizuku without crashing.

- [ ] **Step 4: Run unit tests and confirm 100% pass**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.data.CustomModelsAndCapabilitiesTest" --no-daemon`
Expected: PASS.

- [ ] **Step 5: Commit data, capability, and action layers**

```bash
git add app/src/main/java/com/abood/buds4pro/data/ app/src/main/java/com/abood/buds4pro/service/DeviceCapabilityDetector.kt app/src/main/java/com/abood/buds4pro/service/OfficialAppCoexistence.kt app/src/main/java/com/abood/buds4pro/service/BudsActionExecutor.kt app/src/test/java/com/abood/buds4pro/data/
git commit -m "feat(core): add custom actions, Arabic normalizer, capability gating, and Shizuku coexistence"
```

---

### Task 4: Zero-Ducking In-Ear Smart Voice Command Engine

**Files:**
- Create: `app/src/main/java/com/abood/buds4pro/service/AcousticMatcher.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/SmartVoiceCommandEngine.kt`
- Test: `app/src/test/java/com/abood/buds4pro/service/AcousticMatcherTest.kt`

**Interfaces:**
- Consumes: `BudsState` (`wearLeft`, `wearRight`), `BudsPreferencesRepository`, `BudsActionExecutor`.
- Produces:
  - `AcousticMatcher.extractFeatures(pcm16: ShortArray, sampleRate: Int = 16000): List<FloatArray>` (13-band log-mel energy + delta frames with CMVN normalization)
  - `AcousticMatcher.dtwDistance(a: List<FloatArray>, b: List<FloatArray>): Float`
  - `AcousticMatcher.match(utterancePcm: ShortArray, commands: List<CustomVoiceCommand>, threshold: Float = 0.42f): CustomVoiceCommand?`
  - `SmartVoiceCommandEngine`: `isListening: StateFlow<Boolean>`, `lastRecognizedPhrase: StateFlow<String?>`, `startIfEligible(budsState: BudsState, inCall: Boolean)`, `stop()`, `recordEnrollmentSample(durationMs: Long = 2200L): List<FloatArray>?`

- [ ] **Step 1: Write failing unit tests in `AcousticMatcherTest.kt`**

Cover:
1. `testSilenceRejectedByVadAndMatcher` (Review Focus #3: zero/low-amplitude buffer returns `null`).
2. `testIdenticalAndSlightlyTimeStretchedSignalMatches` (synthesized multi-harmonic PCM burst vs 1.15x time-stretched version produces DTW distance well below threshold and returns the matching `CustomVoiceCommand`).
3. `testDistinctSpectralPatternRejected` (different harmonic envelope produces DTW distance above threshold and returns `null`).
4. `testWearAndCallGatingEligibility` (Review Focus #3: helper `shouldListen(enabled, leftInEar, rightInEar, inCall)` returns `true` ONLY when `enabled && (leftInEar || rightInEar) && !inCall`).

- [ ] **Step 2: Run tests to verify failure**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.service.AcousticMatcherTest" --no-daemon`
Expected: FAIL.

- [ ] **Step 3: Implement `AcousticMatcher` and `SmartVoiceCommandEngine`**

Implement pure-Kotlin FFT + Mel filterbank + Cepstral Mean-Variance Normalization (CMVN) + Sakoe-Chiba banded DTW in `AcousticMatcher.kt`. Implement `SmartVoiceCommandEngine.kt` using raw `AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, CHANNEL_IN_MONO, ENCODING_PCM_16BIT, ...)` with **ZERO `AudioManager.requestAudioFocus()` and ZERO `startBluetoothSco()`** so playing music stays at 100% volume in `SSC 24-bit/48kHz`. Include an energy-threshold VAD segmenter (`300ms` min speech, `450ms` silence end-of-utterance, `2.5s` max window) and cooldown (`1.2s`) to prevent duplicate fires.

- [ ] **Step 4: Run tests and confirm 100% pass**

Run: `gradle :app:testDebugUnitTest --tests "com.abood.buds4pro.service.AcousticMatcherTest" --no-daemon`
Expected: PASS.

- [ ] **Step 5: Commit zero-ducking voice engine**

```bash
git add app/src/main/java/com/abood/buds4pro/service/AcousticMatcher.kt app/src/main/java/com/abood/buds4pro/service/SmartVoiceCommandEngine.kt app/src/test/java/com/abood/buds4pro/service/AcousticMatcherTest.kt
git commit -m "feat(voice): add zero-ducking in-ear AudioRecord + MFCC/DTW custom voice engine"
```

---

### Task 5: System Services, Touch Remapper, Head Gesture Handler, QS Tile, Widget & Pop-up Overlay

**Files:**
- Create: `app/src/main/java/com/abood/buds4pro/service/HeadGestureActionHandler.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/BudsNotificationListenerService.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/TouchRemapAccessibilityService.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/BudsForegroundService.kt`
- Create: `app/src/main/java/com/abood/buds4pro/service/BudsQuickSettingsTile.kt`
- Create: `app/src/main/java/com/abood/buds4pro/widget/BudsControlWidgetProvider.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/PopupOverlayActivity.kt`
- Create: `app/src/main/res/layout/widget_buds_control.xml`

**Interfaces:**
- Consumes: `BudsRfcommClient`, `SmartVoiceCommandEngine`, `BudsActionExecutor`, `BudsPreferencesRepository`, `BudsProtocolEncoder`.
- Produces:
  - `BudsForegroundService` (starts on app open / BT ACL connect, maintains RFCOMM socket, runs hardware-filtered BLE `0x0075` low-power scanner for Case-Open pop-up, routes `BudsEvent.HeadGesture` to `HeadGestureActionHandler` and `BudsEvent.TouchAndHoldCustom` to `BudsActionExecutor`, updates `SmartVoiceCommandEngine`, Quick Settings Tile, and Home Widget).
  - `BudsNotificationListenerService` (finds active VoIP call/alarm notification `PendingIntent`s for Head Gesture Accept/Decline + optional Read Notifications Aloud).
  - `TouchRemapAccessibilityService` (intercepts media/volume keys for Single/Double/Triple pinch and Swipe when user remapped them away from `Default`).
  - `BudsQuickSettingsTile` (cycles Off -> ANC -> Ambient -> Adaptive, displays live `L/R %` subtitle).
  - `BudsControlWidgetProvider` (One UI 7 rounded dark card widget with L/R/Case battery and 4 instant noise-control buttons).
  - `PopupOverlayActivity` (One UI 7 translucent bottom sheet shown on case-open/connect).

- [ ] **Step 1: Implement `HeadGestureActionHandler`, `BudsNotificationListenerService`, and `TouchRemapAccessibilityService`**

Ensure `HeadGestureActionHandler` checks ringing cellular call (`TelecomManager`), then active VoIP/Alarm notification (`BudsNotificationListenerService`), and finally falls back to user's configured `HEAD_NOD_YES` / `HEAD_SHAKE_NO` custom `BudsAction` — with safe SecurityException handling if optional permissions aren't granted.

- [ ] **Step 2: Implement `BudsForegroundService`, `BudsQuickSettingsTile`, `BudsControlWidgetProvider`, `widget_buds_control.xml`, and `PopupOverlayActivity`**

Ensure Android 14/15 `FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE` compliance (only include `MICROPHONE` type when `RECORD_AUDIO` is granted and smart voice listening is actively starting). Use `ScanFilter.Builder().setManufacturerData(0x0075, ...)` with `SCAN_MODE_LOW_POWER` for Samsung Buds4 Pro case-open detection without battery drain, with a 15-second cooldown between pop-ups.

- [ ] **Step 3: Verify compilation of all services & widgets**

Run: `gradle :app:compileDebugKotlin --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit services, tile, widget, and pop-up**

```bash
git add app/src/main/java/com/abood/buds4pro/service/ app/src/main/java/com/abood/buds4pro/widget/ app/src/main/java/com/abood/buds4pro/ui/screens/PopupOverlayActivity.kt app/src/main/res/layout/widget_buds_control.xml
git commit -m "feat(services): add RFCOMM foreground service, Head Gestures, Touch Remapper, QS Tile, Widget, and Pop-up"
```

---

### Task 6: Pixel-Authentic One UI 7 Jetpack Compose UI (All Screens & Original Artwork)

**Files:**
- Create: `app/src/main/java/com/abood/buds4pro/ui/theme/OneUiTheme.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/components/OneUiComponents.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/components/Buds4ProArtwork.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/components/NoiseControlBar.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/HomeScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/NoiseControlDetailScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/MediaControlsScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/PinchAndHoldScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/HeadGesturesScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/VoiceCommandsScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/SoundQualityScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/CallControlsScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/AccessibilityScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/AdvancedFeaturesScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/screens/AppSettingsScreen.kt`
- Create: `app/src/main/java/com/abood/buds4pro/ui/MainActivity.kt`

**Interfaces:**
- Consumes: `BudsForegroundService`, `BudsRfcommClient`, `BudsPreferencesRepository`, `SmartVoiceCommandEngine`, `DeviceCapabilityDetector`, `OfficialAppCoexistence`.
- Produces: Complete 11-screen One UI 7 app indistinguishable visually from `budsunitemgr`, supporting Dark OLED & Light themes and English + Arabic (`values-ar`) RTL.

- [ ] **Step 1: Build One UI 7 Design System (`OneUiTheme.kt`, `OneUiComponents.kt`, `Buds4ProArtwork.kt`, `NoiseControlBar.kt`)**

Match every exact visual token observed from the user's screenshots & Virtual Display dump:
- Dark background `#010101`, card surface `#17171A` (`26.dp` corner radius), inner hairline divider `#2C2C30`, One UI 7 accent blue `#3E91FF`, active pill switch `#3E91FF` with white thumb, large title `28.sp` bold (`"Abdulrahman Sultan's\nBuds4 Pro"`), search & 3-dot overflow icons top-right, L•R battery + Case battery subtitle (`100% | 100%`).
- `Buds4ProArtwork.kt`: Original Compose Canvas artwork of the brushed-titanium metallic blade-stem Galaxy Buds4 Pro pair with subtle teal-slate radial ambient glow behind them, plus an animated pinch-stem guide illustration for `MediaControlsScreen` and animated nod/shake guide for `HeadGesturesScreen`.
- `NoiseControlBar.kt`: Exact 4-circle connected horizontal bar (`Off`, `Ambient sound`, `Adaptive`, `Active noise canceling`) with active solid white circle + dark icon (dark mode) and connecting track line.

- [ ] **Step 2: Build `HomeScreen`, `NoiseControlDetailScreen`, `MediaControlsScreen`, and `PinchAndHoldScreen`**

Match the exact vertical order of the official app's main screen:
1. Header + Battery row + Buds4 Pro Hero Artwork + Live Audio Codec subtle badge (`SSC • 24-bit / 48 kHz`) + RFCOMM connect/Shizuku status pill (only shown when disconnected/conflicting).
2. Noise Controls card (4-circle bar + ANC/Ambient sliders when active + `Auto switch to ambient sound` row).
3. `Media controls` card (`Pinch • Swipe up and down` toggle + click into `MediaControlsScreen` with official illustration + expandable **Custom Touch Remapper** for Single/Double/Triple Pinch & Swipe Up/Down).
4. `Pinch and hold controls` section (`Left` + `Right` toggle & click into `PinchAndHoldScreen` with official presets + Custom Action + Installed App Picker).
5. `Call controls`, `Head gestures` (unlocked!), `Voice commands` (official + custom!), `Sound quality and effects`, `Accessibility`, `Advanced features` (Gaming Mode, Fit Test, Find My Earbuds, Seamless Connection, In-ear Detection), and `About earbuds / App settings`.

- [ ] **Step 3: Build `HeadGesturesScreen`, `VoiceCommandsScreen`, `SoundQualityScreen`, `CallControlsScreen`, `AccessibilityScreen`, `AdvancedFeaturesScreen`, `AppSettingsScreen`, and `MainActivity`**

- `VoiceCommandsScreen`: Identical top toggle (`On`), `Language` card (`العربية (الفصحى)` / `English`), built-in `Music / Volume / Phone` phrases, AND seamlessly integrated **`Custom voice commands (Smart In-Ear)`** One UI card with master toggle, live in-ear listening indicator, `+ Add voice command` dialog (phrase label + action picker + 2-tap voice enrollment recorder), test button, and delete/toggle per command.
- `SoundQualityScreen`: 6 official EQ presets + interactive 9-Band Custom EQ sliders (`63Hz`–`16kHz`) + 360 Audio & Head Tracking + Adjust sound to fit + Boost dialogue + Loudness normalization + dynamic `UHQ 24-bit / 96kHz` & `Auracast` cards (disabled with hardware reason on S21 Ultra, active on supported S23+ phones).
- `AppSettingsScreen`: 1-tap Shizuku Pause/Restore `com.samsung.accessory.budsunitemgr`, Pop-up Overlay toggle, Accessibility & Notification permissions helper, and `Protocol Inspector` live TX/RX hex console.

- [ ] **Step 4: Compile full Debug APK and run all unit tests**

Run: `gradle :app:testDebugUnitTest :app:assembleDebug --no-daemon`
Expected: `BUILD SUCCESSFUL` with all unit tests passing and `app-debug.apk` produced.

- [ ] **Step 5: Commit complete One UI 7 Compose UI**

```bash
git add app/src/main/java/com/abood/buds4pro/ui/ app/src/main/res/
git commit -m "feat(ui): implement pixel-authentic One UI 7 Compose interface for all Buds4 Pro screens"
```

---

### Task 7: Signed Release Build, Live On-Device & Virtual Display Verification, and GitHub Release

**Files:**
- Create: `README.md` (bilingual English + Arabic with screenshots/architecture/feature matrix)
- Verify: `app/build/outputs/apk/release/app-release.apk`

**Interfaces:**
- Consumes: Complete tested project from Tasks 1–6.
- Produces: Installed verified APK on Galaxy S21 Ultra + Public GitHub repository `https://github.com/Abood08072003/buds4-pro-studio` + GitHub Release `v1.0.0` with signed `Buds4ProStudio-v1.0.0.apk` asset.

- [ ] **Step 1: Run full unit test suite & build signed Release APK**

Run: `gradle :app:testDebugUnitTest :app:assembleRelease --no-daemon`
Expected: `BUILD SUCCESSFUL`, all unit tests pass, signed `app-release.apk` verified with `apksigner` / `jarsigner`.

- [ ] **Step 2: Install Release APK on Galaxy S21 Ultra and verify live launch + logs**

Install via `rish -c "pm install -r -g ..."`, launch `com.abood.buds4pro/.ui.MainActivity` (and test on Virtual Display), check `logcat` for zero crashes (`FATAL EXCEPTION` == 0), verify Bluetooth pairing discovery of `8C:A3:EC:12:F3:FA` and live RFCOMM handshake.

- [ ] **Step 3: Write comprehensive bilingual `README.md` and commit final polish**

Document features, S21 Ultra compatibility table, RFCOMM protocol summary, Shizuku coexistence guide, and build instructions.

- [ ] **Step 4: Publish Public GitHub repo & `v1.0.0` Release**

Verify GitHub auth (`gh auth status` / fix DNS if needed via `GODEBUG=netdns=cgo` or plugin account), create public repo `Abood08072003/buds4-pro-studio`, push `main`, tag `v1.0.0`, and create GitHub Release `v1.0.0` attaching `Buds4ProStudio-v1.0.0.apk`.

- [ ] **Step 5: Final Verification**

Verify `gh release view v1.0.0 --repo Abood08072003/buds4-pro-studio` lists the attached APK asset and clean `git status`.
