# LedDmx v1.0.0

First stable release of **LedDmx**, an open-source native Android controller for `LEDDMX-03` BLE addressable RGBIC LED strips built with Kotlin, Jetpack Compose, and Material 3 Expressive.

## Highlights

- **Color Studio:** Responsive HSV color wheel with live hex/RGB readout, hardware-safe Brightness (`1–100%`), collapsible White Kelvin (`2700K–6500K`), vivid 100%-saturation default swatches, and editable Quick Scenes supporting solid colors, white temperatures, or DMX modes.
- **211 Built-in DMX Modes:** Searchable, categorized catalog (`AUTO` + modes `#001`–`#210`) with persistent favorites, a compact floating `Pause / Tune` toolbar, and hardware-verified play/pause control.
- **Audio Sync:** Onboard hardware microphone EQ modes (`1–4`) with sensitivity control and local on-device FFT Phone Beat Sync.
- **Hardware Schedules & Sleep Fade-Out:** Up to 16 on-strip weekly RTC timers with infinite-scroll time wheels, alarm-mirrored execution alerts, and custom `1–180m` smooth dim-to-off sleep fades that automatically restore `100%` brightness on next wake.
- **Material 3 Expressive Experience:** Variable `Roboto Flex`, `Roboto Mono`, and `Roboto Serif` typography, swipeable tabs synced to a detached floating navigation dock, mode-aware power pill, system-respecting haptics, Quick Settings tile, and 4 dark/light themes.

### Added

- **BLE Engine & Diagnostics:** Paced two-lane Bluetooth LE command queue (`≥45 ms`) with zero Location permission requirements, automatic reconnect to your paired strip, unfiltered device picker with a *Show all devices* toggle, pixel/RGB-order Calibration Wizard (`1–1024` pixels, 12 channel orders, pure R/G/B test swatches), and a Raw Hex Console.
- **Custom Quick Scenes & Swatches:** Create, edit, and delete Quick Scenes targeting Solid RGB, White Kelvin, or any DMX mode (with custom brightness and speed), confirmation dialog before resetting presets, and vivid primary default swatches with one-tap reset.
- **Audio Sync Modes:**
  - *Strip Mic:* Hardware onboard microphone EQ (`Classic Bars`, `Center Pulse`, `Spectrum Flow`, `Bass Flash`) and sensitivity slider.
  - *Phone Beat:* Opt-in microphone FFT beat detector with 8-band live visualizer, BPM readout, palette presets, and background foreground-service support.
- **Schedules, Alerts & Quick Settings:** On-strip timer sync with clock sync, foreground snackbar alerts and optional background exact-alarm notifications, Android Quick Settings power tile, and update-safe backup rules for preferences and database storage.

### Fixed

- Corrected Play/Pause (`0x06`) hardware polarity so Pause and Resume behave accurately on `LEDDMX-03` controllers.
- Locked Strip Mic hardware EQ and sensitivity commands to the physical onboard microphone channel (`ch = 0x00`).
- Restored `100%` brightness automatically when turning the strip back on after a completed Sleep Fade-Out (including via Quick Settings tile or mode changes), and disabled starting a new sleep fade while the strip is off.
- Fixed schedule execution alerts by adding exact-alarm support, Doze-safe fallback scheduling, foreground minute monitoring, and deduplicated one-shot handling.

### Performance

- Smooth 120Hz scrolling and tab switching by composing only the active tab on demand, deferring animated slider waves and beat glows to the Draw phase, caching gradient brushes, consolidating variable font instances, isolating mode-list filtering from live color/BLE updates, and throttling rapid haptic ticks.

### Changes Since v0.9.0-beta.1

- Removed album-art media sync and its Notification Access listener service so GitHub APK sideloads no longer trigger Google Play Protect Enhanced Fraud Protection warnings (Audio Sync now focuses on Strip Mic and Phone Beat).
- Added a new adaptive app launcher icon with monochrome support for Android 13+ Material You themed home screens.
- Switched release packaging to per-architecture APK splits (`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `universal`) for smaller downloads.
- Updated GitHub Releases to publish structured release notes and separate stable releases from pre-releases automatically.

## Which APK should I download?

- **`arm64-v8a`** — Almost all modern Android phones (recommended).
- **`armeabi-v7a`** — Older 32-bit Android devices.
- **`x86_64`** — Android emulators and x86_64 tablets/Chromebooks.
- **`universal`** — Works on any device if you are unsure.

> **Upgrade note:** Installing `v1.0.0` over `v0.9.0-beta.1` preserves your paired strip, custom Quick Scenes, favorites, swatches, and schedules. Because `LEDDMX-03` controllers allow only one BLE connection at a time, force-stop the stock `LED LAMP` app before connecting.
