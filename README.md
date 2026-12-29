# Buds4 Pro+ Companion (v2.0)

An open-source **Samsung One UI 7** companion app for **Galaxy Buds4 Pro (`SM-R640`)** that works peacefully alongside Samsung's official `Galaxy Buds4 Pro` plugin (`com.samsung.accessory.budsunitemgr`) with **zero Bluetooth RFCOMM conflicts** and **zero root required**.

تطبيق مُكمّل مفتوح المصدر بواجهات **One UI 7** رسمية لسماعة **Galaxy Buds4 Pro** يعمل بسلام تام بجانب تطبيق سامسونج الرسمي بدون أي تعارض بلوتوث وبدون روت.

---

## Why Companion Mode (v2.0)?
- **Official Samsung App stays 100% active:** Keep official ANC/Ambient/Adaptive, Equalizer, Fit Test, Quick Panel SoundCraft, Pop-up, and Firmware Updates untouched.
- **Zero-Conflict Live Telemetry via Samsung SMEP:** Reads live Left/Right/Case battery, In-Ear / Out-of-Ear / In-Case wear sensors, and active noise control mode directly from Samsung's SMEP metadata (`BluetoothDevice.semGetMetadata` + optional Shizuku SMEP history backfill) without opening RFCOMM.

---

## Features (Every Feature Individually Toggleable ON/OFF)
1. **One UI 7 Battery & Usage Tracker (`Since last charge`):**
   - `Used X% in Y h Z m`, `In-ear active time`, `Connected idle time`, L/R/Case status, and drain rate (`%/hr`).
   - Authentic One UI 7 Battery Area Chart (`⚡100` start badge, vertical "now" marker, projected remaining battery tail, `X h Y m left`, tap-to-inspect points).
   - `Usage by apps and features`: tracks listening time & estimated battery `%` per app (YouTube, WhatsApp, PUBG MOBILE, etc.).
   - Automatically backfills the latest charge cycle from Samsung's SMEP history when Shizuku is granted.
2. **Auto Wear-Based Audio Routing:** Automatically routes audio to Buds4 Pro while worn in-ear and switches to Phone Speaker when both buds are removed (1.5s anti-flap debounce + 1-tap manual override).
3. **Full Touch Controls Remapping:** Customize Single Pinch, Double Pinch, Triple Pinch, Swipe Up, and Swipe Down via Accessibility.
4. **Zero-Ducking Custom Voice Commands (Arabic & English):** Raw `AudioRecord` + local MFCC/DTW voiceprint matching — zero `AudioFocus` and zero Bluetooth SCO switch so `SSC 24-bit/48kHz` music never ducks.
5. **Smart Battery Alerts & Health:** Low-battery threshold (`10%–40%`), Full charge (`100%`), L/R imbalance (`>=15%`), and optional in-ear TTS announcements.
6. **Per-App Smart Volume Profiles:** Save preferred Buds volume per app (e.g. YouTube, PUBG, Spotify), applied automatically on launch and restored on exit.
7. **Smart Arabic/English Notification Reader:** Speaks sender & message aloud **only while wearing at least one earbud** and not in a call.
8. **Anti-Loss Disconnect Alert:** Immediate high-priority alert & vibration if Buds4 Pro disconnect unexpectedly while outside the charging case.
9. **One UI 7 Home Screen Widget + Quick Settings Tile + 1-Tap Official App Launcher.**

---

## Build & License
- Built automatically with unit tests + R8 release minification via GitHub Actions (`.github/workflows/android-release.yml`).
- Licensed under the **MIT License**.
