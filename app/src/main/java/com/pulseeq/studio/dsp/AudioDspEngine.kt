package com.pulseeq.studio.dsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.SessionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.pow

data class DspEngineStatus(
    val attachedSessionId: Int = 0,
    val activePackage: String? = null,
    val dpActive: Boolean = false,
    val bassActive: Boolean = false,
    val virtualizerActive: Boolean = false,
    val loudnessActive: Boolean = false,
    val lastError: String? = null,
    val pipelineSummary: String = "Idle"
)

class AudioDspEngine {
    companion object {
        private const val TAG = "PulseEqDspEngine"
        private const val PRIORITY = Int.MAX_VALUE / 2
    }

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var currentSessionId: Int = -1
    private var currentBandCount: Int = -1
    private var lastPreset: AudioPreset? = null
    private var lastSettings: AudioSettings? = null

    private val _status = MutableStateFlow(DspEngineStatus())
    val status: StateFlow<DspEngineStatus> = _status.asStateFlow()

    @Synchronized
    fun attachToSession(sessionId: Int, packageName: String? = null, preset: AudioPreset, settings: AudioSettings) {
        val targetBandCount = preset.bandMode.bandCount
        val needsRecreate = dynamicsProcessing == null || currentSessionId != sessionId || currentBandCount != targetBandCount
        lastPreset = preset
        lastSettings = settings

        if (needsRecreate) {
            releaseInternal()
            currentSessionId = sessionId
            currentBandCount = targetBandCount
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2, // Stereo channels (L, R)
                    true, targetBandCount,   // Pre-EQ (Graphic EQ)
                    true, 3,                 // Multiband Compressor (3 bands)
                    true, 4,                 // Post-EQ (4-band Parametric EQ)
                    true                     // Master Limiter
                )
                    .setPreferredFrameDuration(
                        when (settings.bufferPrecisionIndex) {
                            0 -> 10f
                            2 -> 25f
                            else -> 15f
                        }
                    )
                    .build()

                dynamicsProcessing = DynamicsProcessing(PRIORITY, sessionId, config).apply {
                    enabled = settings.eqMasterEnabled
                }
            } catch (t: Throwable) {
                Log.w(TAG, "DynamicsProcessing unavailable on session $sessionId: ${t.message}")
                dynamicsProcessing = null
                _status.value = _status.value.copy(
                    attachedSessionId = sessionId,
                    activePackage = packageName,
                    dpActive = false,
                    lastError = "Hardware/OS audio session restricted (${t.javaClass.simpleName})"
                )
            }

            try {
                bassBoost = BassBoost(PRIORITY, sessionId).apply {
                    enabled = settings.eqMasterEnabled && preset.bassBoostEnabled
                }
            } catch (t: Throwable) {
                Log.w(TAG, "BassBoost init skipped: ${t.message}")
                bassBoost = null
            }

            try {
                virtualizer = Virtualizer(PRIORITY, sessionId).apply {
                    enabled = settings.eqMasterEnabled && preset.virtualizerEnabled
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Virtualizer init skipped: ${t.message}")
                virtualizer = null
            }

            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                    enabled = settings.eqMasterEnabled && settings.volumePluginEnabled
                }
            } catch (t: Throwable) {
                Log.w(TAG, "LoudnessEnhancer init skipped: ${t.message}")
                loudnessEnhancer = null
            }
        }

        applyAll(preset, settings, packageName)
    }

    @Synchronized
    fun applyAll(preset: AudioPreset, settings: AudioSettings, packageName: String? = _status.value.activePackage) {
        lastPreset = preset
        lastSettings = settings

        val targetSession = when (settings.sessionMode) {
            SessionMode.GLOBAL_MIX -> 0
            SessionMode.APP_SESSION -> if (currentSessionId >= 0) currentSessionId else 0
        }

        if (dynamicsProcessing == null || currentBandCount != preset.bandMode.bandCount ||
            (settings.sessionMode == SessionMode.GLOBAL_MIX && currentSessionId != 0)
        ) {
            attachToSession(targetSession, packageName, preset, settings)
            return
        }

        val masterOn = settings.eqMasterEnabled
        val wet = preset.dryWetMix.coerceIn(0f, 1f)
        var dpOk = false
        var err: String? = null

        // 1. DynamicsProcessing: InputGain, Pre-EQ (Graphic), MBC, Post-EQ (PEQ), Limiter
        dynamicsProcessing?.let { dp ->
            try {
                dp.enabled = masterOn

                // Stereo volume & balance per channel (0=L, 1=R)
                val volDb = if (settings.volumePluginEnabled) {
                    val v = preset.volumeGain.coerceIn(0.05f, 1.5f)
                    (20f * log10(v)).coerceIn(-24f, 6f)
                } else 0f
                val balLeftDb = if (preset.balance > 0f) (-18f * preset.balance) else 0f
                val balRightDb = if (preset.balance < 0f) (18f * preset.balance) else 0f

                for (ch in 0..1) {
                    val chBal = if (ch == 0) balLeftDb else balRightDb
                    val inGain = (preset.inputGainDb * wet) + volDb + chBal
                    dp.setInputGainbyChannel(ch, inGain.coerceIn(-30f, 15f))
                }

                // Pre-EQ (Graphic EQ: 5 / 10 / 13 / 21 bands)
                val bandCount = preset.bandMode.bandCount
                val preEq = DynamicsProcessing.Eq(true, masterOn, bandCount)
                val freqs = preset.bandMode.frequencies
                for (i in 0 until bandCount) {
                    val cutoff = if (i < freqs.size - 1) {
                        kotlin.math.sqrt(freqs[i] * freqs[i + 1])
                    } else {
                        20000f
                    }
                    val gain = (preset.bandGainsDb.getOrElse(i) { 0f } * wet).coerceIn(-15f, 15f)
                    preEq.setBand(i, DynamicsProcessing.EqBand(true, cutoff.coerceIn(20f, 20000f), gain))
                }
                dp.setPreEqAllChannelsTo(preEq)

                // MBC (3-Band Multiband Compressor)
                val mbcOn = masterOn && preset.mbcEnabled
                val mbc = DynamicsProcessing.Mbc(true, mbcOn, 3)
                for (i in 0 until 3) {
                    val cfg = preset.mbcBands.getOrNull(i)
                    if (cfg != null) {
                        val band = DynamicsProcessing.MbcBand(
                            cfg.enabled && mbcOn,
                            cfg.cutoffHz.coerceIn(40f, 20000f),
                            cfg.attackMs.coerceIn(0.5f, 200f),
                            cfg.releaseMs.coerceIn(10f, 500f),
                            cfg.ratio.coerceIn(1f, 20f),
                            cfg.thresholdDb.coerceIn(-60f, 0f),
                            cfg.kneeWidthDb.coerceIn(0f, 20f),
                            cfg.noiseGateDb.coerceIn(-120f, -20f),
                            cfg.expanderRatio.coerceIn(1f, 10f),
                            (cfg.preGainDb * wet).coerceIn(-12f, 12f),
                            (cfg.postGainDb * wet).coerceIn(-12f, 12f)
                        )
                        mbc.setBand(i, band)
                    }
                }
                dp.setMbcAllChannelsTo(mbc)

                // Post-EQ (4-Band Parametric EQ)
                val peqOn = masterOn && preset.peqEnabled
                val postEq = DynamicsProcessing.Eq(true, peqOn, 4)
                for (i in 0 until 4) {
                    val pb = preset.peqBands.getOrNull(i)
                    if (pb != null) {
                        val gain = if (pb.enabled) (pb.gainDb * wet).coerceIn(-15f, 15f) else 0f
                        postEq.setBand(
                            i,
                            DynamicsProcessing.EqBand(pb.enabled && peqOn, pb.freqHz.coerceIn(20f, 20000f), gain)
                        )
                    }
                }
                dp.setPostEqAllChannelsTo(postEq)

                // Master Limiter
                val lim = preset.limiter
                val limOn = masterOn && lim.enabled
                val limiter = DynamicsProcessing.Limiter(
                    true,
                    limOn,
                    0, // linkGroup
                    lim.attackMs.coerceIn(0.5f, 100f),
                    lim.releaseMs.coerceIn(5f, 300f),
                    lim.ratio.coerceIn(1f, 20f),
                    lim.thresholdDb.coerceIn(-30f, 0f),
                    (lim.postGainDb * wet).coerceIn(-12f, 12f)
                )
                dp.setLimiterAllChannelsTo(limiter)
                dpOk = true
            } catch (t: Throwable) {
                err = t.message
                Log.w(TAG, "Error updating DynamicsProcessing: ${t.message}")
            }
        }

        // 2. Bass Boost (BBS)
        var bassOk = false
        bassBoost?.let { bb ->
            try {
                val active = masterOn && preset.bassBoostEnabled
                bb.enabled = active
                if (active && bb.strengthSupported) {
                    bb.setStrength((preset.bassBoostStrength * wet * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
                bassOk = active
            } catch (_: Throwable) {
            }
        }

        // 3. 3D Virtualizer
        var virtOk = false
        virtualizer?.let { vz ->
            try {
                val active = masterOn && preset.virtualizerEnabled
                vz.enabled = active
                if (active && vz.strengthSupported) {
                    vz.setStrength((preset.virtualizerStrength * wet * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
                virtOk = active
            } catch (_: Throwable) {
            }
        }

        // 4. Loudness Enhancer (extra extended dynamic headroom boost)
        var loudOk = false
        loudnessEnhancer?.let { le ->
            try {
                val active = masterOn && settings.extendedDynamicMode && preset.inputGainDb > 0f
                le.enabled = active
                if (active) {
                    val mB = (preset.inputGainDb * wet * 50f).toInt().coerceIn(0, 600)
                    le.setTargetGain(mB)
                }
                loudOk = active
            } catch (_: Throwable) {
            }
        }

        val activeNodes = buildList {
            if (masterOn) {
                add("${preset.bandMode.bandCount}B-EQ")
                if (preset.peqEnabled) add("PEQ")
                if (preset.bassBoostEnabled) add("BBS")
                if (preset.virtualizerEnabled) add("3D")
                if (preset.mbcEnabled) add("MBC")
                if (preset.limiter.enabled) add("LIM")
            } else {
                add("Bypassed")
            }
        }.joinToString(" → ")

        _status.value = DspEngineStatus(
            attachedSessionId = currentSessionId.coerceAtLeast(0),
            activePackage = packageName,
            dpActive = dpOk,
            bassActive = bassOk,
            virtualizerActive = virtOk,
            loudnessActive = loudOk,
            lastError = err,
            pipelineSummary = activeNodes
        )
    }

    @Synchronized
    fun recoverIfNeeded() {
        val preset = lastPreset ?: return
        val settings = lastSettings ?: return
        if (!settings.autoRecovery) return
        if (dynamicsProcessing == null) {
            val sid = if (settings.sessionMode == SessionMode.GLOBAL_MIX) 0 else currentSessionId.coerceAtLeast(0)
            attachToSession(sid, _status.value.activePackage, preset, settings)
        } else {
            applyAll(preset, settings)
        }
    }

    @Synchronized
    fun release() {
        releaseInternal()
        currentSessionId = -1
        currentBandCount = -1
        _status.value = DspEngineStatus(pipelineSummary = "Stopped")
    }

    private fun releaseInternal() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamicsProcessing = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
