package com.pulseeq.studio.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import com.pulseeq.studio.PulseEqApp
import com.pulseeq.studio.model.MediaTrackInfo

class MediaSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = PulseEqApp.instance
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "unknown"
                app.registerAppSession(sid, pkg)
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
                        packageName = "com.spotify.music"
                    )
                )
            }
            "com.spotify.music.playbackstatechanged" -> {
                val playing = intent.getBooleanExtra("playing", false)
                app.updateNowPlaying(
                    app.nowPlaying.value.copy(
                        isPlaying = playing,
                        sourceApp = "Spotify",
                        packageName = "com.spotify.music"
                    )
                )
            }
        }
    }
}
