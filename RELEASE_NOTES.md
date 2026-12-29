# LedDmx v1.0.1

Native open-source Android controller for `LEDDMX-03` BLE addressable RGBIC LED strips, built with Kotlin, Jetpack Compose, and Material 3 Expressive.

## Highlights

- **Colour Studio:** Responsive HSV colour wheel with live hex/RGB readout, hardware-safe Brightness (`1–100%`), collapsible White Kelvin (`2700K–6500K`), vivid 100%-saturation swatches, and editable Quick Scenes (Solid RGB, Kelvin, or DMX modes).
- **211 Built-in DMX Modes:** Searchable, categorised catalogue (`AUTO` + `#001`–`#210`) with persistent favourites and a floating `Pause / Tune` toolbar.
- **Audio Sync:** Onboard hardware microphone EQ (`Classic Bars`, `Centre Pulse`, `Spectrum Flow`, `Bass Flash`) with sensitivity control, plus local on-device FFT Phone Beat Sync.
- **Schedules & Sleep Fade-Out:** Up to 16 on-strip weekly RTC timers with infinite-scroll time wheels, alarm-mirrored alerts, and custom `1–180m` smooth dim-to-off sleep fades that restore `100%` brightness on wake.
- **Material 3 Expressive & System Tools:** Variable `Roboto Flex` / `Roboto Mono` / `Roboto Serif` typography, swipeable 120Hz tabs, Quick Settings power tile, collapsible Calibration Wizard (`1–1024` px, 12 RGB orders), system haptics, zero Location permissions, and 4 dark/light themes.

### Changed in v1.0.1

- Updated UI labels and documentation across the app to Indian English (`Colour`, `Colour Studio`, `Favourites`, `Centre Pulse`).
- Added app screenshots to the repository documentation.

## Which APK should I download?

- **`arm64-v8a`** — Almost all modern Android phones (recommended).
- **`armeabi-v7a`** — Older 32-bit Android devices.
- **`x86_64`** — Android emulators and x86_64 tablets/Chromebooks.
- **`universal`** — Works on any device if you are unsure.

> **Upgrade note:** Installing `v1.0.1` over `v1.0.0` or `v0.9.0-beta.1` preserves your paired strip, custom Quick Scenes, favourites, swatches, and schedules. Force-stop the stock `LED LAMP` app before connecting (`LEDDMX-03` strips accept one BLE client at a time).
