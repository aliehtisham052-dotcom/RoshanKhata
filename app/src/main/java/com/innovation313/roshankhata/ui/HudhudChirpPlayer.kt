package com.innovation313.roshankhata.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.innovation313.roshankhata.data.HudhudChirp
import java.util.concurrent.Executors

/**
 * Plays Hudhud's little bird calls ([HudhudChirp]: made as numbers, so no sound file and nothing added to the app)
 * when the owner has them on ([HudhudPrefs.chirps]) — 14 Nov 2026, the owner: "cartoonish, interacting awaaz".
 *
 * One short static sound on the phone's own audio track, played as an assistant's sound (USAGE_ASSISTANT; media before
 * Android 8) so the volume keys treat it as they treat his voice. It plays on a thread of its own, one at a time, and
 * the track is let go as soon as it has played. [play] hands back how long the sound lasts so that whatever follows
 * (the microphone, the answer) waits for it instead of talking over it, and 0 when nothing plays. A phone that cannot
 * make the track plays nothing and nothing else changes.
 */
object HudhudChirpPlayer {

    /** A moment past the end of the sound before the track is let go, so its last samples are not cut. */
    private const val HOLD_MARGIN_MS = 80L

    private val main = Handler(Looper.getMainLooper())

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "hudhud-chirp").apply { isDaemon = true } }

    // Each sound is a few thousand numbers: made once.
    private val made = HashMap<HudhudChirp.Kind, ShortArray>()

    @Synchronized
    private fun samplesOf(kind: HudhudChirp.Kind): ShortArray = made.getOrPut(kind) { HudhudChirp.samples(kind) }

    /**
     * Plays [kind] when bird calls are on and the phone is not on silent; returns its length in milliseconds, or 0 when nothing plays. [heard] is told on the
     * main thread whether it really sounds: true as it begins (his beak opens with it), false when the phone would not play it, so that what waits for
     * the call goes on at once (R8a-01, 23 Dec 2026: the microphone and the answer waited for a call nobody heard).
     */
    fun play(context: Context, kind: HudhudChirp.Kind, heard: (Boolean) -> Unit = {}): Int {
        val app = context.applicationContext
        if (!HudhudPrefs.chirps(app) || silent(app)) return 0
        return playAlways(kind, heard)
    }

    /** On silent or on vibrate (a bird does not call out in a mosque because a sheet was opened), or with the volume of his voice at nothing: nobody would hear it, so nothing waits for it. */
    internal fun silent(app: Context): Boolean = runCatching {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }.getOrDefault(false)

    /** Plays [kind] whatever the switch says: the voice settings' own buttons to hear each call. */
    fun playAlways(kind: HudhudChirp.Kind, heard: (Boolean) -> Unit = {}): Int {
        val pcm = samplesOf(kind)
        val millis = HudhudChirp.durationMillis(kind)
        worker.execute {
            var told = false
            val began = { told = true; main.post { heard(true) }; Unit }
            runCatching { hold(pcm, millis, began) }
            if (!told) main.post { heard(false) }
        }
        return millis
    }

    /** Plays [pcm] once, tells [began] when it sounds, and lets the track go; it returns at once when the phone will not play it. On the chirp thread. */
    internal fun hold(pcm: ShortArray, millis: Int, began: () -> Unit, watch: (AudioTrack) -> Unit = {}) {
        val attributes = AudioAttributes.Builder()
            .setUsage(if (Build.VERSION.SDK_INT >= 26) AudioAttributes.USAGE_ASSISTANT else AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(HudhudChirp.SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            // A static track has the state NO_STATIC_DATA until all its sound is written, and only then INITIALIZED (Android's reference): asked
            // before the write it was never ready, and no call was ever heard.
            if (track.state == AudioTrack.STATE_UNINITIALIZED) return
            val sound = HudhudChirp.bytes(pcm)
            if (track.write(sound, 0, sound.size) != sound.size) return
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.play()
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) return
            began()
            watch(track)
            Thread.sleep(millis + HOLD_MARGIN_MS)
        } finally {
            runCatching { track.release() }
        }
    }
}
