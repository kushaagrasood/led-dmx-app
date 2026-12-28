package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedDmxProtocolTest {

    @Test
    fun gattUuids_matchProtocolSpec() {
        assertEquals("0000ffe0-0000-1000-8000-00805f9b34fb", LedDmxProtocol.SERVICE_UUID)
        assertEquals("0000ffe1-0000-1000-8000-00805f9b34fb", LedDmxProtocol.WRITE_CHAR_UUID)
        assertEquals("0000ffe2-0000-1000-8000-00805f9b34fb", LedDmxProtocol.NOTIFY_CHAR_UUID)
        assertEquals("00002902-0000-1000-8000-00805f9b34fb", LedDmxProtocol.CCCD_UUID)
    }

    @Test
    fun powerFrames_matchSpec() {
        assertHex("7B FF 04 01 FF FF FF FF BF", LedDmxProtocol.power(true))
        assertHex("7B FF 04 00 FF FF FF FF BF", LedDmxProtocol.power(false))
        assertHex("7B 04 04 01 FF FF FF FF BF", LedDmxProtocol.powerAlt(true))
        assertHex("7B 04 04 00 FF FF FF FF BF", LedDmxProtocol.powerAlt(false))
    }

    @Test
    fun staticRgb_formatsAndClamps() {
        assertHex("7B FF 07 DC C4 87 FF FF BF", LedDmxProtocol.staticRgb(220, 196, 135))
        assertHex("7B FF 07 10 20 30 FF FF BF", LedDmxProtocol.staticRgb(RgbColor(0x10, 0x20, 0x30)))
        assertHex("7B FF 07 00 FF 80 FF FF BF", LedDmxProtocol.staticRgb(-10, 300, 128))
    }

    @Test
    fun brightness_clampsToHardwareSafeRange1To100() {
        assertHex("7B FF 01 00 01 00 FF FF BF", LedDmxProtocol.brightness(0))
        assertHex("7B FF 01 00 01 00 FF FF BF", LedDmxProtocol.brightness(-5))
        assertHex("7B FF 01 00 01 00 FF FF BF", LedDmxProtocol.brightness(1))
        assertHex("7B FF 01 10 32 00 FF FF BF", LedDmxProtocol.brightness(50))
        assertHex("7B FF 01 1A 54 00 FF FF BF", LedDmxProtocol.brightness(84))
        assertHex("7B FF 01 20 64 00 FF FF BF", LedDmxProtocol.brightness(100))
        assertHex("7B FF 01 20 64 00 FF FF BF", LedDmxProtocol.brightness(150))
        assertHex("7B FF 01 20 64 01 FF FF BF", LedDmxProtocol.brightness(100, isMusic = true))
        assertHex("7B FF 01 00 01 01 FF FF BF", LedDmxProtocol.brightness(0, isMusic = true))
    }

    @Test
    fun dimWhite_formatsAndClamps0To100() {
        assertHex("7B FF 09 00 00 FF FF FF BF", LedDmxProtocol.dimWhite(0))
        assertHex("7B FF 09 00 00 FF FF FF BF", LedDmxProtocol.dimWhite(-10))
        assertHex("7B FF 09 10 32 FF FF FF BF", LedDmxProtocol.dimWhite(50))
        assertHex("7B FF 09 20 64 FF FF FF BF", LedDmxProtocol.dimWhite(100))
        assertHex("7B FF 09 20 64 FF FF FF BF", LedDmxProtocol.dimWhite(125))
    }

    @Test
    fun modeAndSpeedFrames_matchSpec() {
        assertHex("7B FF 03 FF FF FF FF FF BF", LedDmxProtocol.mode(255))
        assertHex("7B FF 03 01 FF FF FF FF BF", LedDmxProtocol.mode(1))
        assertHex("7B FF 03 D2 FF FF FF FF BF", LedDmxProtocol.mode(210))
        assertHex("7B FF 03 00 FF FF FF FF BF", LedDmxProtocol.mode(-3))
        assertHex("7B FF 03 FF FF FF FF FF BF", LedDmxProtocol.mode(999))

        assertHex("7B FF 02 00 FF 00 FF FF BF", LedDmxProtocol.modeSpeed(-1))
        assertHex("7B FF 02 32 FF 00 FF FF BF", LedDmxProtocol.modeSpeed(50))
        assertHex("7B FF 02 64 FF 00 FF FF BF", LedDmxProtocol.modeSpeed(100))
        assertHex("7B FF 02 64 FF 00 FF FF BF", LedDmxProtocol.modeSpeed(120))
    }

    @Test
    fun playPauseAndDirectionFrames_matchSpec() {
        assertEquals(0x00, LedDmxProtocol.PLAY_STATE_RESUME)
        assertEquals(0x01, LedDmxProtocol.PLAY_STATE_PAUSE)
        assertHex("7B FF 06 00 FF FF FF FF BF", LedDmxProtocol.playPause(0))
        assertHex("7B FF 06 01 FF FF FF FF BF", LedDmxProtocol.playPause(1))
        assertHex("7B FF 06 FF FF FF FF FF BF", LedDmxProtocol.playPause(300))
        assertHex("7B FF 06 00 FF FF FF FF BF", LedDmxProtocol.playPause(playing = true))
        assertHex("7B FF 06 01 FF FF FF FF BF", LedDmxProtocol.playPause(playing = false))

        assertHex("7B FF 0D 00 FF FF FF FF BF", LedDmxProtocol.direction(false))
        assertHex("7B FF 0D 01 FF FF FF FF BF", LedDmxProtocol.direction(true))
    }

    @Test
    fun micEqAndSensitivityFrames_matchSpec() {
        assertHex("7B FF 0B 01 00 FF FF FF BF", LedDmxProtocol.micEq(1, isMusicChannel = false))
        assertHex("7B FF 0B 04 01 FF FF FF BF", LedDmxProtocol.micEq(4, isMusicChannel = true))
        assertHex("7B FF 0B 01 00 FF FF FF BF", LedDmxProtocol.micEq(0, isMusicChannel = false))
        assertHex("7B FF 0B 04 01 FF FF FF BF", LedDmxProtocol.micEq(9, isMusicChannel = true))

        assertHex("7B FF 0C 00 00 FF FF FF BF", LedDmxProtocol.micSensitivity(-5, isMusicChannel = false))
        assertHex("7B FF 0C 41 01 FF FF FF BF", LedDmxProtocol.micSensitivity(65, isMusicChannel = true))
        assertHex("7B FF 0C 64 01 FF FF FF BF", LedDmxProtocol.micSensitivity(150, isMusicChannel = true))
    }

    @Test
    fun chipConfig_formatsBigEndianPixelsAndAllRgbOrders() {
        assertHex("7B FF 05 04 00 C8 03 FF BF", LedDmxProtocol.chipConfig(200, RgbOrder.GRB))
        assertHex("7B FF 05 04 00 01 01 FF BF", LedDmxProtocol.chipConfig(0, RgbOrder.RGB))
        assertHex("7B FF 05 04 04 00 0C FF BF", LedDmxProtocol.chipConfig(1024, RgbOrder.BGRW))
        assertHex("7B FF 05 04 04 00 06 FF BF", LedDmxProtocol.chipConfig(2000, RgbOrder.BGR))
        assertEquals(12, RgbOrder.entries.size)
        RgbOrder.entries.forEach { order ->
            val frame = LedDmxProtocol.chipConfig(200, order)
            assertEquals(order.code, frame[6].toInt() and 0xFF)
            assertEquals(RgbOrder.fromCode(order.code), order)
        }
        assertEquals(RgbOrder.GRB, RgbOrder.fromCode(999))
    }

    @Test
    fun customColorSlotCustomModeAndCycleTrigger_matchSpec() {
        assertHex(
            "7B 01 0E FE FF 00 80 04 BF",
            LedDmxProtocol.customColorSlot(
                position = 1,
                gradual = false,
                color = RgbColor(255, 0, 128),
                totalLength = 4
            )
        )
        assertHex(
            "7B 03 0E FD 11 22 33 05 BF",
            LedDmxProtocol.customColorSlot(
                position = 3,
                gradual = true,
                color = RgbColor(0x11, 0x22, 0x33),
                totalLength = 5
            )
        )
        assertHex(
            "7B 04 0E FD 00 FF 10 04 BF",
            LedDmxProtocol.customColorSlot(
                position = 99,
                gradual = true,
                color = RgbColor(-5, 300, 16),
                totalLength = 4
            )
        )
        assertHex("7B FF 13 02 FF FF FF FF BF", LedDmxProtocol.customMode(2))
        assertHex("7B FF 0F 01 FF FF FF FF BF", LedDmxProtocol.cycleTrigger())
    }

    @Test
    fun timerFrames_matchSpec() {
        assertHex(
            "8B 32 FE 7F 12 1E 0C 0F BF",
            LedDmxProtocol.sendTime(
                currentDayIso = 3,
                slotIndex = 2,
                action = 0xFE,
                daysBitmask = 0x7F,
                scheduleHour = 18,
                scheduleMinute = 30,
                nowHour = 12,
                nowMinute = 15
            )
        )
        assertHex(
            "8B 7F 00 00 17 3B 00 00 BF",
            LedDmxProtocol.sendTime(
                currentDayIso = 9,
                slotIndex = 20,
                action = 0,
                daysBitmask = -1,
                scheduleHour = 25,
                scheduleMinute = 70,
                nowHour = -1,
                nowMinute = -1
            )
        )
        assertHex(
            "7B FF 10 03 02 FF 0C 0F BF",
            LedDmxProtocol.endTime(currentDayIso = 3, enabledCount = 2, nowHour = 12, nowMinute = 15)
        )
        assertHex("8B FF FF FF FF FF FF FF BF", LedDmxProtocol.closeTime())
    }

    @Test
    fun kelvinToRgb_producesExpectedBlackbodyValuesAndClamps() {
        assertEquals(RgbColor(255, 167, 87), LedDmxProtocol.kelvinToRgb(2700))
        assertEquals(RgbColor(255, 211, 175), LedDmxProtocol.kelvinToRgb(4200))
        assertEquals(RgbColor(255, 254, 250), LedDmxProtocol.kelvinToRgb(6500))
        assertEquals(LedDmxProtocol.kelvinToRgb(2700), LedDmxProtocol.kelvinToRgb(1000))
        assertEquals(LedDmxProtocol.kelvinToRgb(6500), LedDmxProtocol.kelvinToRgb(9000))
    }

    @Test
    fun parseHexFrame_acceptsCommonSeparatorsAndPrefixes() {
        val expected = byteArrayOf(
            0x7B.toByte(), 0xFF.toByte(), 0x04.toByte(), 0x01.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xBF.toByte()
        )
        assertArrayEquals(expected, LedDmxProtocol.parseHexFrame("7B FF 04 01 FF FF FF FF BF").getOrThrow())
        assertArrayEquals(expected, LedDmxProtocol.parseHexFrame("7b:ff:04:01:ff:ff:ff:ff:bf").getOrThrow())
        assertArrayEquals(
            expected,
            LedDmxProtocol.parseHexFrame("0x7B, 0xFF, 0x04, 0x01, 0xFF, 0xFF, 0xFF, 0xFF, 0xBF").getOrThrow()
        )
        assertArrayEquals(expected, LedDmxProtocol.parseHexFrame("7bff0401ffffffffbf").getOrThrow())
        assertArrayEquals(expected, LedDmxProtocol.parseHexFrame("7B-FF-04-01-FF-FF-FF-FF-BF").getOrThrow())
    }

    @Test
    fun parseHexFrame_rejectsInvalidInputs() {
        assertTrue(LedDmxProtocol.parseHexFrame("").isFailure)
        assertTrue(LedDmxProtocol.parseHexFrame("   ").isFailure)
        assertTrue(LedDmxProtocol.parseHexFrame("7B F").isFailure)
        assertTrue(LedDmxProtocol.parseHexFrame("7B GG 04").isFailure)
        assertTrue(LedDmxProtocol.parseHexFrame("0x0x7B").isFailure)
        assertTrue(LedDmxProtocol.parseHexFrame(", , :").isFailure)
    }

    @Test
    fun rgbColorAndSchemeHelpers_workCorrectly() {
        val color = RgbColor(220, 196, 135)
        assertEquals("#DCC487", color.toHex())
        assertEquals("220,196,135", color.toRgbLabel())
        assertEquals(0xFFDCC487.toInt(), color.toArgbInt())
        assertEquals(color, RgbColor.fromHex("#DCC487"))
        assertEquals(color, RgbColor.fromHex("dcc487"))
        assertEquals(color, RgbColor.fromHex("0xDCC487"))
        assertNull(RgbColor.fromHex("#FFF"))
        assertNull(RgbColor.fromHex("ZZZZZZ"))
        assertEquals(RgbColor(0, 255, 128), RgbColor(-10, 300, 128).clamped())

        assertEquals(AppColorScheme.MIDNIGHT_INDIGO, AppColorScheme.fromId("midnight_indigo"))
        assertEquals(AppColorScheme.PASTEL_CHARCOAL, AppColorScheme.fromId("unknown"))
        assertEquals(AppColorScheme.PASTEL_CHARCOAL, AppColorScheme.fromId(null))
    }

    private fun assertHex(expected: String, actual: ByteArray) {
        assertEquals(9, actual.size)
        assertEquals(expected, LedDmxProtocol.formatHex(actual))
    }
}
