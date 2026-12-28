package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin frame builder and parser for the LEDDMX-03 BLE protocol.
 * Matches docs/PROTOCOL.md and the LEDDMX-03- branch of docs/reference/NetConnectBle.java.
 */
object LedDmxProtocol {
    const val SERVICE_UUID = "0000ffe0-0000-1000-8000-00805f9b34fb"
    const val WRITE_CHAR_UUID = "0000ffe1-0000-1000-8000-00805f9b34fb"
    const val NOTIFY_CHAR_UUID = "0000ffe2-0000-1000-8000-00805f9b34fb"
    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    const val MIN_BRIGHTNESS = 1
    const val MAX_BRIGHTNESS = 100
    const val MIN_PIXELS = 1
    const val MAX_PIXELS = 1024
    const val MIN_KELVIN = 2700
    const val MAX_KELVIN = 6500
    const val PLAY_STATE_RESUME = 0x00
    const val PLAY_STATE_PAUSE = 0x01

    private const val HEADER_STD = 0x7B
    private const val HEADER_TIMER = 0x8B
    private const val FOOTER = 0xBF
    private const val FF = 0xFF

    private val SEPARATOR_REGEX = Regex("[\\s,:;-]+")

    fun power(on: Boolean): ByteArray = frame(
        HEADER_STD, FF, 0x04, if (on) 0x01 else 0x00, FF, FF, FF, FF, FOOTER
    )

    fun powerAlt(on: Boolean): ByteArray = frame(
        HEADER_STD, 0x04, 0x04, if (on) 0x01 else 0x00, FF, FF, FF, FF, FOOTER
    )

    fun staticRgb(r: Int, g: Int, b: Int): ByteArray = frame(
        HEADER_STD, FF, 0x07,
        r.coerceIn(0, 255),
        g.coerceIn(0, 255),
        b.coerceIn(0, 255),
        FF, FF, FOOTER
    )

    fun staticRgb(color: RgbColor): ByteArray = staticRgb(color.r, color.g, color.b)

    fun brightness(percent: Int, isMusic: Boolean = false): ByteArray {
        val clamped = percent.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        val b1 = (clamped * 32) / 100
        val src = if (isMusic) 0x01 else 0x00
        return frame(HEADER_STD, FF, 0x01, b1, clamped, src, FF, FF, FOOTER)
    }

    fun dimWhite(value: Int): ByteArray {
        val clamped = value.coerceIn(0, 100)
        val b1 = (clamped * 32) / 100
        return frame(HEADER_STD, FF, 0x09, b1, clamped, FF, FF, FF, FOOTER)
    }

    fun mode(modeCode: Int): ByteArray = frame(
        HEADER_STD, FF, 0x03, modeCode.coerceIn(0, 255), FF, FF, FF, FF, FOOTER
    )

    fun modeSpeed(speed: Int): ByteArray = frame(
        HEADER_STD, FF, 0x02, speed.coerceIn(0, 100), FF, 0x00, FF, FF, FOOTER
    )

    fun playPause(state: Int): ByteArray = frame(
        HEADER_STD, FF, 0x06, state.coerceIn(0, 255), FF, FF, FF, FF, FOOTER
    )

    fun playPause(playing: Boolean): ByteArray =
        playPause(if (playing) PLAY_STATE_RESUME else PLAY_STATE_PAUSE)

    fun direction(reverse: Boolean): ByteArray = frame(
        HEADER_STD, FF, 0x0D, if (reverse) 0x01 else 0x00, FF, FF, FF, FF, FOOTER
    )

    fun micEq(mode: Int, isMusicChannel: Boolean): ByteArray = frame(
        HEADER_STD, FF, 0x0B,
        mode.coerceIn(1, 4),
        if (isMusicChannel) 0x01 else 0x00,
        FF, FF, FF, FOOTER
    )

    fun micSensitivity(sensitivity: Int, isMusicChannel: Boolean): ByteArray = frame(
        HEADER_STD, FF, 0x0C,
        sensitivity.coerceIn(0, 100),
        if (isMusicChannel) 0x01 else 0x00,
        FF, FF, FF, FOOTER
    )

    fun chipConfig(pixelCount: Int, rgbOrder: RgbOrder): ByteArray {
        val clampedPixels = pixelCount.coerceIn(MIN_PIXELS, MAX_PIXELS)
        val hi = (clampedPixels shr 8) and 0xFF
        val lo = clampedPixels and 0xFF
        return frame(HEADER_STD, FF, 0x05, 0x04, hi, lo, rgbOrder.code and 0xFF, FF, FOOTER)
    }

    fun customColorSlot(
        position: Int,
        gradual: Boolean,
        color: RgbColor,
        totalLength: Int
    ): ByteArray {
        val clampedLen = totalLength.coerceIn(1, 255)
        val clampedPos = position.coerceIn(1, clampedLen)
        val flag = if (gradual) 0xFD else 0xFE
        val c = color.clamped()
        return frame(HEADER_STD, clampedPos, 0x0E, flag, c.r, c.g, c.b, clampedLen, FOOTER)
    }

    fun customMode(mode: Int): ByteArray = frame(
        HEADER_STD, FF, 0x13, mode.coerceIn(0, 255), FF, FF, FF, FF, FOOTER
    )

    fun cycleTrigger(): ByteArray = frame(
        HEADER_STD, FF, 0x0F, 0x01, FF, FF, FF, FF, FOOTER
    )

    fun sendTime(
        currentDayIso: Int,
        slotIndex: Int,
        action: Int,
        daysBitmask: Int,
        scheduleHour: Int,
        scheduleMinute: Int,
        nowHour: Int,
        nowMinute: Int
    ): ByteArray {
        val day = currentDayIso.coerceIn(1, 7)
        val slot = slotIndex.coerceIn(0, 15)
        val param = ((day shl 4) or slot) and 0xFF
        return frame(
            HEADER_TIMER,
            param,
            action.coerceIn(0, 255),
            daysBitmask.coerceIn(0, 0x7F),
            scheduleHour.coerceIn(0, 23),
            scheduleMinute.coerceIn(0, 59),
            nowHour.coerceIn(0, 23),
            nowMinute.coerceIn(0, 59),
            FOOTER
        )
    }

    fun endTime(
        currentDayIso: Int,
        enabledCount: Int,
        nowHour: Int,
        nowMinute: Int
    ): ByteArray = frame(
        HEADER_STD, FF, 0x10,
        currentDayIso.coerceIn(1, 7),
        enabledCount.coerceIn(0, 16),
        FF,
        nowHour.coerceIn(0, 23),
        nowMinute.coerceIn(0, 59),
        FOOTER
    )

    fun closeTime(): ByteArray = frame(
        HEADER_TIMER, FF, FF, FF, FF, FF, FF, FF, FOOTER
    )

    /**
     * Converts correlated color temperature (2700K..6500K) to sRGB using
     * Tanner Helland's blackbody approximation.
     */
    fun kelvinToRgb(kelvin: Int): RgbColor {
        val temp = kelvin.coerceIn(MIN_KELVIN, MAX_KELVIN) / 100.0
        val red = if (temp <= 66.0) {
            255.0
        } else {
            329.698727446 * (temp - 60.0).pow(-0.1332047592)
        }
        val green = if (temp <= 66.0) {
            99.4708025861 * ln(temp) - 161.1195681661
        } else {
            288.1221695283 * (temp - 60.0).pow(-0.0755148492)
        }
        val blue = when {
            temp >= 66.0 -> 255.0
            temp <= 19.0 -> 0.0
            else -> 138.5177312231 * ln(temp - 10.0) - 305.0447927307
        }
        return RgbColor(
            r = red.roundToInt().coerceIn(0, 255),
            g = green.roundToInt().coerceIn(0, 255),
            b = blue.roundToInt().coerceIn(0, 255)
        )
    }

    fun parseHexFrame(input: String): Result<ByteArray> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Hex input is empty."))
        }
        val cleaned = trimmed.split(SEPARATOR_REGEX)
            .filter { it.isNotEmpty() }
            .joinToString(separator = "") { token ->
                if (token.startsWith("0x", ignoreCase = true)) {
                    token.substring(2)
                } else {
                    token
                }
            }
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Hex input contains no byte digits."))
        }
        if (cleaned.any { !it.isHexDigit() }) {
            return Result.failure(
                IllegalArgumentException("Hex input contains invalid non-hex characters.")
            )
        }
        if (cleaned.length % 2 != 0) {
            return Result.failure(
                IllegalArgumentException("Hex input must have an even number of hex digits.")
            )
        }
        val bytes = ByteArray(cleaned.length / 2) { index ->
            cleaned.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
        return Result.success(bytes)
    }

    fun formatHex(bytes: ByteArray): String = buildString(bytes.size * 3) {
        bytes.forEachIndexed { index, b ->
            if (index > 0) append(' ')
            val v = b.toInt() and 0xFF
            append(HEX_CHARS[v ushr 4])
            append(HEX_CHARS[v and 0x0F])
        }
    }

    private fun frame(
        b0: Int,
        b1: Int,
        b2: Int,
        b3: Int,
        b4: Int,
        b5: Int,
        b6: Int,
        b7: Int,
        b8: Int
    ): ByteArray = byteArrayOf(
        b0.toByte(),
        b1.toByte(),
        b2.toByte(),
        b3.toByte(),
        b4.toByte(),
        b5.toByte(),
        b6.toByte(),
        b7.toByte(),
        b8.toByte()
    )

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'A', 'B', 'C', 'D', 'E', 'F'
    )
}
