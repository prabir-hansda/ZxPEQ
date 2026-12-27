package com.pulseeq.studio.dsp

import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.PeqBand
import com.pulseeq.studio.model.PeqFilterType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object FrequencyResponseMath {
    private const val SAMPLE_RATE = 48000.0
    const val MIN_FREQ = 20.0
    const val MAX_FREQ = 20000.0

    fun computeCombinedCurveDb(preset: AudioPreset, points: Int = 96): FloatArray {
        val result = FloatArray(points)
        val freqs = preset.bandMode.frequencies
        val gains = preset.bandGainsDb
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)

        for (i in 0 until points) {
            val t = i.toDouble() / (points - 1).coerceAtLeast(1)
            val f = kotlin.math.exp(logMin + t * (logMax - logMin))
            var db = 0.0

            // Smooth log-frequency interpolation of Graphic EQ bands
            if (freqs.isNotEmpty() && gains.isNotEmpty()) {
                val lf = ln(f)
                val logBands = freqs.map { ln(it.toDouble()) }
                // Sum gentle Gaussian-like bell contributions for realistic EQ curve
                val bw = when (freqs.size) {
                    5 -> 0.82
                    10 -> 0.45
                    13 -> 0.36
                    else -> 0.25
                }
                var weightedSum = 0.0
                var weightTotal = 0.0
                for (b in freqs.indices) {
                    val g = gains.getOrElse(b) { 0f }.toDouble()
                    val dist = (lf - logBands[b]) / bw
                    val w = kotlin.math.exp(-0.5 * dist * dist)
                    weightedSum += g * w
                    weightTotal += w
                }
                if (weightTotal > 0.001) {
                    db += weightedSum / weightTotal.coerceAtLeast(1.0)
                }
            }

            // Parametric EQ biquad magnitude response
            if (preset.peqEnabled) {
                for (band in preset.peqBands) {
                    if (band.enabled && kotlin.math.abs(band.gainDb) > 0.05f) {
                        db += biquadMagnitudeDb(band, f)
                    }
                }
            }

            // Apply Dry/Wet mix visually
            db = (db * preset.dryWetMix) + (preset.inputGainDb * 0.25)
            result[i] = db.toFloat().coerceIn(-16f, 16f)
        }
        return result
    }

    fun computePeqOnlyCurveDb(bands: List<PeqBand>, points: Int = 96): FloatArray {
        val result = FloatArray(points)
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)
        for (i in 0 until points) {
            val t = i.toDouble() / (points - 1).coerceAtLeast(1)
            val f = kotlin.math.exp(logMin + t * (logMax - logMin))
            var db = 0.0
            for (band in bands) {
                if (band.enabled && kotlin.math.abs(band.gainDb) > 0.05f) {
                    db += biquadMagnitudeDb(band, f)
                }
            }
            result[i] = db.toFloat().coerceIn(-16f, 16f)
        }
        return result
    }

    private fun biquadMagnitudeDb(band: PeqBand, freq: Double): Double {
        val a = 10.0.pow(band.gainDb / 40.0)
        val w0 = 2.0 * PI * band.freqHz.coerceIn(20f, 20000f) / SAMPLE_RATE
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val q = band.q.coerceIn(0.25f, 8.0f).toDouble()
        val alpha = sinW0 / (2.0 * q)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        when (band.type) {
            PeqFilterType.PEAK -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW0
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha / a
            }
            PeqFilterType.LOW_SHELF -> {
                val sqA = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + sqA)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - sqA)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + sqA
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - sqA
            }
            PeqFilterType.HIGH_SHELF -> {
                val sqA = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + sqA)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - sqA)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + sqA
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - sqA
            }
        }

        val w = 2.0 * PI * freq / SAMPLE_RATE
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = a0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)

        val numMagSq = numRe * numRe + numIm * numIm
        val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-12)
        return 10.0 * log10((numMagSq / denMagSq).coerceAtLeast(1e-12))
    }

    fun freqToX(freqHz: Float, width: Float): Float {
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)
        val f = freqHz.toDouble().coerceIn(MIN_FREQ, MAX_FREQ)
        return (((ln(f) - logMin) / (logMax - logMin)) * width).toFloat()
    }

    fun xToFreq(x: Float, width: Float): Float {
        val logMin = ln(MIN_FREQ)
        val logMax = ln(MAX_FREQ)
        val t = (x / width.coerceAtLeast(1f)).toDouble().coerceIn(0.0, 1.0)
        return kotlin.math.exp(logMin + t * (logMax - logMin)).toFloat()
    }
}
