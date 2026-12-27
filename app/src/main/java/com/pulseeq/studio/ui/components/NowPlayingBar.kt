package com.pulseeq.studio.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.model.MediaTrackInfo
import com.pulseeq.studio.service.MediaMonitorService
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vintage Cassette Tape Deck universal player bar:
 * - Auto-detects songs from ANY playing app (Spotify, YT Music, YouTube, JioSaavn, VLC, Chrome, etc.)
 * - Rotating dual cassette reels synced to playback state
 * - Album art thumbnail + active player badge + switcher when multiple apps are open
 * - Swipe left = Next track, Swipe right = Previous track!
 * - Interactive seek progress bar + tape counter (`01:23 / 03:45`)
 * - One-tap "ENABLE AUTO-DETECT" banner if Notification Listener isn't granted yet
 */
@Composable
fun NowPlayingBar(
    track: MediaTrackInfo,
    isAnyAudioPlaying: Boolean = false,
    isHiResRadioMode: Boolean = false,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit = {},
    onSwitchPlayer: () -> Unit = {},
    onOpenPlayerApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasAccess = track.hasMediaAccess || MediaMonitorService.isPermissionGranted(context)
    val activelyPlaying = track.isPlaying || isAnyAudioPlaying
    val accent = if (isHiResRadioMode) StudioColors.Amber else StudioColors.Cyan

    val inf = rememberInfiniteTransition(label = "cassette")
    val reelAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reelSpin"
    )
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF2B221B), Color(0xFF1A1410)))
            )
            .border(1.2.dp, if (activelyPlaying) accent.copy(alpha = 0.7f) else StudioColors.SurfaceStroke, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = {
                        if (dragAccum < -90f) onNext()
                        else if (dragAccum > 90f) onPrev()
                        dragAccum = 0f
                    }
                ) { _, dragAmount ->
                    dragAccum += dragAmount
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top tape deck strip: Source App badge + rotating reels + time counter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (activelyPlaying) StudioColors.Emerald else StudioColors.TextMuted)
                )
                Text(
                    text = when {
                        isHiResRadioMode && track.sourceApp.isBlank() -> "HI-RES RADIO DECK"
                        track.sourceApp.isNotBlank() -> track.sourceApp.uppercase()
                        else -> "AUTO-SYNC CASSETTE DECK"
                    },
                    fontSize = 9.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = accent
                )
                if (track.activePlayers.size > 1) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "Switch app",
                        tint = StudioColors.ScrewBrass,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onSwitchPlayer)
                    )
                }
            }
            if (track.durationMs > 0L) {
                Text(
                    text = "${fmtMs(track.positionMs)} / ${fmtMs(track.durationMs)}",
                    fontSize = 9.sp,
                    fontFamily = StudioFonts.Mono,
                    color = StudioColors.VuCream.copy(alpha = 0.8f)
                )
            } else {
                Text(
                    text = "◄ SWIPE TO SKIP ►",
                    fontSize = 8.sp,
                    fontFamily = StudioFonts.Mono,
                    color = StudioColors.TextMuted
                )
            }
        }

        // Main cassette window + album art + title + transport buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Album Art OR Dual Rotating Cassette Reels
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioColors.DialGlass)
                    .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenPlayerApp),
                contentAlignment = Alignment.Center
            ) {
                if (track.albumArt != null) {
                    Image(
                        bitmap = track.albumArt.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp)
                    )
                } else if (isHiResRadioMode) {
                    Icon(Icons.Rounded.Radio, null, tint = accent, modifier = Modifier.size(22.dp))
                } else {
                    CassetteMiniReels(
                        angle = if (activelyPlaying) reelAngle else 0f,
                        active = activelyPlaying,
                        color = accent
                    )
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenPlayerApp)
            ) {
                Text(
                    text = track.title,
                    color = StudioColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = StudioColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Retro tactile mechanical transport keys
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = StudioColors.VuCream, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (activelyPlaying) accent else StudioColors.SurfaceElevated)
                        .border(1.dp, if (activelyPlaying) StudioColors.VuCream.copy(alpha = 0.7f) else StudioColors.SurfaceStroke, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = onPlayPause, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (activelyPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Play/Pause",
                            tint = if (activelyPlaying) StudioColors.Obsidian else StudioColors.VuCream,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = StudioColors.VuCream, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Interactive Tape Seek Bar (shown when song duration is detected)
        if (track.durationMs > 0L) {
            Slider(
                value = track.positionMs.toFloat().coerceIn(0f, track.durationMs.toFloat()),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..track.durationMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = StudioColors.VuCream,
                    activeTrackColor = accent,
                    inactiveTrackColor = StudioColors.DialGlass
                ),
                modifier = Modifier.height(18.dp)
            )
        }

        // One-tap permission banner so auto-detection works for EVERY app
        if (!hasAccess) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioColors.Amber.copy(alpha = 0.16f))
                    .border(1.dp, StudioColors.Amber.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .clickable {
                        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "TAP TO ENABLE AUTO-DETECT FOR ALL MUSIC APPS",
                    fontSize = 9.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = StudioColors.VuCream
                )
            }
        }
    }
}

@Composable
private fun CassetteMiniReels(angle: Float, active: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(width = 38.dp, height = 22.dp)) {
        val cy = size.height / 2f
        val r = 7.dp.toPx()
        val centers = listOf(Offset(size.width * 0.27f, cy), Offset(size.width * 0.73f, cy))
        // Connecting tape ribbon
        drawLine(
            color = if (active) color.copy(alpha = 0.6f) else StudioColors.TextMuted.copy(alpha = 0.35f),
            start = Offset(centers[0].x, cy + r * 0.85f),
            end = Offset(centers[1].x, cy + r * 0.85f),
            strokeWidth = 1.5f
        )
        centers.forEach { c ->
            drawCircle(
                color = if (active) color else StudioColors.TextMuted,
                radius = r,
                center = c,
                style = Stroke(width = 1.4.dp.toPx())
            )
            for (k in 0 until 3) {
                val rad = (angle + k * 120f) * PI / 180.0
                drawLine(
                    color = if (active) StudioColors.VuCream else StudioColors.TextMuted,
                    start = c,
                    end = Offset(c.x + (r * 0.78f * cos(rad)).toFloat(), c.y + (r * 0.78f * sin(rad)).toFloat()),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
        }
    }
}

private fun fmtMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format("%02d:%02d", m, s)
}
