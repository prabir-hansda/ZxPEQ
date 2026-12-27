package com.pulseeq.studio.model

enum class EqBandMode(val bandCount: Int, val label: String, val frequencies: List<Float>) {
    BAND_5(
        5, "5 Bands",
        listOf(60f, 230f, 910f, 3600f, 14000f)
    ),
    BAND_10(
        10, "10 Bands",
        listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    ),
    BAND_13(
        13, "13 Bands",
        listOf(31f, 50f, 80f, 125f, 200f, 315f, 500f, 800f, 1250f, 2000f, 4000f, 8000f, 16000f)
    ),
    BAND_21(
        21, "21 Bands",
        listOf(
            20f, 31f, 45f, 63f, 90f, 125f, 180f, 250f, 355f, 500f,
            710f, 1000f, 1400f, 2000f, 2800f, 4000f, 5600f, 8000f, 11200f, 14000f, 18000f
        )
    );

    companion object {
        fun fromCount(count: Int): EqBandMode =
            entries.firstOrNull { it.bandCount == count } ?: BAND_10
    }
}

enum class PeqFilterType(val label: String) {
    LOW_SHELF("Low Shelf"),
    PEAK("Peak"),
    HIGH_SHELF("High Shelf")
}

data class PeqBand(
    val id: Int,
    val label: String,
    val enabled: Boolean = true,
    val freqHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.0f,
    val type: PeqFilterType = PeqFilterType.PEAK
)

data class MbcBandConfig(
    val id: Int,
    val label: String,
    val enabled: Boolean = true,
    val cutoffHz: Float,
    val preGainDb: Float = 0f,
    val postGainDb: Float = 0f,
    val thresholdDb: Float = -18f,
    val ratio: Float = 3.0f,
    val attackMs: Float = 10f,
    val releaseMs: Float = 120f,
    val kneeWidthDb: Float = 2f,
    val noiseGateDb: Float = -90f,
    val expanderRatio: Float = 1.0f
)

data class MbcPreset(
    val id: String,
    val name: String,
    val xo1Hz: Float,
    val xo2Hz: Float,
    val bands: List<MbcBandConfig>
)

data class LimiterConfig(
    val enabled: Boolean = true,
    val thresholdDb: Float = -0.8f,
    val ratio: Float = 10f,
    val attackMs: Float = 1f,
    val releaseMs: Float = 60f,
    val postGainDb: Float = 1.5f
)

data class AudioPreset(
    val id: String,
    val name: String,
    val category: String = "Custom",
    val isBuiltIn: Boolean = false,
    val bandMode: EqBandMode = EqBandMode.BAND_10,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val inputGainDb: Float = 1.5f,
    val dryWetMix: Float = 1.0f,
    val peqEnabled: Boolean = false,
    val peqBands: List<PeqBand> = defaultPeqBands(),
    val bassBoostEnabled: Boolean = true,
    val bassBoostStrength: Float = 0.28f,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Float = 0.30f,
    val mbcEnabled: Boolean = true,
    val mbcBands: List<MbcBandConfig> = defaultMbcBands(),
    val limiter: LimiterConfig = LimiterConfig(),
    val volumeGain: Float = 1.0f,
    val balance: Float = 0.0f // -1.0 Left .. +1.0 Right
)

enum class DeviceKind(val label: String) {
    SPEAKER("Internal Speaker"),
    WIRED("Wired Headphones"),
    BLUETOOTH("Bluetooth Audio"),
    USB("USB / Hi-Res DAC"),
    CAR("Car Audio"),
    EARBUDS("Earbuds / IEM"),
    STUDIO("Studio Monitors")
}

data class DeviceProfile(
    val id: String,
    val displayName: String,
    val kind: DeviceKind,
    val linkedPresetId: String? = null,
    val isConnected: Boolean = false
)

enum class SessionMode(val label: String, val description: String) {
    GLOBAL_MIX(
        "Global Mix",
        "Applies EQ directly to the entire Android audio output mix (session 0)."
    ),
    APP_SESSION(
        "App Session",
        "Attaches cleanly to individual music apps that share their audio session ID."
    )
}

data class AudioSettings(
    val onboardingDone: Boolean = false,
    val sessionMode: SessionMode = SessionMode.GLOBAL_MIX,
    val keepAppSession: Boolean = true,
    val autoSkipOnStartup: Boolean = false,
    val serviceAlwaysOn: Boolean = true,
    val autoRecovery: Boolean = true,
    val runAtBoot: Boolean = true,
    val extendedDynamicMode: Boolean = true,
    val volumePluginEnabled: Boolean = true,
    val bufferPrecisionIndex: Int = 1, // 0=Low Latency, 1=Balanced, 2=High Precision
    val verticalZoomEq: Boolean = false,
    val eqExpanded: Boolean = false,
    val confirmPresetChange: Boolean = false,
    val vibrateEffect: Boolean = true,
    val limitVibrations: Boolean = true,
    val showMediaBar: Boolean = true,
    val showHiResRadioBar: Boolean = false,
    val activePresetId: String = "builtin_flat",
    val activeMbcPresetId: String = "mbc_default",
    val managedAppPackages: Set<String> = emptySet(),
    val hasDumpPermission: Boolean = false,
    val eqMasterEnabled: Boolean = true
)

data class MediaTrackInfo(
    val title: String = "No track detected",
    val artist: String = "Play music in any app to auto-sync",
    val sourceApp: String = "",
    val packageName: String = "",
    val isPlaying: Boolean = false,
    val sessionId: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val albumArt: android.graphics.Bitmap? = null,
    val hasMediaAccess: Boolean = false,
    val activePlayers: List<String> = emptyList()
)

data class ManagedAppEntry(
    val packageName: String,
    val appName: String,
    val isEnabled: Boolean
)

fun defaultPeqBands(): List<PeqBand> = listOf(
    PeqBand(0, "LF", enabled = true, freqHz = 80f, gainDb = 0f, q = 0.7f, type = PeqFilterType.LOW_SHELF),
    PeqBand(1, "LMF", enabled = true, freqHz = 400f, gainDb = 0f, q = 1.2f, type = PeqFilterType.PEAK),
    PeqBand(2, "HMF", enabled = true, freqHz = 2800f, gainDb = 0f, q = 1.2f, type = PeqFilterType.PEAK),
    PeqBand(3, "HF", enabled = true, freqHz = 10000f, gainDb = 0f, q = 0.7f, type = PeqFilterType.HIGH_SHELF)
)

fun defaultMbcBands(): List<MbcBandConfig> = listOf(
    MbcBandConfig(
        id = 0, label = "Low Band", enabled = true, cutoffHz = 140f,
        preGainDb = 1.5f, postGainDb = 3.5f, thresholdDb = -16f, ratio = 5.0f,
        attackMs = 3f, releaseMs = 135f, kneeWidthDb = 2f
    ),
    MbcBandConfig(
        id = 1, label = "Mid Band", enabled = true, cutoffHz = 2200f,
        preGainDb = 1.0f, postGainDb = 3.0f, thresholdDb = -16f, ratio = 4.5f,
        attackMs = 3f, releaseMs = 120f, kneeWidthDb = 2f
    ),
    MbcBandConfig(
        id = 2, label = "High Band", enabled = true, cutoffHz = 20000f,
        preGainDb = 1.0f, postGainDb = 3.2f, thresholdDb = -17f, ratio = 4.5f,
        attackMs = 2f, releaseMs = 100f, kneeWidthDb = 2f
    )
)

fun resampleGains(sourceFreqs: List<Float>, sourceGains: List<Float>, targetFreqs: List<Float>): List<Float> {
    if (sourceFreqs.isEmpty() || sourceGains.isEmpty()) return List(targetFreqs.size) { 0f }
    if (sourceFreqs.size == targetFreqs.size) return sourceGains.map { it.coerceIn(-15f, 15f) }
    val logSrc = sourceFreqs.map { kotlin.math.ln(it.coerceAtLeast(10f)) }
    return targetFreqs.map { tf ->
        val ltf = kotlin.math.ln(tf.coerceAtLeast(10f))
        if (ltf <= logSrc.first()) return@map sourceGains.first().coerceIn(-15f, 15f)
        if (ltf >= logSrc.last()) return@map sourceGains.last().coerceIn(-15f, 15f)
        val idx = logSrc.indexOfFirst { it >= ltf }.coerceAtLeast(1)
        val x0 = logSrc[idx - 1]
        val x1 = logSrc[idx]
        val t = if (x1 - x0 > 0f) (ltf - x0) / (x1 - x0) else 0f
        (sourceGains[idx - 1] * (1f - t) + sourceGains[idx] * t).coerceIn(-15f, 15f)
    }
}

fun formatFreq(hz: Float): String = when {
    hz >= 1000f -> {
        val k = hz / 1000f
        if (kotlin.math.abs(k - k.toInt()) < 0.05f) "${k.toInt()}k" else String.format("%.1fk", k)
    }
    else -> "${hz.toInt()}"
}

fun formatDb(db: Float): String = String.format("%+.1f dB", db)
