package com.pulseeq.studio.dsp

import android.media.audiofx.Visualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * Real-time analog VU energy meter driven by Android's Visualizer API.
 * Reads live PCM waveform amplitude in memory (never records or saves audio),
 * computes RMS energy with fast attack & smooth analog ballistic decay.
 */
class AudioLevelMeter {
    companion object {
        private const val TAG = "ZxPeqLevelMeter"
    }

    private var visualizer: Visualizer? = null
    private var attachedSession: Int = -1
    private var smoothedLevel: Float = 0f

    private val _musicLevel = MutableStateFlow(0f)
    val musicLevel: StateFlow<Float> = _musicLevel.asStateFlow()

    private val _isLive = MutableStateFlow(false)
    val isLive: StateFlow<Boolean> = _isLive.asStateFlow()

    @Synchronized
    fun start(sessionId: Int = 0) {
        if (visualizer != null && attachedSession == sessionId) return
        stop()
        attachedSession = sessionId
        try {
            val vz = Visualizer(sessionId).apply {
                val range = Visualizer.getCaptureSizeRange()
                captureSize = range[0].coerceAtLeast(128).coerceAtMost(range[1])
                scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sumSq = 0.0
                            for (b in waveform) {
                                val centered = ((b.toInt() and 0xFF) - 128) / 128.0
                                sumSq += centered * centered
                            }
                            val rms = sqrt(sumSq / waveform.size).toFloat()
                            // Real studio VU calibration with soft-knee headroom:
                            // Keeps normal music dancing smoothly around 18%..78% and strong beats around 82%..88%
                            // without slamming/pinning at the 100% end-stop!
                            val raw = (rms * 1.48f).coerceAtLeast(0f)
                            val compressed = (raw / (1f + raw * 0.62f)) * 1.18f
                            val instant = compressed.coerceIn(0f, 0.90f)
                            // Fast punchy attack, smooth analog ballistic release decay
                            smoothedLevel = if (instant > smoothedLevel) {
                                smoothedLevel + (instant - smoothedLevel) * 0.48f
                            } else {
                                smoothedLevel + (instant - smoothedLevel) * 0.14f
                            }
                            _musicLevel.value = smoothedLevel.coerceIn(0f, 0.90f)
                        }

                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {}
                    },
                    (Visualizer.getMaxCaptureRate() * 0.65f).toInt().coerceAtLeast(10000),
                    true,
                    false
                )
                enabled = true
            }
            visualizer = vz
            _isLive.value = true
            Log.d(TAG, "Visualizer attached on session $sessionId")
        } catch (t: Throwable) {
            Log.w(TAG, "Visualizer unavailable on session $sessionId: ${t.message}")
            visualizer = null
            _isLive.value = false
            _musicLevel.value = 0f
        }
    }

    @Synchronized
    fun stop() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        attachedSession = -1
        smoothedLevel = 0f
        _isLive.value = false
        _musicLevel.value = 0f
    }
}
