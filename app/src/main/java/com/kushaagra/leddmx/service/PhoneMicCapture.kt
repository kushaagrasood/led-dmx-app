package com.kushaagra.leddmx.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.engine.Radix2Fft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Safe [AudioRecord] wrapper reading 1024-sample mono PCM frames on [Dispatchers.Default]
 * with a `44_100 Hz -> 16_000 Hz` fallback and strict lifecycle cleanup.
 */
class PhoneMicCapture(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onStarted: (sampleRateHz: Int) -> Unit,
    private val onPcmFrame: (pcm: ShortArray, sampleRateHz: Int, nowMs: Long) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val lock = Any()
    private var captureJob: Job? = null

    val isRunning: Boolean
        get() = synchronized(lock) { captureJob?.isActive == true }

    fun start() {
        synchronized(lock) {
            if (captureJob?.isActive == true) return
            if (!hasMicPermission()) {
                onError("Microphone permission required")
                return
            }
            captureJob = scope.launch(Dispatchers.Default) {
                runCaptureLoop()
            }
        }
    }

    fun stop() {
        val jobToCancel: Job?
        synchronized(lock) {
            jobToCancel = captureJob
            captureJob = null
        }
        jobToCancel?.cancel()
    }

    private suspend fun runCaptureLoop() {
        val myJob = currentCoroutineContext()[Job]
        if (!hasMicPermission()) {
            onError("Microphone permission required")
            return
        }

        val opened = openAudioRecord()
        if (opened == null) {
            onError("Unable to initialize microphone")
            return
        }
        val (record, sampleRateHz) = opened
        val pcmBuffer = ShortArray(Radix2Fft.DEFAULT_FFT_SIZE)
        var filled = 0
        var lastEmitMs = 0L

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                onError("Microphone failed to start recording")
                return
            }
            onStarted(sampleRateHz)

            while (currentCoroutineContext().isActive) {
                val read = record.read(
                    pcmBuffer,
                    filled,
                    Radix2Fft.DEFAULT_FFT_SIZE - filled,
                )
                if (read < 0) {
                    onError("Microphone read failed ($read)")
                    break
                }
                if (read == 0) {
                    delay(5.milliseconds)
                    continue
                }
                filled += read
                if (filled >= Radix2Fft.DEFAULT_FFT_SIZE) {
                    filled = 0
                    val nowMs = SystemClock.elapsedRealtime()
                    if (nowMs - lastEmitMs >= MIN_EMIT_INTERVAL_MS) {
                        lastEmitMs = nowMs
                        onPcmFrame(pcmBuffer.copyOf(), sampleRateHz, nowMs)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            onError("Microphone permission denied")
        } catch (_: IllegalStateException) {
            onError("Microphone session interrupted")
        } finally {
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            } catch (_: IllegalStateException) {
                // Already stopped or released by the OS.
            }
            try {
                record.release()
            } catch (_: IllegalStateException) {
                // Ignore release errors on torn-down instances.
            }
            synchronized(lock) {
                if (captureJob == myJob) {
                    captureJob = null
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openAudioRecord(): Pair<AudioRecord, Int>? {
        if (!hasMicPermission()) return null
        for (sampleRate in SAMPLE_RATES_HZ) {
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) continue
            val bufferSize = maxOf(minBuffer, Radix2Fft.DEFAULT_FFT_SIZE * 2 * 2)
            val candidate = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            } catch (_: SecurityException) {
                return null
            } catch (_: IllegalArgumentException) {
                null
            } ?: continue

            if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate to sampleRate
            }
            try {
                candidate.release()
            } catch (_: IllegalStateException) {
                // Ignore release errors on uninitialized instances.
            }
        }
        return null
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    companion object {
        private val SAMPLE_RATES_HZ = intArrayOf(44_100, 16_000)
        private const val MIN_EMIT_INTERVAL_MS = 48L
    }
}
