package com.pulseeq.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.dsp.DspEngineStatus
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.DeviceKind
import com.pulseeq.studio.model.DeviceProfile
import com.pulseeq.studio.model.EqBandMode
import com.pulseeq.studio.model.MediaTrackInfo
import com.pulseeq.studio.model.formatDb
import com.pulseeq.studio.ui.components.DryWetRing
import com.pulseeq.studio.ui.components.DualAnalogVuMeters
import com.pulseeq.studio.ui.components.FrequencyCurveCanvas
import com.pulseeq.studio.ui.components.InteractiveRetroEqBank
import com.pulseeq.studio.ui.components.NowPlayingBar
import com.pulseeq.studio.ui.components.RotaryKnob
import com.pulseeq.studio.ui.components.StudioCard
import com.pulseeq.studio.ui.components.ZxPeqLogoBadge
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts
import kotlin.math.abs

@Composable
fun EqStudioScreen(
    preset: AudioPreset,
    settings: AudioSettings,
    dspStatus: DspEngineStatus,
    activeDevice: DeviceProfile?,
    nowPlaying: MediaTrackInfo,
    isAnyAudioPlaying: Boolean,
    systemVolumeLevel: Float,
    musicVuLevel: Float,
    isLiveVuActive: Boolean,
    onSetSystemVolume: (Float) -> Unit,
    onToggleMaster: () -> Unit,
    onSetBandMode: (EqBandMode) -> Unit,
    onSetBandGain: (Int, Float) -> Unit,
    onFlatEq: () -> Unit,
    onSetInputGain: (Float) -> Unit,
    onSetDryWet: (Float) -> Unit,
    onToggleBassBoost: () -> Unit,
    onSetBassStrength: (Float) -> Unit,
    onToggleVirtualizer: () -> Unit,
    onSetVirtualizerStrength: (Float) -> Unit,
    onToggleZoom: () -> Unit,
    onToggleExpand: () -> Unit,
    onOpenPresets: () -> Unit,
    onMediaCmd: (String) -> Unit,
    onSeek: (Long) -> Unit,
    onSwitchPlayer: () -> Unit,
    onOpenPlayerApp: () -> Unit,
    onHaptic: (Boolean) -> Unit
) {
    val masterOn = settings.eqMasterEnabled
    val isPlaying = nowPlaying.isPlaying || isAnyAudioPlaying

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(StudioColors.Obsidian)) {
        val compactScreen = maxHeight < 700.dp
        val faderHeight = when {
            settings.eqExpanded && settings.verticalZoomEq -> if (compactScreen) 235.dp else 285.dp
            settings.eqExpanded -> if (compactScreen) 195.dp else 230.dp
            settings.verticalZoomEq -> if (compactScreen) 175.dp else 210.dp
            compactScreen -> 132.dp
            else -> 154.dp
        }
        val knobSize = if (compactScreen) 48.dp else 54.dp
        val hPad = if (maxWidth < 380.dp) 7.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactScreen) 7.dp else 8.dp)
        ) {
        // Engraved Vintage Hi-Fi Faceplate Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF281F19), Color(0xFF1F1813), Color(0xFF281F19))))
                .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                ZxPeqLogoBadge(size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ZxPEQ  ·  STEREO EQUALIZER",
                        fontSize = 8.sp,
                        fontFamily = StudioFonts.Engraved,
                        letterSpacing = 1.0.sp,
                        color = StudioColors.ScrewBrass,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onOpenPresets() }
                    ) {
                        Text(
                            text = preset.name.uppercase(),
                            fontSize = 15.sp,
                            fontFamily = StudioFonts.Display,
                            fontWeight = FontWeight.Normal,
                            color = StudioColors.VuCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("▾", color = StudioColors.Cyan, fontSize = 13.sp)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Device badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioColors.DialGlass)
                        .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (masterOn && dspStatus.dpActive) StudioColors.Emerald else StudioColors.Amber)
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = deviceIconFor(activeDevice?.kind ?: DeviceKind.SPEAKER),
                        contentDescription = null,
                        tint = StudioColors.VuCream,
                        modifier = Modifier.size(14.dp)
                    )
                }

                // Vintage Power Jewel Button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (masterOn) Brush.verticalGradient(listOf(Color(0xFF6B2219), Color(0xFF3E140E)))
                            else Brush.verticalGradient(listOf(StudioColors.SurfaceElevated, StudioColors.SurfaceElevated))
                        )
                        .border(1.5.dp, if (masterOn) StudioColors.Coral else StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
                        .clickable {
                            onHaptic(true)
                            onToggleMaster()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Master Power",
                        tint = if (masterOn) Color(0xFFFFB2A6) else StudioColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Dual Analog Meters: Left = Real Volume, Right = Live Music VU (synced to real audio!)
        DualAnalogVuMeters(
            isActive = masterOn,
            volumeLevel = systemVolumeLevel,
            mixLevel = preset.dryWetMix,
            musicVuLevel = musicVuLevel,
            isLiveVuActive = isLiveVuActive,
            onVolumeDrag = onSetSystemVolume,
            onMixDrag = onSetDryWet
        )

        // Retro CRT Phosphor Scope (hidden when EQ expanded)
        if (!settings.eqExpanded) {
            FrequencyCurveCanvas(preset = preset, enabled = masterOn)
        }

        // Status strip + Dry/Wet Mix Ring
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (masterOn) "${settings.sessionMode.label.uppercase()} · ${dspStatus.pipelineSummary}" else "BYPASS MODE",
                    fontSize = 10.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    color = if (masterOn) StudioColors.Emerald else StudioColors.Coral,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${activeDevice?.displayName ?: "Internal Speaker"} · ${if (isPlaying) "SIGNAL DETECTED" else "STANDBY"}",
                    fontSize = 9.sp,
                    fontFamily = StudioFonts.Mono,
                    color = StudioColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            DryWetRing(dryWet = preset.dryWetMix, onChange = onSetDryWet)
        }

        // Brushed Aluminum Graphic EQ Rack (Draw-Across + Pinch-Zoom + LED Ladder!)
        StudioCard(
            borderColor = if (masterOn) StudioColors.ScrewBrass.copy(alpha = 0.7f) else StudioColors.SurfaceStroke
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        EqBandMode.entries.forEach { mode ->
                            val selected = preset.bandMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onHaptic(true)
                                    onSetBandMode(mode)
                                },
                                label = {
                                    Text(
                                        text = "${mode.bandCount}B",
                                        fontSize = 10.sp,
                                        fontFamily = StudioFonts.Mono,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Cyan,
                                    selectedLabelColor = StudioColors.Obsidian,
                                    containerColor = StudioColors.DialGlass,
                                    labelColor = StudioColors.TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = StudioColors.SurfaceStroke
                                )
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = onToggleZoom, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (settings.verticalZoomEq) Icons.Rounded.ZoomOut else Icons.Rounded.ZoomIn,
                                "Zoom EQ",
                                tint = if (settings.verticalZoomEq) StudioColors.Cyan else StudioColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(onClick = onToggleExpand, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (settings.eqExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                "Expand EQ",
                                tint = if (settings.eqExpanded) StudioColors.Cyan else StudioColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onHaptic(true); onFlatEq() },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, "Flat", tint = StudioColors.VuCream, modifier = Modifier.size(17.dp))
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                InteractiveRetroEqBank(
                    frequencies = preset.bandMode.frequencies,
                    gainsDb = preset.bandGainsDb,
                    faderHeight = faderHeight,
                    enabled = masterOn,
                    onSetBandGain = onSetBandGain,
                    onPinchZoom = { zoom ->
                        if (zoom > 1.08f && !settings.verticalZoomEq) onToggleZoom()
                        else if (zoom < 0.92f && settings.verticalZoomEq) onToggleZoom()
                    },
                    onHaptic = onHaptic
                )

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "DRAW ACROSS TO PAINT CURVE · PINCH TO ZOOM · DOUBLE-TAP RESET",
                    fontSize = 8.sp,
                    fontFamily = StudioFonts.Mono,
                    letterSpacing = 0.5.sp,
                    color = StudioColors.TextMuted
                )
            }
        }

        // Knurled Aluminum Rotary Trim Console (Preamp / BBS / 3D)
        StudioCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "Preamp",
                    valueText = formatDb(preset.inputGainDb),
                    value = preset.inputGainDb,
                    valueRange = -12f..12f,
                    bipolar = true,
                    defaultValue = 0f,
                    size = knobSize,
                    accentColor = StudioColors.Cyan,
                    enabled = masterOn,
                    onValueChange = onSetInputGain
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RotaryKnob(
                        label = "BBS Bass",
                        valueText = "${(preset.bassBoostStrength * 100).toInt()}%",
                        value = preset.bassBoostStrength,
                        valueRange = 0f..1f,
                        defaultValue = 0.35f,
                        size = knobSize,
                        accentColor = StudioColors.Amber,
                        enabled = masterOn && preset.bassBoostEnabled,
                        onValueChange = onSetBassStrength
                    )
                    Spacer(Modifier.height(3.dp))
                    RetroSwitchPill(
                        label = if (preset.bassBoostEnabled) "BBS ON" else "BBS OFF",
                        active = preset.bassBoostEnabled && masterOn,
                        color = StudioColors.Amber,
                        onClick = { onHaptic(true); onToggleBassBoost() }
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RotaryKnob(
                        label = "3D Stage",
                        valueText = "${(preset.virtualizerStrength * 100).toInt()}%",
                        value = preset.virtualizerStrength,
                        valueRange = 0f..1f,
                        defaultValue = 0.30f,
                        size = knobSize,
                        accentColor = StudioColors.Violet,
                        enabled = masterOn && preset.virtualizerEnabled,
                        onValueChange = onSetVirtualizerStrength
                    )
                    Spacer(Modifier.height(3.dp))
                    RetroSwitchPill(
                        label = if (preset.virtualizerEnabled) "3D ON" else "3D OFF",
                        active = preset.virtualizerEnabled && masterOn,
                        color = StudioColors.Violet,
                        onClick = { onHaptic(true); onToggleVirtualizer() }
                    )
                }
            }
        }

        // Universal Auto-Detect Cassette Player Deck
        if (settings.showMediaBar) {
            NowPlayingBar(
                track = nowPlaying,
                isAnyAudioPlaying = isAnyAudioPlaying,
                isHiResRadioMode = false,
                onPrev = { onMediaCmd("prev") },
                onPlayPause = { onMediaCmd("play_pause") },
                onNext = { onMediaCmd("next") },
                onSeek = onSeek,
                onSwitchPlayer = onSwitchPlayer,
                onOpenPlayerApp = onOpenPlayerApp
            )
        }
        if (settings.showHiResRadioBar) {
            NowPlayingBar(
                track = nowPlaying,
                isAnyAudioPlaying = isAnyAudioPlaying,
                isHiResRadioMode = true,
                onPrev = { onMediaCmd("prev") },
                onPlayPause = { onMediaCmd("play_pause") },
                onNext = { onMediaCmd("next") },
                onSeek = onSeek,
                onSwitchPlayer = onSwitchPlayer,
                onOpenPlayerApp = onOpenPlayerApp
            )
        }

        if (dspStatus.lastError != null) {
            Text(
                text = "Note: ${dspStatus.lastError}",
                fontSize = 10.sp,
                color = StudioColors.Amber,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun RetroSwitchPill(
    label: String,
    active: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) color.copy(alpha = 0.22f) else StudioColors.DialGlass)
            .border(1.dp, if (active) color else StudioColors.SurfaceStroke, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = StudioFonts.Mono,
            fontWeight = FontWeight.Bold,
            color = if (active) color else StudioColors.TextMuted
        )
    }
}

fun deviceIconFor(kind: DeviceKind) = when (kind) {
    DeviceKind.SPEAKER -> Icons.Rounded.Speaker
    DeviceKind.WIRED -> Icons.Rounded.Headphones
    DeviceKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    DeviceKind.USB -> Icons.Rounded.Usb
    DeviceKind.CAR -> Icons.Rounded.DirectionsCar
    DeviceKind.EARBUDS -> Icons.Rounded.Headset
    DeviceKind.STUDIO -> Icons.Rounded.Speaker
}
