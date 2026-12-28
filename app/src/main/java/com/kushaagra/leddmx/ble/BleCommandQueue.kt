package com.kushaagra.leddmx.ble

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pure Kotlin two-lane sequential BLE command queue.
 * - Critical lane (UNLIMITED FIFO): power, mode, chip config, timers, raw hex. Never dropped.
 * - Stream lane (CONFLATED): color wheel, kelvin, brightness drags, FFT frames. Latest wins.
 *
 * Strictly enforces [pacingDelayMs] >= 45ms between consecutive writes without blocking threads.
 */
class BleCommandQueue(
    scope: CoroutineScope,
    private val pacingDelayMs: Long = DEFAULT_PACING_MS,
    private val sender: suspend (ByteArray) -> Boolean
) {
    init {
        require(pacingDelayMs >= MIN_PACING_MS) {
            "pacingDelayMs must be >= $MIN_PACING_MS ms, got $pacingDelayMs"
        }
    }

    private val criticalChannel = Channel<ByteArray>(Channel.UNLIMITED)
    private val streamChannel = Channel<ByteArray>(Channel.CONFLATED)

    private val workerJob: Job = scope.launch {
        while (true) {
            val frame = dequeueNext() ?: break
            try {
                sender(frame)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep processing subsequent commands if one write throws.
            }
            delay(pacingDelayMs.milliseconds)
        }
    }

    fun enqueueCritical(payload: ByteArray) {
        criticalChannel.trySend(payload.copyOf())
    }

    fun enqueueStream(payload: ByteArray) {
        streamChannel.trySend(payload.copyOf())
    }

    fun clearPendingStream() {
        while (streamChannel.tryReceive().isSuccess) {
            // Drain any stale conflated stream frame.
        }
    }

    fun stop() {
        criticalChannel.close()
        streamChannel.close()
        workerJob.cancel()
    }

    private suspend fun dequeueNext(): ByteArray? {
        val criticalNow = criticalChannel.tryReceive()
        if (criticalNow.isSuccess) return criticalNow.getOrNull()
        if (criticalNow.isClosed) return null

        val streamNow = streamChannel.tryReceive()
        if (streamNow.isSuccess) return streamNow.getOrNull()
        if (streamNow.isClosed) return null

        return select {
            criticalChannel.onReceiveCatching { it.getOrNull() }
            streamChannel.onReceiveCatching { it.getOrNull() }
        }
    }

    companion object {
        const val MIN_PACING_MS = 45L
        const val DEFAULT_PACING_MS = 50L
    }
}
