package com.innovation313.roshankhata.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import com.innovation313.roshankhata.data.HudhudListen

/**
 * The phone's audio focus for Hudhud's voice conversation (8 Dec 2026; docs/hudhud-voice-mode-research.md, Android's
 * "Manage audio focus"): while the conversation lasts, or his voice says an answer, the app holds TRANSIENT focus as an
 * assistant (USAGE_ASSISTANT, speech) — another app's music or video pauses (or ducks) so it is neither mixed into his voice
 * nor heard by the microphone as the owner's words — and lets it go the moment the look is idle, so that music comes back.
 * Whether to hold it is [com.innovation313.roshankhata.data.HudhudVoiceMode.holdsFocus]; this class only asks Android, once
 * per change, and never touches anyone's volume. A refusal (a phone call holds the audio) changes nothing else: the
 * conversation goes on and the report notes FOCUS 2. Main thread; [release] when the sheet closes.
 */
class HudhudFocus(
    context: Context,
    /** Another app took the sound: for good (music started, true) or for a while (a call, a navigation voice, false). Main thread. */
    private val onLost: (Boolean) -> Unit = {}
) {

    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var held = false

    /** Whether Android really gave the sound: held, not only asked for (a call holds it: refused). */
    var granted = false
        private set

    // Focus lost to another app (22 Dec 2026, BC-1599: it was ignored, and he spoke or listened over a call). Which loss matters is the sheet's
    // to say: the phone's own recogniser takes the focus for a while too. Regained: nothing to do.
    private val onChange = AudioManager.OnAudioFocusChangeListener { change ->
        if (!held) return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> { granted = false; onLost(true) }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { granted = false; onLost(false) }
            AudioManager.AUDIOFOCUS_GAIN -> granted = true
        }
    }

    // Typed Any so that no field of this class names an API 26 class on Android 7 (ART resolves it only inside the checks).
    private val request: Any? = if (Build.VERSION.SDK_INT >= 26) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(onChange)
            .build()
    } else null

    /** Holds the focus when [want], lets it go when not; asks Android only when that changes. */
    fun hold(want: Boolean) {
        if (want == held) return
        if (want) take() else release()
    }

    // Before Android 8 the stream form is the only one (deprecated in 26, still the way on 24 and 25).
    @Suppress("DEPRECATION")
    private fun take() {
        val a = audio ?: return
        granted = runCatching {
            if (Build.VERSION.SDK_INT >= 26) a.requestAudioFocus(request as AudioFocusRequest)
            else a.requestAudioFocus(onChange, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        // Held as asked either way (a refusal is not asked again and again with every change of look); let go at the end.
        held = true
        HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.FOCUS, if (granted) 1 else 2)
    }

    /** Lets the focus go (the conversation is over, or the sheet closed). */
    @Suppress("DEPRECATION")
    fun release() {
        if (!held) return
        held = false
        granted = false
        val a = audio ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) a.abandonAudioFocusRequest(request as AudioFocusRequest)
            else a.abandonAudioFocus(onChange)
        }
        HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.FOCUS, 0)
    }
}
