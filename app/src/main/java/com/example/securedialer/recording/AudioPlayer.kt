package com.example.securedialer.recording

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Small MediaPlayer wrapper whose state is Compose-observable. Call [release] when the screen leaves. */
class AudioPlayer(context: Context) {

    private val ctx = context.applicationContext
    private var player: MediaPlayer? = null
    private var prepared = false

    var current: RecordingItem? by mutableStateOf(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)

    fun play(item: RecordingItem) {
        if (current?.uri == item.uri) {
            toggle()
            return
        }
        release()
        current = item
        error = null
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setDataSource(ctx, item.uri)
            mp.setOnPreparedListener {
                prepared = true
                durationMs = it.duration
                it.start()
                playing = true
            }
            mp.setOnCompletionListener {
                playing = false
                positionMs = durationMs
            }
            mp.setOnErrorListener { _, _, _ ->
                error = "Can't play this recording"
                release()
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            error = "Can't play this recording"
            release()
        }
    }

    fun toggle() {
        val mp = player ?: return
        if (!prepared) return
        try {
            if (mp.isPlaying) {
                mp.pause()
                playing = false
            } else {
                // Restart if it already finished.
                if (positionMs >= durationMs - 50) mp.seekTo(0)
                mp.start()
                playing = true
            }
        } catch (e: IllegalStateException) {
            release()
        }
    }

    fun seekTo(ms: Int) {
        val mp = player ?: return
        if (!prepared) return
        runCatching {
            mp.seekTo(ms)
            positionMs = ms
        }
    }

    /** Refreshes [positionMs]; called about 4 times a second while playing. */
    fun poll() {
        val mp = player ?: return
        if (prepared && playing) runCatching { positionMs = mp.currentPosition }
    }

    fun release() {
        runCatching { player?.release() }
        player = null
        prepared = false
        playing = false
        positionMs = 0
        durationMs = 0
        current = null
    }
}
