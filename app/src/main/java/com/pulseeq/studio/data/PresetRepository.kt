package com.pulseeq.studio.data

import android.content.Context
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.BuiltInPresets
import com.pulseeq.studio.model.DeviceKind
import com.pulseeq.studio.model.DeviceProfile
import com.pulseeq.studio.model.EqBandMode
import com.pulseeq.studio.model.LimiterConfig
import com.pulseeq.studio.model.MbcBandConfig
import com.pulseeq.studio.model.PeqBand
import com.pulseeq.studio.model.PeqFilterType
import com.pulseeq.studio.model.SessionMode
import com.pulseeq.studio.model.defaultMbcBands
import com.pulseeq.studio.model.defaultPeqBands
import org.json.JSONArray
import org.json.JSONObject

class PresetRepository(context: Context) {
    private val prefs = context.getSharedPreferences("pulseeq_studio_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AudioSettings {
        val raw = prefs.getString("settings_json", null) ?: return AudioSettings()
        return runCatching {
            val j = JSONObject(raw)
            val managed = mutableSetOf<String>()
            val marr = j.optJSONArray("managedAppPackages")
            if (marr != null) for (i in 0 until marr.length()) managed.add(marr.getString(i))
            AudioSettings(
                onboardingDone = j.optBoolean("onboardingDone", false),
                sessionMode = runCatching { SessionMode.valueOf(j.optString("sessionMode")) }.getOrDefault(SessionMode.GLOBAL_MIX),
                keepAppSession = j.optBoolean("keepAppSession", true),
                autoSkipOnStartup = j.optBoolean("autoSkipOnStartup", false),
                serviceAlwaysOn = j.optBoolean("serviceAlwaysOn", true),
                autoRecovery = j.optBoolean("autoRecovery", true),
                runAtBoot = j.optBoolean("runAtBoot", true),
                extendedDynamicMode = j.optBoolean("extendedDynamicMode", true),
                volumePluginEnabled = j.optBoolean("volumePluginEnabled", true),
                bufferPrecisionIndex = j.optInt("bufferPrecisionIndex", 1),
                verticalZoomEq = j.optBoolean("verticalZoomEq", false),
                eqExpanded = j.optBoolean("eqExpanded", false),
                confirmPresetChange = j.optBoolean("confirmPresetChange", false),
                vibrateEffect = j.optBoolean("vibrateEffect", true),
                limitVibrations = j.optBoolean("limitVibrations", true),
                showMediaBar = j.optBoolean("showMediaBar", true),
                showHiResRadioBar = j.optBoolean("showHiResRadioBar", false),
                activePresetId = j.optString("activePresetId", "builtin_flat"),
                activeMbcPresetId = j.optString("activeMbcPresetId", "mbc_default"),
                managedAppPackages = managed,
                hasDumpPermission = j.optBoolean("hasDumpPermission", false),
                eqMasterEnabled = j.optBoolean("eqMasterEnabled", true)
            )
        }.getOrDefault(AudioSettings())
    }

    fun saveSettings(s: AudioSettings) {
        val j = JSONObject().apply {
            put("onboardingDone", s.onboardingDone)
            put("sessionMode", s.sessionMode.name)
            put("keepAppSession", s.keepAppSession)
            put("autoSkipOnStartup", s.autoSkipOnStartup)
            put("serviceAlwaysOn", s.serviceAlwaysOn)
            put("autoRecovery", s.autoRecovery)
            put("runAtBoot", s.runAtBoot)
            put("extendedDynamicMode", s.extendedDynamicMode)
            put("volumePluginEnabled", s.volumePluginEnabled)
            put("bufferPrecisionIndex", s.bufferPrecisionIndex)
            put("verticalZoomEq", s.verticalZoomEq)
            put("eqExpanded", s.eqExpanded)
            put("confirmPresetChange", s.confirmPresetChange)
            put("vibrateEffect", s.vibrateEffect)
            put("limitVibrations", s.limitVibrations)
            put("showMediaBar", s.showMediaBar)
            put("showHiResRadioBar", s.showHiResRadioBar)
            put("activePresetId", s.activePresetId)
            put("activeMbcPresetId", s.activeMbcPresetId)
            put("managedAppPackages", JSONArray(s.managedAppPackages.toList()))
            put("hasDumpPermission", s.hasDumpPermission)
            put("eqMasterEnabled", s.eqMasterEnabled)
        }
        prefs.edit().putString("settings_json", j.toString()).apply()
    }

    fun loadCustomPresets(): List<AudioPreset> {
        val raw = prefs.getString("custom_presets_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(presetFromJson(arr.getJSONObject(i)).copy(isBuiltIn = false))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPresets(list: List<AudioPreset>) {
        val arr = JSONArray()
        list.filter { !it.isBuiltIn }.forEach { arr.put(presetToJson(it)) }
        prefs.edit().putString("custom_presets_json", arr.toString()).apply()
    }

    fun loadWorkingState(): AudioPreset {
        val raw = prefs.getString("working_preset_json", null)
        return if (raw != null) {
            runCatching { presetFromJson(JSONObject(raw)) }.getOrDefault(BuiltInPresets.all.first())
        } else {
            BuiltInPresets.all.first()
        }
    }

    fun saveWorkingState(preset: AudioPreset) {
        prefs.edit().putString("working_preset_json", presetToJson(preset).toString()).apply()
    }

    fun loadDevices(): List<DeviceProfile> {
        val raw = prefs.getString("devices_json", null)
        if (raw == null) {
            return listOf(
                DeviceProfile("speaker_internal", "Internal Speaker", DeviceKind.SPEAKER, "builtin_flat", true),
                DeviceProfile("wired_default", "Wired Headphones", DeviceKind.WIRED, "builtin_clarity", false),
                DeviceProfile("bt_default", "Bluetooth Audio", DeviceKind.BLUETOOTH, "builtin_bass", false)
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val j = arr.getJSONObject(i)
                    add(
                        DeviceProfile(
                            id = j.getString("id"),
                            displayName = j.getString("displayName"),
                            kind = runCatching { DeviceKind.valueOf(j.getString("kind")) }.getOrDefault(DeviceKind.SPEAKER),
                            linkedPresetId = j.optString("linkedPresetId").takeIf { it.isNotBlank() },
                            isConnected = false
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDevices(devices: List<DeviceProfile>) {
        val arr = JSONArray()
        devices.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("displayName", d.displayName)
                put("kind", d.kind.name)
                put("linkedPresetId", d.linkedPresetId ?: "")
            })
        }
        prefs.edit().putString("devices_json", arr.toString()).apply()
    }

    fun exportPresetJson(preset: AudioPreset): String = presetToJson(preset).toString(2)

    fun importPresetJson(json: String): AudioPreset? = runCatching {
        val obj = JSONObject(json.trim())
        presetFromJson(obj).copy(
            id = "custom_${System.currentTimeMillis()}",
            isBuiltIn = false,
            category = "Imported"
        )
    }.getOrNull()

    fun exportFullBackup(settings: AudioSettings, customPresets: List<AudioPreset>, devices: List<DeviceProfile>): String {
        val root = JSONObject().apply {
            put("app", "ZxPEQ")
            put("backupVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("customPresets", JSONArray().apply { customPresets.forEach { put(presetToJson(it)) } })
            put("devices", JSONArray().apply {
                devices.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("displayName", d.displayName)
                        put("kind", d.kind.name)
                        put("linkedPresetId", d.linkedPresetId ?: "")
                    })
                }
            })
            put("sessionMode", settings.sessionMode.name)
            put("extendedDynamicMode", settings.extendedDynamicMode)
            put("bufferPrecisionIndex", settings.bufferPrecisionIndex)
            put("showMediaBar", settings.showMediaBar)
            put("vibrateEffect", settings.vibrateEffect)
        }
        return root.toString(2)
    }

    fun importFullBackup(json: String): Triple<List<AudioPreset>, List<DeviceProfile>, JSONObject>? = runCatching {
        val root = JSONObject(json.trim())
        val presetsArr = root.optJSONArray("customPresets") ?: JSONArray()
        val presets = buildList {
            for (i in 0 until presetsArr.length()) {
                add(presetFromJson(presetsArr.getJSONObject(i)).copy(isBuiltIn = false))
            }
        }
        val devArr = root.optJSONArray("devices") ?: JSONArray()
        val devices = buildList {
            for (i in 0 until devArr.length()) {
                val j = devArr.getJSONObject(i)
                add(
                    DeviceProfile(
                        id = j.getString("id"),
                        displayName = j.getString("displayName"),
                        kind = runCatching { DeviceKind.valueOf(j.getString("kind")) }.getOrDefault(DeviceKind.SPEAKER),
                        linkedPresetId = j.optString("linkedPresetId").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        Triple(presets, devices, root)
    }.getOrNull()

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun presetToJson(p: AudioPreset): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("category", p.category)
        put("isBuiltIn", p.isBuiltIn)
        put("bandCount", p.bandMode.bandCount)
        put("bandGainsDb", JSONArray().apply { p.bandGainsDb.forEach { put(it.toDouble()) } })
        put("inputGainDb", p.inputGainDb.toDouble())
        put("dryWetMix", p.dryWetMix.toDouble())
        put("peqEnabled", p.peqEnabled)
        put("peqBands", JSONArray().apply {
            p.peqBands.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("label", b.label)
                    put("enabled", b.enabled)
                    put("freqHz", b.freqHz.toDouble())
                    put("gainDb", b.gainDb.toDouble())
                    put("q", b.q.toDouble())
                    put("type", b.type.name)
                })
            }
        })
        put("bassBoostEnabled", p.bassBoostEnabled)
        put("bassBoostStrength", p.bassBoostStrength.toDouble())
        put("virtualizerEnabled", p.virtualizerEnabled)
        put("virtualizerStrength", p.virtualizerStrength.toDouble())
        put("mbcEnabled", p.mbcEnabled)
        put("mbcBands", JSONArray().apply {
            p.mbcBands.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("label", b.label)
                    put("enabled", b.enabled)
                    put("cutoffHz", b.cutoffHz.toDouble())
                    put("preGainDb", b.preGainDb.toDouble())
                    put("postGainDb", b.postGainDb.toDouble())
                    put("thresholdDb", b.thresholdDb.toDouble())
                    put("ratio", b.ratio.toDouble())
                    put("attackMs", b.attackMs.toDouble())
                    put("releaseMs", b.releaseMs.toDouble())
                    put("kneeWidthDb", b.kneeWidthDb.toDouble())
                    put("noiseGateDb", b.noiseGateDb.toDouble())
                    put("expanderRatio", b.expanderRatio.toDouble())
                })
            }
        })
        put("limiter", JSONObject().apply {
            put("enabled", p.limiter.enabled)
            put("thresholdDb", p.limiter.thresholdDb.toDouble())
            put("ratio", p.limiter.ratio.toDouble())
            put("attackMs", p.limiter.attackMs.toDouble())
            put("releaseMs", p.limiter.releaseMs.toDouble())
            put("postGainDb", p.limiter.postGainDb.toDouble())
        })
        put("volumeGain", p.volumeGain.toDouble())
        put("balance", p.balance.toDouble())
    }

    private fun presetFromJson(j: JSONObject): AudioPreset {
        val bandMode = EqBandMode.fromCount(j.optInt("bandCount", 10))
        val gainsArr = j.optJSONArray("bandGainsDb")
        val gains = if (gainsArr != null && gainsArr.length() == bandMode.bandCount) {
            List(bandMode.bandCount) { gainsArr.optDouble(it, 0.0).toFloat() }
        } else {
            List(bandMode.bandCount) { 0f }
        }
        val peqArr = j.optJSONArray("peqBands")
        val peq = if (peqArr != null && peqArr.length() == 4) {
            List(4) { i ->
                val b = peqArr.getJSONObject(i)
                PeqBand(
                    id = b.optInt("id", i),
                    label = b.optString("label", "B$i"),
                    enabled = b.optBoolean("enabled", true),
                    freqHz = b.optDouble("freqHz", 1000.0).toFloat(),
                    gainDb = b.optDouble("gainDb", 0.0).toFloat(),
                    q = b.optDouble("q", 1.0).toFloat(),
                    type = runCatching { PeqFilterType.valueOf(b.optString("type")) }.getOrDefault(PeqFilterType.PEAK)
                )
            }
        } else defaultPeqBands()

        val mbcArr = j.optJSONArray("mbcBands")
        val mbc = if (mbcArr != null && mbcArr.length() == 3) {
            List(3) { i ->
                val b = mbcArr.getJSONObject(i)
                MbcBandConfig(
                    id = b.optInt("id", i),
                    label = b.optString("label", "Band $i"),
                    enabled = b.optBoolean("enabled", true),
                    cutoffHz = b.optDouble("cutoffHz", 1000.0).toFloat(),
                    preGainDb = b.optDouble("preGainDb", 0.0).toFloat(),
                    postGainDb = b.optDouble("postGainDb", 0.0).toFloat(),
                    thresholdDb = b.optDouble("thresholdDb", -18.0).toFloat(),
                    ratio = b.optDouble("ratio", 3.0).toFloat(),
                    attackMs = b.optDouble("attackMs", 10.0).toFloat(),
                    releaseMs = b.optDouble("releaseMs", 120.0).toFloat(),
                    kneeWidthDb = b.optDouble("kneeWidthDb", 2.0).toFloat(),
                    noiseGateDb = b.optDouble("noiseGateDb", -90.0).toFloat(),
                    expanderRatio = b.optDouble("expanderRatio", 1.0).toFloat()
                )
            }
        } else defaultMbcBands()

        val limObj = j.optJSONObject("limiter")
        val lim = if (limObj != null) {
            LimiterConfig(
                enabled = limObj.optBoolean("enabled", true),
                thresholdDb = limObj.optDouble("thresholdDb", -1.5).toFloat(),
                ratio = limObj.optDouble("ratio", 10.0).toFloat(),
                attackMs = limObj.optDouble("attackMs", 1.0).toFloat(),
                releaseMs = limObj.optDouble("releaseMs", 60.0).toFloat(),
                postGainDb = limObj.optDouble("postGainDb", 0.0).toFloat()
            )
        } else LimiterConfig()

        return AudioPreset(
            id = j.optString("id", "custom_${System.currentTimeMillis()}"),
            name = j.optString("name", "Imported Preset"),
            category = j.optString("category", "Custom"),
            isBuiltIn = j.optBoolean("isBuiltIn", false),
            bandMode = bandMode,
            bandGainsDb = gains,
            inputGainDb = j.optDouble("inputGainDb", 0.0).toFloat(),
            dryWetMix = j.optDouble("dryWetMix", 1.0).toFloat(),
            peqEnabled = j.optBoolean("peqEnabled", false),
            peqBands = peq,
            bassBoostEnabled = j.optBoolean("bassBoostEnabled", false),
            bassBoostStrength = j.optDouble("bassBoostStrength", 0.35).toFloat(),
            virtualizerEnabled = j.optBoolean("virtualizerEnabled", false),
            virtualizerStrength = j.optDouble("virtualizerStrength", 0.3).toFloat(),
            mbcEnabled = j.optBoolean("mbcEnabled", false),
            mbcBands = mbc,
            limiter = lim,
            volumeGain = j.optDouble("volumeGain", 1.0).toFloat(),
            balance = j.optDouble("balance", 0.0).toFloat()
        )
    }
}
