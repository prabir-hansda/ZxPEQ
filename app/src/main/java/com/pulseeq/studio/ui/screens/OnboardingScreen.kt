package com.pulseeq.studio.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1420), StudioColors.Obsidian)
                )
            )
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Spacer(Modifier.height(36.dp))
            com.pulseeq.studio.ui.components.ZxPeqLogoBadge(size = 86.dp)
            Spacer(Modifier.height(22.dp))
            Text(
                text = "ZxPEQ",
                fontSize = 32.sp,
                fontFamily = StudioFonts.Display,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Normal,
                color = StudioColors.VuCream
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A redesigned, zero-ad, studio-grade Android audio engine featuring 5–21 band Graphic EQ, 4-band Parametric EQ, 3-band Multiband Compressor, Limiter, 3D Surround, Bass Boost, and smart per-device auto-switching.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = StudioColors.TextSecondary
            )

            Spacer(Modifier.height(28.dp))
            FeatureBullet(
                icon = Icons.Rounded.Headphones,
                color = StudioColors.Cyan,
                title = "Automatic Device Profiles",
                desc = "Detects Speaker, Wired, Bluetooth, and USB DAC — instantly applies your linked preset."
            )
            Spacer(Modifier.height(14.dp))
            FeatureBullet(
                icon = Icons.Rounded.AutoAwesome,
                color = StudioColors.Amber,
                title = "Full Dynamics Rack — 100% Unlocked",
                desc = "No ads, no subscriptions. Pre-EQ, PEQ Ultracurve, MBC with XO1/XO2, Limiter & L/R Balance."
            )
            Spacer(Modifier.height(14.dp))
            FeatureBullet(
                icon = Icons.Rounded.NotificationsActive,
                color = StudioColors.Emerald,
                title = "Silent Persistent Engine",
                desc = "Runs reliably in the background with optional Notification Listener for Spotify & YT Music."
            )

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(16.dp), tint = StudioColors.Cyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Media Access", fontSize = 11.sp, color = StudioColors.TextPrimary)
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, null, modifier = Modifier.size(16.dp), tint = StudioColors.Amber)
                    Spacer(Modifier.width(6.dp))
                    Text("Unrestricted", fontSize = 11.sp, color = StudioColors.TextPrimary)
                }
            }
        }

        Button(
            onClick = onFinish,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.Cyan,
                contentColor = StudioColors.Obsidian
            )
        ) {
            Text("Launch ZxPEQ", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeatureBullet(icon: ImageVector, color: Color, title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.SurfaceCard)
            .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = StudioColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}
