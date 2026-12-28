package com.kushaagra.leddmx.ble

import com.kushaagra.leddmx.data.MAX_HARDWARE_SCHEDULES
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.ScheduleSyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

data class LocalTimeSnapshot(
    val currentDayIso: Int,
    val hour: Int,
    val minute: Int,
    val timestampMs: Long,
)

/**
 * Pure Kotlin hardware timer uploader for LEDDMX-03 controllers.
 *
 * Assigns contiguous `slotIndex` values (`0 until enabled.size`) to enabled schedules,
 * spaces `0x8B` frames by [frameSpacingMs] (300ms default), and commits with `0x10` (`endTime`).
 * Overlapping `sync` / `clearAll` calls are rejected via [AtomicBoolean].
 */
class HardwareTimerSync(
    private val isConnected: () -> Boolean,
    private val clearPendingStream: () -> Unit,
    private val sendCritical: (ByteArray, String) -> Unit,
    private val nowProvider: () -> LocalTimeSnapshot,
    private val frameSpacingMs: Long = DEFAULT_FRAME_SPACING_MS,
) {
    private val _syncState = MutableStateFlow<ScheduleSyncState>(ScheduleSyncState.Idle)
    val syncState: StateFlow<ScheduleSyncState> = _syncState.asStateFlow()

    private val inFlight = AtomicBoolean(false)

    suspend fun sync(schedules: List<ScheduleItem>) {
        if (!inFlight.compareAndSet(false, true)) return
        try {
            clearPendingStream()
            if (!isConnected()) {
                _syncState.value = ScheduleSyncState.Error(DISCONNECTED_ERROR)
                return
            }

            val now = nowProvider()
            val enabled = schedules
                .filter { it.isEnabled }
                .sortedWith(compareBy<ScheduleItem>({ it.hour }, { it.minute }, { it.id }))
                .take(MAX_HARDWARE_SCHEDULES)

            if (enabled.isEmpty()) {
                sendCritical(LedDmxProtocol.closeTime(), "Clear Timers")
                _syncState.value = ScheduleSyncState.Success(
                    message = "No active schedules — cleared strip timers.",
                    timestampMs = now.timestampMs,
                )
                return
            }

            enabled.forEachIndexed { slotIndex, item ->
                if (!isConnected()) {
                    _syncState.value = ScheduleSyncState.Error(CONNECTION_LOST_ERROR)
                    return
                }
                _syncState.value = ScheduleSyncState.Syncing(
                    sentCount = slotIndex + 1,
                    totalCount = enabled.size,
                )
                val frame = LedDmxProtocol.sendTime(
                    currentDayIso = now.currentDayIso,
                    slotIndex = slotIndex,
                    action = item.actionCode,
                    daysBitmask = item.daysBitmask,
                    scheduleHour = item.hour,
                    scheduleMinute = item.minute,
                    nowHour = now.hour,
                    nowMinute = now.minute,
                )
                sendCritical(frame, "Timer Slot ${slotIndex + 1}/${enabled.size}")
                delay(frameSpacingMs.milliseconds)
            }

            if (!isConnected()) {
                _syncState.value = ScheduleSyncState.Error(CONNECTION_LOST_ERROR)
                return
            }

            val commitFrame = LedDmxProtocol.endTime(
                currentDayIso = now.currentDayIso,
                enabledCount = enabled.size,
                nowHour = now.hour,
                nowMinute = now.minute,
            )
            sendCritical(commitFrame, "Commit Timers (${enabled.size})")
            _syncState.value = ScheduleSyncState.Success(
                message = "Synced ${enabled.size} schedule(s) to strip.",
                timestampMs = now.timestampMs,
            )
        } finally {
            inFlight.set(false)
        }
    }

    suspend fun clearAll() {
        if (!inFlight.compareAndSet(false, true)) return
        try {
            clearPendingStream()
            if (!isConnected()) {
                _syncState.value = ScheduleSyncState.Error(DISCONNECTED_ERROR)
                return
            }
            val now = nowProvider()
            sendCritical(LedDmxProtocol.closeTime(), "Clear Timers")
            _syncState.value = ScheduleSyncState.Success(
                message = "Cleared all hardware schedules.",
                timestampMs = now.timestampMs,
            )
        } finally {
            inFlight.set(false)
        }
    }

    companion object {
        const val DEFAULT_FRAME_SPACING_MS = 300L
        private const val DISCONNECTED_ERROR = "Connect to LEDDMX-03 before syncing schedules."
        private const val CONNECTION_LOST_ERROR = "Connection lost while syncing schedules."
    }
}
