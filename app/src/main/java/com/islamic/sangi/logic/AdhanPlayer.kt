package com.islamic.sangi.logic

import com.islamic.sangi.ui.screens.QuranAudio
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Android side of the HTML `playSound()` / `stopSound()` and the hidden `<audio id="adhanAudio">`.
 *
 *  - "default" -> soft chime, "bell" -> bell: synthesised by [ToneSynth] (the HTML uses Web Audio, not files).
 *  - "custom"  -> the audio file the person chose, copied into the app's private storage (HTML: IndexedDB "ic-audio").
 *  - "silent"  -> nothing.
 *
 * [playing] mirrors `!au.paused`: it is true only while the person's own file plays, and it is what shows the
 * "Stop Adhan" bar on the Adhan page. The built-in tones last about 3 s and never show the bar (same as the HTML).
 *
 * Call everything from the main thread (UI and ViewModels do).
 */
object AdhanPlayer {
    /** HTML MAXFILE. */
    const val MAX_FILE_BYTES = 15L * 1024 * 1024

    private val main = Handler(Looper.getMainLooper())
    private val mediaAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /** Prayer-time alerts (Step 7) play on the alarm volume, so a low media volume does not hide the adhan. */
    private val alarmAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /** Attributes of the sound that is playing / about to play; set by [play]. */
    private var attrs: AudioAttributes = mediaAttrs

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private var media: MediaPlayer? = null
    private var track: AudioTrack? = null
    private var trackEnd: Runnable? = null

    fun customFile(c: Context): File = File(c.applicationContext.filesDir, "adhan_custom")

    /** HTML `hasCustom`: a saved, non-empty file exists. */
    fun hasCustom(c: Context): Boolean = customFile(c).let { it.isFile && it.length() > 0L }

    /**
     * HTML playSound(). Returns true when a sound was started (false for "silent" or when nothing could play).
     * The caller picks which sound: for a preview it is the one just tapped, for alerts the saved one.
     * [alarm] = true for a prayer-time alert (alarm volume); previews on the pages use the media volume.
     */
    fun play(c: Context, sound: String, alarm: Boolean = false): Boolean {
        if (sound == "silent") return false
        stop()
        QuranAudio.pause() // HTML: starting one <audio> pauses the others (the Quran recitation yields to the adhan)
        attrs = if (alarm) alarmAttrs else mediaAttrs
        val app = c.applicationContext
        if (sound == "custom" && hasCustom(app)) {
            // HTML: if au.play() is rejected, fall back to the chime
            return startFile(app) || startTone("chime")
        }
        return startTone(if (sound == "bell") "bell" else "chime")
    }

    /** True while any sound (own file or built-in tone) is still playing. The alert service stops when this turns false. */
    fun isActive(): Boolean = media != null || track != null

    /** HTML stopSound() (also ends a running built-in tone, so two sounds never overlap). */
    fun stop() {
        releaseMedia()
        stopTrack()
    }

    // ---------------------------------------------------------------- the person's own file

    private fun startFile(app: Context): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(attrs)
            mp.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK) // keeps the CPU on while a long file plays with the screen off
            mp.setDataSource(customFile(app).absolutePath)
            mp.setOnPreparedListener { p -> if (media === p) p.start() }
            mp.setOnCompletionListener { p -> if (media === p) releaseMedia() }
            mp.setOnErrorListener { p, _, _ ->
                if (media === p) {
                    releaseMedia()
                    startTone("chime") // same fallback as a rejected au.play()
                }
                true
            }
            media = mp
            _playing.value = true
            mp.prepareAsync()
            true
        } catch (e: Exception) {
            if (media === mp) media = null
            _playing.value = false
            try { mp.release() } catch (ignored: Exception) {}
            false
        }
    }

    private fun releaseMedia() {
        val mp = media
        media = null
        _playing.value = false
        if (mp != null) {
            try { mp.setOnPreparedListener(null); mp.setOnCompletionListener(null); mp.setOnErrorListener(null) } catch (ignored: Exception) {}
            try { mp.release() } catch (ignored: Exception) {}
        }
    }

    // ---------------------------------------------------------------- built-in tones

    private fun startTone(kind: String): Boolean {
        stopTrack()
        var t: AudioTrack? = null
        try {
            val pcm = ToneSynth.pcm(kind)
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(ToneSynth.SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val created = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            t = created
            if (created.write(pcm, 0, pcm.size) != pcm.size) {
                created.release()
                return false
            }
            created.play()
            track = created
            val end = Runnable { if (track === created) stopTrack() }
            trackEnd = end
            // release after the sound has been played out (+0.4 s for the device's output latency)
            main.postDelayed(end, ToneSynth.durationMs(kind) + 400L)
            return true
        } catch (e: Exception) {
            try { t?.release() } catch (ignored: Exception) {}
            return false
        }
    }

    private fun stopTrack() {
        trackEnd?.let { main.removeCallbacks(it) }
        trackEnd = null
        val t = track
        track = null
        if (t != null) {
            try { t.stop() } catch (ignored: Exception) {}
            try { t.release() } catch (ignored: Exception) {}
        }
    }
}
