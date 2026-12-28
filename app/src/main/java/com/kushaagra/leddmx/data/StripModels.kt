package com.kushaagra.leddmx.data

import androidx.compose.runtime.Immutable
import com.kushaagra.leddmx.ble.LedDmxProtocol
import java.util.Locale

const val DEFAULT_MAC = ""
const val DEFAULT_DEVICE_NAME = "No strip paired"

val DEFAULT_SWATCHES: List<RgbColor> = listOf(
    RgbColor(0xFF, 0x00, 0x00), // #FF0000 Red
    RgbColor(0xFF, 0x6A, 0x00), // #FF6A00 Orange
    RgbColor(0xFF, 0xFF, 0x00), // #FFFF00 Yellow
    RgbColor(0x00, 0xFF, 0x00), // #00FF00 Green
    RgbColor(0x00, 0xFF, 0xFF), // #00FFFF Cyan
    RgbColor(0x00, 0x00, 0xFF), // #0000FF Blue
    RgbColor(0x90, 0x00, 0xFF), // #9000FF Purple
    RgbColor(0xFF, 0x00, 0xAA), // #FF00AA Pink
)

@Immutable
data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int
) {
    fun clamped(): RgbColor = RgbColor(
        r = r.coerceIn(0, 255),
        g = g.coerceIn(0, 255),
        b = b.coerceIn(0, 255)
    )

    fun toHex(): String {
        val c = clamped()
        return String.format(Locale.US, "#%02X%02X%02X", c.r, c.g, c.b)
    }

    fun toRgbLabel(): String {
        val c = clamped()
        return "${c.r},${c.g},${c.b}"
    }

    fun toArgbInt(): Int {
        val c = clamped()
        return 0xFF000000.toInt() or (c.r shl 16) or (c.g shl 8) or c.b
    }

    companion object {
        fun fromHex(hex: String): RgbColor? {
            val cleaned = hex.trim()
                .removePrefix("#")
                .let { if (it.startsWith("0x", ignoreCase = true)) it.substring(2) else it }
            if (cleaned.length != 6) return null
            val r = cleaned.substring(0, 2).toIntOrNull(16) ?: return null
            val g = cleaned.substring(2, 4).toIntOrNull(16) ?: return null
            val b = cleaned.substring(4, 6).toIntOrNull(16) ?: return null
            return RgbColor(r, g, b)
        }
    }
}

enum class RgbOrder(val label: String, val code: Int) {
    RGB("RGB", 1),
    RBG("RBG", 2),
    GRB("GRB", 3),
    GBR("GBR", 4),
    BRG("BRG", 5),
    BGR("BGR", 6),
    RGBW("RGBW", 7),
    RBGW("RBGW", 8),
    GRBW("GRBW", 9),
    GBRW("GBRW", 10),
    BRGW("BRGW", 11),
    BGRW("BGRW", 12);

    companion object {
        fun fromCode(code: Int): RgbOrder = entries.firstOrNull { it.code == code } ?: GRB
    }
}

enum class AppColorScheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean
) {
    PASTEL_CHARCOAL("pastel_charcoal", "Pastel Charcoal", "Dark · #100E08", true),
    MIDNIGHT_INDIGO("midnight_indigo", "Midnight Indigo", "Dark · #090B14", true),
    WARM_CREAM("warm_cream", "Warm Cream", "Light · #FFF8F1", false),
    CRISP_DAYLIGHT("crisp_daylight", "Crisp Daylight", "Light · #F7F8FA", false);

    companion object {
        fun fromId(id: String?): AppColorScheme = entries.firstOrNull { it.id == id } ?: PASTEL_CHARCOAL
    }
}

enum class ActiveLightSource(val id: String) {
    SOLID_COLOR("solid_color"),
    DMX_MODE("dmx_mode"),
    STRIP_MIC("strip_mic"),
    PHONE_MIC("phone_mic"),
    NOW_PLAYING("now_playing");

    companion object {
        fun fromId(id: String?): ActiveLightSource =
            entries.firstOrNull { it.id == id } ?: SOLID_COLOR
    }
}

enum class SceneTargetType(val id: String, val label: String) {
    SOLID_RGB("solid_rgb", "Solid Color"),
    KELVIN("kelvin", "White Kelvin"),
    DMX_MODE("dmx_mode", "DMX Effect");

    companion object {
        fun fromId(id: String?): SceneTargetType =
            entries.firstOrNull { it.id == id } ?: SOLID_RGB
    }
}

@Immutable
data class QuickScene(
    val id: Long = 0L,
    val label: String,
    val targetType: SceneTargetType = SceneTargetType.SOLID_RGB,
    val color: RgbColor = RgbColor(0xDC, 0xC4, 0x87),
    val brightness: Int = 85,
    val kelvin: Int? = null,
    val modeCode: Int? = null,
    val modeSpeed: Int = 50,
    val sortOrder: Int = 0,
    val isBuiltIn: Boolean = false,
)

val DefaultQuickScenes: List<QuickScene> = listOf(
    QuickScene(
        id = 0L,
        label = "Focus",
        targetType = SceneTargetType.KELVIN,
        color = LedDmxProtocol.kelvinToRgb(5200),
        brightness = 90,
        kelvin = 5200,
        modeCode = null,
        modeSpeed = 50,
        sortOrder = 0,
        isBuiltIn = true,
    ),
    QuickScene(
        id = 0L,
        label = "Gaming",
        targetType = SceneTargetType.DMX_MODE,
        color = RgbColor(0x80, 0xDE, 0xEA),
        brightness = 95,
        kelvin = null,
        modeCode = 39,
        modeSpeed = 75,
        sortOrder = 1,
        isBuiltIn = true,
    ),
    QuickScene(
        id = 0L,
        label = "Sunset",
        targetType = SceneTargetType.SOLID_RGB,
        color = RgbColor(0xFF, 0x7E, 0x5F),
        brightness = 80,
        kelvin = null,
        modeCode = null,
        modeSpeed = 50,
        sortOrder = 2,
        isBuiltIn = true,
    ),
    QuickScene(
        id = 0L,
        label = "Night",
        targetType = SceneTargetType.KELVIN,
        color = LedDmxProtocol.kelvinToRgb(2700),
        brightness = 15,
        kelvin = 2700,
        modeCode = null,
        modeSpeed = 50,
        sortOrder = 3,
        isBuiltIn = true,
    ),
)

const val MAX_HARDWARE_SCHEDULES = 16
const val MIN_SLEEP_MINUTES = 1
const val MAX_SLEEP_MINUTES = 180

object TimerAction {
    const val TURN_OFF = 0
    const val TURN_ON = 254
    const val AUTO = 255
}

object WeekdayMask {
    const val SUN = 0x01
    const val MON = 0x02
    const val TUE = 0x04
    const val WED = 0x08
    const val THU = 0x10
    const val FRI = 0x20
    const val SAT = 0x40
    const val EVERY_DAY = 0x7F

    val orderedDays: List<Pair<Int, String>> = listOf(
        SUN to "S",
        MON to "M",
        TUE to "T",
        WED to "W",
        THU to "T",
        FRI to "F",
        SAT to "S",
    )
}

enum class SleepDuration(val minutes: Int, val label: String) {
    MIN_15(15, "15m"),
    MIN_30(30, "30m"),
    MIN_60(60, "60m");

    companion object {
        fun fromMinutes(minutes: Int): SleepDuration? =
            entries.firstOrNull { it.minutes == minutes }
    }
}

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val durationMinutes: Int = 0,
    val duration: SleepDuration? = null,
    val remainingSeconds: Int = 0,
    val currentBrightness: Int = 0,
)

enum class SyncTab(val label: String) {
    STRIP_MIC("Strip Mic"),
    PHONE_BEAT("Phone Beat"),
    NOW_PLAYING("Now Playing"),
}

enum class SyncSource {
    NONE,
    STRIP_MIC,
    PHONE_MIC,
    NOW_PLAYING,
}

enum class StripMicEqMode(
    val code: Int,
    val title: String,
    val subtitle: String,
) {
    CLASSIC_BARS(1, "Classic Bars", "Balanced full-strip meter"),
    CENTER_PULSE(2, "Center Pulse", "Outward symmetric wave"),
    SPECTRUM_FLOW(3, "Spectrum Flow", "Rolling rainbow spectrum"),
    BASS_FLASH(4, "Bass Flash", "Punchy low-end strobe");

    companion object {
        fun fromCode(code: Int): StripMicEqMode =
            entries.firstOrNull { it.code == code } ?: CLASSIC_BARS
    }
}

enum class BeatPalette(
    val id: String,
    val label: String,
    val colors: List<RgbColor>,
) {
    NEON_CYBER(
        id = "neon_cyber",
        label = "Neon Cyber",
        colors = listOf(
            RgbColor(0x80, 0xDE, 0xEA),
            RgbColor(0xD0, 0xBC, 0xFF),
            RgbColor(0xFF, 0x40, 0x81),
        ),
    ),
    SUNSET_HEAT(
        id = "sunset_heat",
        label = "Sunset Heat",
        colors = listOf(
            RgbColor(0xFF, 0xB4, 0xAB),
            RgbColor(0xFF, 0x8A, 0x65),
            RgbColor(0xFF, 0xE0, 0x82),
        ),
    ),
    EMERALD_PULSE(
        id = "emerald_pulse",
        label = "Emerald Pulse",
        colors = listOf(
            RgbColor(0xAB, 0xCF, 0xB8),
            RgbColor(0x00, 0xE6, 0x76),
            RgbColor(0x80, 0xDE, 0xEA),
        ),
    ),
    PASTEL_GOLD(
        id = "pastel_gold",
        label = "Pastel Gold",
        colors = listOf(
            RgbColor(0xDC, 0xC4, 0x87),
            RgbColor(0xFF, 0xE0, 0xB2),
            RgbColor(0xB9, 0xD3, 0xFF),
        ),
    );

    companion object {
        fun fromId(id: String?): BeatPalette =
            entries.firstOrNull { it.id == id } ?: PASTEL_GOLD
    }
}

@Immutable
data class NowPlayingTrack(
    val title: String,
    val artist: String,
    val packageName: String = "",
    val isPlaying: Boolean = false,
    val extractedColors: List<RgbColor> = emptyList(),
    val primaryColor: RgbColor? = null,
)

@Immutable
data class SyncState(
    val activeSource: SyncSource = SyncSource.NONE,
    val spectrumBands: List<Float> = List(8) { 0f },
    val bpm: Int = 0,
    val isBeatActive: Boolean = false,
    val micSampleRateHz: Int = 0,
    val micError: String? = null,
    val nowPlayingTrack: NowPlayingTrack? = null,
    val isNotificationAccessGranted: Boolean = false,
)

@Immutable
data class ScheduleAlertEvent(
    val scheduleId: Long,
    val timeLabel: String,
    val actionLabel: String,
    val message: String,
)

@Immutable
data class ScheduleItem(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val actionCode: Int,
    val daysBitmask: Int,
    val isEnabled: Boolean = true,
)

@Immutable
sealed interface ScheduleSyncState {
    data object Idle : ScheduleSyncState
    data class Syncing(val sentCount: Int, val totalCount: Int) : ScheduleSyncState
    data class Success(val message: String, val timestampMs: Long) : ScheduleSyncState
    data class Error(val message: String) : ScheduleSyncState
}

@Immutable
data class StripPreferences(
    val deviceMac: String = DEFAULT_MAC,
    val deviceName: String = DEFAULT_DEVICE_NAME,
    val pixelCount: Int = 200,
    val rgbOrder: RgbOrder = RgbOrder.GRB,
    val isPowerOn: Boolean = true,
    val color: RgbColor = RgbColor(220, 196, 135),
    val brightness: Int = 84,
    val kelvin: Int = 4200,
    val customSwatches: List<RgbColor> = DEFAULT_SWATCHES,
    val colorScheme: AppColorScheme = AppColorScheme.PASTEL_CHARCOAL,
    val activeModeCode: Int = ModeCatalog.AUTO_MODE_CODE,
    val modeSpeed: Int = 50,
    val isModeReverse: Boolean = false,
    val isModePlaying: Boolean = true,
    val stripMicEqMode: StripMicEqMode = StripMicEqMode.CLASSIC_BARS,
    val stripMicMusicChannel: Boolean = false,
    val stripMicSensitivity: Int = 72,
    val beatPalette: BeatPalette = BeatPalette.PASTEL_GOLD,
    val beatReactivity: Int = 65,
    val scheduleAlertsEnabled: Boolean = false,
    val activeLightSource: ActiveLightSource = ActiveLightSource.SOLID_COLOR,
    val restoreFullBrightnessOnPowerOn: Boolean = false,
    val quickScenesSeeded: Boolean = false,
)

@Immutable
sealed interface BleConnectionState {
    data object Disconnected : BleConnectionState
    data class Connecting(val mac: String, val name: String) : BleConnectionState
    data class Connected(val mac: String, val name: String) : BleConnectionState
    data class Error(val message: String, val mac: String? = null) : BleConnectionState
}

@Immutable
data class ScannedStrip(
    val mac: String,
    val name: String?,
    val rssi: Int,
    val isLedDmx: Boolean
)

enum class HexDirection { TX, RX, INFO, ERROR }

@Immutable
data class HexLogEntry(
    val timestampMs: Long,
    val direction: HexDirection,
    val hex: String,
    val label: String
)

@Immutable
data class StripState(
    val connectionState: BleConnectionState = BleConnectionState.Disconnected,
    val preferences: StripPreferences = StripPreferences(),
    val hexLog: List<HexLogEntry> = emptyList(),
    val favoriteModeCodes: Set<Int> = emptySet(),
    val schedules: List<ScheduleItem> = emptyList(),
    val scheduleSyncState: ScheduleSyncState = ScheduleSyncState.Idle,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val syncState: SyncState = SyncState(),
    val quickScenes: List<QuickScene> = DefaultQuickScenes,
    val canScheduleExactAlarms: Boolean = true,
)
