package com.pulseeq.studio.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import com.pulseeq.studio.PulseEqApp

class MediaSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = PulseEqApp.instance
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "unknown"
                app.registerAppSession(sid, pkg)
                val label = resolveLabel(context, pkg)
                if (app.nowPlaying.value.sourceApp.isBlank()) {
                    app.updateNowPlaying(
                        app.nowPlaying.value.copy(
                            sourceApp = label,
                            packageName = pkg,
                            isPlaying = true
                        )
                    )
                }
            }
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                app.unregisterAppSession(sid)
            }
            "com.spotify.music.metadatachanged" -> {
                val track = intent.getStringExtra("track") ?: return
                val artist = intent.getStringExtra("artist") ?: "Spotify"
                app.updateNowPlaying(
                    app.nowPlaying.value.copy(
                        title = track,
                        artist = artist,
                        sourceApp = "Spotify",
                        packageName = "com.spotify.music",
                        hasMediaAccess = true
                    )
                )
            }
            "com.spotify.music.playbackstatechanged" -> {
                val playing = intent.getBooleanExtra("playing", false)
                app.updateNowPlaying(
                    app.nowPlaying.value.copy(
                        isPlaying = playing,
                        sourceApp = "Spotify",
                        packageName = "com.spotify.music",
                        hasMediaAccess = true
                    )
                )
            }
            "com.android.music.metachanged",
            "com.android.music.playstatechanged",
            "com.maxmpz.audioplayer.TRACK_CHANGED",
            "com.maxmpz.audioplayer.STATUS_CHANGED" -> {
                val track = intent.getStringExtra("track")
                    ?: intent.getStringExtra("title")
                val artist = intent.getStringExtra("artist")
                val playing = if (intent.hasExtra("playing")) {
                    intent.getBooleanExtra("playing", app.nowPlaying.value.isPlaying)
                } else {
                    app.nowPlaying.value.isPlaying
                }
                val cur = app.nowPlaying.value
                app.updateNowPlaying(
                    cur.copy(
                        title = track ?: cur.title,
                        artist = artist ?: cur.artist,
                        isPlaying = playing,
                        hasMediaAccess = true
                    )
                )
            }
        }
    }

    private fun resolveLabel(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
}
