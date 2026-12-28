# LEDDMX Controller — Product & Milestone Specification

## Goal
Native Android app (Kotlin, Jetpack Compose, Material 3, OLED dark default) for
`LEDDMX-03-6BC8` (`41:42:FE:95:6B:C8`, 200-pixel GRB addressable neon strip),
replacing the unstable stock `LED LAMP` app.

## Navigation & Persistent Chrome
- **Top Bar:** Strip name (`LEDDMX-03`), live BLE connection pill (Connected / Connecting /
  Disconnected — tap to reconnect or open device picker sheet), Settings icon, glowing Power button.
- **Bottom Nav (4 tabs):** `Color`, `Modes`, `Sync`, `Schedule`.
- **Zero-Friction Launch:** Opens directly into `Color` and auto-connects to the saved MAC.

## Milestones

### Milestone 0 — Design Tokens & Protocol Completion
- Fetch Google Stitch project via Stitch MCP and generate `docs/DESIGN.md`.
- Inspect `docs/reference/TimerFragment.java`, `ModeFragment.java`, and `arrays.xml`
  to finalize `sendTime`/`endTime` byte fields and the 210 DMX mode list in `docs/PROTOCOL.md`.

### Milestone 1 — Core BLE Engine + Color Studio (MVP)
- `ble/`: `BleScanner`, `LedGattClient`, `BleCommandQueue` (two-lane, >=45ms pacing), `LedDmxProtocol` + JUnit tests.
- `data/`: DataStore preferences (MAC, pixelCount=200, rgbOrder=GRB, last power/color/brightness).
- `ui/`: Material 3 OLED theme from `docs/DESIGN.md`, `ColorScreen` (HSV wheel, Warm/Cool Kelvin bar,
  brightness slider clamped 1..100, hex/RGB readout, quick scenes, custom swatches), and Settings Raw Hex Console.
- Hardware smoke-test on OnePlus Nord 4 before starting Milestone 2.

### Milestone 2 — Categorized Modes, Hardware Calibration & Timers
- `data/`: Complete `ModeCatalog` parsed from `docs/reference/arrays.xml` + Room DB (favorite modes, saved palettes, schedules).
- `ModesScreen`: Search bar, category chips (`Favorites`, `Chase/Trailing`, `Breathing/Fade`, `Rainbow`, `Strobe/Jump`),
  2-column card grid, sticky bottom dock (Speed, Brightness, Direction toggle, Play/Pause).
- `Settings → Calibration Wizard`: Pixel count slider (`1..1024`) + interactive RGB order test (`1..12` via `setConfigSPI`).
- `ScheduleScreen`: Hardware weekly On/Off timers (auto clock-sync via `endTime` + `sendTime`, clear via `closeTime`)
    + software Sleep Fade-Out (`15m`, `30m`, `60m` smooth dim-to-off).

### Milestone 3 — Smarter Audio & System Integration
- `SyncScreen`:
    1. **Strip Mic (Hardware EQ):** Cleanly labeled modes `1..4` (`0x0B`) + Sensitivity slider (`0x0C`).
    2. **Phone Mic Beat Sync:** `AudioRecord` PCM + Kotlin Radix-2 FFT running in a `connectedDevice|microphone`
       Foreground Service, streaming coalesced RGB frames at ~20 Hz.
    3. **Now Playing Ambient Sync:** `NotificationListenerService` + Palette API matching active media artwork.
- **Quick Settings Tile (`TileService`):** One-tap strip power toggle from the Android shade.