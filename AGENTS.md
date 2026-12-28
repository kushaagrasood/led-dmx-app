# Project Rules: LEDDMX Controller (Android / Kotlin / Compose)

## Mission
Build a fast, crash-free native Android app (Kotlin + Jetpack Compose + Material 3)
to control an addressable BLE RGBIC LED strip (`LEDDMX-03-6BC8`), replacing the buggy
stock `LED LAMP` app.

## Tech Stack & Standards
- Min SDK: 26, Target SDK: 35+, Kotlin Coroutines + StateFlow, Material 3 (OLED dark default).
- Persistence: Jetpack DataStore (device MAC, RGB order, pixel count, last state) + Room (presets, favorites, schedules).
- Architecture: Unidirectional Data Flow (MVVM). Zero Android BLE classes inside Composables or `LedDmxProtocol.kt`.

## Non-Negotiable BLE Guardrails
1. **Protocol Source of Truth:** Follow `docs/PROTOCOL.md` strictly. Never invent or guess unknown opcodes; mark gaps as TODO and ask the user.
2. **Read-Only Reference:** Never modify anything inside `docs/reference/`.
3. **Android 13+ BLE Writes:** Use `gatt.writeCharacteristic(char, payload, WRITE_TYPE_NO_RESPONSE)` on API 33+, with a clean fallback for API 26–32. Never use deprecated mutable `characteristic.value` on API 33+.
4. **Two-Lane Command Queue:** All writes to `0xFFE1` MUST go through `BleCommandQueue` paced at >=45ms:
    - Critical lane (FIFO, never dropped): Power, Mode, Chip Config, Timers.
    - Stream lane (conflated, latest wins): Color wheel drags, Brightness drags, FFT frames.
5. **Zero GATT Leaks:** Always call `gatt.close()` on `STATE_DISCONNECTED` or error, and null out references. Never hold multiple open `BluetoothGatt` instances for the same MAC.
6. **No Main-Thread Blocking:** Never use `Thread.sleep()` anywhere. Use coroutine `delay()`.
7. **Permissions Hygiene:** Declare `BLUETOOTH_SCAN` with `android:usesPermissionFlags="neverForLocation"` and `BLUETOOTH_CONNECT`. Never require GPS/Location services. Request `RECORD_AUDIO` only when user enables Phone Mic FFT Sync.
8. **Hardware Safety:** Clamp hardware brightness commands to `1..100` (never send `0`, which causes firmware wrap glitches).

## Verification Gate (Required Before Finishing Any Task)
1. Run `./gradlew testDebugUnitTest` and confirm 100% pass.
2. Run `./gradlew assembleDebug` and confirm zero compilation errors.
3. Summarize exact files changed and any remaining TODOs.

## Living Backlog (`docs/TODO.md`)
1. Before drafting any milestone or task plan, read `docs/TODO.md` and propose any open `[ ]` items whose tag or touched files match the current task (wait for user approval before pulling in extra items).
2. Never silently drop or forget open items; add newly discovered bugs/ideas to `docs/TODO.md` under the appropriate phase.
3. After `./gradlew testDebugUnitTest assembleDebug` passes, mark completed items `[x]` in `docs/TODO.md` with a short completion note.