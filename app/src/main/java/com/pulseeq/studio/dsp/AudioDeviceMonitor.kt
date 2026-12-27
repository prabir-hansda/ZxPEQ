package com.pulseeq.studio.dsp

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.pulseeq.studio.model.DeviceKind

data class DetectedDevice(
    val id: String,
    val name: String,
    val kind: DeviceKind
)

class AudioDeviceMonitor(
    context: Context,
    private val onActiveDeviceChanged: (DetectedDevice) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var registered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            reportBestDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            reportBestDevice()
        }
    }

    fun start() {
        if (registered) return
        val am = audioManager ?: return
        runCatching {
            am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
        }
        reportBestDevice()
    }

    fun stop() {
        if (!registered) return
        runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
        registered = false
    }

    fun currentDevice(): DetectedDevice = runCatching {
        val am = audioManager ?: return@runCatching DetectedDevice("speaker_internal", "Internal Speaker", DeviceKind.SPEAKER)
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bt != null) {
            val pname = runCatching { bt.productName?.toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Bluetooth Headphones"
            return@runCatching DetectedDevice("bt_${pname.lowercase().replace(" ", "_")}", pname, DeviceKind.BLUETOOTH)
        }
        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        if (usb != null) {
            val pname = runCatching { usb.productName?.toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "USB Audio DAC"
            return@runCatching DetectedDevice("usb_${pname.lowercase().replace(" ", "_")}", pname, DeviceKind.USB)
        }
        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        if (wired != null) {
            return@runCatching DetectedDevice("wired_default", "Wired Headphones", DeviceKind.WIRED)
        }
        DetectedDevice("speaker_internal", "Internal Speaker", DeviceKind.SPEAKER)
    }.getOrDefault(DetectedDevice("speaker_internal", "Internal Speaker", DeviceKind.SPEAKER))

    private fun reportBestDevice() {
        runCatching { onActiveDeviceChanged(currentDevice()) }
    }
}
