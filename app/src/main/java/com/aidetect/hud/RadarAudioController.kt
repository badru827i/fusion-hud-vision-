package com.aidetect.hud

import android.content.Context
import android.media.MediaPlayer
import android.util.Base64
import java.io.File

/**
 * Plays the supplied 10-second radar reverse sweep only while radar scanning is active.
 * The audio is stored as a text asset so the original uploaded effect can be versioned in Git.
 */
class RadarAudioController(private val context: Context) {
    private var player: MediaPlayer? = null
    private var scanning = false
    private var soundEnabled = true

    fun setScanning(value: Boolean) {
        scanning = value
        syncPlayback()
    }

    fun setSoundEnabled(value: Boolean) {
        soundEnabled = value
        syncPlayback()
    }

    private fun syncPlayback() {
        if (scanning && soundEnabled) {
            runCatching {
                val media = player ?: createPlayer().also { player = it }
                if (!media.isPlaying) {
                    media.seekTo(0)
                    media.start()
                }
            }
        } else {
            player?.let { media ->
                runCatching {
                    if (media.isPlaying) media.pause()
                    media.seekTo(0)
                }
            }
        }
    }

    private fun createPlayer(): MediaPlayer {
        val encoded = context.assets.open("radar_reverse_10s.mp3.b64").bufferedReader().use { it.readText() }
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        val audioFile = File(context.cacheDir, "radar_reverse_10s.mp3")
        audioFile.writeBytes(bytes)
        return MediaPlayer().apply {
            setDataSource(audioFile.absolutePath)
            isLooping = true
            setVolume(0.72f, 0.72f)
            prepare()
        }
    }

    fun release() {
        player?.release()
        player = null
    }
}