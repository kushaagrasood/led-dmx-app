package com.kushaagra.leddmx.engine

import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.RgbColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class AudioDspTest {

    private fun sineWavePcm(
        freqHz: Double,
        sampleRateHz: Int = 44_100,
        amplitude: Double = 0.8,
        length: Int = Radix2Fft.DEFAULT_FFT_SIZE,
    ): ShortArray = ShortArray(length) { i ->
        val sample = amplitude * sin(2.0 * PI * freqHz * i / sampleRateHz)
        (sample * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort()
    }

    @Test
    fun radix2Fft_detectsPeakBinForPureSineWave() {
        val sampleRate = 44_100
        val targetFreq = 1_000.0
        val pcm = sineWavePcm(freqHz = targetFreq, sampleRateHz = sampleRate)

        val spectrum = Radix2Fft.magnitudeSpectrum(pcm)
        assertEquals(Radix2Fft.DEFAULT_FFT_SIZE / 2, spectrum.size)

        val peakBin = spectrum.indices.maxByOrNull { spectrum[it] } ?: -1
        val expectedBin = (targetFreq * Radix2Fft.DEFAULT_FFT_SIZE / sampleRate).roundToInt()
        assertTrue(
            "Expected peak bin near $expectedBin, got $peakBin",
            kotlin.math.abs(peakBin - expectedBin) <= 1,
        )
        assertTrue("Expected positive peak magnitude", spectrum[peakBin] > 0.2f)
    }

    @Test
    fun beatColorAnalyzer_silenceTriggersNoiseGateAndNullOutput() {
        val analyzer = BeatColorAnalyzer(rmsNoiseFloor = 0.012f)
        val quietPcm = sineWavePcm(freqHz = 120.0, amplitude = 0.002)

        val result = analyzer.analyze(
            pcm = quietPcm,
            sampleRateHz = 44_100,
            palette = BeatPalette.NEON_CYBER,
            reactivity = 75,
            nowMs = 1_000L,
        )

        assertTrue(result.isSilent)
        assertFalse(result.isBeat)
        assertNull(result.outputColor)
        assertEquals(8, result.bands.size)
        assertTrue(result.bands.all { it == 0f })
    }

    @Test
    fun beatColorAnalyzer_detects120BpmBassPulsesWithRefractoryPeriod() {
        val analyzer = BeatColorAnalyzer(rmsNoiseFloor = 0.012f)
        val lowFloor = sineWavePcm(freqHz = 80.0, amplitude = 0.04)
        val kick = sineWavePcm(freqHz = 80.0, amplitude = 0.90)

        // Seed adaptive energy baseline with quiet-but-audible frames.
        var t = 0L
        repeat(6) {
            analyzer.analyze(lowFloor, 44_100, BeatPalette.EMERALD_PULSE, 80, t)
            t += 100L
        }

        // Fire beats every 500 ms (120 BPM) with intervening baseline frames.
        var beatCount = 0
        var lastBpm = 0
        repeat(5) {
            val beatResult = analyzer.analyze(kick, 44_100, BeatPalette.EMERALD_PULSE, 80, t)
            assertFalse(beatResult.isSilent)
            assertNotNull(beatResult.outputColor)
            if (beatResult.isBeat) beatCount++
            lastBpm = beatResult.bpm

            // Immediate follow-up inside 220 ms refractory window must NOT double-trigger.
            val refractoryResult = analyzer.analyze(kick, 44_100, BeatPalette.EMERALD_PULSE, 80, t + 80L)
            assertFalse("Refractory window should suppress duplicate beat", refractoryResult.isBeat)

            t += 250L
            analyzer.analyze(lowFloor, 44_100, BeatPalette.EMERALD_PULSE, 80, t)
            t += 125L
            analyzer.analyze(lowFloor, 44_100, BeatPalette.EMERALD_PULSE, 80, t)
            t += 125L
        }

        assertTrue("Expected multiple beats detected, got $beatCount", beatCount >= 3)
        assertTrue("Expected BPM near 120, got $lastBpm", lastBpm in 110..130)
    }

    @Test
    fun beatColorAnalyzer_highFreqToneEnergizesUpperBandsMoreThanBass() {
        val analyzer = BeatColorAnalyzer()
        val highTone = sineWavePcm(freqHz = 8_000.0, amplitude = 0.7)

        val result = analyzer.analyze(highTone, 44_100, BeatPalette.SUNSET_HEAT, 65, 500L)
        assertFalse(result.isSilent)
        assertNotNull(result.outputColor)
        val lowEnergy = result.bands.take(3).average()
        val highEnergy = result.bands.takeLast(3).average()
        assertTrue(
            "Expected upper bands ($highEnergy) > lower bands ($lowEnergy)",
            highEnergy > lowEnergy,
        )
    }

    @Test
    fun hasSignificantColorDelta_respectsMinDeltaThreshold() {
        val base = RgbColor(100, 120, 140)
        assertTrue(hasSignificantColorDelta(null, base))
        assertFalse(hasSignificantColorDelta(base, RgbColor(103, 122, 137), minDelta = 4))
        assertTrue(hasSignificantColorDelta(base, RgbColor(104, 120, 140), minDelta = 4))
        assertTrue(hasSignificantColorDelta(base, RgbColor(100, 120, 136), minDelta = 4))
    }
}
