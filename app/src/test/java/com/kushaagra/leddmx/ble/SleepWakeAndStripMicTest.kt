package com.kushaagra.leddmx.ble

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SleepWakeAndStripMicTest {

    @Test
    fun buildPowerOnCommands_withoutRestore_emitsSinglePowerOnFrame() {
        val commands = buildPowerOnCommands(restoreFullBrightness = false)
        assertEquals(1, commands.size)
        assertEquals("7B FF 04 01 FF FF FF FF BF", LedDmxProtocol.formatHex(commands[0].first))
    }

    @Test
    fun buildPowerOnCommands_withRestore_emitsPowerOnThenFullBrightness() {
        val commands = buildPowerOnCommands(restoreFullBrightness = true)
        assertEquals(2, commands.size)
        assertEquals("7B FF 04 01 FF FF FF FF BF", LedDmxProtocol.formatHex(commands[0].first))
        assertEquals("7B FF 01 20 64 00 FF FF BF", LedDmxProtocol.formatHex(commands[1].first))
    }

    @Test
    fun sleepFadeController_completionTriggersPowerOff_earlyCancelDoesNot() = runTest {
        var powerOffCalls = 0
        val sentBrightness = mutableListOf<Int>()
        val controller = SleepFadeController(
            scope = backgroundScope,
            clockMs = { testScheduler.currentTime },
            onSendBrightness = { sentBrightness += it },
            onCompletePowerOff = { powerOffCalls++ },
        )

        controller.start(durationMinutes = 1, startBrightness = 40)
        advanceTimeBy(30_000.milliseconds)
        runCurrent()
        controller.cancel()
        advanceTimeBy(60_000.milliseconds)
        runCurrent()

        assertEquals(0, powerOffCalls)
        assertFalse(controller.state.value.isActive)

        controller.start(durationMinutes = 1, startBrightness = 20)
        advanceTimeBy(60_000.milliseconds)
        runCurrent()

        assertEquals(1, powerOffCalls)
        assertFalse(controller.state.value.isActive)
        assertEquals(1, sentBrightness.last())
    }

    @Test
    fun canStartSleepFade_andGatedStart_skipWhenOffAndRunWhenOn() = runTest {
        assertFalse(canStartSleepFade(false))
        assertTrue(canStartSleepFade(true))

        var powerOffCalls = 0
        var serviceEnsureCalls = 0
        val sentBrightness = mutableListOf<Int>()
        val controller = SleepFadeController(
            scope = backgroundScope,
            clockMs = { testScheduler.currentTime },
            onSendBrightness = { sentBrightness += it },
            onCompletePowerOff = { powerOffCalls++ },
        )

        val startedWhenOff = startSleepFadeIfPoweredOn(
            isPowerOn = false,
            minutes = 1,
            currentBrightness = 40,
            sleepFadeController = controller,
            onStarted = { serviceEnsureCalls++ },
        )
        assertFalse(startedWhenOff)
        assertFalse(controller.state.value.isActive)
        assertEquals(0, serviceEnsureCalls)
        advanceTimeBy(60_000.milliseconds)
        runCurrent()
        assertTrue(sentBrightness.isEmpty())
        assertEquals(0, powerOffCalls)

        val startedWhenOn = startSleepFadeIfPoweredOn(
            isPowerOn = true,
            minutes = 1,
            currentBrightness = 20,
            sleepFadeController = controller,
            onStarted = { serviceEnsureCalls++ },
        )
        assertTrue(startedWhenOn)
        assertTrue(controller.state.value.isActive)
        assertEquals(1, serviceEnsureCalls)
        advanceTimeBy(60_000.milliseconds)
        runCurrent()
        assertFalse(controller.state.value.isActive)
        assertEquals(1, powerOffCalls)
        assertTrue(sentBrightness.isNotEmpty() && sentBrightness.all { it in 1..100 })
        assertEquals(1, sentBrightness.last())
    }

    @Test
    fun stripMicCommands_channelZero_encodeByte4AsZero() {
        for (mode in 1..4) {
            val eq = LedDmxProtocol.micEq(mode, isMusicChannel = false)
            assertEquals(9, eq.size)
            assertEquals(0x0B, eq[2].toInt() and 0xFF)
            assertEquals(mode, eq[3].toInt() and 0xFF)
            assertEquals(0x00, eq[4].toInt() and 0xFF)
        }

        val sens = LedDmxProtocol.micSensitivity(72, isMusicChannel = false)
        assertEquals(9, sens.size)
        assertEquals(0x0C, sens[2].toInt() and 0xFF)
        assertEquals(72, sens[3].toInt() and 0xFF)
        assertEquals(0x00, sens[4].toInt() and 0xFF)
        assertEquals("7B FF 0C 48 00 FF FF FF BF", LedDmxProtocol.formatHex(sens))
    }
}
