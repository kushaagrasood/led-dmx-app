# LEDDMX-03 — Design System & Component Specification

> Source of Truth: Google Stitch project **RGBIC Neon Controller App** (`projects/7199432649473069586`)  
> Design System Asset: **LEDDMX-03 — Design System** (`assets/canvas_node_node_6537514038062965655`)  
> Screens: **Color Studio**, **Modes Browser**, **Audio & Media Sync**, **Schedules & Sleep**

---

## 1. Visual Direction
**Google Pastel Material 3 Expressive** anchored in OLED-friendly dark surfaces with dynamic LED ambient glow:
- Default theme is **Pastel Charcoal** (warm dark `#100E08` canvas, `#000000` lowest OLED layer, `#1D1910` elevated containers) paired with soft pastel sand (`#DCC487`), sage mint (`#ABCFB8`), and sky blue (`#B9D3FF`) tonal accents.
- Supports **4 selectable colour schemes** in Settings:
  1. **Pastel Charcoal** *(Default Dark)* — Canvas `#100E08`, Card `#1D1910`
  2. **Midnight Indigo** *(Dark)* — Canvas `#090B14`, Card `#161929`
  3. **Warm Cream** *(Light)* — Canvas `#FFF8F1`, Card `#F6EDDD`
  4. **Crisp Daylight** *(Light)* — Canvas `#F7F8FA`, Card `#FFFFFF`
- Active LED controls (color wheel, power button, top ambient header glow) reflect the live selected LED color (`--led-color`, glow alpha `0.28`).

---

## 2. Color Tokens

### OLED Dark Palette (`Pastel Charcoal` — Default)
| Material 3 Role | Hex | Usage |
| :--- | :--- | :--- |
| `primary` | `#DCC487` | Active LED controls, selected filter chips, primary CTA, active switch track |
| `onPrimary` | `#4E3E0E` | Text/icons on `primary` |
| `primaryContainer` | `#61511F` | Tonal active containers, nav bar active indicator |
| `onPrimaryContainer` | `#FAE1A1` | Text/icons on `primaryContainer` |
| `secondary` | `#ABCFB8` | Tactile squircle controls, power button accent, secondary highlights |
| `onSecondary` | `#274736` | Text/icons on `secondary` |
| `secondaryContainer` | `#224231` | Secondary tonal surfaces |
| `onSecondaryContainer` | `#A4C8B1` | Text/icons on `secondaryContainer` |
| `tertiary` | `#B9D3FF` | Cool Kelvin / accent highlights |
| `onTertiary` | `#284874` | Text/icons on `tertiary` |
| `tertiaryContainer` | `#A6C5F8` | Tertiary tonal container |
| `onTertiaryContainer` | `#1D3F6A` | Text/icons on `tertiaryContainer` |
| `error` | `#F97758` | Disconnected/error states, destructive actions |
| `onError` | `#450900` | Text/icons on `error` |
| `errorContainer` | `#85230A` | Error chip/banner surface |
| `onErrorContainer` | `#FF9B82` | Text/icons on `errorContainer` |
| `background` | `#100E08` | Main app canvas |
| `onBackground` | `#EFE4D1` | Primary text on canvas |
| `surface` | `#100E08` | Base surface |
| `surfaceDim` | `#100E08` | Dimmed surface |
| `surfaceBright` | `#312C1F` | Brightest dark surface |
| `surfaceContainerLowest` | `#000000` | True OLED black backdrop / recessed wells |
| `surfaceContainerLow` | `#16130B` | Subtle grouped surface |
| `surfaceContainer` | `#1D1910` | Standard elevated card (`charcoal-card`) |
| `surfaceContainerHigh` | `#231F15` | Hover/pressed card, secondary buttons |
| `surfaceContainerHighest` | `#2A2519` | Slider tracks, inactive toggles, day pills |
| `onSurface` | `#EFE4D1` | Primary text & icons |
| `surfaceVariant` | `#2A2519` | Variant container |
| `onSurfaceVariant` | `#B3AA98` | Secondary text, helper labels, inactive icons |
| `outline` | `#7C7565` | High-contrast borders, inactive switch border |
| `outlineVariant` | `#4D4739` | `1.dp` hairline card & button borders |
| `inverseSurface` | `#FFF8F1` | Snackbar / inverse tooltip surface |
| `inverseOnSurface` | `#59554C` | Text on `inverseSurface` |
| `inversePrimary` | `#6F5D2A` | Action text on `inverseSurface` |
| `scrim` / `shadow` | `#000000` | Modal scrims & shadows |

### Light Palette (`Warm Cream`)
| Role | Hex | Role | Hex |
| :--- | :--- | :--- | :--- |
| `primary` | `#725D1B` | `onPrimary` | `#FFF8EF` |
| `primaryContainer` | `#FEE090` | `onPrimaryContainer` | `#634F0D` |
| `secondary` | `#456653` | `onSecondary` | `#E6FFED` |
| `secondaryContainer` | `#C7EBD4` | `onSecondaryContainer` | `#385847` |
| `tertiary` | `#41608D` | `onTertiary` | `#F8F8FF` |
| `tertiaryContainer` | `#A6C5F8` | `onTertiaryContainer` | `#1D3F6A` |
| `error` | `#A73B21` | `onError` | `#FFF7F6` |
| `errorContainer` | `#FD795A` | `onErrorContainer` | `#6E1400` |
| `background` / `surface` | `#FFF8F1` | `onBackground` / `onSurface` | `#373225` |
| `surfaceDim` | `#E3D9C6` | `surfaceContainerLowest` | `#FFFFFF` |
| `surfaceContainerLow` | `#FBF3E4` | `surfaceContainer` | `#F6EDDD` |
| `surfaceContainerHigh` | `#F1E7D6` | `surfaceContainerHighest` | `#ECE1CE` |
| `onSurfaceVariant` | `#655E4F` | `outline` / `outlineVariant` | `#827A6A` / `#BAB19F` |

### Semantic BLE & LED Tokens
| Token | Dark Hex | Light Hex | Usage |
| :--- | :--- | :--- | :--- |
| `bleOnline` | `#7BDA9D` | `#006D3D` | Connected status dot |
| `onBleOnline` | `#00391D` | `#FFFFFF` | Text on `bleOnline` |
| `bleOnlineContainer` | `#00522D` | `#97F7B7` | Connected BLE pill background |
| `onBleOnlineContainer` | `#97F7B7` | `#00210F` | Connected BLE pill text/icon |
| `bleAmber` | `#E8C349` | `#725C00` | Connecting / scanning dot |
| `onBleAmber` | `#3C2F00` | `#FFFFFF` | Text on `bleAmber` |
| `bleAmberContainer` | `#564500` | `#FFE083` | Connecting BLE pill background |
| `onBleAmberContainer` | `#FFE083` | `#231B00` | Connecting BLE pill text/icon |
| `ledCyan` | `#80DEEA` | `#80DEEA` | Mode preview gradient / swatch |
| `ledViolet` | `#D0BCFF` | `#D0BCFF` | Mode preview gradient / swatch |
| `ledSunset` | `#FFB4AB` | `#FFB4AB` | Kelvin warm end (2700K) / Sunset scene |
| `ledWarmWhite` | `#FFE0B2` | `#FFE0B2` | Kelvin mid (4200K) / Warm White |
| `ledCoolBlue` | `#B9D3FF` | `#B9D3FF` | Kelvin cool end (6500K) |

---

## 3. Typography
- **Typeface:** `Roboto Flex` (fallback: `Roboto`, `Noto Sans`).
- **Expressive Display Headers:** Wide-axis bold (`wdth = 120`, `wght = 700`) for screen titles (`Color Studio`, `Modes`, `Audio Sync`, `Schedules`).
- **Numeric Figures:** Use `fontFeatureSettings = "tnum"` (`tabular-nums`) for all hex readouts (`#DCC487`), RGB tuples (`220,196,135`), Kelvin (`4200K`), percentages (`84%`), BPM (`124 BPM`), and times (`08:30`, `15m`).

| Token | Compose Role | Size | Weight | Line Height | Letter Spacing |
| :--- | :--- | :---: | :---: | :---: | :---: |
| `display-lg` | `displayLarge` | `36.sp` | `700` (Bold) | `40.sp` | `-0.5.sp` |
| `display-lg-mobile` | `displayMedium` | `28.sp` | `700` (Bold) | `34.sp` | `-0.25.sp` |
| `headline-lg` | `headlineLarge` | `24.sp` | `700` (Bold) | `30.sp` | `-0.25.sp` |
| `headline-md` | `headlineMedium` | `20.sp` | `600` (SemiBold) | `26.sp` | `-0.15.sp` |
| `title-md` | `titleMedium` | `16.sp` | `600` (SemiBold) | `22.sp` | `0.sp` |
| `body-md` | `bodyMedium` | `14.sp` | `400` (Normal) | `20.sp` | `0.1.sp` |
| `body-sm` | `bodySmall` | `12.sp` | `400` (Normal) | `16.sp` | `0.2.sp` |
| `label-lg` | `labelLarge` | `14.sp` | `500` (Medium) | `20.sp` | `0.1.sp` |
| `label-md` | `labelMedium` | `12.sp` | `500` (Medium) | `16.sp` | `0.4.sp` |
| `label-sm` | `labelSmall` | `12.sp` | `500` (Medium) | `14.sp` | `0.4.sp` |
| `mono-md` | Custom / `tnum` | `13.sp` | `500` (Medium) | `18.sp` | `0.1.sp` |
| `mono-sm` | Custom / `tnum` | `12.sp` | `500` (Medium) | `14.sp` | `0.1.sp` |

---

## 4. Layout, Spacing, Shapes & Motion

### Spacing Scale
| Token | Value | Usage |
| :--- | :---: | :--- |
| `gutter-xs` | `4.dp` | Tight badge/pill internal spacing |
| `gutter-sm` | `8.dp` | Icon-to-label gap, compact row gaps |
| `gutter-md` | `12.dp` | Card-to-card vertical/grid gap |
| `gutter-lg` | `16.dp` | Page horizontal margin (`page-margin`), card internal padding |
| `gutter-xl` / `section` | `24.dp` | Major section separation, primary button horizontal padding |

### Chrome & Touch Targets
- **Base Mobile Viewport:** `390.dp` width; `16.dp` horizontal page margins.
- **Persistent Top Bar:** `64.dp` height.
- **Bottom Navigation Bar:** `72.dp` height, 4 destinations (`Color`, `Modes`, `Sync`, `Schedule`).
- **Minimum Touch Target:** `48.dp × 48.dp` on all buttons, toggles, swatches, and chips.

### Corner Radii (`Shapes`)
| Token | Value | Usage |
| :--- | :---: | :--- |
| `sm` | `8.dp` | Small badges, inner preview strips |
| `md` (`DEFAULT`) | `12.dp` | Search inputs, text fields, compact chips |
| `lg` | `16.dp` | Mode effect cards, EQ tiles, quick scene tiles |
| `xl` | `24.dp` | Primary elevated control cards (`20.dp`–`24.dp`) |
| `full` | `CircleShape` (`50%`) | Pills, filter chips, sliders, power button, icon buttons |

### Elevation & Depth
- Avoid heavy drop shadows on OLED dark surfaces; rely on tonal surface steps (`surface` `#100E08` → `surfaceContainer` `#1D1910` → `surfaceContainerHigh` `#231F15`) plus `1.dp` `outlineVariant` (`#4D4739`) hairline borders.
- Dynamic LED ambient glow: radial gradient at top of canvas (`50% 0%`, `var(--led-glow)` → transparent at `65%`) and `22.dp` soft tinted glow around the active Power button.

### Motion
- `state-change`: `100 ms`, `EaseOut` — button presses (`scale 0.95f`), swatch taps, toggles.
- `surface-enter`: `250 ms`, `CubicBezierEasing(0.2f, 0f, 0f, 1f)` — sheet/modal transitions, mode previews.
- `glow-shift`: `300 ms`, `EaseInOut` — ambient LED color & power glow transitions.

---

## 5. Component Specifications

### Persistent Top Bar (`64.dp`)
- **Left:** Strip title (`LEDDMX-03`, `titleMedium`) + tappable BLE Status Pill (`minHeight = 36.dp`, `CircleShape`, `bleOnlineContainer` / `bleAmberContainer` / `errorContainer`, `8.dp` status dot + `labelSmall` label: `BLE` / `Connecting` / `Offline`). Tapping opens Device Picker / triggers reconnect.
- **Right:** Settings icon button (`48.dp` circle, `surfaceContainer` fill, `1.dp` `outlineVariant` border, `22.dp` icon) + Power toggle button (`48.dp` circle, `primary` or active LED fill when ON with `22.dp` glow, `surfaceContainerHigh` when OFF, `24.dp` power icon).

### Bottom Navigation Bar (`72.dp`)
- 4 Material 3 tabs:
  1. **Color** (`palette`)
  2. **Modes** (`auto_awesome`)
  3. **Sync** (`graphic_eq`)
  4. **Schedule** (`schedule`)

### Core Reusable Components
1. **Primary Button (`button-primary`):** `minHeight = 48.dp`, `horizontalPadding = 24.dp`, `CircleShape`, `primary` fill, `onPrimary` `labelLarge` text. Disabled: `surfaceContainerHigh` at `50%` alpha.
2. **Tonal Button with Icon (`button-with-icon`):** `minHeight = 48.dp`, `horizontalPadding = 16.dp`, `8.dp` icon-label gap, `CircleShape`, `surfaceContainerHigh` fill, `1.dp` `outlineVariant` border.
3. **Elevated Control Card (`card-elevated`):** `RoundedCornerShape(24.dp)`, `surfaceContainer` fill, `1.dp` `outlineVariant` border, `16.dp` padding, `12.dp` internal vertical spacing.
4. **Filter / Action Chip (`chip-action` / `chip-filter`):** `minHeight = 40.dp`, `horizontalPadding = 16.dp`, `CircleShape`. Unselected: `surfaceContainer` + `1.dp` `outlineVariant`; Selected: `primary` fill + `onPrimary` text.
5. **Tactile Continuous Slider (`slider-continuous`):** `12.dp` rounded track (`surfaceContainerHighest`), `24.dp` circular thumb (`#FFF8F1` fill with `3.dp` active color border), header row with `labelMedium` title + `mono-md` (`tabular-nums`) value readout.
   - *White Kelvin Slider:* Track uses horizontal linear gradient `#FFB4AB` (`2700K`) → `#FFE0B2` (`4200K`) → `#B9D3FF` (`6500K`).
   - *Brightness Slider:* Clamped strictly to `1..100` (never `0`).
6. **Toggle Switch (`toggle-standard`):** `56.dp × 32.dp` pill (`CircleShape`), ON: `primary` track + `24.dp` `onPrimary` thumb; OFF: `surfaceContainerHighest` track + `1.dp` `outline` border + `20.dp` `onSurfaceVariant` thumb.

### Screen Blueprints (4 Stitch Screens)
1. **Color Studio (Milestone 1):**
   - Header: `Color Studio` (`display-lg-mobile`) + subtitle `RGBIC desk strip control`.
   - Interactive HSV Color Wheel with live radial glow + centered/below hex & RGB pill (`#DCC487 · 220,196,135` in `mono-md`).
   - Elevated Card: **White Kelvin** slider (`2700K Warm` – `6500K Cool`, live `4200K` readout) + **Brightness** slider (`1..100%`, live `84%` readout).
   - **Quick Scenes** 4-tile row (`Focus`, `Gaming`, `Sunset`, `Night`).
   - **Custom Swatches** horizontal row (`Tap to apply` + `+` add swatch circle button).
2. **Modes Browser (Milestone 2):**
   - Search field (`RoundedCornerShape(12.dp)`), horizontal category filter chips (`Favorites`, `Chase`, `Breathing`, `Rainbow`, `Strobe`).
   - 2-column grid of interactive mode cards (`RoundedCornerShape(16.dp)`, `12.dp` padding, `64.dp` top gradient preview strip, title + star favorite toggle).
   - Sticky bottom dock: Speed slider, Brightness slider, Direction toggle (`swap_horiz`), Play/Pause button.
3. **Audio & Media Sync (Milestone 3):**
   - 3-way segmented selector (`Strip Mic`, `Phone Beat`, `Now Playing`).
   - Strip Mic: 4 EQ cards (`Classic Bars`, `Center Pulse`, `Spectrum Flow`, `Bass Flash`) + Mic Sensitivity slider (`0..100%`).
   - Phone Beat: Live Input visualizer + BPM readout (`tabular-nums`) + Beat Palette + Reactivity slider.
   - Now Playing: Media artwork card + Extracted Strip Gradient preview + Ambient Color Sync toggle.
4. **Schedules & Sleep (Milestone 2):**
   - Sleep Fade-Out card (`15m`, `30m`, `60m` pills, `Smooth dim-to-off`).
   - Weekly Schedules header + `Add` button + list of schedule action cards (`08:30` `headline-md`, mode/kelvin subtitle, M–S day pills, enable toggle).
