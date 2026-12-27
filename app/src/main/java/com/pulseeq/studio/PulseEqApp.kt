package com.pulseeq.studio

import android.app.Application
import com.pulseeq.studio.data.PresetRepository
import com.pulseeq.studio.dsp.AudioDeviceMonitor
import com.pulseeq.studio.dsp.AudioDspEngine
import com.pulseeq.studio.dsp.AudioLevelMeter
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.BuiltInPresets
import com.pulseeq.studio.model.DeviceProfile
import com.pulseeq.studio.model.MediaTrackInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PulseEqApp : Application() {

    lateinit var repository: PresetRepository
        private set
    lateinit var dspEngine: AudioDspEngine
        private set
    lateinit var levelMeter: AudioLevelMeter
        private set
    lateinit var deviceMonitor: AudioDeviceMonitor
        private set

    private val _settings = MutableStateFlow(AudioSettings())
    val settings: StateFlow<AudioSettings> = _settings.asStateFlow()

    private val _workingPreset = MutableStateFlow(BuiltInPresets.all.first())
    val workingPreset: StateFlow<AudioPreset> = _workingPreset.asStateFlow()

    private val _customPresets = MutableStateFlow<List<AudioPreset>>(emptyList())
    val customPresets: StateFlow<List<AudioPreset>> = _customPresets.asStateFlow()

    private val _devices = MutableStateFlow<List<DeviceProfile>>(emptyList())
    val devices: StateFlow<List<DeviceProfile>> = _devices.asStateFlow()

    private val _activeDeviceId = MutableStateFlow("speaker_internal")
    val activeDeviceId: StateFlow<String> = _activeDeviceId.asStateFlow()

    private val _nowPlaying = MutableStateFlow(MediaTrackInfo())
    val nowPlaying: StateFlow<MediaTrackInfo> = _nowPlaying.asStateFlow()

    private val _isAnyAudioPlaying = MutableStateFlow(false)
    val isAnyAudioPlaying: StateFlow<Boolean> = _isAnyAudioPlaying.asStateFlow()

    private val _activeAudioSessions = MutableStateFlow<Map<Int, String>>(emptyMap())
    val activeAudioSessions: StateFlow<Map<Int, String>> = _activeAudioSessions.asStateFlow()

    @Volatile
    var isUiVisible: Boolean = false

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var savePresetJob: Job? = null

    private fun persistWorkingPresetDebounced(preset: AudioPreset) {
        savePresetJob?.cancel()
        savePresetJob = ioScope.launch {
            delay(280L)
            runCatching { repository.saveWorkingState(preset) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = PresetRepository(this)
        dspEngine = AudioDspEngine()
        levelMeter = AudioLevelMeter()

        _settings.value = runCatching { repository.loadSettings() }.getOrDefault(AudioSettings())
        _customPresets.value = runCatching { repository.loadCustomPresets() }.getOrDefault(emptyList())
        _workingPreset.value = runCatching { repository.loadWorkingState() }.getOrDefault(BuiltInPresets.all.first())
        _devices.value = runCatching { repository.loadDevices() }.getOrDefault(emptyList())

        // One-time v4.3.0 studio loudness & punch upgrade for existing installs
        val migPrefs = getSharedPreferences("pulseeq_studio_prefs", MODE_PRIVATE)
        if (!migPrefs.getBoolean("dsp_tuning_v430", false)) {
            val cur = _workingPreset.value
            val boosted = cur.copy(
                inputGainDb = if (cur.inputGainDb < 1.5f) 1.5f else cur.inputGainDb,
                bassBoostEnabled = true,
                bassBoostStrength = if (cur.bassBoostStrength < 0.28f) 0.28f else cur.bassBoostStrength,
                mbcEnabled = true,
                mbcBands = com.pulseeq.studio.model.defaultMbcBands(),
                limiter = com.pulseeq.studio.model.LimiterConfig()
            )
            _workingPreset.value = boosted
            runCatching { repository.saveWorkingState(boosted) }
            migPrefs.edit().putBoolean("dsp_tuning_v430", true).apply()
        }

        // One-time v4.3.2 clean headroom & zero-glitch mastering upgrade for existing installs
        if (!migPrefs.getBoolean("dsp_glitchfix_v432", false)) {
            val cur = _workingPreset.value
            val clean = cur.copy(
                mbcBands = com.pulseeq.studio.model.defaultMbcBands(),
                limiter = com.pulseeq.studio.model.LimiterConfig()
            )
            _workingPreset.value = clean
            runCatching { repository.saveWorkingState(clean) }
            migPrefs.edit().putBoolean("dsp_glitchfix_v432", true).apply()
        }

        runCatching {
            deviceMonitor = AudioDeviceMonitor(this) { detected ->
                runCatching {
                    _activeDeviceId.value = detected.id
                    val existing = _devices.value.toMutableList()
                    val idx = existing.indexOfFirst { it.id == detected.id }
                    val updatedList = if (idx >= 0) {
                        existing.mapIndexed { i, d -> d.copy(isConnected = i == idx) }
                    } else {
                        existing.map { it.copy(isConnected = false) } +
                            DeviceProfile(
                                id = detected.id,
                                displayName = detected.name,
                                kind = detected.kind,
                                linkedPresetId = null,
                                isConnected = true
                            )
                    }
                    _devices.value = updatedList
                    repository.saveDevices(updatedList)

                    val linkedId = updatedList.firstOrNull { it.id == detected.id }?.linkedPresetId
                    if (linkedId != null && linkedId != _settings.value.activePresetId) {
                        val target = (BuiltInPresets.all + _customPresets.value).firstOrNull { it.id == linkedId }
                        if (target != null) {
                            applyPreset(target)
                        }
                    }
                }
            }
            deviceMonitor.start()
        }
    }

    fun updateSettings(transform: (AudioSettings) -> AudioSettings) {
        val prev = _settings.value
        val next = transform(prev)
        _settings.value = next
        repository.saveSettings(next)
        if (next.eqMasterEnabled) {
            dspEngine.applyAll(_workingPreset.value, next)
            if (!prev.eqMasterEnabled && next.onboardingDone) {
                com.pulseeq.studio.service.EqualizerService.start(this)
            }
        } else {
            levelMeter.stop()
            dspEngine.applyAll(_workingPreset.value, next)
        }
    }

    fun updateWorkingPreset(transform: (AudioPreset) -> AudioPreset) {
        val next = transform(_workingPreset.value)
        _workingPreset.value = next
        dspEngine.applyAll(next, _settings.value)
        persistWorkingPresetDebounced(next)
    }

    fun setBandGainFast(index: Int, gainDb: Float) {
        val cur = _workingPreset.value
        val nextGains = cur.bandGainsDb.toMutableList()
        if (index !in nextGains.indices) return
        nextGains[index] = gainDb.coerceIn(-15f, 15f)
        val next = cur.copy(bandGainsDb = nextGains)
        _workingPreset.value = next
        dspEngine.updateSingleBandFast(index, next, _settings.value)
        persistWorkingPresetDebounced(next)
    }

    fun setPreampFast(db: Float) {
        val next = _workingPreset.value.copy(inputGainDb = db.coerceIn(-12f, 12f))
        _workingPreset.value = next
        dspEngine.updatePreampFast(next, _settings.value)
        persistWorkingPresetDebounced(next)
    }

    fun setBassFast(enabled: Boolean? = null, strength: Float? = null) {
        val cur = _workingPreset.value
        val next = cur.copy(
            bassBoostEnabled = enabled ?: cur.bassBoostEnabled,
            bassBoostStrength = (strength ?: cur.bassBoostStrength).coerceIn(0f, 1f)
        )
        _workingPreset.value = next
        dspEngine.updateBassFast(next, _settings.value)
        persistWorkingPresetDebounced(next)
    }

    fun setVirtualizerFast(enabled: Boolean? = null, strength: Float? = null) {
        val cur = _workingPreset.value
        val next = cur.copy(
            virtualizerEnabled = enabled ?: cur.virtualizerEnabled,
            virtualizerStrength = (strength ?: cur.virtualizerStrength).coerceIn(0f, 1f)
        )
        _workingPreset.value = next
        dspEngine.updateVirtualizerFast(next, _settings.value)
        persistWorkingPresetDebounced(next)
    }

    fun applyPreset(preset: AudioPreset) {
        _workingPreset.value = preset
        val nextSettings = _settings.value.copy(activePresetId = preset.id)
        _settings.value = nextSettings
        repository.saveWorkingState(preset)
        repository.saveSettings(nextSettings)
        dspEngine.applyAll(preset, nextSettings)
    }

    fun setCustomPresets(list: List<AudioPreset>) {
        _customPresets.value = list
        repository.saveCustomPresets(list)
    }

    fun setDevices(list: List<DeviceProfile>) {
        _devices.value = list
        repository.saveDevices(list)
    }

    fun updateNowPlaying(info: MediaTrackInfo) {
        _nowPlaying.value = info
    }

    fun setAnyAudioPlaying(playing: Boolean) {
        _isAnyAudioPlaying.value = playing
    }

    fun registerAppSession(sessionId: Int, packageName: String) {
        if (sessionId <= 0) return
        val managed = _settings.value.managedAppPackages
        if (managed.isNotEmpty() && packageName !in managed) return
        _activeAudioSessions.value = _activeAudioSessions.value + (sessionId to packageName)
        if (_settings.value.sessionMode == com.pulseeq.studio.model.SessionMode.APP_SESSION) {
            dspEngine.attachToSession(sessionId, packageName, _workingPreset.value, _settings.value)
        }
    }

    fun unregisterAppSession(sessionId: Int) {
        _activeAudioSessions.value = _activeAudioSessions.value - sessionId
    }

    fun factoryReset() {
        repository.clearAll()
        _settings.value = AudioSettings(onboardingDone = true)
        _customPresets.value = emptyList()
        _workingPreset.value = BuiltInPresets.all.first()
        _devices.value = repository.loadDevices()
        dspEngine.applyAll(_workingPreset.value, _settings.value)
    }

    companion object {
        lateinit var instance: PulseEqApp
            private set
    }
}
