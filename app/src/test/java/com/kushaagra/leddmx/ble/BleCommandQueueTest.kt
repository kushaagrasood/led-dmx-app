package com.kushaagra.leddmx.ble

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BleCommandQueueTest {

    @Test(expected = IllegalArgumentException::class)
    fun constructor_rejectsPacingBelow45ms() = runTest {
        BleCommandQueue(backgroundScope, pacingDelayMs = 44L) { true }
    }

    @Test(expected = IllegalArgumentException::class)
    fun constructor_rejectsZeroPacing() = runTest {
        BleCommandQueue(backgroundScope, pacingDelayMs = 0L) { true }
    }

    @Test
    fun pacing_enforcesMinimum45msBetweenConsecutiveWrites() = runTest {
        val timestamps = mutableListOf<Long>()
        val sent = mutableListOf<Byte>()
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 45L) { frame ->
            timestamps += testScheduler.currentTime
            sent += frame[0]
            true
        }

        queue.enqueueCritical(byteArrayOf(1))
        queue.enqueueCritical(byteArrayOf(2))
        queue.enqueueCritical(byteArrayOf(3))

        runCurrent()
        assertEquals(listOf<Byte>(1), sent)

        advanceTimeBy(44L)
        runCurrent()
        assertEquals(listOf<Byte>(1), sent)

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(listOf<Byte>(1, 2), sent)

        advanceTimeBy(45L)
        runCurrent()
        assertEquals(listOf<Byte>(1, 2, 3), sent)

        assertEquals(listOf(0L, 45L, 90L), timestamps)
        assertTrue(timestamps[1] - timestamps[0] >= 45L)
        assertTrue(timestamps[2] - timestamps[1] >= 45L)
        queue.stop()
    }

    @Test
    fun criticalLane_preservesFifoOrderWithoutDrops() = runTest {
        val sent = mutableListOf<Int>()
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 50L) { frame ->
            sent += frame[0].toInt() and 0xFF
            true
        }

        (1..5).forEach { queue.enqueueCritical(byteArrayOf(it.toByte())) }
        runCurrent()
        repeat(4) {
            advanceTimeBy(50L)
            runCurrent()
        }

        assertEquals(listOf(1, 2, 3, 4, 5), sent)
        queue.stop()
    }

    @Test
    fun streamLane_conflatesBurstToLatestFrame() = runTest {
        val sent = mutableListOf<Int>()
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 50L) { frame ->
            sent += frame[0].toInt() and 0xFF
            true
        }

        // Kick off first write so the worker enters its 50ms pacing window.
        queue.enqueueStream(byteArrayOf(1))
        runCurrent()
        assertEquals(listOf(1), sent)

        // Rapid burst of 10 drags while paced; only the latest (11) should survive.
        (2..11).forEach { queue.enqueueStream(byteArrayOf(it.toByte())) }

        advanceTimeBy(50L)
        runCurrent()
        assertEquals(listOf(1, 11), sent)

        // No extra intermediate frames follow.
        advanceTimeBy(200L)
        runCurrent()
        assertEquals(listOf(1, 11), sent)
        queue.stop()
    }

    @Test
    fun criticalCommand_preemptsPendingStreamFrame() = runTest {
        val sent = mutableListOf<String>()
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 50L) { frame ->
            sent += frame.decodeToString()
            true
        }

        queue.enqueueStream("S0".encodeToByteArray())
        runCurrent()
        assertEquals(listOf("S0"), sent)

        queue.enqueueStream("S1".encodeToByteArray())
        queue.enqueueStream("S2".encodeToByteArray())
        queue.enqueueCritical("C1".encodeToByteArray())

        advanceTimeBy(50L)
        runCurrent()
        assertEquals(listOf("S0", "C1"), sent)

        advanceTimeBy(50L)
        runCurrent()
        assertEquals(listOf("S0", "C1", "S2"), sent)
        queue.stop()
    }

    @Test
    fun clearPendingStream_discardsStreamWithoutAffectingCritical() = runTest {
        val sent = mutableListOf<String>()
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 50L) { frame ->
            sent += frame.decodeToString()
            true
        }

        queue.enqueueCritical("C0".encodeToByteArray())
        runCurrent()

        queue.enqueueStream("STALE".encodeToByteArray())
        queue.clearPendingStream()
        queue.enqueueCritical("C1".encodeToByteArray())

        advanceTimeBy(50L)
        runCurrent()
        advanceTimeBy(50L)
        runCurrent()

        assertEquals(listOf("C0", "C1"), sent)
        queue.stop()
    }

    @Test
    fun enqueue_copiesPayloadAndSurvivesSenderException() = runTest {
        val sent = mutableListOf<ByteArray>()
        var attempts = 0
        val queue = BleCommandQueue(backgroundScope, pacingDelayMs = 50L) { frame ->
            attempts++
            if (attempts == 1) {
                throw RuntimeException("Simulated write failure")
            }
            sent += frame
            true
        }

        val first = byteArrayOf(0x01, 0x02)
        queue.enqueueCritical(first)
        val second = byteArrayOf(0x7B, 0xBF.toByte())
        queue.enqueueCritical(second)
        second[0] = 0x00 // Mutate caller buffer after enqueue.

        runCurrent()
        advanceTimeBy(50L)
        runCurrent()

        assertEquals(2, attempts)
        assertEquals(1, sent.size)
        assertArrayEquals(byteArrayOf(0x7B, 0xBF.toByte()), sent[0])
        queue.stop()
    }
}
