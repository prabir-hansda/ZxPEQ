package com.pulseeq.studio.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseeq.studio.PulseEqApp
import com.pulseeq.studio.data.AppUpdateInfo
import com.pulseeq.studio.data.InstallLaunchResult
import com.pulseeq.studio.data.UpdateChecker
import com.pulseeq.studio.data.UpdateDownloadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import com.pulseeq.studio.dsp.DspEngineStatus
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.BuiltInPresets
import com.pulseeq.studio.model.DeviceKind
import com.pulseeq.studio.model.DeviceProfile
import com.pulseeq.studio.model.EqBandMode
import com.pulseeq.studio.model.LimiterConfig
import com.pulseeq.studio.model.ManagedAppEntry
import com.pulseeq.studio.model.MbcBandConfig
import com.pulseeq.studio.model.MbcPreset
import com.pulseeq.studio.model.MediaTrackInfo
import com.pulseeq.studio.model.PeqBand
import com.pulseeq.studio.model.SessionMode
import com.pulseeq.studio.model.resampleGains
import com.pulseeq.studio.service.EqualizerService
import com.pulseeq.studio.service.MediaMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel : ViewModel() {
    private val app = PulseEqApp.instance

    val settings: StateFlow<AudioSettings> = app.settings
    val workingPreset: StateFlow<AudioPreset> = app.workingPreset
    val customPresets: StateFlow<List<AudioPreset>> = app.customPresets
    val devices: StateFlow<List<DeviceProfile>> = app.devices
    val activeDeviceId: StateFlow<String> = app.activeDeviceId
    val nowPlaying: StateFlow<MediaTrackInfo> = app.nowPlaying
    val isAnyAudioPlaying: StateFlow<Boolean> = app.isAnyAudioPlaying
    val musicVuLevel: StateFlow<Float> = app.levelMeter.musicLevel
    val isLiveVuActive: StateFlow<Boolean> = app.levelMeter.isLive
    val dspStatus: StateFlow<DspEngineStatus> = app.dspEngine.status
    val activeSessions: StateFlow<Map<Int, String>> = app.activeAudioSessions

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private var downloadJob: Job? = null
    private var pendingInstallFile: File? = null

    val builtInPresets: List<AudioPreset> = BuiltInPresets.all
    val mbcPresets: List<MbcPreset> = BuiltInPresets.mbcPresets

    fun checkForUpdates(manual: Boolean = false) {
        if (_checkingUpdate.value) return
        _checkingUpdate.value = true
        viewModelScope.launch {
            val res = UpdateChecker.checkForUpdate()
            _checkingUpdate.value = false
            res.onSuccess { info ->
                if (info != null) {
                    _availableUpdate.value = info
                } else if (manual) {
                    showMessage("ZxPEQ is up to date!")
                }
            }.onFailure {
                if (manual) showMessage("Could not reach GitHub. Check internet.")
            }
        }
    }

    fun dismissUpdate() {
        downloadJob?.cancel()
        downloadJob = null
        pendingInstallFile = null
        _updateDownloadState.value = UpdateDownloadState.Idle
        _availableUpdate.value = null
    }

    fun startInAppUpdate(context: Context) {
        val info = _availableUpdate.value ?: return
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return
        if (!info.downloadUrl.endsWith(".apk", ignoreCase = true) && !info.downloadUrl.contains("/releases/download/")) {
            _updateDownloadState.value = UpdateDownloadState.Error("Direct APK not found in release. Use Browser.")
            return
        }
        downloadJob?.cancel()
        _updateDownloadState.value = UpdateDownloadState.Downloading(0f, 0L, info.fileSizeBytes)
        val appCtx = context.applicationContext
        downloadJob = viewModelScope.launch {
            val result = UpdateChecker.downloadApk(appCtx, info) { downloaded, total ->
                val pct = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                _updateDownloadState.value = UpdateDownloadState.Downloading(pct, downloaded, total)
            }
            result.onSuccess { file ->
                val launchRes = UpdateChecker.launchInstaller(context, file)
                when (launchRes) {
                    InstallLaunchResult.STARTED -> {
                        pendingInstallFile = null
                        _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file, awaitingPermission = false)
                        showMessage("Opening ZxPEQ installer...")
                    }
                    InstallLaunchResult.NEEDS_PERMISSION -> {
                        pendingInstallFile = file
                        _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file, awaitingPermission = true)
                        showMessage("Allow \"Install unknown apps\" for ZxPEQ to finish update")
                    }
                    InstallLaunchResult.FAILED -> {
                        _updateDownloadState.value = UpdateDownloadState.Error("Could not launch installer. Try Browser.")
                    }
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) {
                    _updateDownloadState.value = UpdateDownloadState.Idle
                } else {
                    _updateDownloadState.value = UpdateDownloadState.Error(err.message ?: "Download failed")
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    fun installDownloadedUpdate(context: Context) {
        val state = _updateDownloadState.value
        val file = (state as? UpdateDownloadState.ReadyToInstall)?.file ?: pendingInstallFile ?: return
        when (UpdateChecker.launchInstaller(context, file)) {
            InstallLaunchResult.STARTED -> {
                pendingInstallFile = null
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file, awaitingPermission = false)
            }
            InstallLaunchResult.NEEDS_PERMISSION -> {
                pendingInstallFile = file
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file, awaitingPermission = true)
                showMessage("Enable \"Allow from this source\" for ZxPEQ")
            }
            InstallLaunchResult.FAILED -> {
                _updateDownloadState.value = UpdateDownloadState.Error("Could not launch installer. Try Browser.")
            }
        }
    }

    fun resumePendingInstallIfAllowed(context: Context) {
        val file = pendingInstallFile ?: return
        if (file.exists() && context.packageManager.canRequestPackageInstalls()) {
            pendingInstallFile = null
            val res = UpdateChecker.launchInstaller(context, file)
            if (res == InstallLaunchResult.STARTED) {
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file, awaitingPermission = false)
            }
        }
    }

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun consumeMessage() {
        _toastMessage.value = null
    }

    fun completeOnboarding(context: Context) {
        app.updateSettings { it.copy(onboardingDone = true) }
        EqualizerService.start(context)
    }

    fun toggleMasterEnabled() {
        app.updateSettings { it.copy(eqMasterEnabled = !it.eqMasterEnabled) }
    }

    fun setBandMode(mode: EqBandMode) {
        app.updateWorkingPreset { p ->
            val resampled = resampleGains(p.bandMode.frequencies, p.bandGainsDb, mode.frequencies)
            p.copy(bandMode = mode, bandGainsDb = resampled)
        }
        showMessage("Switched to ${mode.label}")
    }

    fun setBandGain(index: Int, gainDb: Float) {
        app.setBandGainFast(index, gainDb)
    }

    fun flatEq() {
        app.updateWorkingPreset { p ->
            p.copy(bandGainsDb = List(p.bandMode.bandCount) { 0f }, inputGainDb = 0f)
        }
        showMessage("EQ flattened to 0 dB")
    }

    fun setInputGain(db: Float) = app.setPreampFast(db)
    fun setDryWetMix(mix: Float) = app.updateWorkingPreset { it.copy(dryWetMix = mix.coerceIn(0f, 1f)) }
    fun setPeqEnabled(enabled: Boolean) = app.updateWorkingPreset { it.copy(peqEnabled = enabled) }

    fun updatePeqBand(bandId: Int, transform: (PeqBand) -> PeqBand) {
        app.updateWorkingPreset { p ->
            p.copy(peqBands = p.peqBands.map { if (it.id == bandId) transform(it) else it })
        }
    }

    fun setBassBoost(enabled: Boolean? = null, strength: Float? = null) = app.setBassFast(enabled, strength)

    fun setVirtualizer(enabled: Boolean? = null, strength: Float? = null) = app.setVirtualizerFast(enabled, strength)

    fun setMbcEnabled(enabled: Boolean) = app.updateWorkingPreset { it.copy(mbcEnabled = enabled) }

    fun applyMbcPreset(preset: MbcPreset) {
        app.updateWorkingPreset { it.copy(mbcEnabled = true, mbcBands = preset.bands) }
        app.updateSettings { it.copy(activeMbcPresetId = preset.id) }
        showMessage("MBC profile: ${preset.name}")
    }

    fun updateMbcBand(bandId: Int, transform: (MbcBandConfig) -> MbcBandConfig) {
        app.updateWorkingPreset { p ->
            p.copy(mbcBands = p.mbcBands.map { if (it.id == bandId) transform(it) else it })
        }
    }

    fun setMbcCrossover(xoIndex: Int, hz: Float) {
        app.updateWorkingPreset { p ->
            val list = p.mbcBands.toMutableList()
            if (xoIndex == 1 && list.size >= 2) {
                val safeHz = hz.coerceIn(60f, (list[1].cutoffHz - 100f).coerceAtLeast(120f))
                list[0] = list[0].copy(cutoffHz = safeHz)
            } else if (xoIndex == 2 && list.size >= 3) {
                val safeHz = hz.coerceIn((list[0].cutoffHz + 100f).coerceAtMost(8000f), 12000f)
                list[1] = list[1].copy(cutoffHz = safeHz)
            }
            p.copy(mbcBands = list)
        }
    }

    fun updateLimiter(transform: (LimiterConfig) -> LimiterConfig) {
        app.updateWorkingPreset { it.copy(limiter = transform(it.limiter)) }
    }

    fun setVolumeGain(v: Float) = app.updateWorkingPreset { it.copy(volumeGain = v.coerceIn(0.05f, 1.5f)) }
    fun setBalance(b: Float) = app.updateWorkingPreset { it.copy(balance = b.coerceIn(-1f, 1f)) }

    fun selectPreset(preset: AudioPreset) {
        app.applyPreset(preset)
        showMessage("Loaded: ${preset.name}")
    }

    fun saveNewPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            showMessage("Enter a preset name")
            return
        }
        val current = app.workingPreset.value
        val existing = app.customPresets.value
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) {
            showMessage("Preset name already exists")
            return
        }
        val created = current.copy(
            id = "custom_${System.currentTimeMillis()}",
            name = clean,
            category = "Custom",
            isBuiltIn = false
        )
        app.setCustomPresets(listOf(created) + existing)
        app.applyPreset(created)
        showMessage("Saved preset \"$clean\"")
    }

    fun overwritePreset(target: AudioPreset) {
        if (target.isBuiltIn) {
            saveNewPreset("${target.name} Custom")
            return
        }
        val updated = app.workingPreset.value.copy(
            id = target.id,
            name = target.name,
            category = target.category,
            isBuiltIn = false
        )
        app.setCustomPresets(app.customPresets.value.map { if (it.id == target.id) updated else it })
        app.applyPreset(updated)
        showMessage("Updated \"${target.name}\"")
    }

    fun renamePreset(target: AudioPreset, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty() || target.isBuiltIn) return
        app.setCustomPresets(app.customPresets.value.map { if (it.id == target.id) it.copy(name = clean) else it })
        if (app.workingPreset.value.id == target.id) {
            app.updateWorkingPreset { it.copy(name = clean) }
        }
        showMessage("Renamed to \"$clean\"")
    }

    fun deletePreset(target: AudioPreset) {
        if (target.isBuiltIn) return
        app.setCustomPresets(app.customPresets.value.filterNot { it.id == target.id })
        showMessage("Deleted \"${target.name}\"")
    }

    fun moveCustomPreset(index: Int, delta: Int) {
        val list = app.customPresets.value.toMutableList()
        val targetIdx = index + delta
        if (index !in list.indices || targetIdx !in list.indices) return
        val item = list.removeAt(index)
        list.add(targetIdx, item)
        app.setCustomPresets(list)
    }

    fun sharePresetToClipboard(context: Context, preset: AudioPreset) {
        val json = app.repository.exportPresetJson(preset)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("ZxPEQ Preset", json))
        showMessage("Copied \"${preset.name}\" JSON to clipboard")
    }

    fun importPresetFromClipboard(context: Context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.text?.toString()
        if (text.isNullOrBlank()) {
            showMessage("Clipboard is empty")
            return
        }
        val imported = app.repository.importPresetJson(text)
        if (imported == null) {
            showMessage("No valid ZxPEQ preset JSON in clipboard")
            return
        }
        app.setCustomPresets(listOf(imported) + app.customPresets.value)
        app.applyPreset(imported)
        showMessage("Imported \"${imported.name}\"")
    }

    fun exportBackupJson(): String = app.repository.exportFullBackup(
        app.settings.value,
        app.customPresets.value,
        app.devices.value
    )

    fun importBackupJson(json: String): Boolean {
        val parsed = app.repository.importFullBackup(json) ?: run {
            showMessage("Invalid backup JSON")
            return false
        }
        val (presets, devs, root) = parsed
        app.setCustomPresets(presets)
        if (devs.isNotEmpty()) app.setDevices(devs)
        app.updateSettings {
            it.copy(
                sessionMode = runCatching { SessionMode.valueOf(root.optString("sessionMode")) }.getOrDefault(it.sessionMode),
                extendedDynamicMode = root.optBoolean("extendedDynamicMode", it.extendedDynamicMode),
                bufferPrecisionIndex = root.optInt("bufferPrecisionIndex", it.bufferPrecisionIndex),
                showMediaBar = root.optBoolean("showMediaBar", it.showMediaBar),
                vibrateEffect = root.optBoolean("vibrateEffect", it.vibrateEffect)
            )
        }
        showMessage("Backup restored (${presets.size} presets)")
        return true
    }

    fun updateDevice(id: String, name: String, kind: DeviceKind, linkedPresetId: String?) {
        val updated = app.devices.value.map {
            if (it.id == id) it.copy(displayName = name.trim().ifEmpty { it.displayName }, kind = kind, linkedPresetId = linkedPresetId)
            else it
        }
        app.setDevices(updated)
        showMessage("Device profile updated")
    }

    fun addManualDevice(name: String, kind: DeviceKind, linkedPresetId: String?) {
        val id = "manual_${System.currentTimeMillis()}"
        app.setDevices(app.devices.value + DeviceProfile(id, name.trim().ifEmpty { kind.label }, kind, linkedPresetId, false))
        showMessage("Added device \"$name\"")
    }

    fun updateSetting(transform: (AudioSettings) -> AudioSettings) {
        app.updateSettings(transform)
    }

    fun toggleManagedApp(packageName: String) {
        app.updateSettings { s ->
            val set = s.managedAppPackages.toMutableSet()
            if (packageName in set) set.remove(packageName) else set.add(packageName)
            s.copy(managedAppPackages = set)
        }
    }

    fun loadInstalledAudioApps(context: Context): List<ManagedAppEntry> {
        val pm = context.packageManager
        val managed = app.settings.value.managedAppPackages
        return runCatching {
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            apps.filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || it.packageName.contains("music") || it.packageName.contains("spotify") || it.packageName.contains("youtube") }
                .map { info ->
                    ManagedAppEntry(
                        packageName = info.packageName,
                        appName = pm.getApplicationLabel(info).toString(),
                        isEnabled = managed.isEmpty() || info.packageName in managed
                    )
                }
                .sortedBy { it.appName.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun mediaCommand(context: Context, cmd: String) {
        val handled = MediaMonitorService.instance?.dispatchMediaCommand(cmd) ?: false
        if (!handled) {
            MediaMonitorService.sendGlobalMediaKey(context, cmd)
        }
    }

    fun seekTo(positionMs: Long) {
        MediaMonitorService.instance?.seekTo(positionMs)
    }

    fun cycleActivePlayer() {
        val cycled = MediaMonitorService.instance?.cycleActivePlayer() ?: false
        if (cycled) showMessage("Switched active player")
    }

    fun openSourceApp(context: Context, packageName: String) {
        if (packageName.isBlank()) return
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) context.startActivity(intent)
        }
    }

    fun triggerHaptic(context: Context, significant: Boolean = false) {
        val s = app.settings.value
        if (!s.vibrateEffect) return
        if (s.limitVibrations && !significant) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createOneShot(if (significant) 16 else 8, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun clearCache(context: Context) {
        runCatching { context.cacheDir.deleteRecursively() }
        showMessage("Cache cleared")
    }

    fun factoryReset() {
        app.factoryReset()
        showMessage("Factory reset complete")
    }
}
