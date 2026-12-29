# Buds4 Pro Studio (`Buds4 Pro`)

An open-source, pixel-authentic **One UI 7** Jetpack Compose controller for **Samsung Galaxy Buds4 Pro**, unlocking hidden firmware features on older Samsung Galaxy phones (such as **Galaxy S21 Ultra / One UI 7.0**) while preserving full parity with Samsung's official manager and adding deep power-user controls.

تطبيق مفتوح المصدر بواجهة **One UI 7** مطابقة للتطبيق الرسمي للتحكم الكامل بسماعة **Samsung Galaxy Buds4 Pro**، يفتح المميزات المخفية على الهواتف الأقدم (مثل Galaxy S21 Ultra) ويضيف تخصيصاً شاملاً للمسات والأوامر الصوتية وتوجيه الصوت التلقائي.

---

## Features / المميزات

### Official Buds4 Pro Parity (Direct Bluetooth RFCOMM `B4A9D6A0-B2E3-4E40-976D-A69F167EA895`)
- **One UI 7 Dark OLED (`#010101`) & Light (`#F1F1F3`) UI** with full **English & Arabic (RTL)** support and original Compose Canvas Buds4 Pro artwork.
- **Live Telemetry:** Left, Right, and Case battery levels, charging state, in-ear wear detection, serial numbers, firmware version, and live Bluetooth Audio Codec badge (`SSC • 24-bit / 48 kHz`).
- **Noise Controls:** 4-mode circular bar (`Off`, `Ambient sound`, `Adaptive`, `Active noise canceling`), 5-level ANC & Ambient sliders, Adaptive sensitivity, Voice Detect (`0x7A`), Siren Detect (`0xDE`), and One-Earbud ANC (`0x6F`).
- **Sound Quality & Effects:** 6 EQ presets + **9-Band Custom Equalizer** (`63 Hz`–`16 kHz`), Adjust Sound to Fit (`0xDA`), Boost Dialogue & Loudness Normalization (`0x6A`), 360 Audio, and dynamic hardware-aware **UHQ 96 kHz & Auracast** gating (cleanly explained on BT 5.2 / S21 Ultra, automatically unlocked on supported S23+ / BT 5.3+ hardware).
- **Calls, Accessibility & Labs:** Ambient sound during calls / Sidetone (`0x8B`), In-ear call routing (`0x6E`), Hearing Enhancements (`0x8F`) + L/R Sound Balance, Neck Stretch Reminders (`0xC9`), Gaming Mode (`0x87`), Seamless Connection (`0xAF`), Earbud Fit Test (`0x9E`), and Find My Earbuds (`0xA0`/`0xA1` + L/R mute).

### Unlocked & Power-User Enhancements
- **Unlocked Hardware Head Gestures (`MSG_ID_HEAD_GESTURE 0xE7`):** Enables native firmware Nod-Yes / Shake-No detection on One UI 7 phones (bypassing Samsung's `isSupportUI8` UI gate) for cellular calls, WhatsApp/Telegram VoIP calls, Clock alarms, and custom actions.
- **Full Touch & Pinch Remapping:** Direct firmware `0x92`/`0x93` Pinch & Hold custom actions (zero assistant hijacking) + optional Accessibility remapping for Single, Double, Triple Pinch, and Swipe Up/Down to any earbud action or installed app.
- **Zero-Ducking Smart In-Ear Custom Voice Commands:** Add unlimited Arabic or English voice commands inside the exact `Voice commands` screen using raw `AudioRecord` + local offline MFCC/DTW voiceprint matching — **zero `AudioFocus` request, zero Bluetooth SCO switch, zero music ducking**, strictly active while worn in-ear.
- **Auto Wear-Based Audio Routing (Toggleable):** Automatically routes audio to Buds4 Pro while worn and switches to the phone speaker when both earbuds are removed.
- **System Integration & Official App Coexistence:** Quick Settings Tile, One UI 7 Home Screen Widget, low-power Samsung BLE (`0x0075`) Case-Open Pop-up overlay, live RFCOMM Hex Protocol Inspector, and a 1-tap Shizuku toggle to safely pause/restore `com.samsung.accessory.budsunitemgr` without uninstalling it.

---

## Verified Buds4 Pro RFCOMM Protocol Summary

| Frame Field | Specification |
| :--- | :--- |
| RFCOMM Service UUID | `B4A9D6A0-B2E3-4E40-976D-A69F167EA895` |
| Packet Envelope | `0xFD` (SOM) + 16-bit LE Header (`len` + `isResponse` + `isFragment`) + `msgId` + `payload` + `CRC16-CCITT` (LE, `init=0x0000`, `poly=0x1021`) + `0xDD` (EOM) |
| Key Verified IDs | `0x60`/`0x61` Status, `0x78` Noise Controls, `0x83`/`0x84` ANC/Ambient Level, `0x86`/`0x85` EQ, `0x90`/`0x92`/`0x93` Touch & Custom Hold, `0xE7` Head Gestures, `0x64` Hot Voice Commands, `0x87` Gaming Mode |

---

## License

MIT License — see [LICENSE](LICENSE). All artwork and code are 100% original clean-room implementations.
