package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pure Kotlin sleep-timer brightness fader.
 *
 * Uses an injectable monotonic clock ([clockMs]) so wall-clock jumps cannot skew fade progress
 * and unit tests can drive exact time with `testScheduler.currentTime`.
 * Hardware brightness is always clamped to `1..100` (never `0`).
 */
class SleepFadeController(
    private val scope: CoroutineScope,
    private val clockMs: () -> Long,
    private val onSendBrightness: (Int) -> Unit,
    private val onCompletePowerOff: () -> Unit,
    private val tickIntervalMs: Long = 1_000L,
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private val lock = Any()
    private val activeRunId = AtomicLong(0L)
    private var fadeJob: Job? = null

    fun start(duration: SleepDuration, startBrightness: Int) {
        val runId: Long
        val clampedStart = startBrightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        )
        val totalMs = duration.minutes * 60_000L
        val startMs = clockMs()
        val endMs = startMs + totalMs

        synchronized(lock) {
            runId = activeRunId.incrementAndGet()
            fadeJob?.cancel()
            _state.value = SleepTimerState(
                isActive = true,
                duration = duration,
                remainingSeconds = duration.minutes * 60,
                currentBrightness = clampedStart,
            )
            fadeJob = scope.launch {
                runFade(
                    runId = runId,
                    duration = duration,
                    clampedStart = clampedStart,
                    totalMs = totalMs,
                    endMs = endMs,
                )
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            activeRunId.incrementAndGet()
            fadeJob?.cancel()
            fadeJob = null
            _state.value = SleepTimerState()
        }
    }

    private suspend fun runFade(
        runId: Long,
        duration: SleepDuration,
        clampedStart: Int,
        totalMs: Long,
        endMs: Long,
    ) {
        var lastSentBrightness = clampedStart
        var remainingMs = totalMs

        while (remainingMs > 0L) {
            val stepMs = minOf(tickIntervalMs.coerceAtLeast(1L), remainingMs)
            delay(stepMs.milliseconds)
            if (activeRunId.get() != runId) return

            val now = clockMs()
            remainingMs = (endMs - now).coerceAtLeast(0L)
            if (remainingMs == 0L) break

            val fraction = remainingMs.toDouble() / totalMs.toDouble()
            val targetBrightness = (1 + ((clampedStart - 1) * fraction))
                .roundToInt()
                .coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, clampedStart)

            if (targetBrightness != lastSentBrightness) {
                lastSentBrightness = targetBrightness
                onSendBrightness(targetBrightness)
            }

            if (activeRunId.get() != runId) return
            val remainingSeconds = ((remainingMs + 999L) / 1_000L).toInt().coerceAtLeast(1)
            _state.value = SleepTimerState(
                isActive = true,
                duration = duration,
                remainingSeconds = remainingSeconds,
                currentBrightness = targetBrightness,
            )
        }

        val shouldComplete = synchronized(lock) {
            if (activeRunId.get() != runId) {
                false
            } else {
                fadeJob = null
                _state.value = SleepTimerState()
                true
            }
        }
        if (shouldComplete) {
            onCompletePowerOff()
        }
    }
}
