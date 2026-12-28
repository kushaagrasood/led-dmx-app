# LEDDMX-03 BLE Protocol Specification

## Target Hardware
- Device Name: `LEDDMX-03-6BC8` (prefix filter: `LEDDMX-03-`)
- Default MAC: `41:42:FE:95:6B:C8`
- Addressable IC Strip: Default `200` pixels (`SETPIX`, range `1..1024`), default RGB order `GRB` (code `3`)
- Connection Limit: Single BLE client only (write-only state; persist last state locally)

## GATT Profile
- Primary Service: `0000ffe0-0000-1000-8000-00805f9b34fb`
- Write Char (use `WRITE_TYPE_NO_RESPONSE`): `0000ffe1-0000-1000-8000-00805f9b34fb`
- Notify Char: `0000ffe2-0000-1000-8000-00805f9b34fb`

## Verified 9-Byte Frames (`LEDDMX-03-` Branch of `NetConnectBle.java`)
All standard frames start with `0x7B` (`123`) and end with `0xBF` (`191`). Timer frames start with `0x8B` (`139`).

| Command | 9-Byte Hex Frame | Notes |
| :--- | :--- | :--- |
| Power ON | `7B FF 04 01 FF FF FF FF BF` | Alt fallback: `7B 04 04 01 FF FF FF FF BF` |
| Power OFF | `7B FF 04 00 FF FF FF FF BF` | Alt fallback: `7B 04 04 00 FF FF FF FF BF` |
| Static RGB | `7B FF 07 [R] [G] [B] FF FF BF` | `R,G,B` in `0x00..0xFF` (`setDmxRgb` uses `0x00` at byte 6) |
| Brightness | `7B FF 01 [B1] [pct] [src] FF FF BF` | `pct` = `1..100`, `B1 = (pct * 32) / 100`, `src` = `0` (RGB/Mode) or `1` (Music) |
| Dim / White | `7B FF 09 [B1] [val] FF FF FF BF` | `val` = `0..100`, `B1 = (val * 32) / 100` |
| Built-in Mode | `7B FF 03 [idx] FF FF FF FF BF` | `idx` = mode index (`0..255`) |
| Mode Speed | `7B FF 02 [spd] FF 00 FF FF BF` | `spd` = `0..100` |
| Play / Pause | `7B FF 06 [state] FF FF FF FF BF` | `0x01` = Pause, `0x00` = Play / Resume (verified on `LEDDMX-03-6BC8` hardware) |
| Direction | `7B FF 0D [dir] FF FF FF FF BF` | `0x00` forward, `0x01` reverse (applies to custom DIY `0x0E` modes only; built-in `1..210` DMX patterns use separate Forward/Backward mode codes) |
| Hardware Mic EQ | `7B FF 0B [mode] [ch] FF FF FF BF` | `mode` = `1..4`; `ch = 0x00` = physical onboard microphone (reacts directly to ambient sound on `LEDDMX-03-6BC8`), `ch = 0x01` = app-driven music mode (expects continuous `src = 1` amplitude frames; does not react to room noise standalone) |
| Mic Sensitivity | `7B FF 0C [sens] [ch] FF FF FF BF` | `sens` = `0..100`; `ch = 0x00` = physical onboard microphone, `ch = 0x01` = app-driven music mode (expects continuous `src = 1` amplitude frames) |
| Chip Config (`SETPIX` + Sort) | `7B FF 05 04 [hi] [lo] [sort] FF BF` | `pix` = `1..1024` big-endian (`hi = pix >> 8`, `lo = pix & 0xFF`); `GRB` = `3` |
| Custom Color Slot | `7B [pos] 0E [flag] [R] [G] [B] [len] BF` | `pos` = `1..len`, `flag` = `0xFE` (jump) or `0xFD` (gradual) |
| Custom Mode / Cycle | `7B FF 13 [mode] FF FF FF FF BF` | Cycle trigger: `7B FF 0F 01 FF FF FF FF BF` |
| Clear Timers | `8B FF FF FF FF FF FF FF BF` | Clears hardware schedules |

## RgbOrder

| Label | Code | Label | Code |
| :--- | :---: | :--- | :---: |
| RGB | 1 | RGBW | 7 |
| RBG | 2 | RBGW | 8 |
| GRB (default) | 3 | GRBW | 9 |
| GBR | 4 | GBRW | 10 |
| BRG | 5 | BRGW | 11 |
| BGR | 6 | BGRW | 12 |

## Verified Built-in Modes (`ModeFragment.dmx03Model()` + `docs/reference/arrays.xml`)
- **Resource Array:** `<array name="dmx03_model">` in `docs/reference/arrays.xml` (lines 279–491).
- **Entry Count:** **211 items** total — `AUTO,255` followed by 210 numbered effects (`1` through `210`).
- **String Format:** `"<DisplayName>,<ModeCode>"`, split on the **last comma**:
  - Display name: `entry.substring(0, entry.lastIndexOf(","))` (e.g. `"1:Forward Dreaming"`, `"AUTO"`).
  - Wire mode code: `entry.substring(entry.lastIndexOf(",") + 1).trim().toInt()` (e.g. `255` for `AUTO`, `1..210` for numbered modes).
- **Wire Command:** `7B FF 03 [ModeCode] FF FF FF FF BF` — always send the parsed `ModeCode` after the comma, **never** the list index.
- **Stock Array Notes:**
  - `AUTO` is index 0 in the array with wire code `0xFF` (`255`).
  - Entries `198`, `200`, and `202` contain stock label typos (`Forward Swab CN/VT/WH` instead of `Backward Swab CN/VT/WH`), though their wire codes (`198`, `200`, `202`) are sequential and valid.

## Verified Hardware Timers (`TimeActivity.java` + `NetConnectBle.java`)
The `LEDDMX-03-` controller supports up to **16** hardware schedules (`slotIdx` in `0..15`). When committing schedules, the stock app sends one `sendTime` frame per enabled schedule (`type == 1`) spaced by `300 ms`, followed by a single `endTime` commit & clock-sync frame.

| Step | 9-Byte Hex Frame (`LEDDMX-03-`) | Exact Byte Mapping |
| :--- | :--- | :--- |
| 1. Each enabled schedule (`sendTime`) | `8B [param] [action] [days] [schH] [schM] [nowH] [nowM] BF` | `0x8B` (`139`), `param`, `action`, `days`, `schH`, `schM`, `nowH`, `nowM`, `0xBF` (`191`) |
| 2. Commit + clock sync (`endTime`) | `7B FF 10 [currentDay] [enabledCount] FF [nowH] [nowM] BF` | Sent once after all enabled `sendTime` frames finish (`LEDDMX-03-` falls into the `else` branch of `NetConnectBle.endTime()`) |
| 3. Clear all timers (`closeTime`) | `8B FF FF FF FF FF FF FF BF` | Disables/clears all stored hardware schedules |

### Exact Timer Field Definitions
- **`currentDay` (`1..7`, ISO-8601):** Computed by `TimeActivity.getWeekOfDate(Date)` as `Monday = 1`, `Tuesday = 2`, `Wednesday = 3`, `Thursday = 4`, `Friday = 5`, `Saturday = 6`, `Sunday = 7`.
- **`param` (`Byte 1` of `sendTime`):** `(currentDay << 4) | slotIdx` where `currentDay` is `1..7` (upper nibble) and `slotIdx` is the 0-based schedule slot `0..15` (lower nibble).
- **`action` (`Byte 2` of `sendTime`):** Mapped via `TimeActivity.dmx[modeIdx]` (matching `<array name="timer_model_dmx">`):
  - `0x00` (`0`) = **Turn Off**
  - `0xFE` (`254`) = **Turn On**
  - `0xFF` (`255`) = **AUTO**
  - `0x01..0xD2` (`1..210`) = **Built-in DMX Mode 1..210**
- **`days` (`Byte 3` of `sendTime`):** 7-bit weekday repeat bitmask aligned to `<array name="week">` (`Sun-0` .. `Sat-6`):
  - `0x01` (`1`) = Sunday, `0x02` (`2`) = Monday, `0x04` (`4`) = Tuesday, `0x08` (`8`) = Wednesday, `0x10` (`16`) = Thursday, `0x20` (`32`) = Friday, `0x40` (`64`) = Saturday.
  - `0x7F` (`127`) = Every day; `0x00` = One-shot (no repeat).
- **`schH` / `schM` (`Bytes 4..5`):** Scheduled trigger hour (`0..23`) and minute (`0..59`).
- **`nowH` / `nowM` (`Bytes 6..7`):** Phone's current local hour (`0..23`) and minute (`0..59`) used to sync the controller's internal clock.
- **`enabledCount` (`Byte 4` of `endTime`):** Total count of enabled schedules (`0..16`) transmitted in step 1.