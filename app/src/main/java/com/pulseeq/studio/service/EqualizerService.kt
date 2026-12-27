package com.pulseeq.studio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.pulseeq.studio.MainActivity
import com.pulseeq.studio.PulseEqApp
import com.pulseeq.studio.R
import com.pulseeq.studio.model.SessionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class EqualizerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var audioManager: AudioManager? = null
    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val active = !configs.isNullOrEmpty()
            PulseEqApp.instance.setAnyAudioPlaying(active)
            if (active) {
                PulseEqApp.instance.dspEngine.recoverIfNeeded()
                MediaMonitorService.instance?.refreshSessions()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val app = PulseEqApp.instance
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        runCatching {
            audioManager?.registerAudioPlaybackCallback(playbackCallback, Handler(Looper.getMainLooper()))
            app.setAnyAudioPlaying(!audioManager?.activePlaybackConfigurations.isNullOrEmpty())
        }

        val notification = buildNotification(
            app.workingPreset.value.name,
            app.settings.value.eqMasterEnabled
        )
        val fgStarted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess
        if (!fgStarted) {
            stopSelf()
            return
        }

        // Attach audio engine & live music VU meter safely
        runCatching {
            val sid = if (app.settings.value.sessionMode == SessionMode.GLOBAL_MIX) 0
            else app.activeAudioSessions.value.keys.firstOrNull() ?: 0
            app.dspEngine.attachToSession(sid, null, app.workingPreset.value, app.settings.value)
        }
        // Start live VU Visualizer only when UI is actually visible to prevent background AudioFlinger jitter
        runCatching {
            if (app.isUiVisible &&
                checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                app.levelMeter.start(0)
            }
        }

        scope.launch {
            combine(app.workingPreset, app.settings) { preset, settings ->
                preset.name to settings.eqMasterEnabled
            }.distinctUntilChanged().collect { (name, enabled) ->
                if (enabled) {
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIFICATION_ID, buildNotification(name, true))
                } else {
                    // Hide notification and stop foreground service cleanly when EQ is turned OFF
                    app.levelMeter.stop()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = PulseEqApp.instance
        when (intent?.action) {
            ACTION_TOGGLE_BYPASS -> {
                val nextEnabled = !app.settings.value.eqMasterEnabled
                app.updateSettings { it.copy(eqMasterEnabled = nextEnabled) }
                if (!nextEnabled) {
                    app.levelMeter.stop()
                    app.dspEngine.release()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_STOP_SERVICE -> {
                app.updateSettings { it.copy(eqMasterEnabled = false) }
                app.levelMeter.stop()
                app.dspEngine.release()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RECOVER -> {
                if (app.settings.value.eqMasterEnabled) {
                    app.dspEngine.recoverIfNeeded()
                }
            }
        }
        if (!app.settings.value.eqMasterEnabled) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return if (app.settings.value.serviceAlwaysOn) START_STICKY else START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { audioManager?.unregisterAudioPlaybackCallback(playbackCallback) }
        PulseEqApp.instance.levelMeter.stop()
        scope.cancel()
        PulseEqApp.instance.dspEngine.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(presetName: String, enabled: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getBroadcast(
            this, 1,
            Intent(this, NotificationActionReceiver::class.java).setAction(ACTION_TOGGLE_BYPASS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stateText = if (enabled) "Active · $presetName" else "Bypassed · Tap to enable"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eq_notif)
            .setContentTitle("ZxPEQ")
            .setContentText(stateText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                "Turn Off EQ",
                toggleIntent
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "zxpeq_engine_silent"
        const val NOTIFICATION_ID = 4216
        const val ACTION_TOGGLE_BYPASS = "com.zxpeq.app.ACTION_TOGGLE_BYPASS"
        const val ACTION_STOP_SERVICE = "com.zxpeq.app.ACTION_STOP_SERVICE"
        const val ACTION_RECOVER = "com.zxpeq.app.ACTION_RECOVER"

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, EqualizerService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
