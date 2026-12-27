package com.pulseeq.studio.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.R
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts
import kotlinx.coroutines.delay

/**
 * Custom photorealistic retro 80s/90s ZxPEQ emblem (transparent PNG).
 */
@Composable
fun ZxPeqLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    Image(
        painter = painterResource(id = R.drawable.zxpeq_logo),
        contentDescription = "ZxPEQ Logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

/**
 * Smooth centered startup splash showing the premium ZxPEQ retro hardware logo,
 * warm tungsten halo, spring scale-in, and engraved title fade-up.
 */
@Composable
fun ZxPeqSplashScreen(onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    var textVisible by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
        label = "logoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (textVisible) 1f else 0f,
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "textAlpha"
    )
    val textOffsetY by animateFloatAsState(
        targetValue = if (textVisible) 0f else 18f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "textSlide"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(220)
        textVisible = true
        delay(1250)
        onFinished()
    }

    val woodBrush = Brush.horizontalGradient(
        listOf(StudioColors.WoodDark, StudioColors.WoodMid, StudioColors.WoodDark)
    )

    Row(modifier = Modifier.fillMaxSize().background(StudioColors.Obsidian)) {
        Box(modifier = Modifier.width(6.dp).fillMaxHeight().background(woodBrush))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF4D3214).copy(alpha = 0.58f * logoAlpha),
                            StudioColors.Obsidian
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ZxPeqLogoBadge(
                    size = 186.dp,
                    modifier = Modifier
                        .scale(scale)
                        .alpha(logoAlpha)
                )
                Spacer(Modifier.height(14.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(textAlpha)
                        .offset(y = textOffsetY.dp)
                ) {
                    Text(
                        text = "ZxPEQ",
                        fontSize = 34.sp,
                        fontFamily = StudioFonts.Display,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 4.sp,
                        color = StudioColors.VuCream
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "RETRO AUDIO DSP CONSOLE",
                        fontSize = 9.sp,
                        fontFamily = StudioFonts.Engraved,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 2.0.sp,
                        color = StudioColors.Cyan
                    )
                }
            }
        }
        Box(modifier = Modifier.width(6.dp).fillMaxHeight().background(woodBrush))
    }
}
