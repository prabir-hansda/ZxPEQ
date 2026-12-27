package com.pulseeq.studio.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.BuildConfig
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.ManagedAppEntry
import com.pulseeq.studio.model.SessionMode
import com.pulseeq.studio.service.MediaMonitorService
import com.pulseeq.studio.ui.components.AudioPipelineDiagram
import com.pulseeq.studio.ui.components.StudioCard
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts

@Composable
fun SettingsScreen(
    preset: AudioPreset,
    settings: AudioSettings,
    activeSessions: Map<Int, String>,
    onUpdateSetting: ((AudioSettings) -> AudioSettings) -> Unit,
    onLoadInstalledApps: (Context) -> List<ManagedAppEntry>,
    onToggleManagedApp: (String) -> Unit,
    onExportBackupJson: () -> String,
    onImportBackupJson: (String) -> Boolean,
    onClearCache: () -> Unit,
    onFactoryReset: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    checkingUpdates: Boolean = false,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showPipeline by remember { mutableStateOf(false) }
    var showManagedApps by remember { mutableStateOf(false) }
    var managedApps by remember { mutableStateOf<List<ManagedAppEntry>>(emptyList()) }
    var showAdbHelper by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var backupText by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val listenerOk = remember { MediaMonitorService.isPermissionGranted(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Obsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("CONFIGURATION", fontSize = 10.sp, fontFamily = StudioFonts.Mono, letterSpacing = 1.6.sp, color = StudioColors.Cyan)
            Text("Audio Engine & Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StudioColors.TextPrimary)
        }

        // Audio Engine & Session Mode
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("AUDIO ENGINE & SESSION MODE")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SessionMode.entries.forEach { mode ->
                        val sel = settings.sessionMode == mode
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateSetting { it.copy(sessionMode = mode) } },
                            label = { Text(mode.label, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Cyan,
                                selectedLabelColor = StudioColors.Obsidian
                            )
                        )
                    }
                }
                Text(settings.sessionMode.description, fontSize = 11.sp, color = StudioColors.TextSecondary)
                if (activeSessions.isNotEmpty()) {
                    Text(
                        "Attached sessions: ${activeSessions.entries.joinToString { "${it.value} (#${it.key})" }}",
                        fontSize = 10.sp,
                        fontFamily = StudioFonts.Mono,
                        color = StudioColors.Emerald
                    )
                }

                SettingSwitch("Extended Dynamic Mode", "Full DynamicsProcessing headroom & loudness stage", settings.extendedDynamicMode) { v ->
                    onUpdateSetting { it.copy(extendedDynamicMode = v) }
                }
                SettingSwitch("Keep App Session", "Preserve active app audio session between tracks", settings.keepAppSession) { v ->
                    onUpdateSetting { it.copy(keepAppSession = v) }
                }
                SettingSwitch("Stabilize on Startup", "Auto-recover DSP session on track start", settings.autoSkipOnStartup) { v ->
                    onUpdateSetting { it.copy(autoSkipOnStartup = v) }
                }

                Text("Buffer Precision (Low-Frequency Accuracy)", fontSize = 12.sp, color = StudioColors.TextPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("10 ms", "15 ms", "25 ms").forEachIndexed { idx, lbl ->
                        val sel = settings.bufferPrecisionIndex == idx
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateSetting { it.copy(bufferPrecisionIndex = idx) } },
                            label = { Text(lbl, fontSize = 11.sp, fontFamily = StudioFonts.Mono) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Amber,
                                selectedLabelColor = StudioColors.Obsidian
                            )
                        )
                    }
                }

                OutlinedButton(onClick = { showPipeline = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("Inspect Audio Pipeline", color = StudioColors.Cyan, fontSize = 12.sp)
                }
            }
        }

        // App Recognition & Permissions
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("APPS & ADVANCED RECOGNITION")
                SettingActionRow(
                    title = "Managed Apps",
                    subtitle = if (settings.managedAppPackages.isEmpty()) "Processing all audio apps" else "${settings.managedAppPackages.size} selected apps",
                    onClick = {
                        managedApps = onLoadInstalledApps(context)
                        showManagedApps = true
                    }
                )
                SettingActionRow(
                    title = "Notification / Media Listener",
                    subtitle = if (listenerOk) "Connected (Spotify / YT Music / Radio ready)" else "Tap to grant Notification Access",
                    onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
                )
                SettingActionRow(
                    title = "Advanced Recognition (ADB / DUMP)",
                    subtitle = "Optional guide: copy grant/revoke ADB commands",
                    onClick = { showAdbHelper = true }
                )
            }
        }

        // Background & Reliability
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("RELIABILITY & BACKGROUND")
                SettingSwitch("Audio Service Always On", "Keep silent foreground service active", settings.serviceAlwaysOn) { v ->
                    onUpdateSetting { it.copy(serviceAlwaysOn = v) }
                }
                SettingSwitch("Automatic Audio Recovery", "Re-attach DSP if OS resets audio session", settings.autoRecovery) { v ->
                    onUpdateSetting { it.copy(autoRecovery = v) }
                }
                SettingSwitch("Run at Boot", "Start ZxPEQ automatically after restart", settings.runAtBoot) { v ->
                    onUpdateSetting { it.copy(runAtBoot = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Battery", fontSize = 11.sp, color = StudioColors.TextPrimary) }
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Overlays", fontSize = 11.sp, color = StudioColors.TextPrimary) }
                }
            }
        }

        // Interface & Integrations
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("INTERFACE & PLAYER BARS")
                SettingSwitch("Vertical Zoom EQ", "Taller fader travel for fine adjustments", settings.verticalZoomEq) { v ->
                    onUpdateSetting { it.copy(verticalZoomEq = v) }
                }
                SettingSwitch("Confirm Preset Change", "Ask confirmation before switching presets", settings.confirmPresetChange) { v ->
                    onUpdateSetting { it.copy(confirmPresetChange = v) }
                }
                SettingSwitch("Haptic Vibration Feedback", "Subtle tactile response on faders & toggles", settings.vibrateEffect) { v ->
                    onUpdateSetting { it.copy(vibrateEffect = v) }
                }
                SettingSwitch("Limit Vibrations", "Vibrate only at key detents (0 dB / toggles)", settings.limitVibrations) { v ->
                    onUpdateSetting { it.copy(limitVibrations = v) }
                }
                SettingSwitch("Spotify / Media Control Bar", "Show live mini player bar in EQ Studio", settings.showMediaBar) { v ->
                    onUpdateSetting { it.copy(showMediaBar = v) }
                }
                SettingSwitch("Hi-Res Radio Control Bar", "Show secondary radio/stream control bar", settings.showHiResRadioBar) { v ->
                    onUpdateSetting { it.copy(showHiResRadioBar = v) }
                }
            }
        }

        // Backup, Maintenance & About
        StudioCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("BACKUP, RESET & ABOUT")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            backupText = onExportBackupJson()
                            showBackup = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.Obsidian)
                    ) { Text("Backup & Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onClearCache, shape = RoundedCornerShape(12.dp)) {
                        Text("Clear Cache", fontSize = 12.sp, color = StudioColors.TextPrimary)
                    }
                }
                SettingActionRow(
                    title = if (checkingUpdates) "Checking GitHub..." else "Check for Updates",
                    subtitle = "Installed: v${BuildConfig.VERSION_NAME} · Auto-updates via GitHub Releases",
                    onClick = onCheckUpdates
                )
                SettingActionRow(
                    title = "About ZxPEQ & Developer",
                    subtitle = "ZxPEQ v${BuildConfig.VERSION_NAME} · Created & Developed by Prabir Hansda",
                    onClick = { showLicenses = true }
                )
                CreatorSocialRow(context = context)
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Factory Reset All Parameters", color = StudioColors.Coral, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showPipeline) {
        AlertDialog(
            onDismissRequest = { showPipeline = false },
            title = { Text("Active Audio Pipeline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AudioPipelineDiagram(preset = preset, masterEnabled = settings.eqMasterEnabled)
                    Text(
                        "Signal flows through Android's native 2-channel DynamicsProcessing chain: Input Trim/Balance → ${preset.bandMode.bandCount}-Band Pre-EQ → 3-Band MBC → 4-Band Post-EQ (PEQ) → Master Limiter, paired with BassBoost & 3D Virtualizer.",
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showPipeline = false }) { Text("Close") } }
        )
    }

    if (showManagedApps) {
        AlertDialog(
            onDismissRequest = { showManagedApps = false },
            title = { Text("Managed Audio Apps") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(managedApps, key = { it.packageName }) { appEntry ->
                        val checked = settings.managedAppPackages.isEmpty() || appEntry.packageName in settings.managedAppPackages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleManagedApp(appEntry.packageName) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleManagedApp(appEntry.packageName) })
                            Column {
                                Text(appEntry.appName, fontSize = 13.sp, color = StudioColors.TextPrimary)
                                Text(appEntry.packageName, fontSize = 10.sp, color = StudioColors.TextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManagedApps = false }) { Text("Done") } }
        )
    }

    if (showAdbHelper) {
        val grantCmd = "adb shell pm grant com.zxpeq.app android.permission.DUMP"
        val revokeCmd = "adb shell pm revoke com.zxpeq.app android.permission.DUMP"
        AlertDialog(
            onDismissRequest = { showAdbHelper = false },
            title = { Text("Advanced Recognition (ADB)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Optional: On some Android devices, granting DUMP lets App Session Mode detect audio sessions faster. You can also use WebADB from another device.",
                        fontSize = 12.sp,
                        color = StudioColors.TextSecondary
                    )
                    Text(grantCmd, fontSize = 10.sp, fontFamily = StudioFonts.Mono, color = StudioColors.Cyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            copyToClip(context, grantCmd)
                            onMessage("Grant command copied")
                        }) { Text("Copy Grant", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            copyToClip(context, revokeCmd)
                            onMessage("Revoke command copied")
                        }) { Text("Copy Revoke", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdbHelper = false }) { Text("Close") } }
        )
    }

    if (showBackup) {
        AlertDialog(
            onDismissRequest = { showBackup = false },
            title = { Text("Backup & Restore (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Copy this JSON to save your presets & device profiles, or paste a backup below to restore.", fontSize = 11.sp, color = StudioColors.TextSecondary)
                    OutlinedTextField(
                        value = backupText,
                        onValueChange = { backupText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = StudioFonts.Mono, fontSize = 10.sp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            copyToClip(context, backupText)
                            onMessage("Backup JSON copied to clipboard")
                        }) { Text("Copy", fontSize = 11.sp) }
                        Button(onClick = {
                            if (onImportBackupJson(backupText)) showBackup = false
                        }) { Text("Restore JSON", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBackup = false }) { Text("Close") } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Factory Reset?") },
            text = { Text("This deletes all custom presets and resets every EQ, PEQ, MBC, Limiter, and device profile back to default.") },
            confirmButton = {
                Button(
                    onClick = { onFactoryReset(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Coral)
                ) { Text("Reset All") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = StudioColors.SurfaceCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.pulseeq.studio.ui.components.ZxPeqLogoBadge(size = 44.dp)
                    Column {
                        Text("ZxPEQ", fontFamily = StudioFonts.Display, fontWeight = FontWeight.Normal, fontSize = 20.sp, color = StudioColors.VuCream)
                        Text("v${BuildConfig.VERSION_NAME} · Retro Audio DSP", fontSize = 11.sp, fontFamily = StudioFonts.Mono, color = StudioColors.Cyan)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioColors.DialGlass)
                            .border(1.dp, StudioColors.ScrewBrass.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            "CREATOR & DEVELOPER",
                            fontSize = 9.sp,
                            fontFamily = StudioFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = StudioColors.ScrewBrass
                        )
                        Text(
                            "Prabir Hansda",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioColors.VuCream
                        )
                        Text(
                            "Designed & crafted with vintage Hi-Fi passion.",
                            fontSize = 11.sp,
                            color = StudioColors.TextSecondary
                        )
                    }

                    CreatorSocialRow(context = context)

                    Text(
                        "Built with Jetpack Compose, Material 3, AndroidX, and Android framework audiofx APIs.\n• Universal media auto-detect\n• Zero ads & zero trackers\n• All DSP features unlocked locally",
                        fontSize = 11.sp,
                        color = StudioColors.TextSecondary
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("CLOSE", color = StudioColors.Cyan) } }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontFamily = StudioFonts.Mono,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = StudioColors.Cyan
    )
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = StudioColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioColors.Obsidian,
                checkedTrackColor = StudioColors.Cyan,
                uncheckedTrackColor = StudioColors.SurfaceElevated
            )
        )
    }
}

@Composable
private fun SettingActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioColors.SurfaceElevated)
            .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StudioColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = StudioColors.TextMuted)
        }
        Spacer(Modifier.width(8.dp))
        Text("›", fontSize = 18.sp, color = StudioColors.TextSecondary)
    }
}

private fun copyToClip(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ZxPEQ", text))
}

@Composable
private fun CreatorSocialRow(context: Context) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // GitHub Button
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1F2328))
                .border(1.dp, Color(0xFF6E7681).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .clickable {
                    openExternalUrl(context, "https://github.com/prabir-hansda")
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = GitHubIcon,
                contentDescription = "GitHub",
                tint = Color(0xFFF0F6FC),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "GitHub",
                fontSize = 12.sp,
                fontFamily = StudioFonts.Mono,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF0F6FC)
            )
        }

        // PayPal Button
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF003087))
                .border(1.dp, Color(0xFF0079C1), RoundedCornerShape(10.dp))
                .clickable {
                    openExternalUrl(context, "https://paypal.me/PRABIRHANSDA")
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            PayPalLogoMark(modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = "PayPal",
                fontSize = 12.sp,
                fontFamily = StudioFonts.Mono,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFFFFF)
            )
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private val GitHubIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHub",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = androidx.compose.ui.graphics.SolidColor(Color.White)) {
            // Standard GitHub Octocat mark path
            moveTo(12f, 2f)
            curveTo(6.477f, 2f, 2f, 6.484f, 2f, 12.017f)
            curveTo(2f, 16.442f, 4.865f, 20.197f, 8.839f, 21.521f)
            curveTo(9.339f, 21.612f, 9.521f, 21.304f, 9.521f, 21.038f)
            curveTo(9.521f, 20.801f, 9.512f, 20.174f, 9.508f, 19.342f)
            curveTo(6.726f, 19.947f, 6.139f, 17.999f, 6.139f, 17.999f)
            curveTo(5.684f, 16.842f, 5.029f, 16.535f, 5.029f, 16.535f)
            curveTo(4.121f, 15.915f, 5.098f, 15.927f, 5.098f, 15.927f)
            curveTo(6.101f, 15.998f, 6.629f, 16.959f, 6.629f, 16.959f)
            curveTo(7.521f, 18.489f, 8.97f, 18.047f, 9.54f, 17.791f)
            curveTo(9.631f, 17.145f, 9.889f, 16.704f, 10.175f, 16.454f)
            curveTo(7.954f, 16.201f, 5.62f, 15.342f, 5.62f, 11.503f)
            curveTo(5.62f, 10.409f, 6.01f, 9.515f, 6.649f, 8.814f)
            curveTo(6.546f, 8.561f, 6.203f, 7.543f, 6.747f, 6.165f)
            curveTo(6.747f, 6.165f, 7.586f, 5.896f, 9.497f, 7.193f)
            curveTo(10.295f, 6.971f, 11.15f, 6.86f, 12f, 6.856f)
            curveTo(12.85f, 6.86f, 13.705f, 6.971f, 14.505f, 7.193f)
            curveTo(16.414f, 5.896f, 17.251f, 6.165f, 17.251f, 6.165f)
            curveTo(17.797f, 7.543f, 17.454f, 8.561f, 17.351f, 8.814f)
            curveTo(17.992f, 9.515f, 18.379f, 10.409f, 18.379f, 11.503f)
            curveTo(18.379f, 15.352f, 16.041f, 16.198f, 13.813f, 16.446f)
            curveTo(14.172f, 16.755f, 14.492f, 17.367f, 14.492f, 18.303f)
            curveTo(14.492f, 19.644f, 14.48f, 20.726f, 14.48f, 21.038f)
            curveTo(14.48f, 21.307f, 14.66f, 21.617f, 15.167f, 21.52f)
            curveTo(19.138f, 20.193f, 22f, 16.44f, 22f, 12.017f)
            curveTo(22f, 6.484f, 17.522f, 2f, 12f, 2f)
            close()
        }
    }.build()
}

@Composable
private fun PayPalLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Back light-blue P
        val backP = Path().apply {
            moveTo(w * 0.36f, h * 0.24f)
            lineTo(w * 0.72f, h * 0.24f)
            cubicTo(w * 0.88f, h * 0.24f, w * 0.92f, h * 0.38f, w * 0.86f, h * 0.52f)
            cubicTo(w * 0.81f, h * 0.65f, w * 0.69f, h * 0.69f, w * 0.55f, h * 0.69f)
            lineTo(w * 0.44f, h * 0.69f)
            lineTo(w * 0.38f, h * 0.93f)
            lineTo(w * 0.22f, h * 0.93f)
            close()
        }
        drawPath(backP, Color(0xFF00A8E8))
        // Front white P
        val frontP = Path().apply {
            moveTo(w * 0.24f, h * 0.08f)
            lineTo(w * 0.62f, h * 0.08f)
            cubicTo(w * 0.80f, h * 0.08f, w * 0.84f, h * 0.22f, w * 0.78f, h * 0.38f)
            cubicTo(w * 0.72f, h * 0.52f, w * 0.59f, h * 0.56f, w * 0.44f, h * 0.56f)
            lineTo(w * 0.32f, h * 0.56f)
            lineTo(w * 0.26f, h * 0.82f)
            lineTo(w * 0.10f, h * 0.82f)
            close()
        }
        drawPath(frontP, Color(0xFFFFFFFF))
    }
}
