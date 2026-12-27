package com.pulseeq.studio.model

object BuiltInPresets {

    private fun eq10(
        id: String,
        name: String,
        category: String,
        gains: List<Float>,
        bass: Boolean = true,
        bassStr: Float = 0.25f,
        virt: Boolean = false,
        virtStr: Float = 0f,
        mbc: Boolean = true,
        preamp: Float = 1.5f
    ): AudioPreset = AudioPreset(
        id = id,
        name = name,
        category = category,
        isBuiltIn = true,
        bandMode = EqBandMode.BAND_10,
        bandGainsDb = gains,
        inputGainDb = preamp,
        bassBoostEnabled = bass,
        bassBoostStrength = bassStr,
        virtualizerEnabled = virt,
        virtualizerStrength = virtStr,
        mbcEnabled = mbc
    )

    val all: List<AudioPreset> = listOf(
        eq10("builtin_flat", "Flat Reference", "Studio", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        eq10("builtin_studio", "Studio Master", "Studio", listOf(1.5f, 2.0f, 1.0f, 0f, -0.5f, 0f, 1.0f, 1.5f, 2.5f, 2.0f), mbc = true, preamp = -1.0f),
        eq10("builtin_bass", "Deep Bass", "Bass", listOf(7.5f, 6.5f, 4.5f, 2.0f, 0f, -0.5f, 0f, 0.5f, 1.0f, 1.0f), bass = true, bassStr = 0.65f, preamp = -3.0f),
        eq10("builtin_turbo_bass", "Sub Impact", "Bass", listOf(9.0f, 8.0f, 5.0f, 1.5f, -1.0f, -0.5f, 1.0f, 2.0f, 2.5f, 1.5f), bass = true, bassStr = 0.85f, mbc = true, preamp = -4.0f),
        eq10("builtin_clarity", "Crystal Clarity", "Vocal", listOf(-1.5f, -1.0f, -0.5f, 0.5f, 1.5f, 2.5f, 4.0f, 5.5f, 5.0f, 4.5f), virt = true, virtStr = 0.35f, preamp = -1.5f),
        eq10("builtin_vocal", "Vocal Presence", "Vocal", listOf(-2.0f, -1.5f, -0.5f, 1.0f, 3.0f, 4.5f, 4.0f, 2.5f, 1.0f, 0f), preamp = -1.5f),
        eq10("builtin_podcast", "Podcast / Speech", "Vocal", listOf(-6.0f, -4.5f, -1.5f, 1.5f, 3.5f, 4.0f, 3.0f, 1.5f, -1.0f, -3.0f), mbc = true),
        eq10("builtin_pop", "Modern Pop", "Genre", listOf(2.5f, 3.5f, 2.0f, 0f, -1.0f, -0.5f, 1.5f, 3.0f, 3.5f, 2.5f), virt = true, virtStr = 0.25f, preamp = -1.5f),
        eq10("builtin_pop_rock", "Pop Rock", "Genre", listOf(3.0f, 3.5f, 1.5f, -0.5f, -1.0f, 0.5f, 2.5f, 3.5f, 3.0f, 2.0f), preamp = -1.5f),
        eq10("builtin_dance", "Club Dance", "Genre", listOf(6.0f, 5.0f, 3.0f, 0.5f, -1.0f, 0f, 2.0f, 3.5f, 4.5f, 4.0f), bass = true, bassStr = 0.5f, mbc = true, preamp = -2.5f),
        eq10("builtin_electronic", "EDM Surge", "Genre", listOf(6.5f, 5.5f, 2.5f, -1.0f, -2.0f, -0.5f, 2.0f, 4.0f, 5.0f, 4.5f), bass = true, bassStr = 0.6f, virt = true, virtStr = 0.4f, preamp = -3.0f),
        eq10("builtin_hiphop", "Hip-Hop Punch", "Genre", listOf(6.0f, 5.5f, 3.0f, 0.5f, -1.0f, 0.5f, 2.0f, 2.5f, 3.0f, 2.0f), bass = true, bassStr = 0.55f, preamp = -2.5f),
        eq10("builtin_rnb", "Smooth R&B", "Genre", listOf(4.5f, 5.0f, 3.0f, 1.0f, -0.5f, 0f, 1.5f, 2.5f, 2.0f, 1.5f), bass = true, bassStr = 0.4f, preamp = -2.0f),
        eq10("builtin_rock", "Classic Rock", "Genre", listOf(4.0f, 3.0f, 1.5f, -0.5f, -1.5f, 0f, 2.0f, 3.5f, 4.0f, 3.0f), preamp = -2.0f),
        eq10("builtin_metal", "Heavy Metal", "Genre", listOf(5.0f, 4.5f, 2.0f, -1.5f, -3.5f, -1.5f, 2.0f, 4.5f, 5.0f, 3.5f), mbc = true, preamp = -2.5f),
        eq10("builtin_metal_bass", "Metal xBass", "Genre", listOf(7.0f, 6.0f, 3.0f, -1.5f, -3.5f, -1.0f, 2.5f, 4.5f, 4.5f, 3.0f), bass = true, bassStr = 0.6f, mbc = true, preamp = -3.5f),
        eq10("builtin_grunge", "Grunge Drive", "Genre", listOf(3.5f, 2.5f, 1.0f, 0f, -2.0f, -1.0f, 2.0f, 3.0f, 2.0f, 0.5f), preamp = -1.5f),
        eq10("builtin_jazz", "Warm Jazz", "Genre", listOf(3.0f, 2.5f, 1.5f, 1.0f, -0.5f, -0.5f, 0.5f, 1.5f, 2.5f, 3.0f), virt = true, virtStr = 0.3f, preamp = -1.5f),
        eq10("builtin_classical", "Orchestra Hall", "Genre", listOf(3.0f, 2.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 2.0f, 3.5f, 4.0f), virt = true, virtStr = 0.5f, preamp = -1.5f),
        eq10("builtin_reggae", "Dub Reggae", "Genre", listOf(6.0f, 5.0f, 2.5f, -1.0f, -2.0f, 1.0f, 2.5f, 2.0f, 1.5f, 1.0f), bass = true, bassStr = 0.5f, preamp = -2.5f),
        eq10("builtin_soul", "Vintage Soul", "Genre", listOf(3.5f, 3.5f, 2.0f, 0.5f, 0f, 1.0f, 2.0f, 2.5f, 1.5f, 0.5f), preamp = -1.5f),
        eq10("builtin_acoustic", "Acoustic Air", "Genre", listOf(2.0f, 2.0f, 1.0f, 0f, 1.0f, 2.0f, 2.5f, 3.5f, 4.0f, 3.5f), virt = true, virtStr = 0.25f, preamp = -1.5f),
        eq10("builtin_samba", "Latin Groove", "Genre", listOf(4.0f, 3.0f, 1.0f, 0f, -0.5f, 1.5f, 3.0f, 3.5f, 2.5f, 1.5f), preamp = -1.5f),
        eq10("builtin_night", "Late Night Soft", "Utility", listOf(-2.0f, -1.0f, 0.5f, 1.5f, 1.5f, 1.0f, 0.5f, -1.0f, -2.5f, -3.5f), mbc = true),
        eq10("builtin_spatial", "Wide Stage 3D", "Utility", listOf(2.0f, 1.5f, 0.5f, -0.5f, 0f, 0.5f, 2.0f, 3.0f, 4.0f, 3.5f), virt = true, virtStr = 0.75f, preamp = -1.5f),
        eq10("builtin_kick", "Tight Kick", "Bass", listOf(3.5f, 7.0f, 5.5f, 1.5f, -1.0f, 0f, 1.5f, 2.0f, 1.5f, 1.0f), bass = true, bassStr = 0.45f, preamp = -2.5f)
    )

    val mbcPresets: List<MbcPreset> = listOf(
        MbcPreset(
            id = "mbc_default", name = "Balanced", xo1Hz = 140f, xo2Hz = 2400f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 140f, 0f, 1.5f, -16f, 4.0f, 12f, 140f),
                MbcBandConfig(1, "Mid Band", true, 2400f, 0f, 0.5f, -18f, 3.0f, 8f, 110f),
                MbcBandConfig(2, "High Band", true, 20000f, 0f, 1.0f, -20f, 3.5f, 4f, 90f)
            )
        ),
        MbcPreset(
            id = "mbc_energy", name = "Energy", xo1Hz = 120f, xo2Hz = 2800f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 120f, 2f, 4f, -15f, 6.0f, 6f, 120f),
                MbcBandConfig(1, "Mid Band", true, 2800f, 1f, 3f, -16f, 5.0f, 5f, 100f),
                MbcBandConfig(2, "High Band", true, 20000f, 1.5f, 3.5f, -17f, 5.5f, 2f, 80f)
            )
        ),
        MbcPreset(
            id = "mbc_fast_loud", name = "Fast & Loud", xo1Hz = 160f, xo2Hz = 3200f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 160f, 2f, 5f, -14f, 8.0f, 1f, 90f),
                MbcBandConfig(1, "Mid Band", true, 3200f, 2f, 4.5f, -14f, 8.0f, 1f, 80f),
                MbcBandConfig(2, "High Band", true, 20000f, 1.5f, 4.5f, -15f, 8.0f, 1f, 70f)
            )
        ),
        MbcPreset(
            id = "mbc_bass_tight", name = "Tight Bass", xo1Hz = 130f, xo2Hz = 1800f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 130f, 3f, 4.5f, -18f, 6.5f, 8f, 160f),
                MbcBandConfig(1, "Mid Band", true, 1800f, 0f, 0f, -14f, 2.0f, 12f, 140f),
                MbcBandConfig(2, "High Band", true, 20000f, 0f, 0.5f, -16f, 2.0f, 6f, 100f)
            )
        ),
        MbcPreset(
            id = "mbc_vocal_ctrl", name = "Vocal Control", xo1Hz = 200f, xo2Hz = 4000f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 200f, -1f, 0f, -14f, 2.5f, 15f, 160f),
                MbcBandConfig(1, "Mid Band", true, 4000f, 2f, 3.5f, -20f, 5.5f, 4f, 110f),
                MbcBandConfig(2, "High Band", true, 20000f, 0.5f, 1.5f, -18f, 4.0f, 2f, 85f)
            )
        ),
        MbcPreset(
            id = "mbc_drums", name = "Drum Snap", xo1Hz = 110f, xo2Hz = 3600f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 110f, 2.5f, 4f, -16f, 5.0f, 22f, 110f),
                MbcBandConfig(1, "Mid Band", true, 3600f, 1f, 2f, -17f, 4.0f, 18f, 95f),
                MbcBandConfig(2, "High Band", true, 20000f, 1f, 3f, -19f, 4.5f, 10f, 75f)
            )
        ),
        MbcPreset(
            id = "mbc_warm_lf", name = "Low Focus", xo1Hz = 180f, xo2Hz = 2200f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 180f, 2.5f, 3.5f, -17f, 4.5f, 10f, 150f),
                MbcBandConfig(1, "Mid Band", true, 2200f, -0.5f, 0f, -15f, 2.0f, 14f, 120f),
                MbcBandConfig(2, "High Band", true, 20000f, -0.5f, 0f, -16f, 2.0f, 8f, 100f)
            )
        ),
        MbcPreset(
            id = "mbc_gentle", name = "Gentle Glue", xo1Hz = 150f, xo2Hz = 2500f,
            bands = listOf(
                MbcBandConfig(0, "Low Band", true, 150f, 0f, 1f, -20f, 1.8f, 25f, 180f),
                MbcBandConfig(1, "Mid Band", true, 2500f, 0f, 1f, -20f, 1.8f, 20f, 160f),
                MbcBandConfig(2, "High Band", true, 20000f, 0f, 1f, -22f, 1.6f, 12f, 130f)
            )
        )
    )
}
