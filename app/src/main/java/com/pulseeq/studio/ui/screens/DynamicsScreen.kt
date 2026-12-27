package com.pulseeq.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.LimiterConfig
import com.pulseeq.studio.model.MbcBandConfig
import com.pulseeq.studio.model.MbcPreset
import com.pulseeq.studio.model.PeqBand
import com.pulseeq.studio.model.PeqFilterType
import com.pulseeq.studio.model.formatDb
import com.pulseeq.studio.model.formatFreq
import com.pulseeq.studio.ui.components.AudioPipelineDiagram
import com.pulseeq.studio.ui.components.ModuleToggleHeader
import com.pulseeq.studio.ui.components.PeqInteractiveCanvas
import com.pulseeq.studio.ui.components.RotaryKnob
import com.pulseeq.studio.ui.components.StudioCard
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts
import kotlin.math.roundToInt

@Composable
fun DynamicsScreen(
    preset: AudioPreset,
    settings: AudioSettings,
    mbcPresets: List<MbcPreset>,
    onSetPeqEnabled: (Boolean) -> Unit,
    onUpdatePeqBand: (Int, (PeqBand) -> PeqBand) -> Unit,
    onSetBassBoost: (Boolean?, Float?) -> Unit,
    onSetVirtualizer: (Boolean?, Float?) -> Unit,
    onSetMbcEnabled: (Boolean) -> Unit,
    onApplyMbcPreset: (MbcPreset) -> Unit,
    onUpdateMbcBand: (Int, (MbcBandConfig) -> MbcBandConfig) -> Unit,
    onSetMbcCrossover: (Int, Float) -> Unit,
    onUpdateLimiter: ((LimiterConfig) -> LimiterConfig) -> Unit,
    onSetVolumeGain: (Float) -> Unit,
    onSetBalance: (Float) -> Unit,
    onToggleVolumePlugin: (Boolean) -> Unit
) {
    var selectedPeqBand by remember { mutableIntStateOf(0) }
    var selectedMbcBand by remember { mutableIntStateOf(0) }
    val masterOn = settings.eqMasterEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Obsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                text = "DYNAMICS & MASTER RACK",
                fontSize = 10.sp,
                fontFamily = StudioFonts.Mono,
                letterSpacing = 1.6.sp,
                color = StudioColors.Amber
            )
            Text(
                text = "Sculpt & Process",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = StudioColors.TextPrimary
            )
        }

        // Live Audio Pipeline Visualizer
        AudioPipelineDiagram(preset = preset, masterEnabled = masterOn)

        // 4-Band Parametric EQ (Ultracurve + Fine Adjust)
        StudioCard(borderColor = if (preset.peqEnabled) StudioColors.Violet.copy(alpha = 0.5f) else StudioColors.SurfaceStroke) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleToggleHeader(
                    title = "4-Band Parametric EQ (PEQ)",
                    subtitle = "Fine Frequency Shape · Cut/boost exact frequencies (LF/LMF/HMF/HF)",
                    enabled = preset.peqEnabled,
                    accent = StudioColors.Violet,
                    onToggle = onSetPeqEnabled
                )

                PeqInteractiveCanvas(
                    bands = preset.peqBands,
                    selectedBandId = selectedPeqBand,
                    enabled = masterOn && preset.peqEnabled,
                    onSelectBand = { selectedPeqBand = it },
                    onBandDrag = { id, freq, gain ->
                        onUpdatePeqBand(id) { it.copy(freqHz = freq, gainDb = gain) }
                    }
                )

                // Band selector chips
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    preset.peqBands.forEach { b ->
                        val sel = b.id == selectedPeqBand
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) StudioColors.Violet else StudioColors.SurfaceElevated)
                                .border(1.dp, if (sel) StudioColors.Violet else StudioColors.SurfaceStroke, RoundedCornerShape(10.dp))
                                .clickable { selectedPeqBand = b.id }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = b.label,
                                fontSize = 11.sp,
                                fontFamily = StudioFonts.Mono,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) StudioColors.Obsidian else StudioColors.TextSecondary
                            )
                        }
                    }
                }

                val activePeq = preset.peqBands.firstOrNull { it.id == selectedPeqBand } ?: preset.peqBands.first()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PeqFilterType.entries.forEach { type ->
                            val sel = activePeq.type == type
                            FilterChip(
                                selected = sel,
                                onClick = { onUpdatePeqBand(activePeq.id) { it.copy(type = type) } },
                                label = { Text(type.label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Violet.copy(alpha = 0.25f),
                                    selectedLabelColor = StudioColors.Violet,
                                    containerColor = StudioColors.SurfaceElevated,
                                    labelColor = StudioColors.TextMuted
                                )
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "Freq",
                        valueText = "${formatFreq(activePeq.freqHz)} Hz",
                        value = activePeq.freqHz,
                        valueRange = 20f..18000f,
                        accentColor = StudioColors.Violet,
                        enabled = masterOn && preset.peqEnabled && activePeq.enabled,
                        onValueChange = { v -> onUpdatePeqBand(activePeq.id) { it.copy(freqHz = v) } }
                    )
                    RotaryKnob(
                        label = "Gain",
                        valueText = formatDb(activePeq.gainDb),
                        value = activePeq.gainDb,
                        valueRange = -15f..15f,
                        bipolar = true,
                        defaultValue = 0f,
                        accentColor = StudioColors.Cyan,
                        enabled = masterOn && preset.peqEnabled && activePeq.enabled,
                        onValueChange = { v -> onUpdatePeqBand(activePeq.id) { it.copy(gainDb = (v * 2f).roundToInt() / 2f) } }
                    )
                    RotaryKnob(
                        label = "Q Width",
                        valueText = String.format("%.2f", activePeq.q),
                        value = activePeq.q,
                        valueRange = 0.3f..6.0f,
                        defaultValue = 1.0f,
                        accentColor = StudioColors.Amber,
                        enabled = masterOn && preset.peqEnabled && activePeq.enabled,
                        onValueChange = { v -> onUpdatePeqBand(activePeq.id) { it.copy(q = v) } }
                    )
                }
            }
        }

        // 3D & BBS Spatial Card
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Spatial & Bass Enhancer (3D / BBS)", color = StudioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("BBS = Deep Bass Boost  ·  3D = Wider Stereo Soundstage", color = StudioColors.TextSecondary, fontSize = 11.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RotaryKnob(
                            label = "BBS Strength",
                            valueText = "${(preset.bassBoostStrength * 100).toInt()}%",
                            value = preset.bassBoostStrength,
                            valueRange = 0f..1f,
                            defaultValue = 0.35f,
                            accentColor = StudioColors.Amber,
                            enabled = masterOn && preset.bassBoostEnabled,
                            onValueChange = { onSetBassBoost(null, it) }
                        )
                        Spacer(Modifier.height(6.dp))
                        FilterChip(
                            selected = preset.bassBoostEnabled,
                            onClick = { onSetBassBoost(!preset.bassBoostEnabled, null) },
                            label = { Text(if (preset.bassBoostEnabled) "BBS Active" else "Enable BBS", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Amber,
                                selectedLabelColor = StudioColors.Obsidian
                            )
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RotaryKnob(
                            label = "3D Surround",
                            valueText = "${(preset.virtualizerStrength * 100).toInt()}%",
                            value = preset.virtualizerStrength,
                            valueRange = 0f..1f,
                            defaultValue = 0.30f,
                            accentColor = StudioColors.Cyan,
                            enabled = masterOn && preset.virtualizerEnabled,
                            onValueChange = { onSetVirtualizer(null, it) }
                        )
                        Spacer(Modifier.height(6.dp))
                        FilterChip(
                            selected = preset.virtualizerEnabled,
                            onClick = { onSetVirtualizer(!preset.virtualizerEnabled, null) },
                            label = { Text(if (preset.virtualizerEnabled) "3D Active" else "Enable 3D", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Cyan,
                                selectedLabelColor = StudioColors.Obsidian
                            )
                        )
                    }
                }
            }
        }

        // 3-Band Multiband Compressor (MBC)
        StudioCard(borderColor = if (preset.mbcEnabled) StudioColors.AmberDim else StudioColors.SurfaceStroke) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleToggleHeader(
                    title = "3-Band Multiband Compressor (MBC)",
                    subtitle = "Loudness & Punch Control · Balances Low, Mid & High separately",
                    enabled = preset.mbcEnabled,
                    accent = StudioColors.Amber,
                    onToggle = onSetMbcEnabled
                )

                // MBC Preset chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mbcPresets.forEach { mp ->
                        val sel = settings.activeMbcPresetId == mp.id && preset.mbcEnabled
                        FilterChip(
                            selected = sel,
                            onClick = { onApplyMbcPreset(mp) },
                            label = { Text(mp.name, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Amber,
                                selectedLabelColor = StudioColors.Obsidian,
                                containerColor = StudioColors.SurfaceElevated,
                                labelColor = StudioColors.TextSecondary
                            )
                        )
                    }
                }

                // Crossover XO1 / XO2 sliders
                val xo1 = preset.mbcBands.getOrNull(0)?.cutoffHz ?: 140f
                val xo2 = preset.mbcBands.getOrNull(1)?.cutoffHz ?: 2400f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("XO1 Low↔Mid", fontSize = 10.sp, color = StudioColors.TextSecondary)
                        Text("${xo1.roundToInt()} Hz", fontSize = 10.sp, fontFamily = StudioFonts.Mono, color = StudioColors.Amber)
                    }
                    Slider(
                        value = xo1,
                        onValueChange = { onSetMbcCrossover(1, it) },
                        valueRange = 60f..900f,
                        enabled = masterOn && preset.mbcEnabled,
                        colors = SliderDefaults.colors(thumbColor = StudioColors.Amber, activeTrackColor = StudioColors.Amber)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("XO2 Mid↔High", fontSize = 10.sp, color = StudioColors.TextSecondary)
                        Text("${formatFreq(xo2)} Hz", fontSize = 10.sp, fontFamily = StudioFonts.Mono, color = StudioColors.Amber)
                    }
                    Slider(
                        value = xo2,
                        onValueChange = { onSetMbcCrossover(2, it) },
                        valueRange = 1000f..10000f,
                        enabled = masterOn && preset.mbcEnabled,
                        colors = SliderDefaults.colors(thumbColor = StudioColors.Amber, activeTrackColor = StudioColors.Amber)
                    )
                }

                // Band tabs: Low / Mid / High
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    preset.mbcBands.forEachIndexed { idx, band ->
                        val sel = selectedMbcBand == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) StudioColors.Amber else StudioColors.SurfaceElevated)
                                .clickable { selectedMbcBand = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = band.label.uppercase(),
                                fontSize = 10.sp,
                                fontFamily = StudioFonts.Mono,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) StudioColors.Obsidian else StudioColors.TextSecondary
                            )
                        }
                    }
                }

                val mb = preset.mbcBands.getOrNull(selectedMbcBand) ?: preset.mbcBands.first()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "In Gain", valueText = formatDb(mb.preGainDb),
                        value = mb.preGainDb, valueRange = -12f..12f, bipolar = true, defaultValue = 0f,
                        size = 58.dp, accentColor = StudioColors.Cyan, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(preGainDb = v) } }
                    )
                    RotaryKnob(
                        label = "Threshold", valueText = "${mb.thresholdDb.roundToInt()} dB",
                        value = mb.thresholdDb, valueRange = -48f..0f, defaultValue = -18f,
                        size = 58.dp, accentColor = StudioColors.Amber, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(thresholdDb = v) } }
                    )
                    RotaryKnob(
                        label = "Ratio", valueText = "${String.format("%.1f", mb.ratio)}:1",
                        value = mb.ratio, valueRange = 1f..12f, defaultValue = 3f,
                        size = 58.dp, accentColor = StudioColors.Amber, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(ratio = v) } }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "Attack", valueText = "${mb.attackMs.roundToInt()} ms",
                        value = mb.attackMs, valueRange = 1f..100f, defaultValue = 10f,
                        size = 58.dp, accentColor = StudioColors.Emerald, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(attackMs = v) } }
                    )
                    RotaryKnob(
                        label = "Release", valueText = "${mb.releaseMs.roundToInt()} ms",
                        value = mb.releaseMs, valueRange = 20f..400f, defaultValue = 120f,
                        size = 58.dp, accentColor = StudioColors.Emerald, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(releaseMs = v) } }
                    )
                    RotaryKnob(
                        label = "Out Gain", valueText = formatDb(mb.postGainDb),
                        value = mb.postGainDb, valueRange = -12f..12f, bipolar = true, defaultValue = 0f,
                        size = 58.dp, accentColor = StudioColors.Cyan, enabled = masterOn && preset.mbcEnabled,
                        onValueChange = { v -> onUpdateMbcBand(mb.id) { it.copy(postGainDb = v) } }
                    )
                }
            }
        }

        // Master Limiter Card
        StudioCard(borderColor = if (preset.limiter.enabled) StudioColors.Emerald.copy(alpha = 0.45f) else StudioColors.SurfaceStroke) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleToggleHeader(
                    title = "Master Limiter (LIM)",
                    subtitle = "Clipping Protection · Keeps loud peaks clean & distortion-free",
                    enabled = preset.limiter.enabled,
                    accent = StudioColors.Emerald,
                    onToggle = { en -> onUpdateLimiter { it.copy(enabled = en) } }
                )
                val lim = preset.limiter
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "Threshold", valueText = "${String.format("%.1f", lim.thresholdDb)} dB",
                        value = lim.thresholdDb, valueRange = -24f..0f, defaultValue = -1.5f,
                        size = 56.dp, accentColor = StudioColors.Emerald, enabled = masterOn && lim.enabled,
                        onValueChange = { v -> onUpdateLimiter { it.copy(thresholdDb = v) } }
                    )
                    RotaryKnob(
                        label = "Ratio", valueText = "${String.format("%.0f", lim.ratio)}:1",
                        value = lim.ratio, valueRange = 1f..20f, defaultValue = 10f,
                        size = 56.dp, accentColor = StudioColors.Amber, enabled = masterOn && lim.enabled,
                        onValueChange = { v -> onUpdateLimiter { it.copy(ratio = v) } }
                    )
                    RotaryKnob(
                        label = "Attack", valueText = "${String.format("%.1f", lim.attackMs)} ms",
                        value = lim.attackMs, valueRange = 0.5f..50f, defaultValue = 1f,
                        size = 56.dp, accentColor = StudioColors.Cyan, enabled = masterOn && lim.enabled,
                        onValueChange = { v -> onUpdateLimiter { it.copy(attackMs = v) } }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "Release", valueText = "${lim.releaseMs.roundToInt()} ms",
                        value = lim.releaseMs, valueRange = 10f..250f, defaultValue = 60f,
                        size = 56.dp, accentColor = StudioColors.Cyan, enabled = masterOn && lim.enabled,
                        onValueChange = { v -> onUpdateLimiter { it.copy(releaseMs = v) } }
                    )
                    RotaryKnob(
                        label = "Post Gain", valueText = formatDb(lim.postGainDb),
                        value = lim.postGainDb, valueRange = -12f..12f, bipolar = true, defaultValue = 0f,
                        size = 56.dp, accentColor = StudioColors.Emerald, enabled = masterOn && lim.enabled,
                        onValueChange = { v -> onUpdateLimiter { it.copy(postGainDb = v) } }
                    )
                }
            }
        }

        // Volume & L/R Stereo Balance Card
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleToggleHeader(
                    title = "Volume & L/R Balance",
                    subtitle = "Output Trim & Stereo Pan · Shift sound left, center, or right",
                    enabled = settings.volumePluginEnabled,
                    accent = StudioColors.Cyan,
                    onToggle = onToggleVolumePlugin
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RotaryKnob(
                        label = "Output Vol",
                        valueText = "${(preset.volumeGain * 100).roundToInt()}%",
                        value = preset.volumeGain,
                        valueRange = 0.1f..1.4f,
                        defaultValue = 1.0f,
                        accentColor = StudioColors.Cyan,
                        enabled = masterOn && settings.volumePluginEnabled,
                        onValueChange = onSetVolumeGain
                    )
                    val balText = when {
                        preset.balance < -0.04f -> "L ${(-preset.balance * 100).roundToInt()}%"
                        preset.balance > 0.04f -> "R ${(preset.balance * 100).roundToInt()}%"
                        else -> "Center"
                    }
                    RotaryKnob(
                        label = "L / R Pan",
                        valueText = balText,
                        value = preset.balance,
                        valueRange = -1f..1f,
                        bipolar = true,
                        defaultValue = 0f,
                        accentColor = StudioColors.Amber,
                        enabled = masterOn && settings.volumePluginEnabled,
                        onValueChange = onSetBalance
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
