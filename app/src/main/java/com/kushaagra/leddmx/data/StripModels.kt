package com.kushaagra.leddmx.data

import java.util.Locale

const val DEFAULT_MAC = "41:42:FE:95:6B:C8"
const val DEFAULT_DEVICE_NAME = "LEDDMX-03-6BC8"

val DEFAULT_SWATCHES: List<RgbColor> = listOf(
    RgbColor(0xDC, 0xC4, 0x87), // #DCC487
    RgbColor(0x80, 0xDE, 0xEA), // #80DEEA
    RgbColor(0xD0, 0xBC, 0xFF), // #D0BCFF
    RgbColor(0xFF, 0xB4, 0xAB), // #FFB4AB
    RgbColor(0xFF, 0xE0, 0xB2), // #FFE0B2
    RgbColor(0xAB, 0xCF, 0xB8)  // #ABCFB8
)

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

data class QuickScene(
    val id: String,
    val label: String,
    val color: RgbColor,
    val brightness: Int,
    val kelvin: Int? = null
)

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
    val colorScheme: AppColorScheme = AppColorScheme.PASTEL_CHARCOAL
)

sealed interface BleConnectionState {
    data object Disconnected : BleConnectionState
    data class Connecting(val mac: String, val name: String) : BleConnectionState
    data class Connected(val mac: String, val name: String) : BleConnectionState
    data class Error(val message: String, val mac: String? = null) : BleConnectionState
}

data class ScannedStrip(
    val mac: String,
    val name: String?,
    val rssi: Int,
    val isLedDmx: Boolean
)

enum class HexDirection { TX, RX, INFO, ERROR }

data class HexLogEntry(
    val timestampMs: Long,
    val direction: HexDirection,
    val hex: String,
    val label: String
)

data class StripState(
    val connectionState: BleConnectionState = BleConnectionState.Disconnected,
    val preferences: StripPreferences = StripPreferences(),
    val hexLog: List<HexLogEntry> = emptyList()
)
