<div align="center">

# LedDmx

**Clean-room open-source Android controller for `LEDDMX-03` BLE addressable RGBIC LED strips.**

[![Android CI](https://github.com/kushaagrasood/led-dmx-app/actions/workflows/ci.yml/badge.svg)](https://github.com/kushaagrasood/led-dmx-app/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/kushaagrasood/led-dmx-app?include_prereleases&label=release)](https://github.com/kushaagrasood/led-dmx-app/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/kushaagrasood/led-dmx-app/total)](https://github.com/kushaagrasood/led-dmx-app/releases)
[![Min API](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/oreo)
[![License](https://img.shields.io/github/license/kushaagrasood/led-dmx-app)](LICENSE)

</div>

---

<!-- Drop 4 screenshots into docs/screenshots/ after Milestone 4 -->
<p align="center">
  <img src="docs/screenshots/color_studio.png" width="23%" alt="Color Studio" />
  <img src="docs/screenshots/modes.png" width="23%" alt="Modes Browser" />
  <img src="docs/screenshots/sync.png" width="23%" alt="Audio & Media Sync" />
  <img src="docs/screenshots/schedules.png" width="23%" alt="Schedules & Sleep" />
</p>

## Why

The stock `LED LAMP` app for `LEDDMX-03` controllers drops BLE connections, floods the GATT characteristic during slider drags, requests unnecessary permissions, and ships an unsearchable wheel of 211 modes. **LedDmx** is a native Kotlin + Jetpack Compose replacement built from scratch against the documented 9-byte `LEDDMX-03` wire protocol.

## Features

- **Color Studio:** HSV color wheel with live hex/RGB readout, collapsible White Kelvin (`2700K–6500K`), hardware-safe Brightness (`1–100%`), custom swatches, and Room-backed editable Quick Scenes (solid RGB, Kelvin, or DMX modes).
- **211 Built-in DMX Modes:** Searchable, categorized catalog (`AUTO` + modes `1–210`) with persistent favorites, floating `Pause / Tune` dock, and verified `0x06` pause/resume polarity.
- **Audio & Media Sync:**
  - *Strip Mic:* Onboard hardware microphone EQ modes `1–4` (`0x0B`) and sensitivity (`0x0C`).
  - *Phone Beat:* On-device 1024-point Radix-2 FFT beat detector with RMS noise gate running in a Foreground Service.
  - *Now Playing:* Extracts dominant colors from active media artwork via AndroidX Palette.
- **Hardware Schedules & Sleep Fade-Out:** Up to 16 on-strip weekly timers (`0x8B` + `0x10` RTC sync), alarm-mirrored execution alerts, and custom `1–180m` smooth dim-to-off sleep fades that restore `100%` brightness on next wake.
- **System Integration & Diagnostics:** Android Quick Settings tile, 4 Material 3 Expressive themes (2 OLED dark, 2 light), pixel/RGB-order Calibration Wizard (`1–1024` px, 12 channel orders), and a Raw Hex Console.

## Supported Hardware

| Field | Spec |
| :--- | :--- |
| Controller family | `LEDDMX-03-*` (tested on `LEDDMX-03-6BC8`, 200 px `GRB`) |
| GATT Service / Write / Notify | `0xFFE0` / `0xFFE1` (`WRITE_TYPE_NO_RESPONSE`) / `0xFFE2` |
| Wire protocol | 9-byte frames (`0x7B ... 0xBF`, timers `0x8B ... 0xBF`) — see [`docs/PROTOCOL.md`](docs/PROTOCOL.md) |

## Install

Download the latest signed APK from [**Releases**](https://github.com/kushaagrasood/led-dmx-app/releases/latest) and install it on Android 8.0+ (API 26+).

> Because `LEDDMX-03` controllers accept only one BLE client at a time, force-stop the stock `LED LAMP` app before connecting.

## Permissions

| Permission | When requested | Purpose |
| :--- | :--- | :--- |
| `BLUETOOTH_SCAN` (`neverForLocation`) & `BLUETOOTH_CONNECT` | First launch | Discover and control `LEDDMX-03` strips — **Location is never requested** |
| `RECORD_AUDIO` | Opt-in (Phone Beat tab) | Local on-device FFT audio analysis; audio never leaves the device |
| `POST_NOTIFICATIONS` / `SCHEDULE_EXACT_ALARM` | Opt-in (Schedule Alerts) | Notify when a hardware schedule fires while the app is closed |
| Notification Access | Opt-in (Now Playing tab) | Read active media artwork for Ambient Color Sync |

## Build From Source

```bash
git clone https://github.com/kushaagrasood/led-dmx-app.git
cd led-dmx-app
./gradlew testDebugUnitTest assembleDebug
```
    Debug APK output: app/build/outputs/apk/debug/app-debug.apk.

## Architecture

    Kotlin, Jetpack Compose, Material 3 (Min SDK 26, Target SDK 37), single-activity MVVM with StateFlow.

    Two-lane BleCommandQueue (≥45 ms pacing): FIFO critical lane (power, modes, timers, chip config) + conflated stream lane (wheel/slider drags, FFT frames).

    Persistence: Jetpack DataStore (preferences/last state) + Room (favorites, schedules, custom scenes).

## Disclaimer & License

Independent clean-room open-source project for hardware interoperability. Not affiliated with or endorsed by LED LAMP or any LED strip manufacturer; contains no vendor code.

Licensed under the terms in [LICENSE](LICENSE).
