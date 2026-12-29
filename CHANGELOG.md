# Changelog

All notable changes to **LedDmx** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [v1.0.1] - 2026-12-30

### Added

- Added app screenshots across the repository README.

### Changed

- Standardised user-facing UI labels, accessibility descriptions, and documentation on Indian English (`Colour`, `Colour Studio`, `Solid Colour`, `Favourites`, `Centre Pulse`, `analysed`).

## [v1.0.0] - 2026-12-30

### Added

- **Color Studio:** Interactive HSV color wheel with live hex/RGB readout, hardware-safe Brightness (`1–100%`), collapsible White Kelvin (`2700K–6500K`), vivid 100%-saturation default swatches (`#FF0000`, `#FF6A00`, `#FFFF00`, `#00FF00`, `#00FFFF`, `#0000FF`, `#9000FF`, `#FF00AA`) with one-tap reset, and Room-backed editable Quick Scenes (Solid RGB, Kelvin, or DMX modes) with a reset confirmation dialog.
- **211 Built-in DMX Modes:** Searchable, categorized effect catalog (`AUTO` + modes `#001`–`#210`, including fixed labels for modes `198`, `200`, and `202`) with persistent favorites and a compact floating `Pause / Tune` toolbar.
- **Audio Sync:**
  - *Strip Mic:* Onboard hardware microphone EQ modes (`1–4`) and sensitivity control (`0–100%`) with quick exit back to static color or DMX mode.
  - *Phone Beat:* Opt-in on-device 1024-point Radix-2 FFT beat detector with 8-band visualizer, BPM readout, palette selector, noise gate, and foreground service support.
- **Hardware Schedules & Sleep Fade-Out:** Room-backed weekly timers (up to 16 hardware RTC slots synced with 300 ms spacing and clock sync), infinite-scroll time wheel picker defaulting to current time, foreground snackbar & opt-in background schedule alerts with exact-alarm deep-link, and custom `1–180m` smooth dim-to-off sleep fades hosted in a foreground service.
- **System Integration & Diagnostics:** Android Quick Settings power toggle tile (with cold-start auto-connect), collapsible Calibration Wizard (`1–1024` pixels, 12 RGB orders, pure `#FF0000`/`#00FF00`/`#0000FF` test buttons, Reset to Defaults), Raw Hex Console, and update-safe Android Backup/Data Extraction rules for DataStore and Room.
- **Material 3 Expressive UI & Haptics:** Bundled variable `Roboto Flex`, `Roboto Mono` (`tnum`), and `Roboto Serif` typography, detached floating bottom navigation pill, swipeable `HorizontalPager` tabs with isolated Color Wheel gestures, elongated mode-aware Power pill, system-respecting haptics (`AppHaptics`), and 4 themes (*Pastel Charcoal*, *Midnight Indigo*, *Warm Cream*, *Crisp Daylight*).
- **Adaptive Launcher Icon & ABI Splits *(since v0.9.0-beta.1)*:** New adaptive launcher icon with Android 13+ monochrome themed icon support, plus per-ABI release APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`).

### Changed

- Left the default device MAC empty on fresh installs so new users land cleanly in the Device Picker without pre-configured hardware addresses.
- Enabled full R8 release optimization with explicit keep rules for coroutines, Room, and ProcessLifecycleOwner.
- Updated release packaging to build per-ABI APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`) and attach curated release notes *(since v0.9.0-beta.1)*.

### Removed

- Removed album-art media ambient sync, its Notification Access listener service, and the `androidx.palette` dependency *(since v0.9.0-beta.1)* to avoid Google Play Protect Enhanced Fraud Protection warnings on GitHub APK sideloads; Audio Sync now provides Strip Mic and Phone Beat.

### Fixed

- Corrected `0x06` Play/Pause wire polarity (`0x01` = Pause, `0x00` = Play/Resume) and removed the non-functional `0x0D` direction toggle from built-in DMX modes.
- Locked Strip Mic hardware EQ (`0x0B`) and sensitivity (`0x0C`) commands to the physical onboard microphone channel (`ch = 0x00`).
- Automatically restored `100%` brightness on the next power-on (via Power pill, Quick Settings tile, or mode switch) after a Sleep Fade-Out finishes turning the strip off, and disabled starting sleep fades while the strip is off.
- Fixed schedule execution alerts with `SCHEDULE_EXACT_ALARM`, Doze-safe `setAndAllowWhileIdle` fallback, foreground minute watcher, shared trigger deduplication, and automatic one-shot disablement.

### Performance

- Eliminated 120Hz scrolling and tab-swipe jank by setting `HorizontalPager(beyondViewportPageCount = 0)`, deferring wavy slider and beat-glow animations to the Draw phase with `Path.rewind()`, gating animations on active visibility and sync state, annotating UI models `@Immutable`, isolating mode-list filtering and closed-sheet hex logs in `MainViewModel`, caching gradient brushes, consolidating variable font families from 10 to 7, and adding a 35 ms cooldown to rapid haptic ticks.

## [v0.9.0-beta.1] - 2026-12-29

- Initial public pre-release beta featuring Color Studio, 211 DMX modes, Audio & Media Sync, Hardware Schedules & Sleep Fade-Out, Quick Settings tile, Material 3 Expressive typography, swipe navigation, system haptics, and 120Hz Compose optimizations.
