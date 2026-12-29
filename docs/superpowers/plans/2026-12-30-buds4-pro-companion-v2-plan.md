# Buds4 Pro+ Companion (v2.0) Implementation Plan

> **For agentic workers:** Executing inline using TDD and verification-before-completion, followed by GitHub Actions CI unit test + R8 release build + on-device install & live verification.

**Goal:** Refactor `com.abood.buds4pro` from an RFCOMM clone into a rock-solid, zero-conflict One UI 7 Companion App (`v2.0.0`) working alongside Samsung's official `com.samsung.accessory.budsunitemgr`, powered by live Samsung SMEP telemetry and featuring the One UI 7 `Since last charge` battery usage tracker plus all 8 toggleable companion features.

**Architecture:** Remove the conflicting `BudsRfcommClient` and 10+ duplicate official screens. Introduce `SmepParser` + `BudsSmepMonitor` (zero-RFCOMM live Samsung SMEP + Shizuku history backfill), `BatteryUsageTracker` (drain curve + in-ear/idle time + per-app audio attribution), `WearAudioRouter`, `SmartBatteryAlerts`, `PerAppVolumeController`, `NotificationReaderEngine`, `AntiLossMonitor`, and a streamlined 8-screen One UI 7 Compose UI.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3 + One UI 7 tokens), Coroutines/Flow, Shizuku Binder API (`13.1.5`), AccessibilityService, NotificationListenerService, UsageStatsManager, AudioRecord (MFCC/DTW), JUnit 4 + `org.json`.

**Spec:** `docs/superpowers/specs/2026-12-30-buds4-pro-companion-v2-design.md`

## Global Constraints
- Never open Bluetooth RFCOMM sockets (`B4A9D6A0-...`) or disable/uninstall `com.samsung.accessory.budsunitemgr`.
- Every companion feature has an independent master ON/OFF toggle persisted in `CompanionPreferencesRepository`.
- Strict Android 14/15 FGS compliance (never request `MICROPHONE` FGS type from background; guard `BLUETOOTH_CONNECT` before starting FGS).
- Bilingual English + Arabic RTL UI matching One UI 7 Dark (`#010101`/`#17171A`) and Light (`#F1F1F3`/`#FCFCFF`).
- Permanent release keystore configured via GitHub Actions Secrets so `v2.x` updates install in-place without uninstalling.

## Review Focus
1. **Malformed or truncated SMEP hex / gzip payloads** from `dumpsys bluetooth_manager` -> `SmepParser` must safely ignore invalid TLV lengths or corrupt base64/gzip without throwing.
2. **Charge-cycle reset boundary** -> Battery jumping from 15% to 98% (or rising >=10% while in case) must start a fresh `Since last charge` session cleanly without negative drain percentages (`Used -83%`).
3. **Rapid wear-state flapping** (taking bud out briefly for 1 second) -> `WearAudioRouter` must debounce removal by 1500ms before switching audio to phone speaker, while switching back to Buds immediately on re-insert.
4. **Per-app volume restore edge case** -> Leaving a profiled app must restore the prior user volume only if the Buds are still connected, and never fight the user if they manually adjusted volume inside the app.
5. **Notification reader spam / call interruption** -> Must suppress reading during active/ringing calls, when buds are not worn in-ear, for group summary notifications (`FLAG_GROUP_SUMMARY`), and for duplicate rapid messages within 3 seconds.

---

### Task 1: Samsung SMEP Parser, Telemetry State & Battery Usage Tracker (Pure Kotlin + TDD)
- **Files:**
  - Create: `app/src/main/java/com/abood/buds4pro/telemetry/BudsTelemetryState.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/telemetry/SmepParser.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/telemetry/BatteryUsageTracker.kt`
  - Test: `app/src/test/java/com/abood/buds4pro/telemetry/SmepParserTest.kt`
  - Test: `app/src/test/java/com/abood/buds4pro/telemetry/BatteryUsageTrackerTest.kt`

### Task 2: Companion Preferences & Models Refactor
- **Files:**
  - Modify: `app/src/main/java/com/abood/buds4pro/data/CustomModels.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/data/BudsPreferencesRepository.kt`
  - Test: `app/src/test/java/com/abood/buds4pro/data/CustomModelsAndCapabilitiesTest.kt`

### Task 3: Zero-Conflict Live Monitor & All 8 Companion Engines
- **Files:**
  - Create: `app/src/main/java/com/abood/buds4pro/telemetry/BudsSmepMonitor.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/service/WearAudioRouter.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/service/SmartBatteryAlerts.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/service/PerAppVolumeController.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/service/AntiLossMonitor.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/BudsActionExecutor.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/BudsForegroundService.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/BudsNotificationListenerService.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/TouchRemapAccessibilityService.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/SmartVoiceCommandEngine.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/BluetoothConnectionReceiver.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/BudsQuickSettingsTile.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/service/OfficialAppCoexistence.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/BudsApplication.kt`
  - Delete obsolete RFCOMM/clone files: `protocol/*`, `HeadGestureActionHandler.kt`, `DeviceCapabilityDetector.kt`, `PopupOverlayActivity.kt`, duplicate official screens.

### Task 4: One UI 7 Companion UI, Battery Usage Chart & Widget
- **Files:**
  - Create: `app/src/main/java/com/abood/buds4pro/ui/components/OneUiBatteryChart.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/ui/screens/BatteryUsageScreen.kt`
  - Create: `app/src/main/java/com/abood/buds4pro/ui/screens/SmartFeaturesScreens.kt` (Audio Routing, Battery Alerts, Per-App Volume, Notification Reader, Anti-Loss)
  - Modify: `app/src/main/java/com/abood/buds4pro/ui/screens/HomeScreen.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/ui/screens/MediaControlsScreen.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/ui/screens/VoiceCommandsScreen.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/ui/screens/AppSettingsScreen.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/ui/MainActivity.kt`
  - Modify: `app/src/main/java/com/abood/buds4pro/widget/BudsControlWidgetProvider.kt`
  - Modify: `app/src/main/res/layout/widget_buds_control.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values-ar/strings.xml`, `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`

### Task 5: Permanent Release Keystore Secret + GitHub Actions CI + Live Install & Verification
- Generate PKCS12 keystore cleanly via `openssl` (never committed to git), upload to GitHub Actions Secrets (`RELEASE_KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- Update `.github/workflows/android-release.yml` to use the persistent keystore secret (with ephemeral fallback for forks).
- Update `README.md`, bump to `v2.0.0` (`versionCode = 3`), push tag `v2.0.0`, verify all unit tests + R8 release build pass in CI, download `Buds4ProStudio-v2.0.0.apk`, install on Galaxy S21 Ultra, launch, and verify zero crashes in `logcat`!
