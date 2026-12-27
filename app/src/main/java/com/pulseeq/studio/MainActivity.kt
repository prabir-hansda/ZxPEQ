package com.pulseeq.studio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulseeq.studio.data.UpdateChecker
import com.pulseeq.studio.data.UpdateDownloadState
import com.pulseeq.studio.service.EqualizerService
import com.pulseeq.studio.ui.MainViewModel
import com.pulseeq.studio.ui.components.ZxPeqSplashScreen
import com.pulseeq.studio.ui.screens.DynamicsScreen
import com.pulseeq.studio.ui.screens.EqStudioScreen
import com.pulseeq.studio.ui.screens.OnboardingScreen
import com.pulseeq.studio.ui.screens.PresetsDevicesScreen
import com.pulseeq.studio.ui.screens.SettingsScreen
import com.pulseeq.studio.ui.theme.PulseEqTheme
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts

class MainActivity : ComponentActivity() {

    private var activeViewModel: MainViewModel? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true &&
            PulseEqApp.instance.isUiVisible &&
            PulseEqApp.instance.settings.value.eqMasterEnabled
        ) {
            PulseEqApp.instance.levelMeter.start(0)
        }
    }

    override fun onStart() {
        super.onStart()
        val app = PulseEqApp.instance
        app.isUiVisible = true
        if (app.settings.value.eqMasterEnabled &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            app.levelMeter.start(0)
        }
    }

    override fun onResume() {
        super.onResume()
        activeViewModel?.resumePendingInstallIfAllowed(this)
    }

    override fun onStop() {
        PulseEqApp.instance.isUiVisible = false
        // Pause Visualizer in background to eliminate AudioFlinger & Bluetooth capture jitter
        PulseEqApp.instance.levelMeter.stop()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (perms.isNotEmpty()) {
            runCatching { permissionLauncher.launch(perms.toTypedArray()) }
        }

        val initSettings = PulseEqApp.instance.settings.value
        if (initSettings.onboardingDone && initSettings.eqMasterEnabled) {
            EqualizerService.start(this)
        }

        setContent {
            PulseEqTheme {
                val vm: MainViewModel = viewModel()
                val context = LocalContext.current
                val settings by vm.settings.collectAsState()
                val preset by vm.workingPreset.collectAsState()
                val customPresets by vm.customPresets.collectAsState()
                val devices by vm.devices.collectAsState()
                val activeDeviceId by vm.activeDeviceId.collectAsState()
                val nowPlaying by vm.nowPlaying.collectAsState()
                val isAnyAudioPlaying by vm.isAnyAudioPlaying.collectAsState()
                val musicVuLevel by vm.musicVuLevel.collectAsState()
                val isLiveVuActive by vm.isLiveVuActive.collectAsState()
                val dspStatus by vm.dspStatus.collectAsState()
                val activeSessions by vm.activeSessions.collectAsState()
                val toast by vm.toastMessage.collectAsState()
                val availableUpdate by vm.availableUpdate.collectAsState()
                val updateDownloadState by vm.updateDownloadState.collectAsState()
                val checkingUpdate by vm.checkingUpdate.collectAsState()
                LaunchedEffect(vm) { activeViewModel = vm }
                val snackbarHostState = remember { SnackbarHostState() }
                var showSplash by remember { androidx.compose.runtime.mutableStateOf(true) }
                var currentTab by remember { mutableIntStateOf(0) }
                var navSwipeAccum by remember { mutableFloatStateOf(0f) }

                LaunchedEffect(Unit) {
                    vm.checkForUpdates(manual = false)
                }
                val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
                var systemVolumeLevel by remember {
                    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    mutableFloatStateOf(cur.toFloat() / max.toFloat())
                }
                DisposableEffect(audioManager) {
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(ctx: Context?, intent: Intent?) {
                            runCatching {
                                val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                systemVolumeLevel = cur.toFloat() / max.toFloat()
                            }
                        }
                    }
                    val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                        } else {
                            context.registerReceiver(receiver, filter)
                        }
                    }
                    onDispose { runCatching { context.unregisterReceiver(receiver) } }
                }

                LaunchedEffect(toast) {
                    toast?.let {
                        snackbarHostState.showSnackbar(it)
                        vm.consumeMessage()
                    }
                }

                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 480),
                    label = "splashCrossfade"
                ) { splashing ->
                if (splashing) {
                    ZxPeqSplashScreen(onFinished = { showSplash = false })
                } else if (!settings.onboardingDone) {
                    OnboardingScreen(onFinish = { vm.completeOnboarding(context) })
                } else {
                    val activeDevice = devices.firstOrNull { it.id == activeDeviceId } ?: devices.firstOrNull()
                    val woodBrush = Brush.horizontalGradient(
                        listOf(StudioColors.WoodDark, StudioColors.WoodMid, StudioColors.WoodDark)
                    )
                    Row(modifier = Modifier.fillMaxSize().background(StudioColors.Obsidian)) {
                        // Left Walnut Wood Cheek Panel
                        Box(modifier = Modifier.width(6.dp).fillMaxHeight().background(woodBrush))

                        Scaffold(
                            modifier = Modifier.weight(1f),
                            containerColor = StudioColors.Obsidian,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                CompactRetroBottomBar(
                                    currentTab = currentTab,
                                    onSelectTab = { idx ->
                                        currentTab = idx
                                        vm.triggerHaptic(context, true)
                                    },
                                    onSwipeLeft = {
                                        if (currentTab < 3) {
                                            currentTab++
                                            vm.triggerHaptic(context, true)
                                        }
                                    },
                                    onSwipeRight = {
                                        if (currentTab > 0) {
                                            currentTab--
                                            vm.triggerHaptic(context, true)
                                        }
                                    }
                                )
                            }
                        ) { innerPadding ->
                            Box(modifier = Modifier.padding(innerPadding)) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        val dir = if (targetState > initialState) 1 else -1
                                        (slideInHorizontally(tween(260)) { w -> dir * w / 3 } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(220)) { w -> -dir * w / 4 } + fadeOut(tween(180)))
                                    },
                                    label = "tabTransition"
                                ) { tab ->
                                    when (tab) {
                                        0 -> EqStudioScreen(
                                            preset = preset,
                                            settings = settings,
                                            dspStatus = dspStatus,
                                            activeDevice = activeDevice,
                                            nowPlaying = nowPlaying,
                                            isAnyAudioPlaying = isAnyAudioPlaying,
                                            systemVolumeLevel = systemVolumeLevel,
                                            musicVuLevel = musicVuLevel,
                                            isLiveVuActive = isLiveVuActive,
                                            onSetSystemVolume = { level ->
                                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                val target = kotlin.math.round(level.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                                systemVolumeLevel = target.toFloat() / max.toFloat()
                                            },
                                            onToggleMaster = vm::toggleMasterEnabled,
                                            onSetBandMode = vm::setBandMode,
                                            onSetBandGain = vm::setBandGain,
                                            onFlatEq = vm::flatEq,
                                            onSetInputGain = vm::setInputGain,
                                            onSetDryWet = vm::setDryWetMix,
                                            onToggleBassBoost = { vm.setBassBoost(enabled = !preset.bassBoostEnabled) },
                                            onSetBassStrength = { vm.setBassBoost(strength = it) },
                                            onToggleVirtualizer = { vm.setVirtualizer(enabled = !preset.virtualizerEnabled) },
                                            onSetVirtualizerStrength = { vm.setVirtualizer(strength = it) },
                                            onToggleZoom = { vm.updateSetting { it.copy(verticalZoomEq = !it.verticalZoomEq) } },
                                            onToggleExpand = { vm.updateSetting { it.copy(eqExpanded = !it.eqExpanded) } },
                                            onOpenPresets = { currentTab = 2 },
                                            onMediaCmd = { cmd -> vm.mediaCommand(context, cmd) },
                                            onSeek = vm::seekTo,
                                            onSwitchPlayer = vm::cycleActivePlayer,
                                            onOpenPlayerApp = { vm.openSourceApp(context, nowPlaying.packageName) },
                                            onHaptic = { sig -> vm.triggerHaptic(context, sig) }
                                        )

                                        1 -> DynamicsScreen(
                                            preset = preset,
                                            settings = settings,
                                            mbcPresets = vm.mbcPresets,
                                            onSetPeqEnabled = vm::setPeqEnabled,
                                            onUpdatePeqBand = vm::updatePeqBand,
                                            onSetBassBoost = vm::setBassBoost,
                                            onSetVirtualizer = vm::setVirtualizer,
                                            onSetMbcEnabled = vm::setMbcEnabled,
                                            onApplyMbcPreset = vm::applyMbcPreset,
                                            onUpdateMbcBand = vm::updateMbcBand,
                                            onSetMbcCrossover = vm::setMbcCrossover,
                                            onUpdateLimiter = vm::updateLimiter,
                                            onSetVolumeGain = vm::setVolumeGain,
                                            onSetBalance = vm::setBalance,
                                            onToggleVolumePlugin = { en -> vm.updateSetting { it.copy(volumePluginEnabled = en) } }
                                        )

                                        2 -> PresetsDevicesScreen(
                                            workingPreset = preset,
                                            builtInPresets = vm.builtInPresets,
                                            customPresets = customPresets,
                                            devices = devices,
                                            settings = settings,
                                            onSelectPreset = vm::selectPreset,
                                            onSaveNew = vm::saveNewPreset,
                                            onOverwrite = vm::overwritePreset,
                                            onRename = vm::renamePreset,
                                            onDelete = vm::deletePreset,
                                            onMoveCustom = vm::moveCustomPreset,
                                            onSharePreset = { vm.sharePresetToClipboard(context, it) },
                                            onPasteImport = { vm.importPresetFromClipboard(context) },
                                            onUpdateDevice = vm::updateDevice,
                                            onAddDevice = vm::addManualDevice
                                        )

                                        3 -> SettingsScreen(
                                            preset = preset,
                                            settings = settings,
                                            activeSessions = activeSessions,
                                            onUpdateSetting = vm::updateSetting,
                                            onLoadInstalledApps = vm::loadInstalledAudioApps,
                                            onToggleManagedApp = vm::toggleManagedApp,
                                            onExportBackupJson = vm::exportBackupJson,
                                            onImportBackupJson = vm::importBackupJson,
                                            onClearCache = { vm.clearCache(context) },
                                            onFactoryReset = vm::factoryReset,
                                            onCheckUpdates = { vm.checkForUpdates(manual = true) },
                                            checkingUpdates = checkingUpdate,
                                            onMessage = vm::showMessage
                                        )
                                    }
                                }
                            }
                        }

                        // Right Walnut Wood Cheek Panel
                        Box(modifier = Modifier.width(6.dp).fillMaxHeight().background(woodBrush))
                    }
                }
                }

                // Retro Hi-Fi GitHub Auto-Update Popup (In-App Download & Install)
                availableUpdate?.let { upd ->
                    val dlState = updateDownloadState
                    val isDownloading = dlState is UpdateDownloadState.Downloading
                    val sizeLabel = UpdateChecker.formatBytes(upd.fileSizeBytes)
                    val openInBrowser: () -> Unit = {
                        runCatching {
                            val i = Intent(Intent.ACTION_VIEW, Uri.parse(upd.downloadUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(i)
                        }
                    }

                    AlertDialog(
                        onDismissRequest = {
                            if (!isDownloading) vm.dismissUpdate()
                        },
                        containerColor = StudioColors.SurfaceCard,
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                com.pulseeq.studio.ui.components.ZxPeqLogoBadge(size = 42.dp)
                                Column {
                                    Text(
                                        text = when (dlState) {
                                            is UpdateDownloadState.Downloading -> "DOWNLOADING UPDATE"
                                            is UpdateDownloadState.ReadyToInstall -> "READY TO INSTALL"
                                            is UpdateDownloadState.Error -> "DOWNLOAD ERROR"
                                            UpdateDownloadState.Idle -> "UPDATE AVAILABLE"
                                        },
                                        fontSize = 11.sp,
                                        fontFamily = StudioFonts.Mono,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                        color = if (dlState is UpdateDownloadState.Error) StudioColors.Coral else StudioColors.Emerald
                                    )
                                    Text(
                                        "ZxPEQ ${upd.latestVersion}",
                                        fontSize = 18.sp,
                                        fontFamily = StudioFonts.Mono,
                                        fontWeight = FontWeight.Bold,
                                        color = StudioColors.VuCream
                                    )
                                }
                            }
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = buildString {
                                        append("${upd.currentVersion}  →  ${upd.latestVersion}")
                                        if (sizeLabel.isNotEmpty()) append("  ·  $sizeLabel")
                                    },
                                    fontSize = 11.sp,
                                    fontFamily = StudioFonts.Mono,
                                    color = StudioColors.Cyan
                                )

                                when (dlState) {
                                    is UpdateDownloadState.Downloading -> {
                                        val pctText = if (dlState.progress >= 0f) {
                                            "${(dlState.progress * 100f).toInt()}%"
                                        } else {
                                            "..."
                                        }
                                        val dlText = buildString {
                                            append(UpdateChecker.formatBytes(dlState.downloadedBytes).ifEmpty { "0 KB" })
                                            if (dlState.totalBytes > 0L) {
                                                append(" / ${UpdateChecker.formatBytes(dlState.totalBytes)}")
                                            }
                                            append("  ·  $pctText")
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(StudioColors.DialGlass)
                                                .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (dlState.progress >= 0f) {
                                                LinearProgressIndicator(
                                                    progress = { dlState.progress },
                                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                                    color = StudioColors.Cyan,
                                                    trackColor = StudioColors.SurfaceStroke
                                                )
                                            } else {
                                                LinearProgressIndicator(
                                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                                    color = StudioColors.Cyan,
                                                    trackColor = StudioColors.SurfaceStroke
                                                )
                                            }
                                            Text(
                                                text = dlText,
                                                fontSize = 11.sp,
                                                fontFamily = StudioFonts.Mono,
                                                color = StudioColors.VuCream
                                            )
                                        }
                                    }

                                    is UpdateDownloadState.ReadyToInstall -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(StudioColors.DialGlass)
                                                .border(1.dp, StudioColors.Emerald.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = if (dlState.awaitingPermission) {
                                                    "Download complete! Allow \"Install unknown apps\" for ZxPEQ and tap Install."
                                                } else {
                                                    "Download complete! Tap INSTALL NOW to update ZxPEQ."
                                                },
                                                fontSize = 12.sp,
                                                color = StudioColors.TextSecondary
                                            )
                                        }
                                    }

                                    is UpdateDownloadState.Error -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(StudioColors.DialGlass)
                                                .border(1.dp, StudioColors.Coral.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = dlState.message,
                                                fontSize = 12.sp,
                                                color = StudioColors.VuCream
                                            )
                                        }
                                    }

                                    UpdateDownloadState.Idle -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(StudioColors.DialGlass)
                                                .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(8.dp))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = upd.releaseNotes.take(400),
                                                fontSize = 12.sp,
                                                color = StudioColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            when (dlState) {
                                is UpdateDownloadState.Downloading -> {
                                    Button(
                                        onClick = { vm.cancelUpdateDownload() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.SurfaceStroke,
                                            contentColor = StudioColors.VuCream
                                        )
                                    ) {
                                        Text("CANCEL", fontFamily = StudioFonts.Mono, fontWeight = FontWeight.Bold)
                                    }
                                }
                                is UpdateDownloadState.ReadyToInstall -> {
                                    Button(
                                        onClick = { vm.installDownloadedUpdate(context) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.Emerald,
                                            contentColor = StudioColors.Obsidian
                                        )
                                    ) {
                                        Text("INSTALL NOW", fontFamily = StudioFonts.Mono, fontWeight = FontWeight.Bold)
                                    }
                                }
                                is UpdateDownloadState.Error -> {
                                    Button(
                                        onClick = { vm.startInAppUpdate(context) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.Cyan,
                                            contentColor = StudioColors.Obsidian
                                        )
                                    ) {
                                        Text("RETRY", fontFamily = StudioFonts.Mono, fontWeight = FontWeight.Bold)
                                    }
                                }
                                UpdateDownloadState.Idle -> {
                                    Button(
                                        onClick = { vm.startInAppUpdate(context) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.Cyan,
                                            contentColor = StudioColors.Obsidian
                                        )
                                    ) {
                                        Text("UPDATE NOW", fontFamily = StudioFonts.Mono, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        },
                        dismissButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (dlState is UpdateDownloadState.Error) {
                                    TextButton(onClick = openInBrowser) {
                                        Text("BROWSER", fontFamily = StudioFonts.Mono, color = StudioColors.TextMuted)
                                    }
                                }
                                if (!isDownloading) {
                                    TextButton(onClick = { vm.dismissUpdate() }) {
                                        Text("LATER", fontFamily = StudioFonts.Mono, color = StudioColors.TextSecondary)
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactRetroBottomBar(
    currentTab: Int,
    onSelectTab: (Int) -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
) {
    val navItems = remember {
        listOf(
            Triple("EQ", Icons.Rounded.Equalizer, 0),
            Triple("RACK", Icons.Rounded.Tune, 1),
            Triple("TAPES", Icons.Rounded.LibraryMusic, 2),
            Triple("SETUP", Icons.Rounded.Settings, 3)
        )
    }
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF231C16), StudioColors.NavBar))
            )
            .pointerInput(currentTab) {
                detectHorizontalDragGestures(
                    onDragStart = { swipeAccum = 0f },
                    onDragEnd = {
                        if (swipeAccum < -70f) onSwipeLeft()
                        else if (swipeAccum > 70f) onSwipeRight()
                        swipeAccum = 0f
                    }
                ) { _, amt -> swipeAccum += amt }
            }
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = StudioColors.ScrewBrass.copy(alpha = 0.45f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { (label, icon, idx) ->
                val selected = currentTab == idx
                val pillColor by animateColorAsState(
                    if (selected) StudioColors.Cyan else Color.Transparent,
                    label = "pill$idx"
                )
                val iconColor by animateColorAsState(
                    if (selected) StudioColors.Obsidian else StudioColors.TextMuted,
                    label = "icon$idx"
                )
                val textColor by animateColorAsState(
                    if (selected) StudioColors.Cyan else StudioColors.TextMuted,
                    label = "txt$idx"
                )
                val itemScale by animateFloatAsState(
                    if (selected) 1.0f else 0.94f,
                    spring(stiffness = Spring.StiffnessMedium),
                    label = "scl$idx"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .scale(itemScale)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(idx) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(25.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(pillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        fontFamily = StudioFonts.Mono,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

