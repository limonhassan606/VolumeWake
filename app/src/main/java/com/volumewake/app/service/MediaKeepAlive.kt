package com.volumewake.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.volumewake.app.AppContainer
import com.volumewake.app.core.VolumeKey

/**
 * Keeps an *active, playing* MediaSession with remote volume control alive, backed by a looping
 * silent audio track.
 *
 * Why: Android routes hardware volume keys to the "priority" media session, even with the screen
 * off. By being that session we keep receiving volume key events in situations where the
 * accessibility key filter does not (the fallback path), and the playing audio track makes
 * phone-maker battery managers treat the app like a music player.
 *
 * The cost is a small, constant audio-path wake-up - which is why it can be turned off in
 * Triggers > Reliability.
 */
class MediaKeepAlive(private val context: Context, private val c: AppContainer) {

    private val main = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var track: AudioTrack? = null

    val isRunning: Boolean get() = session != null

    fun start() {
        if (session != null) return
        try {
            val provider = object : VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
                override fun onAdjustVolume(direction: Int) {
                    // Called on a binder thread: hop to the main thread.
                    val key = when {
                        direction > 0 -> VolumeKey.UP
                        direction < 0 -> VolumeKey.DOWN
                        else -> return
                    }
                    main.post { c.input.onMediaAdjust(key) }
                }
            }
            val s = MediaSession(context, "VolumeWakeKeepAlive")
            s.setPlaybackToRemote(provider)
            s.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(0L)
                    .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
                    .build(),
            )
            s.isActive = true
            session = s
            c.runtime.keepAliveActive.value = true

            if (!startSilence()) c.runtime.lastError.value = RuntimeError.AUDIO_FAILED
        } catch (t: Throwable) {
            Log.e(TAG, "media session failed", t)
            c.runtime.lastError.value = RuntimeError.MEDIA_SESSION_FAILED
            stop()
        }
    }

    fun stop() {
        try {
            track?.let {
                try {
                    it.stop()
                } catch (e: IllegalStateException) {
                }
                it.release()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "track release failed", t)
        }
        track = null
        try {
            session?.let {
                it.isActive = false
                it.release()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "session release failed", t)
        }
        session = null
        c.runtime.keepAliveActive.value = false
    }

    /** One second of silence, looped forever. MODE_STATIC means no feeder thread and no CPU use. */
    private fun startSilence(): Boolean = try {
        val bytes = SAMPLE_RATE * 2 // mono, 16-bit
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(ByteArray(bytes), 0, bytes)
        t.setLoopPoints(0, SAMPLE_RATE, -1)
        t.play()
        track = t
        true
    } catch (t: Throwable) {
        Log.e(TAG, "silent audio failed", t)
        false
    }

    private companion object {
        const val TAG = "VolumeWake"
        const val SAMPLE_RATE = 8000
    }
}
