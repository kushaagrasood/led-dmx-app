package com.kushaagra.leddmx.engine

import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.RgbColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DspFrameResult(
    val bands: List<Float>,
    val isSilent: Boolean,
    val isBeat: Boolean,
    val bpm: Int,
    val outputColor: RgbColor?,
)

/**
 * Pure Kotlin in-place iterative Radix-2 Cooley-Tukey FFT with Hann windowing.
 */
object Radix2Fft {
    const val DEFAULT_FFT_SIZE = 1024

    private val defaultHannWindow: DoubleArray = createHannWindow(DEFAULT_FFT_SIZE)

    fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        require(n == imag.size) { "real and imag arrays must have the same length" }
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be a power of 2, got $n" }

        // Bit-reversal permutation.
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmpR = real[i]
                real[i] = real[j]
                real[j] = tmpR
                val tmpI = imag[i]
                imag[i] = imag[j]
                imag[j] = tmpI
            }
        }

        // Iterative butterfly stages.
        var size = 2
        while (size <= n) {
            val half = size shr 1
            val angleStep = -2.0 * PI / size
            val wStepR = cos(angleStep)
            val wStepI = sin(angleStep)

            var start = 0
            while (start < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until half) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + half
                    val tR = wR * real[oddIdx] - wI * imag[oddIdx]
                    val tI = wR * imag[oddIdx] + wI * real[oddIdx]

                    real[oddIdx] = real[evenIdx] - tR
                    imag[oddIdx] = imag[evenIdx] - tI
                    real[evenIdx] = real[evenIdx] + tR
                    imag[evenIdx] = imag[evenIdx] + tI

                    val nextWR = wR * wStepR - wI * wStepI
                    wI = wR * wStepI + wI * wStepR
                    wR = nextWR
                }
                start += size
            }
            size = size shl 1
        }
    }

    fun magnitudeSpectrum(pcm: ShortArray, length: Int = DEFAULT_FFT_SIZE): FloatArray {
        require(length >= 2 && (length and (length - 1)) == 0) {
            "FFT length must be a power of 2 >= 2, got $length"
        }
        val window = if (length == DEFAULT_FFT_SIZE) defaultHannWindow else createHannWindow(length)
        val real = DoubleArray(length)
        val imag = DoubleArray(length)
        val copyCount = minOf(pcm.size, length)

        for (i in 0 until copyCount) {
            val normalized = pcm[i].toDouble() / 32768.0
            real[i] = normalized * window[i]
        }

        fft(real, imag)

        val scale = 2.0 / length.toDouble()
        val half = length / 2
        return FloatArray(half) { bin ->
            (hypot(real[bin], imag[bin]) * scale).toFloat()
        }
    }

    private fun createHannWindow(size: Int): DoubleArray {
        if (size <= 1) return doubleArrayOf(1.0)
        val denom = (size - 1).toDouble()
        return DoubleArray(size) { i ->
            0.5 * (1.0 - cos(2.0 * PI * i / denom))
        }
    }
}

/**
 * Pure Kotlin 8-band FFT analyzer, adaptive bass-onset beat detector, and palette color generator.
 */
class BeatColorAnalyzer(
    private val rmsNoiseFloor: Float = 0.012f,
) {
    private val previousBands = FloatArray(BAND_COUNT)
    private val energyHistory = ArrayDeque<Float>(ENERGY_HISTORY_SIZE)
    private val beatTimestampsMs = ArrayDeque<Long>(MAX_BEAT_TIMESTAMPS)
    private var lastBeatMs: Long = Long.MIN_VALUE / 2
    private var paletteIndex: Int = 0
    private var currentIntensity: Float = 0f

    fun reset() {
        previousBands.fill(0f)
        energyHistory.clear()
        beatTimestampsMs.clear()
        lastBeatMs = Long.MIN_VALUE / 2
        paletteIndex = 0
        currentIntensity = 0f
    }

    fun analyze(
        pcm: ShortArray,
        sampleRateHz: Int,
        palette: BeatPalette,
        reactivity: Int,
        nowMs: Long,
        length: Int = Radix2Fft.DEFAULT_FFT_SIZE,
    ): DspFrameResult {
        val count = minOf(pcm.size, length)
        if (count == 0 || sampleRateHz <= 0) {
            decaySilentState()
            return DspFrameResult(
                bands = previousBands.toList(),
                isSilent = true,
                isBeat = false,
                bpm = computeBpm(nowMs),
                outputColor = null,
            )
        }

        var sumSquares = 0.0
        for (i in 0 until count) {
            val s = pcm[i].toDouble() / 32768.0
            sumSquares += s * s
        }
        val rms = sqrt(sumSquares / count.toDouble()).toFloat()

        if (rms < rmsNoiseFloor) {
            decaySilentState()
            return DspFrameResult(
                bands = previousBands.toList(),
                isSilent = true,
                isBeat = false,
                bpm = computeBpm(nowMs),
                outputColor = null,
            )
        }

        val clampedReactivity = reactivity.coerceIn(0, 100)
        val reactivityNorm = clampedReactivity / 100f
        val magnitudes = Radix2Fft.magnitudeSpectrum(pcm, length)
        val rawBands = computeLogBands(magnitudes, sampleRateHz, length, reactivityNorm)

        for (i in 0 until BAND_COUNT) {
            val prev = previousBands[i]
            val target = rawBands[i]
            val alpha = if (target >= prev) 0.75f else 0.45f
            previousBands[i] = (prev + alpha * (target - prev)).coerceIn(0f, 1f)
        }

        val bassEnergy = (rawBands[0] + rawBands[1] * 0.8f + rawBands[2] * 0.4f) / 2.2f
        val avgEnergy = if (energyHistory.isEmpty()) 0f else energyHistory.sum() / energyHistory.size
        val thresholdFactor = 1.55f - reactivityNorm * 0.35f
        val isBeat = energyHistory.size >= MIN_HISTORY_FOR_BEAT &&
            bassEnergy > MIN_BEAT_ENERGY &&
            bassEnergy > avgEnergy * thresholdFactor &&
            (nowMs - lastBeatMs) >= BEAT_REFRACTORY_MS

        energyHistory.addLast(bassEnergy)
        while (energyHistory.size > ENERGY_HISTORY_SIZE) {
            energyHistory.removeFirst()
        }

        val paletteColors = palette.colors.ifEmpty { BeatPalette.PASTEL_GOLD.colors }
        if (isBeat) {
            lastBeatMs = nowMs
            paletteIndex = (paletteIndex + 1) % paletteColors.size
            beatTimestampsMs.addLast(nowMs)
            while (beatTimestampsMs.size > MAX_BEAT_TIMESTAMPS) {
                beatTimestampsMs.removeFirst()
            }
            currentIntensity = 1f
        } else {
            val avgBandEnergy = rawBands.sum() / BAND_COUNT.toFloat()
            currentIntensity = maxOf(avgBandEnergy, currentIntensity * 0.82f).coerceIn(0f, 1f)
        }

        val primary = paletteColors[paletteIndex % paletteColors.size]
        val secondary = paletteColors[(paletteIndex + 1) % paletteColors.size]
        val highEnergy = ((rawBands[5] + rawBands[6] + rawBands[7]) / 3f).coerceIn(0f, 1f)
        val mix = (highEnergy * 0.45f * reactivityNorm).coerceIn(0f, 0.45f)
        val intensityScale = (0.35f + 0.65f * currentIntensity * (0.4f + 0.6f * reactivityNorm))
            .coerceIn(0.18f, 1f)

        val outputColor = RgbColor(
            r = ((primary.r + (secondary.r - primary.r) * mix) * intensityScale).roundToInt(),
            g = ((primary.g + (secondary.g - primary.g) * mix) * intensityScale).roundToInt(),
            b = ((primary.b + (secondary.b - primary.b) * mix) * intensityScale).roundToInt(),
        ).clamped()

        return DspFrameResult(
            bands = previousBands.toList(),
            isSilent = false,
            isBeat = isBeat,
            bpm = computeBpm(nowMs),
            outputColor = outputColor,
        )
    }

    private fun decaySilentState() {
        for (i in 0 until BAND_COUNT) {
            val decayed = previousBands[i] * SILENCE_BAND_DECAY
            previousBands[i] = if (decayed < 0.02f) 0f else decayed
        }
        currentIntensity *= 0.7f
        if (currentIntensity < 0.01f) currentIntensity = 0f
    }

    private fun computeLogBands(
        magnitudes: FloatArray,
        sampleRateHz: Int,
        fftLength: Int,
        reactivityNorm: Float,
    ): FloatArray {
        val bands = FloatArray(BAND_COUNT)
        val binHz = sampleRateHz.toDouble() / fftLength.toDouble()
        val nyquist = (sampleRateHz / 2.0).coerceAtLeast(MIN_FREQ_HZ + 1.0)
        val maxFreq = minOf(MAX_FREQ_HZ, nyquist)
        val gain = 2.2f + reactivityNorm * 2.6f

        for (band in 0 until BAND_COUNT) {
            val fLow = MIN_FREQ_HZ * (maxFreq / MIN_FREQ_HZ).pow(band.toDouble() / BAND_COUNT)
            val fHigh = MIN_FREQ_HZ * (maxFreq / MIN_FREQ_HZ).pow((band + 1).toDouble() / BAND_COUNT)
            val loBin = (fLow / binHz).toInt().coerceIn(1, magnitudes.lastIndex)
            val hiBin = maxOf(loBin, (fHigh / binHz).toInt().coerceIn(1, magnitudes.lastIndex))

            var peak = 0f
            var sum = 0f
            var n = 0
            for (bin in loBin..hiBin) {
                val mag = magnitudes[bin]
                if (mag > peak) peak = mag
                sum += mag
                n++
            }
            val combined = if (n > 0) (peak * 0.65f + (sum / n) * 0.35f) else 0f
            // Mild square-root compression gives lively midrange response without clipping early.
            bands[band] = sqrt((combined * gain).toDouble()).toFloat().coerceIn(0f, 1f)
        }
        return bands
    }

    private fun computeBpm(nowMs: Long): Int {
        while (beatTimestampsMs.isNotEmpty() && nowMs - beatTimestampsMs.first() > BPM_WINDOW_MS) {
            beatTimestampsMs.removeFirst()
        }
        if (beatTimestampsMs.size < 2) return 0

        val intervals = ArrayList<Long>(beatTimestampsMs.size - 1)
        val list = beatTimestampsMs.toList()
        for (i in 1 until list.size) {
            val dt = list[i] - list[i - 1]
            if (dt in MIN_BEAT_INTERVAL_MS..MAX_BEAT_INTERVAL_MS) {
                intervals.add(dt)
            }
        }
        if (intervals.isEmpty()) return 0
        intervals.sort()
        val medianMs = intervals[intervals.size / 2]
        return (60_000.0 / medianMs.toDouble()).roundToInt().coerceIn(MIN_BPM, MAX_BPM)
    }

    companion object {
        const val BAND_COUNT = 8
        private const val MIN_FREQ_HZ = 60.0
        private const val MAX_FREQ_HZ = 16_000.0
        private const val ENERGY_HISTORY_SIZE = 32
        private const val MIN_HISTORY_FOR_BEAT = 4
        private const val MIN_BEAT_ENERGY = 0.04f
        private const val BEAT_REFRACTORY_MS = 220L
        private const val SILENCE_BAND_DECAY = 0.5f
        private const val MAX_BEAT_TIMESTAMPS = 12
        private const val BPM_WINDOW_MS = 8_000L
        private const val MIN_BPM = 50
        private const val MAX_BPM = 200
        private const val MIN_BEAT_INTERVAL_MS = 300L // 200 BPM
        private const val MAX_BEAT_INTERVAL_MS = 1_200L // 50 BPM
    }
}

/**
 * Returns true when any RGB channel differs by at least [minDelta] (or when [previous] is null).
 */
fun hasSignificantColorDelta(previous: RgbColor?, next: RgbColor, minDelta: Int = 4): Boolean {
    if (previous == null) return true
    val threshold = minDelta.coerceAtLeast(1)
    return abs(previous.r - next.r) >= threshold ||
        abs(previous.g - next.g) >= threshold ||
        abs(previous.b - next.b) >= threshold
}
