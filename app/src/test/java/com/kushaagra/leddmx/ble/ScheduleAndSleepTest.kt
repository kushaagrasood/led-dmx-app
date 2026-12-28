package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.ScheduleSyncState
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.TimerAction
import com.kushaagra.leddmx.data.WeekdayMask
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleAndSleepTest {

    private class SentFrame(val timeMs: Long, val bytes: ByteArray, val label: String)

    @Test
    fun hardwareTimerSync_assignsContiguousSlotsWith300msSpacingAndCommit() = runTest {
        val sent = mutableListOf<SentFrame>()
        var clearedStreamCount = 0
        val now = LocalTimeSnapshot(currentDayIso = 3, hour = 14, minute = 25, timestampMs = 12345L)
        val sync = HardwareTimerSync(
            isConnected = { true },
            clearPendingStream = { clearedStreamCount++ },
            sendCritical = { bytes, label -> sent += SentFrame(testScheduler.currentTime, bytes, label) },
            nowProvider = { now },
        )

        val schedules = listOf(
            ScheduleItem(id = 10L, hour = 22, minute = 30, actionCode = TimerAction.TURN_OFF, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
            ScheduleItem(id = 11L, hour = 9, minute = 0, actionCode = TimerAction.AUTO, daysBitmask = WeekdayMask.MON, isEnabled = false),
            ScheduleItem(id = 12L, hour = 7, minute = 15, actionCode = TimerAction.TURN_ON, daysBitmask = WeekdayMask.MON or WeekdayMask.WED, isEnabled = true),
            ScheduleItem(id = 13L, hour = 18, minute = 0, actionCode = 42, daysBitmask = WeekdayMask.FRI, isEnabled = false),
            ScheduleItem(id = 14L, hour = 19, minute = 45, actionCode = 25, daysBitmask = WeekdayMask.SAT or WeekdayMask.SUN, isEnabled = true),
        )

        sync.sync(schedules)

        assertEquals(1, clearedStreamCount)
        assertEquals(4, sent.size)

        // Sorted by (hour, minute, id): id 12 (07:15) -> slot 0, id 14 (19:45) -> slot 1, id 10 (22:30) -> slot 2.
        assertArrayEquals(
            LedDmxProtocol.sendTime(3, 0, TimerAction.TURN_ON, WeekdayMask.MON or WeekdayMask.WED, 7, 15, 14, 25),
            sent[0].bytes,
        )
        assertArrayEquals(
            LedDmxProtocol.sendTime(3, 1, 25, WeekdayMask.SAT or WeekdayMask.SUN, 19, 45, 14, 25),
            sent[1].bytes,
        )
        assertArrayEquals(
            LedDmxProtocol.sendTime(3, 2, TimerAction.TURN_OFF, WeekdayMask.EVERY_DAY, 22, 30, 14, 25),
            sent[2].bytes,
        )
        assertArrayEquals(
            LedDmxProtocol.endTime(3, 3, 14, 25),
            sent[3].bytes,
        )

        // Verify exact 300ms spacing between every consecutive frame.
        assertEquals(0L, sent[0].timeMs)
        assertEquals(300L, sent[1].timeMs)
        assertEquals(600L, sent[2].timeMs)
        assertEquals(900L, sent[3].timeMs)

        // Verify lower nibble slotIndex is strictly contiguous 0..2 (< enabledCount=3).
        val slotIndices = sent.take(3).map { it.bytes[1].toInt() and 0x0F }
        assertEquals(listOf(0, 1, 2), slotIndices)
        assertEquals("Timer Slot 1/3", sent[0].label)
        assertEquals("Commit Timers (3)", sent[3].label)

        val state = sync.syncState.value
        assertTrue(state is ScheduleSyncState.Success)
        assertEquals(12345L, (state as ScheduleSyncState.Success).timestampMs)
    }

    @Test
    fun hardwareTimerSync_zeroEnabledSendsCloseTime() = runTest {
        val sent = mutableListOf<SentFrame>()
        var clearedStreamCount = 0
        val sync = HardwareTimerSync(
            isConnected = { true },
            clearPendingStream = { clearedStreamCount++ },
            sendCritical = { bytes, label -> sent += SentFrame(testScheduler.currentTime, bytes, label) },
            nowProvider = { LocalTimeSnapshot(1, 8, 0, 999L) },
        )

        sync.sync(
            listOf(
                ScheduleItem(id = 1L, hour = 7, minute = 0, actionCode = TimerAction.TURN_ON, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = false),
            )
        )

        assertEquals(1, clearedStreamCount)
        assertEquals(1, sent.size)
        assertArrayEquals(LedDmxProtocol.closeTime(), sent[0].bytes)
        assertTrue(sync.syncState.value is ScheduleSyncState.Success)
    }

    @Test
    fun hardwareTimerSync_disconnectedEmitsErrorAndSendsNothing() = runTest {
        val sent = mutableListOf<SentFrame>()
        var clearedStreamCount = 0
        val sync = HardwareTimerSync(
            isConnected = { false },
            clearPendingStream = { clearedStreamCount++ },
            sendCritical = { bytes, label -> sent += SentFrame(testScheduler.currentTime, bytes, label) },
            nowProvider = { LocalTimeSnapshot(1, 8, 0, 999L) },
        )

        sync.sync(
            listOf(
                ScheduleItem(id = 1L, hour = 7, minute = 0, actionCode = TimerAction.TURN_ON, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
            )
        )
        assertEquals(1, clearedStreamCount)
        assertTrue(sent.isEmpty())
        assertTrue(sync.syncState.value is ScheduleSyncState.Error)

        sync.clearAll()
        assertEquals(2, clearedStreamCount)
        assertTrue(sent.isEmpty())
        assertTrue(sync.syncState.value is ScheduleSyncState.Error)
    }

    @Test
    fun hardwareTimerSync_rejectsOverlappingSyncAndClearCalls() = runTest {
        val sent = mutableListOf<SentFrame>()
        val sync = HardwareTimerSync(
            isConnected = { true },
            clearPendingStream = {},
            sendCritical = { bytes, label -> sent += SentFrame(testScheduler.currentTime, bytes, label) },
            nowProvider = { LocalTimeSnapshot(5, 20, 0, 5000L) },
        )
        val items = listOf(
            ScheduleItem(id = 1L, hour = 21, minute = 0, actionCode = TimerAction.TURN_OFF, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
            ScheduleItem(id = 2L, hour = 22, minute = 0, actionCode = TimerAction.AUTO, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
        )

        val firstJob = launch { sync.sync(items) }
        runCurrent()
        // First slot sent, now suspended on 300ms delay.
        assertEquals(1, sent.size)

        val overlappingSync = launch { sync.sync(items) }
        val overlappingClear = launch { sync.clearAll() }
        runCurrent()
        assertTrue(overlappingSync.isCompleted)
        assertTrue(overlappingClear.isCompleted)
        assertEquals(1, sent.size)

        advanceTimeBy(600.milliseconds)
        runCurrent()
        assertTrue(firstJob.isCompleted)
        // Exactly 2 sendTime + 1 endTime frames; zero duplicates.
        assertEquals(3, sent.size)
        assertTrue(sync.syncState.value is ScheduleSyncState.Success)
    }

    @Test
    fun hardwareTimerSync_capsAt16EnabledSchedulesWithContiguousSlots() = runTest {
        val sent = mutableListOf<SentFrame>()
        val sync = HardwareTimerSync(
            isConnected = { true },
            clearPendingStream = {},
            sendCritical = { bytes, label -> sent += SentFrame(testScheduler.currentTime, bytes, label) },
            nowProvider = { LocalTimeSnapshot(2, 10, 0, 1000L) },
        )
        val items = (1..20).map { i ->
            ScheduleItem(
                id = i.toLong(),
                hour = i % 24,
                minute = 0,
                actionCode = i,
                daysBitmask = WeekdayMask.EVERY_DAY,
                isEnabled = true,
            )
        }

        sync.sync(items)

        assertEquals(17, sent.size)
        assertEquals((0..15).toList(), sent.take(16).map { it.bytes[1].toInt() and 0x0F })
        assertEquals(16, sent[16].bytes[4].toInt() and 0xFF)
        assertTrue(sync.syncState.value is ScheduleSyncState.Success)
    }

    @Test
    fun hardwareTimerSync_midSyncDisconnectEmitsErrorAndSkipsCommit() = runTest {
        val sent = mutableListOf<SentFrame>()
        var connected = true
        val sync = HardwareTimerSync(
            isConnected = { connected },
            clearPendingStream = {},
            sendCritical = { bytes, label ->
                sent += SentFrame(testScheduler.currentTime, bytes, label)
            },
            nowProvider = { LocalTimeSnapshot(4, 12, 0, 2000L) },
        )
        val items = listOf(
            ScheduleItem(id = 1L, hour = 7, minute = 0, actionCode = TimerAction.TURN_ON, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
            ScheduleItem(id = 2L, hour = 22, minute = 0, actionCode = TimerAction.TURN_OFF, daysBitmask = WeekdayMask.EVERY_DAY, isEnabled = true),
        )

        val job = launch { sync.sync(items) }
        runCurrent()
        assertEquals(1, sent.size)

        connected = false
        advanceTimeBy(300.milliseconds)
        runCurrent()

        assertTrue(job.isCompleted)
        assertEquals(1, sent.size)
        val state = sync.syncState.value
        assertTrue(state is ScheduleSyncState.Error)
        assertEquals(
            "Connection lost while syncing schedules.",
            (state as ScheduleSyncState.Error).message,
        )

        // Also cover disconnect right before endTime (after the final slot frame delay).
        sent.clear()
        connected = true
        val singleItem = listOf(items.first())
        val commitDropJob = launch { sync.sync(singleItem) }
        runCurrent()
        assertEquals(1, sent.size)

        connected = false
        advanceTimeBy(300.milliseconds)
        runCurrent()

        assertTrue(commitDropJob.isCompleted)
        assertEquals(1, sent.size)
        val commitDropState = sync.syncState.value
        assertTrue(commitDropState is ScheduleSyncState.Error)
        assertEquals(
            "Connection lost while syncing schedules.",
            (commitDropState as ScheduleSyncState.Error).message,
        )
    }

    @Test
    fun sleepFadeController_fadesLinearlyToOneAndPowersOffAtEnd() = runTest {
        val brightnessEvents = mutableListOf<Pair<Long, Int>>()
        var powerOffCount = 0
        var powerOffTimeMs = -1L

        val controller = SleepFadeController(
            scope = backgroundScope,
            clockMs = { testScheduler.currentTime },
            onSendBrightness = { value -> brightnessEvents += testScheduler.currentTime to value },
            onCompletePowerOff = {
                powerOffCount++
                powerOffTimeMs = testScheduler.currentTime
            },
        )

        controller.start(SleepDuration.MIN_15, startBrightness = 80)
        assertTrue(controller.state.value.isActive)
        assertEquals(900, controller.state.value.remainingSeconds)
        assertEquals(80, controller.state.value.currentBrightness)

        // Halfway through 15 minutes (450s): expected ~41 (1 + 79 * 0.5 = 40.5 -> 41).
        advanceTimeBy(450_000.milliseconds)
        runCurrent()
        assertTrue(controller.state.value.isActive)
        assertEquals(450, controller.state.value.remainingSeconds)
        assertEquals(41, controller.state.value.currentBrightness)
        assertEquals(0, powerOffCount)

        // Advance to exact end (total 900s).
        advanceTimeBy(450_000.milliseconds)
        runCurrent()

        assertFalse(controller.state.value.isActive)
        assertEquals(0, controller.state.value.remainingSeconds)
        assertEquals(0, controller.state.value.currentBrightness)
        assertEquals(1, powerOffCount)
        assertEquals(900_000L, powerOffTimeMs)

        // Never sends 0, strictly decreasing with no duplicate consecutive values.
        assertTrue(brightnessEvents.isNotEmpty())
        assertTrue(brightnessEvents.all { it.second in 1..80 })
        assertEquals(1, brightnessEvents.last().second)
        brightnessEvents.zipWithNext().forEach { (prev, next) ->
            assertTrue(
                "Expected strictly decreasing brightness: $prev -> $next",
                next.second < prev.second,
            )
        }
    }

    @Test
    fun sleepFadeController_clampsStartBrightnessAndCancelSuppressesPowerOff() = runTest {
        val brightnessEvents = mutableListOf<Int>()
        var powerOffCount = 0

        val controller = SleepFadeController(
            scope = backgroundScope,
            clockMs = { testScheduler.currentTime },
            onSendBrightness = { brightnessEvents += it },
            onCompletePowerOff = { powerOffCount++ },
        )

        // Starting with 0 must clamp to 1 and never emit 0.
        controller.start(SleepDuration.MIN_15, startBrightness = 0)
        assertEquals(1, controller.state.value.currentBrightness)

        advanceTimeBy(120_000.milliseconds)
        runCurrent()
        assertTrue(brightnessEvents.all { it >= 1 })

        controller.cancel()
        assertFalse(controller.state.value.isActive)
        assertEquals(0, controller.state.value.remainingSeconds)

        val countAtCancel = brightnessEvents.size
        advanceTimeBy(1_000_000.milliseconds)
        runCurrent()

        assertEquals(countAtCancel, brightnessEvents.size)
        assertEquals(0, powerOffCount)

        // Starting above 100 clamps to 100.
        controller.start(SleepDuration.MIN_30, startBrightness = 150)
        assertEquals(100, controller.state.value.currentBrightness)
        assertEquals(30, controller.state.value.durationMinutes)
        assertEquals(SleepDuration.MIN_30, controller.state.value.duration)
        controller.cancel()

        // Custom minutes outside presets set durationMinutes with null preset enum and clamp to 1..180.
        controller.start(durationMinutes = 90, startBrightness = 50)
        assertEquals(90, controller.state.value.durationMinutes)
        assertEquals(null, controller.state.value.duration)
        assertEquals(90 * 60, controller.state.value.remainingSeconds)
        controller.cancel()

        controller.start(durationMinutes = 0, startBrightness = 50)
        assertEquals(1, controller.state.value.durationMinutes)
        assertEquals(60, controller.state.value.remainingSeconds)
        controller.cancel()

        controller.start(durationMinutes = 999, startBrightness = 50)
        assertEquals(180, controller.state.value.durationMinutes)
        assertEquals(180 * 60, controller.state.value.remainingSeconds)
        controller.cancel()
    }
}
