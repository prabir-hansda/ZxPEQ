package com.pulseeq.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.dsp.FrequencyResponseMath
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.PeqBand
import com.pulseeq.studio.model.formatFreq
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Vintage anodized faceplate rack module with brushed grain, brass corner screws,
 * and optional walnut side cheeks.
 */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    borderColor: Color = StudioColors.SurfaceStroke,
    showScrews: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B231D), StudioColors.SurfaceCard, Color(0xFF1C1612))
                )
            )
            .border(1.2.dp, borderColor, shape)
            .drawBehind {
                // Subtle brushed horizontal aluminum lines
                val step = 6.dp.toPx()
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.018f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }
                if (showScrews) {
                    val inset = 7.dp.toPx()
                    val r = 2.6.dp.toPx()
                    val corners = listOf(
                        Offset(inset, inset),
                        Offset(size.width - inset, inset),
                        Offset(inset, size.height - inset),
                        Offset(size.width - inset, size.height - inset)
                    )
                    corners.forEach { c ->
                        drawCircle(StudioColors.ScrewBrass.copy(alpha = 0.55f), radius = r, center = c)
                        drawLine(
                            color = StudioColors.Obsidian.copy(alpha = 0.7f),
                            start = Offset(c.x - r * 0.7f, c.y - r * 0.4f),
                            end = Offset(c.x + r * 0.7f, c.y + r * 0.4f),
                            strokeWidth = 1f
                        )
                    }
                }
            }
            .padding(12.dp)
    ) {
        content()
    }
}

/**
 * Real-data Dual Backlit Analog Meters:
 * - Left Meter  (VOLUME): Tracks real Android STREAM_MUSIC volume + drag left/right to adjust volume!
 * - Right Meter (MUSIC VU): Swings LIVE in exact sync with playing music energy via Android Visualizer API!
 *                           Falls back cleanly to Dry/Wet Mix % when Visualizer isn't active.
 *                           Still supports drag left/right to adjust Dry/Wet Mix (double-tap = 100%)!
 */
@Composable
fun DualAnalogVuMeters(
    isActive: Boolean,
    volumeLevel: Float,
    mixLevel: Float,
    musicVuLevel: Float = 0f,
    isLiveVuActive: Boolean = false,
    onVolumeDrag: (Float) -> Unit = {},
    onMixDrag: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val volTarget = volumeLevel.coerceIn(0f, 1f)
    val useLiveVu = isActive && isLiveVuActive
    val rightTarget = when {
        !isActive -> 0f
        useLiveVu -> musicVuLevel.coerceIn(0f, 1f)
        else -> mixLevel.coerceIn(0f, 1f)
    }
    val leftLvl by animateFloatAsState(
        volTarget,
        spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "volNeedle"
    )
    // Snappy ballistic spring for real live music response
    val rightLvl by animateFloatAsState(
        rightTarget,
        spring(stiffness = if (useLiveVu) Spring.StiffnessMedium else Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "vuMixNeedle"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnalogMeterFace(
            title = "VOLUME",
            valueText = "${(volTarget * 100f).roundToInt()}%",
            level = leftLvl,
            powered = true,
            accent = StudioColors.Amber,
            onDragValue = onVolumeDrag,
            onDoubleTap = null,
            modifier = Modifier.weight(1f)
        )
        AnalogMeterFace(
            title = if (useLiveVu) "MUSIC VU" else "MIXING",
            valueText = when {
                !isActive -> "OFF"
                useLiveVu -> "${(rightTarget * 100f).roundToInt()}%"
                else -> "${(mixLevel * 100f).roundToInt()}%"
            },
            level = rightLvl,
            powered = isActive,
            accent = if (useLiveVu) StudioColors.Emerald else StudioColors.Cyan,
            onDragValue = onMixDrag,
            onDoubleTap = { onMixDrag(1f) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AnalogMeterFace(
    title: String,
    valueText: String,
    level: Float,
    powered: Boolean,
    accent: Color,
    onDragValue: (Float) -> Unit,
    onDoubleTap: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val latestLevel by rememberUpdatedState(level)
    val latestCb by rememberUpdatedState(onDragValue)
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (powered) Brush.verticalGradient(listOf(Color(0xFF4B3719), Color(0xFF281C0C)))
                else Brush.verticalGradient(listOf(Color(0xFF1D1814), Color(0xFF14100D)))
            )
            .border(1.5.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
            .pointerInput(onDoubleTap != null) {
                if (onDoubleTap == null) return@pointerInput
                detectTapGestures(onDoubleTap = { onDoubleTap() })
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = (dragAmount.x - dragAmount.y * 0.5f) / 180f
                    latestCb((latestLevel + delta).coerceIn(0f, 1f))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
            val w = size.width
            val h = size.height
            val pivot = Offset(w / 2f, h * 1.24f)
            val radius = minOf(w * 0.44f, h * 0.96f)
            val startDeg = 214f
            val sweepDeg = 112f

            // Backlit amber dial glow
            if (powered) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFFC259).copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w / 2f, h * 0.5f),
                        radius = w * 0.58f
                    ),
                    center = Offset(w / 2f, h * 0.5f),
                    radius = w * 0.58f
                )
            }

            // Scale arcs: cream safe zone + red high/clip zone
            val arcTopLeft = Offset(pivot.x - radius, pivot.y - radius)
            val arcSize = Size(radius * 2, radius * 2)
            drawArc(
                color = if (powered) StudioColors.VuCream.copy(alpha = 0.72f) else StudioColors.TextMuted.copy(alpha = 0.3f),
                startAngle = startDeg,
                sweepAngle = sweepDeg * 0.75f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 2.dp.toPx())
            )
            drawArc(
                color = if (powered) StudioColors.Coral else StudioColors.TextMuted.copy(alpha = 0.3f),
                startAngle = startDeg + sweepDeg * 0.75f,
                sweepAngle = sweepDeg * 0.25f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx())
            )

            // Scale ticks (0, 25, 50, 75, 100%)
            for (i in 0..8) {
                val t = i / 8f
                val ang = ((startDeg + sweepDeg * t) * PI / 180.0)
                val innerR = radius - if (i % 2 == 0) 7.dp.toPx() else 4.dp.toPx()
                val p1 = Offset(pivot.x + (innerR * cos(ang)).toFloat(), pivot.y + (innerR * sin(ang)).toFloat())
                val p2 = Offset(pivot.x + (radius * cos(ang)).toFloat(), pivot.y + (radius * sin(ang)).toFloat())
                drawLine(
                    color = if (i >= 6 && powered) StudioColors.Coral else StudioColors.VuCream.copy(alpha = if (powered) 0.75f else 0.2f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 2 == 0) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            // Needle tied directly to real Volume / Music VU level — clamped smoothly inside dial glass
            val needleDeg = startDeg + sweepDeg * level.coerceIn(0.02f, 0.90f)
            val nRad = needleDeg * PI / 180.0
            val tipR = (radius - 3.dp.toPx()).coerceAtLeast(10f)
            val tip = Offset(pivot.x + (tipR * cos(nRad)).toFloat(), pivot.y + (tipR * sin(nRad)).toFloat())
            drawLine(
                color = if (powered) Color(0xFFFFE7B0) else StudioColors.TextMuted,
                start = pivot,
                end = tip,
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            // High level LED indicator
            drawCircle(
                color = if (powered && level >= 0.80f) StudioColors.Coral else Color(0xFF3E1915),
                radius = 3.dp.toPx(),
                center = Offset(w - 4.dp.toPx(), 6.dp.toPx())
            )
        }
        // Clean unobstructed top-left legend & top-right live % readout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 8.sp,
                fontFamily = StudioFonts.Mono,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = if (powered) StudioColors.VuCream.copy(alpha = 0.88f) else StudioColors.TextMuted
            )
            Text(
                text = valueText,
                fontSize = 9.sp,
                fontFamily = StudioFonts.Mono,
                fontWeight = FontWeight.Bold,
                color = if (powered) accent else StudioColors.TextMuted,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
fun ModuleToggleHeader(
    title: String,
    subtitle: String,
    enabled: Boolean,
    accent: Color = StudioColors.Cyan,
    onToggle: (Boolean) -> Unit
) {
    val ledColor by animateColorAsState(if (enabled) accent else Color(0xFF3A312A), label = "led")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Vintage round pilot jewel LED
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(ledColor)
                        .border(1.dp, StudioColors.SurfaceStroke, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    color = StudioColors.TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = StudioColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioColors.VuCream,
                checkedTrackColor = accent,
                uncheckedThumbColor = StudioColors.TextSecondary,
                uncheckedTrackColor = StudioColors.SurfaceElevated,
                uncheckedBorderColor = StudioColors.SurfaceStroke
            )
        )
    }
}

/**
 * Knurled brushed-aluminum retro rotary knob with:
 * - Glowing scale arc & double-tap reset
 * - Floating value balloon above the thumb while dragging
 * - Tap the value readout to open the exact numeric Fine-Adjust dialog
 */
@Composable
fun RotaryKnob(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 66.dp,
    accentColor: Color = StudioColors.Cyan,
    enabled: Boolean = true,
    defaultValue: Float? = null,
    bipolar: Boolean = false
) {
    val min = valueRange.start
    val max = valueRange.endInclusive
    val rawNorm = ((value - min) / (max - min).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    val norm by animateFloatAsState(rawNorm, spring(stiffness = Spring.StiffnessHigh), label = "knobNorm")
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    var isDragging by remember { mutableStateOf(false) }
    var showFineDialog by remember { mutableStateOf(false) }
    val startAngle = 135f
    val sweepTotal = 270f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(enabled, min, max) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = {
                            if (defaultValue != null) latestOnChange(defaultValue.coerceIn(min, max))
                        }
                    )
                }
                .pointerInput(enabled, min, max) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaNorm = (-dragAmount.y + dragAmount.x * 0.4f) / 160f
                        val next = (latestValue + deltaNorm * (max - min)).coerceIn(min, max)
                        latestOnChange(next)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isDragging && enabled) {
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = IntOffset(0, -86),
                    properties = PopupProperties(focusable = false)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xF2120E0B))
                            .border(1.2.dp, accentColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = valueText,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontFamily = StudioFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = this.size.minDimension * 0.075f
                val pad = strokeW * 1.35f
                val arcSize = Size(this.size.width - pad * 2, this.size.height - pad * 2)
                val topLeft = Offset(pad, pad)
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val tickOuter = this.size.minDimension * 0.48f
                val tickInner = this.size.minDimension * 0.43f

                // Vintage dial ticks around knob
                for (i in 0..10) {
                    val ang = ((startAngle + sweepTotal * (i / 10f)) * PI / 180.0)
                    drawLine(
                        color = StudioColors.TextMuted.copy(alpha = if (i % 5 == 0) 0.85f else 0.4f),
                        start = Offset(center.x + (tickInner * cos(ang)).toFloat(), center.y + (tickInner * sin(ang)).toFloat()),
                        end = Offset(center.x + (tickOuter * cos(ang)).toFloat(), center.y + (tickOuter * sin(ang)).toFloat()),
                        strokeWidth = if (i % 5 == 0) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Track arc
                drawArc(
                    color = StudioColors.DialGlass,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                val drawColor = if (enabled) accentColor else StudioColors.TextMuted
                if (bipolar) {
                    val midAngle = startAngle + sweepTotal / 2f
                    val targetAngle = startAngle + sweepTotal * norm
                    drawArc(
                        color = drawColor,
                        startAngle = midAngle,
                        sweepAngle = targetAngle - midAngle,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = drawColor,
                        startAngle = startAngle,
                        sweepAngle = sweepTotal * norm,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                // Brushed aluminum cylindrical cap
                val capR = this.size.minDimension * 0.34f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF5C4D40), Color(0xFF2B221B), Color(0xFF17120E)),
                        center = Offset(center.x - capR * 0.25f, center.y - capR * 0.28f),
                        radius = capR * 1.5f
                    ),
                    radius = capR,
                    center = center
                )
                drawCircle(
                    color = StudioColors.ScrewBrass.copy(alpha = 0.5f),
                    radius = capR,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )

                // Engraved pointer line
                val angleRad = ((startAngle + sweepTotal * norm) * PI / 180.0)
                val pStart = Offset(
                    center.x + (capR * 0.28f * cos(angleRad)).toFloat(),
                    center.y + (capR * 0.28f * sin(angleRad)).toFloat()
                )
                val pEnd = Offset(
                    center.x + (capR * 0.88f * cos(angleRad)).toFloat(),
                    center.y + (capR * 0.88f * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (enabled) StudioColors.VuCream else StudioColors.TextMuted,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = valueText,
            color = if (enabled) accentColor else StudioColors.TextMuted,
            fontSize = 10.sp,
            fontFamily = StudioFonts.Mono,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(enabled = enabled) { showFineDialog = true }
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
        Text(
            text = label.uppercase(),
            color = StudioColors.TextSecondary,
            fontSize = 9.sp,
            fontFamily = StudioFonts.Mono,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (showFineDialog && enabled) {
        FineAdjustDialog(
            label = label,
            value = value,
            valueRange = valueRange,
            valueText = valueText,
            defaultValue = defaultValue,
            accentColor = accentColor,
            onDismiss = { showFineDialog = false },
            onApply = { next ->
                latestOnChange(next.coerceIn(min, max))
                showFineDialog = false
            }
        )
    }
}

@Composable
private fun FineAdjustDialog(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    defaultValue: Float?,
    accentColor: Color,
    onDismiss: () -> Unit,
    onApply: (Float) -> Unit
) {
    val isPercent = valueText.trim().endsWith("%") && valueRange.start >= 0f && valueRange.endInclusive <= 1.01f
    val isHz = valueText.contains("Hz", ignoreCase = true) || valueText.trim().endsWith("k", ignoreCase = true)
    val scale = if (isPercent) 100f else 1f
    val dispMin = valueRange.start * scale
    val dispMax = valueRange.endInclusive * scale
    val step = when {
        isPercent -> 1f
        isHz && value >= 1000f -> 50f
        isHz -> 10f
        (dispMax - dispMin) <= 10f -> 0.05f
        (dispMax - dispMin) <= 30f -> 0.5f
        else -> 1f
    }
    val decimals = when {
        step < 0.1f -> 2
        step < 1f -> 1
        else -> 0
    }
    fun formatNum(v: Float): String = if (decimals == 0) "${v.roundToInt()}" else String.format("%.${decimals}f", v)

    var textVal by remember(value) { mutableStateOf(formatNum(value * scale)) }
    val parsedDisp = textVal.toFloatOrNull()?.coerceIn(dispMin, dispMax) ?: (value * scale)
    val unitLabel = when {
        isPercent -> "%"
        isHz -> "Hz"
        valueText.contains("dB", ignoreCase = true) -> "dB"
        valueText.contains("ms", ignoreCase = true) -> "ms"
        valueText.contains(":") -> "ratio"
        else -> ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        title = {
            Column {
                Text(
                    text = "FINE ADJUST",
                    fontSize = 10.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = accentColor
                )
                Text(
                    text = label.uppercase(),
                    fontSize = 16.sp,
                    fontFamily = StudioFonts.Display,
                    color = StudioColors.VuCream
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Range: ${formatNum(dispMin)} .. ${formatNum(dispMax)}${if (unitLabel.isNotEmpty()) " $unitLabel" else ""}",
                    fontSize = 10.sp,
                    fontFamily = StudioFonts.Mono,
                    color = StudioColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val next = (parsedDisp - step).coerceIn(dispMin, dispMax)
                            textVal = formatNum(next)
                        },
                        modifier = Modifier.size(44.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("−", fontSize = 20.sp, color = StudioColors.VuCream)
                    }
                    OutlinedTextField(
                        value = textVal,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' || it == '-' }
                            textVal = cleaned
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        suffix = if (unitLabel.isNotEmpty()) {
                            { Text(unitLabel, fontSize = 11.sp, fontFamily = StudioFonts.Mono, color = accentColor) }
                        } else null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = StudioColors.SurfaceStroke,
                            focusedTextColor = StudioColors.VuCream,
                            unfocusedTextColor = StudioColors.VuCream,
                            cursorColor = accentColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val next = (parsedDisp + step).coerceIn(dispMin, dispMax)
                            textVal = formatNum(next)
                        },
                        modifier = Modifier.size(44.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+", fontSize = 20.sp, color = StudioColors.VuCream)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val out = (parsedDisp / scale).coerceIn(valueRange.start, valueRange.endInclusive)
                    onApply(out)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = StudioColors.Obsidian
                )
            ) {
                Text("APPLY", fontFamily = StudioFonts.Mono, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (defaultValue != null) {
                    TextButton(onClick = { textVal = formatNum(defaultValue * scale) }) {
                        Text("RESET", fontFamily = StudioFonts.Mono, color = StudioColors.Amber)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("CANCEL", fontFamily = StudioFonts.Mono, color = StudioColors.TextSecondary)
                }
            }
        }
    )
}

@Composable
fun DryWetRing(
    dryWet: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest by rememberUpdatedState(dryWet)
    val latestCb by rememberUpdatedState(onChange)
    val animated by animateFloatAsState(dryWet, spring(stiffness = Spring.StiffnessMedium), label = "mix")
    val pct = (dryWet * 100f).roundToInt()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.DialGlass)
            .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { latestCb(1f) })
            }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val delta = (drag.x - drag.y) / 140f
                    latestCb((latest + delta).coerceIn(0f, 1f))
                }
            }
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            drawCircle(color = StudioColors.SurfaceStroke, style = Stroke(width = 4f))
            drawArc(
                color = StudioColors.Cyan,
                startAngle = -90f,
                sweepAngle = 360f * animated.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
        Spacer(Modifier.width(7.dp))
        Column {
            Text("MIX", fontSize = 8.sp, fontFamily = StudioFonts.Mono, color = StudioColors.TextMuted, letterSpacing = 0.8.sp)
            Text(
                "$pct%",
                fontSize = 11.sp,
                fontFamily = StudioFonts.Mono,
                fontWeight = FontWeight.Bold,
                color = StudioColors.Cyan
            )
        }
    }
}

/**
 * Retro LED Ladder + Slider Fader Bank supporting:
 * - Fluid DRAW-ACROSS gesture (drag horizontally across bands to paint a curve!)
 * - Pinch-to-Zoom gesture (pinch vertically to adjust zoom height!)
 * - Double-tap any band to spring-reset to 0 dB!
 */
@Composable
fun InteractiveRetroEqBank(
    frequencies: List<Float>,
    gainsDb: List<Float>,
    faderHeight: Dp,
    enabled: Boolean,
    onSetBandGain: (Int, Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onHaptic: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestGains by rememberUpdatedState(gainsDb)
    val latestCount by rememberUpdatedState(frequencies.size)
    val latestOnGain by rememberUpdatedState(onSetBandGain)
    val latestOnZoom by rememberUpdatedState(onPinchZoom)
    var activeBandIdx by remember { mutableIntStateOf(-1) }

    // Smooth animated gains per band
    val animatedGains = gainsDb.mapIndexed { idx, g ->
        val a by animateFloatAsState(
            targetValue = g,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
            label = "eqBand$idx"
        )
        a
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Gain readouts row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            frequencies.indices.forEach { i ->
                val g = gainsDb.getOrElse(i) { 0f }
                Text(
                    text = if (abs(g) < 0.1f) "0" else String.format("%+.0f", g),
                    color = when {
                        !enabled -> StudioColors.TextMuted
                        g > 0.2f -> StudioColors.Cyan
                        g < -0.2f -> StudioColors.Amber
                        else -> StudioColors.TextMuted
                    },
                    fontSize = if (frequencies.size >= 13) 7.sp else 9.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        // Unified gesture canvas for draw-across curve + pinch zoom + double-tap reset
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(faderHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioColors.DialGlass)
                .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
                .pointerInput(enabled, frequencies.size) {
                    if (!enabled) return@pointerInput
                    detectTransformGestures { _, _, zoom, _ ->
                        if (abs(zoom - 1f) > 0.04f) {
                            latestOnZoom(zoom)
                        }
                    }
                }
                .pointerInput(enabled, frequencies.size) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onTap = { pos ->
                            val cnt = latestCount.coerceAtLeast(1)
                            val idx = ((pos.x / size.width.toFloat()) * cnt).toInt().coerceIn(0, cnt - 1)
                            val norm = 1f - (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                            val db = ((norm * 30f - 15f).coerceIn(-15f, 15f) * 2f).roundToInt() / 2f
                            onHaptic(abs(db) < 0.1f)
                            latestOnGain(idx, db)
                        },
                        onDoubleTap = { pos ->
                            val cnt = latestCount.coerceAtLeast(1)
                            val idx = ((pos.x / size.width.toFloat()) * cnt).toInt().coerceIn(0, cnt - 1)
                            onHaptic(true)
                            latestOnGain(idx, 0f)
                        }
                    )
                }
                .pointerInput(enabled, frequencies.size) {
                    if (!enabled) return@pointerInput
                    var lastIdx = -1
                    detectDragGestures(
                        onDragEnd = {
                            lastIdx = -1
                            activeBandIdx = -1
                        },
                        onDragCancel = {
                            lastIdx = -1
                            activeBandIdx = -1
                        }
                    ) { change, _ ->
                        change.consume()
                        val cnt = latestCount.coerceAtLeast(1)
                        val idx = ((change.position.x / size.width.toFloat()) * cnt).toInt().coerceIn(0, cnt - 1)
                        val norm = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val db = ((norm * 30f - 15f).coerceIn(-15f, 15f) * 2f).roundToInt() / 2f
                        activeBandIdx = idx
                        if (idx != lastIdx || abs(db - latestGains.getOrElse(idx) { 0f }) >= 0.5f) {
                            onHaptic(abs(db) < 0.1f)
                            lastIdx = idx
                        }
                        latestOnGain(idx, db)
                    }
                }
        ) {
            if (activeBandIdx in frequencies.indices && enabled) {
                val bFreq = formatFreq(frequencies[activeBandIdx])
                val bGain = gainsDb.getOrElse(activeBandIdx) { 0f }
                val bColor = when {
                    bGain > 0.2f -> StudioColors.Cyan
                    bGain < -0.2f -> StudioColors.Amber
                    else -> StudioColors.VuCream
                }
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = IntOffset(0, -78),
                    properties = PopupProperties(focusable = false)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xF2120E0B))
                            .border(1.2.dp, bColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$bFreq Hz  ·  ${String.format("%+.1f dB", bGain)}",
                            color = bColor,
                            fontSize = 11.sp,
                            fontFamily = StudioFonts.Mono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 10.dp)) {
                val cnt = frequencies.size.coerceAtLeast(1)
                val slotW = size.width / cnt
                val usableH = size.height
                val midY = usableH / 2f

                // Horizontal dB scale markings
                for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
                    val y = (1f - (db + 15f) / 30f) * usableH
                    drawLine(
                        color = if (db == 0f) StudioColors.ScrewBrass.copy(alpha = 0.55f) else StudioColors.SurfaceStroke.copy(alpha = 0.28f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (db == 0f) 1.5f else 1f
                    )
                }

                // Draw LED segments + brushed metal fader cap for each band
                val segCount = 18
                val segGap = 2.dp.toPx()
                val segH = ((usableH - segGap * (segCount - 1)) / segCount).coerceAtLeast(2f)
                val barW = (slotW * 0.44f).coerceIn(5.dp.toPx(), 20.dp.toPx())

                for (i in 0 until cnt) {
                    val cx = slotW * i + slotW / 2f
                    val gain = animatedGains.getOrElse(i) { 0f }
                    val norm = ((gain + 15f) / 30f).coerceIn(0f, 1f)
                    val thumbY = (1f - norm) * usableH

                    // Recessed slot groove
                    drawLine(
                        color = Color(0xFF060504),
                        start = Offset(cx, 0f),
                        end = Offset(cx, usableH),
                        strokeWidth = 2.dp.toPx()
                    )

                    // Segmented LED ladder lit between 0 dB center and thumb
                    for (s in 0 until segCount) {
                        val sy = usableH - (s + 1) * segH - s * segGap
                        val sCenter = sy + segH / 2f
                        val isLit = if (gain >= 0f) sCenter in thumbY..midY else sCenter in midY..thumbY
                        val color = when {
                            !isLit -> Color(0xFF28201A)
                            !enabled -> StudioColors.TextMuted.copy(alpha = 0.5f)
                            s >= segCount - 3 -> StudioColors.Coral
                            gain < 0f -> StudioColors.Amber
                            s >= segCount / 2 -> StudioColors.Cyan
                            else -> StudioColors.Emerald
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(cx - barW / 2f, sy),
                            size = Size(barW, segH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }

                    // Brushed metal slider cap
                    val capW = (slotW * 0.68f).coerceIn(9.dp.toPx(), 26.dp.toPx())
                    val capH = 9.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(StudioColors.VuCream, Color(0xFF9C886B))),
                        topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                        size = Size(capW, capH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawLine(
                        color = StudioColors.Obsidian,
                        start = Offset(cx - capW * 0.32f, thumbY),
                        end = Offset(cx + capW * 0.32f, thumbY),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        // Frequency legend row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            frequencies.forEachIndexed { idx, freq ->
                val show = frequencies.size <= 13 || idx % 2 == 0
                Text(
                    text = if (show) formatFreq(freq) else "",
                    color = StudioColors.TextSecondary,
                    fontSize = if (frequencies.size >= 13) 7.sp else 9.sp,
                    fontFamily = StudioFonts.Mono,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Retro CRT Phosphor Scope showing the combined Graphic + Parametric EQ curve
 * with glowing beam and subtle breathing phosphor shimmer.
 */
@Composable
fun FrequencyCurveCanvas(
    preset: AudioPreset,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val curve = remember(preset.bandMode, preset.bandGainsDb, preset.peqEnabled, preset.peqBands, preset.dryWetMix, preset.inputGainDb) {
        FrequencyResponseMath.computeCombinedCurveDb(preset, 90)
    }
    val inf = rememberInfiniteTransition(label = "crt")
    val glowPulse by inf.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val lineColor = if (enabled) StudioColors.Cyan else StudioColors.TextMuted

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.DialGlass)
            .border(1.2.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
    ) {
        val w = size.width
        val h = size.height
        val padY = 8.dp.toPx()
        val usableH = h - padY * 2
        val midY = padY + usableH / 2f

        val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
        for (db in listOf(-10f, -5f, 0f, 5f, 10f)) {
            val y = padY + (1f - (db + 15f) / 30f) * usableH
            drawLine(
                color = if (db == 0f) StudioColors.ScrewBrass.copy(alpha = 0.45f) else StudioColors.SurfaceStroke.copy(alpha = 0.35f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0f) 1.2f else 1f,
                pathEffect = if (db == 0f) null else dash
            )
        }
        for (freq in listOf(60f, 250f, 1000f, 4000f, 12000f)) {
            val x = FrequencyResponseMath.freqToX(freq, w)
            drawLine(
                color = StudioColors.SurfaceStroke.copy(alpha = 0.25f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1f
            )
        }

        val linePath = Path()
        val fillPath = Path()
        for (i in curve.indices) {
            val x = (i.toFloat() / (curve.size - 1)) * w
            val y = padY + (1f - ((curve[i] + 15f) / 30f).coerceIn(0f, 1f)) * usableH
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f * glowPulse), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        // Soft CRT bloom behind main trace
        drawPath(
            path = linePath,
            color = lineColor.copy(alpha = 0.32f * glowPulse),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = linePath,
            color = if (enabled) Color(0xFFFFE29A) else StudioColors.TextMuted,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun PeqInteractiveCanvas(
    bands: List<PeqBand>,
    selectedBandId: Int,
    enabled: Boolean,
    onSelectBand: (Int) -> Unit,
    onBandDrag: (bandId: Int, freqHz: Float, gainDb: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val curve = remember(bands) { FrequencyResponseMath.computePeqOnlyCurveDb(bands, 90) }
    val latestBands by rememberUpdatedState(bands)
    val latestSelected by rememberUpdatedState(selectedBandId)
    val latestOnSelect by rememberUpdatedState(onSelectBand)
    val latestOnDrag by rememberUpdatedState(onBandDrag)
    val accent = if (enabled) StudioColors.Violet else StudioColors.TextMuted

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.DialGlass)
            .border(1.2.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        var bestId = latestSelected
                        var bestDist = Float.MAX_VALUE
                        latestBands.forEach { b ->
                            val bx = FrequencyResponseMath.freqToX(b.freqHz, w)
                            val by = (1f - (b.gainDb + 15f) / 30f) * h
                            val d = (bx - start.x) * (bx - start.x) + (by - start.y) * (by - start.y)
                            if (d < bestDist) {
                                bestDist = d
                                bestId = b.id
                            }
                        }
                        latestOnSelect(bestId)
                    }
                ) { change, _ ->
                    change.consume()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val freq = FrequencyResponseMath.xToFreq(change.position.x.coerceIn(0f, w), w)
                    val normY = 1f - (change.position.y / h).coerceIn(0f, 1f)
                    val gain = ((normY * 30f - 15f).coerceIn(-15f, 15f) * 2f).roundToInt() / 2f
                    latestOnDrag(latestSelected, freq, gain)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val padY = 12.dp.toPx()
        val usableH = h - padY * 2
        val midY = padY + usableH / 2f

        for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
            val y = padY + (1f - (db + 15f) / 30f) * usableH
            drawLine(
                color = if (db == 0f) StudioColors.ScrewBrass.copy(alpha = 0.45f) else StudioColors.SurfaceStroke.copy(alpha = 0.3f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0f) 1.5f else 1f
            )
        }
        val path = Path()
        val fill = Path()
        curve.forEachIndexed { i, db ->
            val x = (i.toFloat() / (curve.size - 1)) * w
            val y = padY + (1f - ((db + 15f) / 30f).coerceIn(0f, 1f)) * usableH
            if (i == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, midY)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(w, midY)
        fill.close()
        drawPath(
            fill,
            brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(path, color = accent.copy(alpha = 0.3f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, color = accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        bands.forEach { b ->
            val x = FrequencyResponseMath.freqToX(b.freqHz, w)
            val y = padY + (1f - ((b.gainDb + 15f) / 30f).coerceIn(0f, 1f)) * usableH
            val isSel = b.id == selectedBandId
            val nodeColor = when {
                !b.enabled || !enabled -> StudioColors.TextMuted
                isSel -> StudioColors.Cyan
                else -> StudioColors.Violet
            }
            if (isSel) {
                drawCircle(nodeColor.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = Offset(x, y))
            }
            drawCircle(nodeColor, radius = if (isSel) 7.dp.toPx() else 5.dp.toPx(), center = Offset(x, y))
            drawCircle(StudioColors.Obsidian, radius = 2.5.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
fun AudioPipelineDiagram(
    preset: AudioPreset,
    masterEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val nodes = listOf(
        Triple("IN", true, StudioColors.Emerald),
        Triple("${preset.bandMode.bandCount}B EQ", masterEnabled, StudioColors.Cyan),
        Triple("PEQ", masterEnabled && preset.peqEnabled, StudioColors.Violet),
        Triple("BBS", masterEnabled && preset.bassBoostEnabled, StudioColors.Amber),
        Triple("3D", masterEnabled && preset.virtualizerEnabled, StudioColors.Violet),
        Triple("MBC", masterEnabled && preset.mbcEnabled, StudioColors.Amber),
        Triple("LIM", masterEnabled && preset.limiter.enabled, StudioColors.Emerald),
        Triple("OUT", true, StudioColors.Emerald)
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.DialGlass)
            .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        nodes.forEachIndexed { idx, (label, active, color) ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (active) color.copy(alpha = 0.16f) else StudioColors.SurfaceElevated)
                    .border(1.dp, if (active) color.copy(alpha = 0.8f) else StudioColors.SurfaceStroke, RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 8.sp,
                    fontFamily = StudioFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    color = if (active) color else StudioColors.TextMuted
                )
            }
            if (idx < nodes.lastIndex) {
                Text("›", color = if (active) StudioColors.ScrewBrass else StudioColors.TextMuted, fontSize = 10.sp)
            }
        }
    }
}
