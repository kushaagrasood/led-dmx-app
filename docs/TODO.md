# LEDDMX Controller — Living Backlog

> Workflow rules live in [AGENTS.md](../AGENTS.md#living-backlog-docstodomd).  
> Before drafting any milestone or task plan, read this file and propose open `[ ]` items whose tag or touched files match the task. After `./gradlew testDebugUnitTest assembleDebug` passes, mark completed items `[x]` with a brief completion note.

---

## Phase A — M2.5 Hotfix (`T-01`–`T-06`)
- [x] **T-01** `[ble, protocol]` Fix `0x06` Play/Pause polarity (`0x01` = Pause, `0x00` = Play/Resume) in `docs/PROTOCOL.md`, `LedDmxProtocol.kt`, `LedRepository.kt`, and unit tests. *(Done: added `PLAY_STATE_RESUME`/`PLAY_STATE_PAUSE` + `playPause(Boolean)` overload, updated `LedRepository.setModePlaying`, and added explicit unit tests.)*
- [x] **T-02** `[ui, settings]` Fix Calibration Test R/G/B swatches in `CalibrationWizardCard.kt` to pure `#FF0000` / `#00FF00` / `#0000FF` + 1-line helper text. *(Done: updated pure RGB constants/labels, added helper line, and added crisp dot outline for light/dark themes.)*
- [x] **T-03** `[ui, modes]` Remove non-working `0x0D` Direction button from `ModesScreen.kt` dock and replace the large dock with a compact floating 2-button pill (Pause/Play + expandable Tune card for Speed & Brightness). Note `0x0D` applies to custom DIY `0x0E` modes only in `docs/PROTOCOL.md`. *(Done: replaced `ModesStickyDock` with `ModesFloatingToolbar`, added `324.dp` expanded grid clearance, and documented `0x0D` scope in `PROTOCOL.md`.)*
- [x] **T-04** `[ui, chrome]` Add `Icons.Rounded.BluetoothConnected` / `BluetoothSearching` / `BluetoothDisabled` to the top BLE status pill in `TopChrome.kt`. *(Done: replaced bare status dot with `16.dp` state-aware Material Bluetooth icons inside `48.dp` touch target.)*
- [x] **T-05** `[ui, color]` Move White Kelvin slider into a default-collapsed expandable card at the bottom of `ColorScreen.kt`. *(Done: moved below Custom Swatches with `rememberSaveable` collapsed default and removed duplicate inner label row.)*
- [x] **T-06** `[test, ci]` Guard `ModeCatalogTest.kt` XML reference parity check with `Assume.assumeTrue(xmlFile.exists())` so CI passes when `docs/reference/` is absent, while keeping pure-Kotlin 211-mode/typo assertions unconditional. *(Done: added `allModes_has211EntriesAndFixedTyposWithoutXml()` and `Assume.assumeTrue` guard in `parseDmx03ModelXml()`.)*

---

## Phase B — M3 Sync + Schedule / Sleep (`T-07`–`T-10`)
- [ ] **T-07** `[ui, schedule]` Replace hour/minute steppers with an iOS-style snapping wheel time picker in `ScheduleEditorSheet.kt`.
- [ ] **T-08** `[service, sleep, ui]` Add custom minute picker (`1–180m`) for Sleep Fade-Out hosted in `LedControlService`.
- [ ] **T-09** `[service, schedule]` Add schedule execution alerts via `AlarmManager` mirror (in-app toast when open, opt-in `POST_NOTIFICATIONS` when closed).
- [ ] **T-10** `[data, privacy]` Leave `DEFAULT_MAC` empty on fresh install for public repo readiness.

---

## Phase C — M4 PixelPlayer M3 Expressive Overhaul + Custom Presets (`T-11`–`T-14`)
- [ ] **T-11** `[ui, theme]` PixelPlayer-inspired Material 3 Expressive redesign (`app/src/main/res/font/roboto_flex.ttf` variable font axes, tonal surfaces replacing noisy `1.dp` outlines, floating pill bottom nav bar, elongated/squircle M3E button groups, wavy/chunky sliders).
- [ ] **T-12** `[ui, nav]` Directional slide + fade `AnimatedContent` screen transitions synced with bottom nav pill.
- [ ] **T-13** `[ui, chrome]` Elongated M3E Power button reflecting active DMX mode gradient (`previewColors`) or solid RGB.
- [ ] **T-14** `[data, db, ui]` Room-backed editable/creatable/deletable Quick Scenes (Solid RGB, Kelvin, or DMX Mode + fix light-theme contrast).

---

## Backlog (`T-15`–`T-16`)
- [ ] **T-15** `[ble, ui, modes]` Custom DIY multi-color/mode-chain builder (`0x0E`/`0x13`/`0x0D`) & Smart Forward↔Backward mode pair flip.
- [ ] **T-16** `[hardware, schedule]` Verify weekly repeat hardware timer firing across days on `LEDDMX-03-6BC8`.
