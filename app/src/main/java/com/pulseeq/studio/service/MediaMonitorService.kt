package com.pulseeq.studio.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import com.pulseeq.studio.PulseEqApp
import com.pulseeq.studio.model.MediaTrackInfo

class MediaMonitorService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private val controllerCallbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var activeController: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var polling = false

    private val progressTicker = object : Runnable {
        override fun run() {
            val ctrl = activeController
            if (ctrl != null) {
                val ps = ctrl.playbackState
                if (ps != null && ps.state == PlaybackState.STATE_PLAYING) {
                    val elapsed = (android.os.SystemClock.elapsedRealtime() - ps.lastPositionUpdateTime)
                        .coerceAtLeast(0L)
                    val pos = (ps.position + (elapsed * ps.playbackSpeed).toLong()).coerceAtLeast(0L)
                    val cur = PulseEqApp.instance.nowPlaying.value
                    val clamped = if (cur.durationMs > 0L) pos.coerceAtMost(cur.durationMs) else pos
                    PulseEqApp.instance.updateNowPlaying(cur.copy(positionMs = clamped, isPlaying = true))
                }
            }
            if (polling) mainHandler.postDelayed(this, 800L)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncControllers(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val component = ComponentName(this, MediaMonitorService::class.java)
        PulseEqApp.instance.updateNowPlaying(
            PulseEqApp.instance.nowPlaying.value.copy(hasMediaAccess = true)
        )
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            refreshSessions()
        }
        polling = true
        mainHandler.post(progressTicker)
    }

    override fun onListenerDisconnected() {
        polling = false
        mainHandler.removeCallbacks(progressTicker)
        clearCallbacks()
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeController = null
        instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        val extras = sbn.notification?.extras ?: return
        @Suppress("DEPRECATION")
        val hasMediaToken = extras.getParcelable<MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION) != null
        val isMediaCategory = sbn.notification.category == Notification.CATEGORY_TRANSPORT
        if (hasMediaToken || isMediaCategory) {
            refreshSessions()
            // Fallback metadata directly from notification if MediaSession hasn't emitted yet
            if (activeController == null) {
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                if (!title.isNullOrBlank()) {
                    val label = resolveAppLabel(sbn.packageName)
                    PulseEqApp.instance.updateNowPlaying(
                        PulseEqApp.instance.nowPlaying.value.copy(
                            title = title,
                            artist = text ?: label,
                            sourceApp = label,
                            packageName = sbn.packageName,
                            hasMediaAccess = true
                        )
                    )
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn?.packageName == activeController?.packageName) {
            refreshSessions()
        }
    }

    fun refreshSessions() {
        val component = ComponentName(this, MediaMonitorService::class.java)
        val list = runCatching { sessionManager?.getActiveSessions(component).orEmpty() }.getOrDefault(emptyList())
        syncControllers(list)
    }

    private fun syncControllers(controllers: List<MediaController>) {
        clearCallbacks()
        val app = PulseEqApp.instance
        val allNames = controllers.map { resolveAppLabel(it.packageName) }.distinct()

        val primary = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.metadata != null
        } ?: controllers.firstOrNull()

        activeController = primary
        if (primary != null) {
            updateFromController(primary, allNames)
        } else {
            app.updateNowPlaying(
                MediaTrackInfo(
                    hasMediaAccess = true,
                    activePlayers = emptyList()
                )
            )
        }

        controllers.forEach { controller ->
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    // Promote controller if it's currently playing or active is idle
                    if (controller.playbackState?.state == PlaybackState.STATE_PLAYING || activeController == null || activeController == controller) {
                        activeController = controller
                        updateFromController(controller, allNames)
                    }
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    if (state?.state == PlaybackState.STATE_PLAYING) {
                        activeController = controller
                        app.dspEngine.recoverIfNeeded()
                        updateFromController(controller, allNames)
                    } else if (controller == activeController) {
                        // Look for another playing controller first
                        val otherPlaying = controllerCallbacks.keys.firstOrNull {
                            it != controller && it.playbackState?.state == PlaybackState.STATE_PLAYING
                        }
                        if (otherPlaying != null) {
                            activeController = otherPlaying
                            updateFromController(otherPlaying, allNames)
                        } else {
                            updateFromController(controller, allNames)
                        }
                    }
                }
            }
            runCatching {
                controller.registerCallback(cb, mainHandler)
                controllerCallbacks[controller] = cb
            }
        }
    }

    private fun updateFromController(controller: MediaController, allPlayers: List<String>) {
        val md = controller.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Active Audio"
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: resolveAppLabel(controller.packageName)
        val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val ps = controller.playbackState
        val isPlaying = ps?.state == PlaybackState.STATE_PLAYING
        val pos = ps?.position?.coerceAtLeast(0L) ?: 0L
        val rawArt: Bitmap? = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val scaledArt = rawArt?.let { bmp ->
            runCatching {
                val max = 144
                if (bmp.width > max || bmp.height > max) {
                    Bitmap.createScaledBitmap(bmp, max, max, true)
                } else bmp
            }.getOrNull()
        }

        PulseEqApp.instance.updateNowPlaying(
            MediaTrackInfo(
                title = title,
                artist = artist,
                sourceApp = resolveAppLabel(controller.packageName),
                packageName = controller.packageName,
                isPlaying = isPlaying,
                positionMs = if (duration > 0L) pos.coerceAtMost(duration) else pos,
                durationMs = duration,
                albumArt = scaledArt,
                hasMediaAccess = true,
                activePlayers = allPlayers
            )
        )
    }

    fun dispatchMediaCommand(command: String): Boolean {
        val ctrl = activeController ?: run {
            refreshSessions()
            activeController
        }
        if (ctrl != null) {
            return when (command) {
                "play_pause" -> {
                    if (ctrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
                        ctrl.transportControls.pause()
                    } else {
                        ctrl.transportControls.play()
                    }
                    true
                }
                "next" -> { ctrl.transportControls.skipToNext(); true }
                "prev" -> { ctrl.transportControls.skipToPrevious(); true }
                else -> false
            }
        }
        return false
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun cycleActivePlayer(): Boolean {
        val list = controllerCallbacks.keys.toList()
        if (list.size <= 1) return false
        val idx = list.indexOf(activeController)
        val next = list[(idx + 1) % list.size]
        activeController = next
        updateFromController(next, list.map { resolveAppLabel(it.packageName) }.distinct())
        return true
    }

    private fun resolveAppLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })

    private fun clearCallbacks() {
        controllerCallbacks.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        controllerCallbacks.clear()
    }

    companion object {
        var instance: MediaMonitorService? = null
            private set

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            return enabled.contains(context.packageName)
        }

        fun sendGlobalMediaKey(context: Context, command: String) {
            val code = when (command) {
                "play_pause" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                else -> return
            }
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }
}
