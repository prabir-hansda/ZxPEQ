package com.pulseeq.studio.dsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.SessionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.log10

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
        private const val PREFERRED_PRIORITY = Int.MAX_VALUE
    }

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var currentSessionId: Int = -1
    private var currentBandCount: Int = -1
    private var currentFrameMs: Float = -1f
    private var lastRecoverMs: Long = 0L
    private var dpFailedSessionId: Int = -1
    private var legacyEqFailedSessionId: Int = -1
    private var isAttaching: Boolean = false

    private var lastPreset: AudioPreset? = null
    private var lastSettings: AudioSettings? = null

    private val _status = MutableStateFlow(DspEngineStatus())
    val status: StateFlow<DspEngineStatus> = _status.asStateFlow()

    @Synchronized
    fun attachToSession(
        sessionId: Int,
        packageName: String? = null,
        preset: AudioPreset,
        settings: AudioSettings
    ) {
        if (isAttaching) return
        isAttaching = true
        try {
            val targetBandCount = preset.bandMode.bandCount
            val targetFrameMs = frameDurationMs(settings.bufferPrecisionIndex)
            val sessionChanged = currentSessionId != sessionId
            if (sessionChanged) {
                dpFailedSessionId = -1
                legacyEqFailedSessionId = -1
            }

            val hasAnyEngine = dynamicsProcessing != null || legacyEqualizer != null
            val needsRecreate = sessionChanged ||
                currentBandCount != targetBandCount ||
                (dynamicsProcessing != null && currentFrameMs != targetFrameMs) ||
                !hasAnyEngine

            lastPreset = preset
            lastSettings = settings

            if (needsRecreate) {
                // Only tear down if session changed or DP config (band count / frame duration) actually needs rebuild
                val shouldResetAll = sessionChanged ||
                    (dynamicsProcessing != null && (currentBandCount != targetBandCount || currentFrameMs != targetFrameMs))
                if (shouldResetAll) {
                    releaseInternal()
                }
                currentSessionId = sessionId
                currentBandCount = targetBandCount
                currentFrameMs = targetFrameMs

                // 1. Try DynamicsProcessing first (safe FFT frame durations prevent buffer underruns/glitches!)
                if (dynamicsProcessing == null && dpFailedSessionId != sessionId) {
                    try {
                        val config = DynamicsProcessing.Config.Builder(
                            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                            2,
                            true, targetBandCount,
                            true, 3,
                            true, 4,
                            true
                        )
                            .setPreferredFrameDuration(targetFrameMs)
                            .build()

                        dynamicsProcessing = try {
                            DynamicsProcessing(PREFERRED_PRIORITY, sessionId, config)
                        } catch (_: Throwable) {
                            DynamicsProcessing(0, sessionId, config)
                        }.apply {
                            enabled = settings.eqMasterEnabled
                        }
                        dpFailedSessionId = -1
                        runCatching { legacyEqualizer?.release() }
                        legacyEqualizer = null
                    } catch (t: Throwable) {
                        Log.w(TAG, "DynamicsProcessing unavailable on session $sessionId: ${t.message}; falling back to hardware Equalizer")
                        dynamicsProcessing = null
                        dpFailedSessionId = sessionId
                    }
                }

                // 2. Automatic universal fallback to android.media.audiofx.Equalizer
                if (dynamicsProcessing == null && legacyEqualizer == null && legacyEqFailedSessionId != sessionId) {
                    try {
                        legacyEqualizer = try {
                            Equalizer(PREFERRED_PRIORITY, sessionId)
                        } catch (_: Throwable) {
                            Equalizer(0, sessionId)
                        }.apply {
                            enabled = settings.eqMasterEnabled
                        }
                        Log.i(TAG, "Fallback Equalizer attached on session $sessionId (${legacyEqualizer?.numberOfBands} bands)")
                    } catch (t: Throwable) {
                        Log.w(TAG, "Fallback Equalizer unavailable on session $sessionId: ${t.message}")
                        legacyEqualizer = null
                        legacyEqFailedSessionId = sessionId
                    }
                }

                // 3. Auxiliary effects (match high priority with safe fallback so another EQ can't silently steal control!)
                if (bassBoost == null) {
                    runCatching {
                        bassBoost = try {
                            BassBoost(PREFERRED_PRIORITY, sessionId)
                        } catch (_: Throwable) {
                            BassBoost(0, sessionId)
                        }.apply {
                            enabled = settings.eqMasterEnabled && preset.bassBoostEnabled
                        }
                    }.onFailure { bassBoost = null }
                }

                if (virtualizer == null) {
                    runCatching {
                        virtualizer = try {
                            Virtualizer(PREFERRED_PRIORITY, sessionId)
                        } catch (_: Throwable) {
                            Virtualizer(0, sessionId)
                        }.apply {
                            enabled = settings.eqMasterEnabled && preset.virtualizerEnabled
                        }
                    }.onFailure { virtualizer = null }
                }

                if (loudnessEnhancer == null) {
                    runCatching {
                        loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                            enabled = settings.eqMasterEnabled && settings.volumePluginEnabled
                        }
                    }.onFailure { loudnessEnhancer = null }
                }
            }

            // NEVER recursively call attachToSession from here!
            applyInternal(preset, settings, packageName)
        } finally {
            isAttaching = false
        }
    }

    @Synchronized
    fun applyAll(preset: AudioPreset, settings: AudioSettings, packageName: String? = _status.value.activePackage) {
        lastPreset = preset
        lastSettings = settings

        val targetSession = when (settings.sessionMode) {
            SessionMode.GLOBAL_MIX -> 0
            SessionMode.APP_SESSION -> if (currentSessionId >= 0) currentSessionId else 0
        }

        val sessionMismatch = (settings.sessionMode == SessionMode.GLOBAL_MIX && currentSessionId != 0) ||
            currentSessionId < 0
        val targetFrameMs = frameDurationMs(settings.bufferPrecisionIndex)
        val dpNeedsRebuild = dynamicsProcessing != null &&
            (currentBandCount != preset.bandMode.bandCount || currentFrameMs != targetFrameMs)
        val noEngineYet = (dynamicsProcessing == null && dpFailedSessionId != targetSession) ||
            (dynamicsProcessing == null && legacyEqualizer == null && legacyEqFailedSessionId != targetSession)

        if (!isAttaching && (sessionMismatch || dpNeedsRebuild || noEngineYet)) {
            attachToSession(targetSession, packageName, preset, settings)
            return
        }

        applyInternal(preset, settings, packageName)
    }

    private fun applyInternal(
        preset: AudioPreset,
        settings: AudioSettings,
        packageName: String?
    ) {
        val masterOn = settings.eqMasterEnabled
        val wet = preset.dryWetMix.coerceIn(0f, 1f)
        var eqOk = false
        var err: String? = null

        // 1A. Primary: DynamicsProcessing
        val dp = dynamicsProcessing
        if (dp != null) {
            try {
                dp.enabled = masterOn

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

                val bandCount = preset.bandMode.bandCount
                val preEq = DynamicsProcessing.Eq(true, masterOn, bandCount)
                val freqs = preset.bandMode.frequencies
                for (i in 0 until bandCount) {
                    val cutoff = if (i < freqs.size - 1) {
                        kotlin.math.sqrt(freqs[i] * freqs[i + 1])
                    } else 20000f
                    val gain = (preset.bandGainsDb.getOrElse(i) { 0f } * wet).coerceIn(-15f, 15f)
                    preEq.setBand(i, DynamicsProcessing.EqBand(true, cutoff.coerceIn(20f, 20000f), gain))
                }
                dp.setPreEqAllChannelsTo(preEq)

                val mbcOn = masterOn && preset.mbcEnabled
                val mbc = DynamicsProcessing.Mbc(true, mbcOn, 3)
                for (i in 0 until 3) {
                    val cfg = preset.mbcBands.getOrNull(i) ?: continue
                    mbc.setBand(
                        i,
                        DynamicsProcessing.MbcBand(
                            cfg.enabled && mbcOn,
                            cfg.cutoffHz.coerceIn(40f, 20000f),
                            cfg.attackMs.coerceIn(2f, 200f),
                            cfg.releaseMs.coerceIn(40f, 500f),
                            cfg.ratio.coerceIn(1f, 12f),
                            cfg.thresholdDb.coerceIn(-60f, 0f),
                            cfg.kneeWidthDb.coerceIn(0f, 20f),
                            cfg.noiseGateDb.coerceIn(-120f, -20f),
                            cfg.expanderRatio.coerceIn(1f, 10f),
                            (cfg.preGainDb * wet).coerceIn(-12f, 6f),
                            (cfg.postGainDb * wet).coerceIn(-12f, 6f)
                        )
                    )
                }
                dp.setMbcAllChannelsTo(mbc)

                val peqOn = masterOn && preset.peqEnabled
                val postEq = DynamicsProcessing.Eq(true, peqOn, 4)
                for (i in 0 until 4) {
                    val pb = preset.peqBands.getOrNull(i) ?: continue
                    val gain = if (pb.enabled) (pb.gainDb * wet).coerceIn(-15f, 15f) else 0f
                    postEq.setBand(
                        i,
                        DynamicsProcessing.EqBand(pb.enabled && peqOn, pb.freqHz.coerceIn(20f, 20000f), gain)
                    )
                }
                dp.setPostEqAllChannelsTo(postEq)

                val lim = preset.limiter
                val limOn = masterOn && lim.enabled
                dp.setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(
                        true,
                        limOn,
                        0,
                        lim.attackMs.coerceIn(2f, 100f),
                        lim.releaseMs.coerceIn(50f, 300f),
                        lim.ratio.coerceIn(1f, 20f),
                        lim.thresholdDb.coerceIn(-30f, -0.5f),
                        (lim.postGainDb * wet).coerceIn(-12f, 0f)
                    )
                )
                eqOk = true
                if (!dp.hasControl()) {
                    err = "Another equalizer is controlling audio — turn off other EQ apps for full effect"
                }
            } catch (t: Throwable) {
                err = t.message
                Log.w(TAG, "Error updating DynamicsProcessing: ${t.message}")
            }
        }

        // 1B. Fallback: universal hardware Equalizer (maps 5/10/13/21 bands smoothly!)
        val legEq = legacyEqualizer
        if (!eqOk && legEq != null) {
            try {
                legEq.enabled = masterOn
                val range = legEq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val hwBands = legEq.numberOfBands.toInt()
                val srcFreqs = preset.bandMode.frequencies
                val srcGains = preset.bandGainsDb
                for (b in 0 until hwBands) {
                    val centerHz = legEq.getCenterFreq(b.toShort()) / 1000f
                    // Nearest + linear log blend from preset bands
                    var nearestIdx = 0
                    var bestDist = Float.MAX_VALUE
                    for (s in srcFreqs.indices) {
                        val d = abs(kotlin.math.ln(centerHz.coerceAtLeast(10f)) - kotlin.math.ln(srcFreqs[s].coerceAtLeast(10f)))
                        if (d < bestDist) {
                            bestDist = d
                            nearestIdx = s
                        }
                    }
                    val targetDb = (srcGains.getOrElse(nearestIdx) { 0f } + preset.inputGainDb * 0.4f) * wet
                    val mb = (targetDb * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                    legEq.setBandLevel(b.toShort(), mb)
                }
                eqOk = true
                if (!legEq.hasControl()) {
                    err = "Another equalizer is controlling audio — turn off other EQ apps for full effect"
                } else {
                    err = "Compat EQ mode active (device HAL)"
                }
            } catch (t: Throwable) {
                err = t.message
                Log.w(TAG, "Fallback Equalizer update failed: ${t.message}")
            }
        }

        // 2. Bass Boost (BBS) — combines explicit BBS control + subtle low-EQ reinforcement!
        var bassOk = false
        bassBoost?.let { bb ->
            runCatching {
                val freqs = preset.bandMode.frequencies
                var lowSum = 0f
                var lowCnt = 0
                for (i in freqs.indices) {
                    if (freqs[i] <= 125f) {
                        lowSum += preset.bandGainsDb.getOrElse(i) { 0f }
                        lowCnt++
                    }
                }
                val avgLowBoost = if (lowCnt > 0) (lowSum / lowCnt).coerceAtLeast(0f) else 0f
                val effectiveStrength = when {
                    preset.bassBoostEnabled -> (preset.bassBoostStrength + (avgLowBoost / 36f)).coerceIn(0f, 0.85f)
                    avgLowBoost >= 3f -> ((avgLowBoost - 2f) / 18f).coerceIn(0f, 0.6f)
                    else -> 0f
                }
                val active = masterOn && effectiveStrength > 0.01f
                bb.enabled = active
                if (active && bb.strengthSupported) {
                    bb.setStrength((effectiveStrength * wet * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
                bassOk = active
            }
        }

        // 3. 3D Virtualizer
        var virtOk = false
        virtualizer?.let { vz ->
            runCatching {
                val active = masterOn && preset.virtualizerEnabled
                vz.enabled = active
                if (active && vz.strengthSupported) {
                    vz.setStrength((preset.virtualizerStrength * wet * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
                virtOk = active
            }
        }

        // 4. Loudness Enhancer — gentle headroom-safe lift when EQ is ON (zero clipping/glitch!)
        var loudOk = false
        loudnessEnhancer?.let { le ->
            runCatching {
                val baseLiftMb = if (settings.extendedDynamicMode) 80f else 0f
                val preampLiftMb = (preset.inputGainDb * 25f).coerceAtLeast(0f)
                val targetMb = ((baseLiftMb + preampLiftMb) * wet).toInt().coerceIn(0, 280)
                val active = masterOn && targetMb > 0
                le.enabled = active
                if (active) {
                    le.setTargetGain(targetMb)
                }
                loudOk = active
            }
        }

        val activeNodes = buildList {
            if (masterOn) {
                if (dynamicsProcessing != null) {
                    add("${preset.bandMode.bandCount}B-EQ")
                    if (preset.peqEnabled) add("PEQ")
                    if (preset.bassBoostEnabled) add("BBS")
                    if (preset.virtualizerEnabled) add("3D")
                    if (preset.mbcEnabled) add("MBC")
                    if (preset.limiter.enabled) add("LIM")
                } else if (legacyEqualizer != null) {
                    add("HW-EQ")
                    if (preset.bassBoostEnabled) add("BBS")
                    if (preset.virtualizerEnabled) add("3D")
                } else {
                    if (preset.bassBoostEnabled) add("BBS")
                    if (preset.virtualizerEnabled) add("3D")
                    if (isEmpty()) add("Standby")
                }
            } else {
                add("Bypassed")
            }
        }.joinToString(" → ")

        _status.value = DspEngineStatus(
            attachedSessionId = currentSessionId.coerceAtLeast(0),
            activePackage = packageName,
            dpActive = eqOk,
            bassActive = bassOk,
            virtualizerActive = virtOk,
            loudnessActive = loudOk,
            lastError = err,
            pipelineSummary = activeNodes
        )
    }

    /**
     * Ultra-low-latency single-band update while dragging a fader live.
     * Avoids rebuilding MBC/PostEQ/Limiter so the audio changes the exact millisecond you drag!
     */
    @Synchronized
    fun updateSingleBandFast(index: Int, preset: AudioPreset, settings: AudioSettings) {
        lastPreset = preset
        lastSettings = settings
        val masterOn = settings.eqMasterEnabled
        val wet = preset.dryWetMix.coerceIn(0f, 1f)
        val dp = dynamicsProcessing
        if (dp != null && currentBandCount == preset.bandMode.bandCount) {
            runCatching {
                val freqs = preset.bandMode.frequencies
                val cutoff = if (index < freqs.size - 1) {
                    kotlin.math.sqrt(freqs[index] * freqs[index + 1])
                } else 20000f
                val gain = (preset.bandGainsDb.getOrElse(index) { 0f } * wet).coerceIn(-15f, 15f)
                val band = DynamicsProcessing.EqBand(masterOn, cutoff.coerceIn(20f, 20000f), gain)
                dp.setPreEqBandAllChannelsTo(index, band)
                // Also dynamically reinforce sub-bass hardware BassBoost when moving low bands!
                if (freqs.getOrElse(index) { 1000f } <= 125f) {
                    updateBassFast(preset, settings)
                }
                return
            }
        }
        val legEq = legacyEqualizer
        if (legEq != null) {
            runCatching {
                val range = legEq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val hwBands = legEq.numberOfBands.toInt()
                val srcFreqs = preset.bandMode.frequencies
                val srcGains = preset.bandGainsDb
                for (b in 0 until hwBands) {
                    val centerHz = legEq.getCenterFreq(b.toShort()) / 1000f
                    var nearestIdx = 0
                    var bestDist = Float.MAX_VALUE
                    for (s in srcFreqs.indices) {
                        val d = abs(kotlin.math.ln(centerHz.coerceAtLeast(10f)) - kotlin.math.ln(srcFreqs[s].coerceAtLeast(10f)))
                        if (d < bestDist) {
                            bestDist = d
                            nearestIdx = s
                        }
                    }
                    val targetDb = (srcGains.getOrElse(nearestIdx) { 0f } + preset.inputGainDb * 0.4f) * wet
                    legEq.setBandLevel(b.toShort(), (targetDb * 100f).toInt().coerceIn(minMb, maxMb).toShort())
                }
                return
            }
        }
        applyAll(preset, settings)
    }

    @Synchronized
    fun updatePreampFast(preset: AudioPreset, settings: AudioSettings) {
        lastPreset = preset
        lastSettings = settings
        val wet = preset.dryWetMix.coerceIn(0f, 1f)
        val dp = dynamicsProcessing
        if (dp != null) {
            runCatching {
                val volDb = if (settings.volumePluginEnabled) {
                    val v = preset.volumeGain.coerceIn(0.05f, 1.5f)
                    (20f * log10(v)).coerceIn(-24f, 6f)
                } else 0f
                val balLeftDb = if (preset.balance > 0f) (-18f * preset.balance) else 0f
                val balRightDb = if (preset.balance < 0f) (18f * preset.balance) else 0f
                dp.setInputGainbyChannel(0, ((preset.inputGainDb * wet) + volDb + balLeftDb).coerceIn(-30f, 15f))
                dp.setInputGainbyChannel(1, ((preset.inputGainDb * wet) + volDb + balRightDb).coerceIn(-30f, 15f))
                loudnessEnhancer?.let { le ->
                    val baseLiftMb = if (settings.extendedDynamicMode) 80f else 0f
                    val preampLiftMb = (preset.inputGainDb * 25f).coerceAtLeast(0f)
                    val targetMb = ((baseLiftMb + preampLiftMb) * wet).toInt().coerceIn(0, 280)
                    val active = settings.eqMasterEnabled && targetMb > 0
                    le.enabled = active
                    if (active) le.setTargetGain(targetMb)
                }
                return
            }
        }
        applyAll(preset, settings)
    }

    @Synchronized
    fun updateBassFast(preset: AudioPreset, settings: AudioSettings) {
        lastPreset = preset
        lastSettings = settings
        val bb = bassBoost ?: return
        runCatching {
            val freqs = preset.bandMode.frequencies
            var lowSum = 0f
            var lowCnt = 0
            for (i in freqs.indices) {
                if (freqs[i] <= 125f) {
                    lowSum += preset.bandGainsDb.getOrElse(i) { 0f }
                    lowCnt++
                }
            }
            val avgLowBoost = if (lowCnt > 0) (lowSum / lowCnt).coerceAtLeast(0f) else 0f
            val effectiveStrength = when {
                preset.bassBoostEnabled -> (preset.bassBoostStrength + (avgLowBoost / 36f)).coerceIn(0f, 0.85f)
                avgLowBoost >= 3f -> ((avgLowBoost - 2f) / 18f).coerceIn(0f, 0.6f)
                else -> 0f
            }
            val active = settings.eqMasterEnabled && effectiveStrength > 0.01f
            bb.enabled = active
            if (active && bb.strengthSupported) {
                bb.setStrength((effectiveStrength * preset.dryWetMix.coerceIn(0f, 1f) * 1000f).toInt().coerceIn(0, 1000).toShort())
            }
        }
    }

    @Synchronized
    fun updateVirtualizerFast(preset: AudioPreset, settings: AudioSettings) {
        lastPreset = preset
        lastSettings = settings
        val vz = virtualizer ?: return
        runCatching {
            val active = settings.eqMasterEnabled && preset.virtualizerEnabled
            vz.enabled = active
            if (active && vz.strengthSupported) {
                vz.setStrength((preset.virtualizerStrength * preset.dryWetMix.coerceIn(0f, 1f) * 1000f).toInt().coerceIn(0, 1000).toShort())
            }
        }
    }

    @Synchronized
    fun recoverIfNeeded() {
        val preset = lastPreset ?: return
        val settings = lastSettings ?: return
        if (!settings.autoRecovery || isAttaching) return
        val now = System.currentTimeMillis()
        if (now - lastRecoverMs < 2000L) return

        val dp = dynamicsProcessing
        val legEq = legacyEqualizer
        if (dp == null && legEq == null) {
            val sid = if (settings.sessionMode == SessionMode.GLOBAL_MIX) 0 else currentSessionId.coerceAtLeast(0)
            if (dpFailedSessionId != sid || legacyEqFailedSessionId != sid) {
                lastRecoverMs = now
                attachToSession(sid, _status.value.activePackage, preset, settings)
            }
            return
        }

        // Only touch live DSP buffers if enabled state actually drifted — NEVER click/glitch an active song!
        val expectedOn = settings.eqMasterEnabled
        val actualOn = runCatching { dp?.enabled ?: legEq?.enabled ?: false }.getOrDefault(false)
        if (actualOn != expectedOn) {
            lastRecoverMs = now
            applyInternal(preset, settings, _status.value.activePackage)
        }
    }

    private fun frameDurationMs(bufferPrecisionIndex: Int): Float = when (bufferPrecisionIndex) {
        0 -> 10f
        2 -> 25f
        else -> 20f
    }

    @Synchronized
    fun release() {
        releaseInternal()
        currentSessionId = -1
        currentBandCount = -1
        currentFrameMs = -1f
        dpFailedSessionId = -1
        legacyEqFailedSessionId = -1
        _status.value = DspEngineStatus(pipelineSummary = "Stopped")
    }

    private fun releaseInternal() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
