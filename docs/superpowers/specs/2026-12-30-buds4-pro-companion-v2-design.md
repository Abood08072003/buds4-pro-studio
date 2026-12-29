# Buds4 Pro+ Companion (v2.0) — Design Specification

**Date:** 2026-12-30  
**Package:** `com.abood.buds4pro`  
**Repository:** `https://github.com/Abood08072003/buds4-pro-studio` (Public MIT)  
**Target Device:** Samsung Galaxy S21 Ultra (`SM-G998U`, One UI 7.0 / Android 15, non-rooted) + Galaxy Buds4 Pro (`SM-R640`), and any Android 11+ / One UI device.

---

## 1. Core Architectural Decision: Zero-Conflict Companion

### Problem with v1.0 Full-Clone Approach
Opening a direct RFCOMM socket (`B4A9D6A0-...`) conflicts with Samsung's official `com.samsung.accessory.budsunitemgr`, forces users to disable official features (Firmware Updates, Quick Panel SoundCraft, Pop-up), and duplicates ~15 settings screens.

### v2.0 Companion Solution (Approved)
- **Samsung's official `com.samsung.accessory.budsunitemgr` stays 100% enabled and untouched** for all core earbud controls (ANC/Ambient/Adaptive, EQ, Fit Test, Software Updates, Pop-up).
- **Buds4 Pro+ Companion NEVER opens an RFCOMM socket.** Zero Bluetooth contention.
- **Live Telemetry via Samsung SMEP (Verified on SM-G998U + SM-R640):**
  1. Primary: `BluetoothDevice.semGetMetadata(byte[] {tag, 0x02})` + `com.samsung.bluetooth.device.action.META_DATA_CHANGED` broadcast.
  2. Secondary + Historical Backfill: Shizuku Binder (`dev.rikka.shizuku:api:13.1.5`) reading `dumpsys bluetooth_manager` (`SMEP:` live TLV `Data(...)` + `BEGIN:SMEP` gzipped event log).
  3. Fallback: Standard Android HFP `BluetoothDevice.getBatteryLevel()` + `AudioManager` output device state.
  - Verified SMEP tags: `0x0602` Left Wear (`1=In-Ear, 2=Outside, 3=In-Case`), `0x0702` Right Wear, `0x0802` Left Battery %, `0x0902` Right Battery %, `0x0A02` Case Battery %, `0x0C02` Noise Mode (`0=Off, 1=ANC, 2=Ambient, 3=Adaptive`), `0x1702` Firmware, `0x1802` Model, `0x2602` Name.

---

## 2. Feature Set (All Individually Toggleable ON/OFF)

1. **One UI 7 Battery & Usage Tracker (`Since last charge`):**
   - Exact One UI 7 Device Care visual layout: `Used X% in Y h Z m`, `In-ear active time`, `Connected idle time`, L/R/Case status, One UI 7 area graph (`⚡100` pill, current `%` white pill, vertical "now" marker, dashed estimated drain line, `Xh Ym left`, legend), and `Usage by apps and features` list (app icon, listening duration, estimated `%` battery share).
   - Auto-resets session when buds charge back to >=95% or rise >=10% in case; backfills from Samsung's SMEP gzip history when Shizuku is granted.
2. **Auto Wear-Based Audio Routing (Toggleable):**
   - Routes audio to Buds4 Pro while `leftInEar || rightInEar`; switches media & call audio to Phone Speaker when both buds are removed (`AudioManager.setBluetoothA2dpOn(false)` + `setCommunicationDevice(TYPE_BUILTIN_SPEAKER)`), restoring Buds immediately when worn again. Includes manual override toggle.
3. **Custom Touch Controls Remap (Toggleable):**
   - Single Pinch, Double Pinch, Triple Pinch, Swipe Up, Swipe Down remapped via `TouchRemapAccessibilityService` to safe Android/Companion actions without interfering with the official app.
4. **Zero-Ducking Custom Voice Commands (Toggleable):**
   - Raw `AudioRecord` (`VOICE_RECOGNITION`, zero `AudioFocus`, zero SCO) + pure-Kotlin `AcousticMatcher` MFCC/DTW for custom Arabic/English phrases, strictly gated to active in-ear wear state and not in a call.
5. **Smart Battery Alerts & Health (Toggleable):**
   - Configurable low-battery threshold (10%–35%), full-charge alert (100%), L/R drain imbalance alert (>15% delta), optional spoken TTS alert, and drain-rate (`%/hr`) health metrics.
6. **Per-App Volume Profiles (Toggleable):**
   - Automatically applies a saved Bluetooth media volume when specific apps enter foreground while Buds4 Pro are connected (via `TouchRemapAccessibilityService` window events / `UsageStatsManager`), restoring prior volume on exit.
7. **Smart Arabic/English Notification Reader (Toggleable):**
   - Reads incoming notifications from selected apps (WhatsApp, Telegram, Messages, etc.) via TTS **only while wearing at least one earbud** and not in a call.
8. **Anti-Loss Disconnect Alert (Toggleable):**
   - High-priority notification + vibration if Buds4 Pro disconnect unexpectedly while outside the case or if one bud stays outside the case idle past threshold, storing last-seen timestamp & battery.
9. **One UI 7 Widget + Quick Settings Tile + 1-Tap Official App Shortcut:**
   - Displays L/R/Case battery, wear badge, remaining time estimate, quick Phone/Buds audio toggle, and 1-tap launch into Samsung's official `com.samsung.accessory.budsunitemgr`.

---

## 3. UI & Quality Constraints
- **Authentic One UI 7 Design:** OLED Dark (`#010101` / `#17171A` cards, `26.dp` radius, `#3E91FF` accent, `#A7CEFF` sub-screen headers) + Light (`#F1F1F3` / `#FCFCFF` cards, `#0381FE` accent), full English + Arabic RTL support.
- **No Unnecessary Permissions or Crashes:** Android 14/15 foreground service strict compliance (`BLUETOOTH_CONNECT` check before FGS, `MICROPHONE` type only when foreground-eligible, `NotificationManager.notify()` for updates).
- **Permanent Release Keystore:** Stored in GitHub Actions Secrets (`RELEASE_KEYSTORE_B64` etc.) so all future `v2.x` APKs upgrade seamlessly in-place.
- **Clean-Room Public MIT Repo:** Zero Samsung proprietary binary assets; all graphics are original Jetpack Compose Canvas / vector XML.
