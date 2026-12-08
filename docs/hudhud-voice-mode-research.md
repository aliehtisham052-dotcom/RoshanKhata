# Hudhud's voice conversation: research (8 Dec 2026)

Why: the owner, on the APK of e73c382 (7 and 8 Dec 2026): the microphone "behaves strangely", "it doesn't cover up", he
cannot tell when it is listening or when it will run; he wants it to work like the big assistants' voice mode — hear the
WHOLE sentence and answer when he has finished. This note is what the official sources say, and what was decided from it.
The design is `shared/.../data/HudhudVoiceMode.kt`; the flow is `docs/hudhud-mic-flow.md`.

## (a) Which extras control the end of speech, and where they are ignored

- `RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS`: "Note that it is extremely rare you'd want to
  specify this value in an intent. Generally, it should be specified only when it is also used as the value for
  EXTRA_SEGMENTED_SESSION … Depending on the recognizer implementation, these values may have no effect."
  `..._POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS` and `..._MINIMUM_LENGTH_MILLIS` carry the same warning.
  [RecognizerIntent](https://developer.android.com/reference/android/speech/RecognizerIntent)
- Google's own recogniser has ignored the timing extras in some app versions (Google app 5.11–6.1, 2016; reported fixed
  later) — the known case behind "may have no effect".
  [Stack Overflow answer](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/a/38150919)
- `EXTRA_PARTIAL_RESULTS`: "The server may ignore a request for partial results in some or all cases";
  `onPartialResults` "may be called zero, one or multiple times … depending on the speech recognition service
  implementation". [RecognitionListener](https://developer.android.com/reference/android/speech/RecognitionListener)

Conclusion: no extra can be trusted to stop the recogniser cutting the owner off. The APP must decide the end of the turn
and keep the turn open across the recogniser's own session ends. The app still asks for a long silence (3 s) — a
recogniser that honours it ends fewer sessions early.

## (b) Android 13+: segmented sessions, own audio, the phone's own recogniser

- Added in API 33: `RecognitionListener.onSegmentResults(Bundle)` and `onEndOfSegmentedSession()`
  ([API 33 diff](https://developer.android.com/sdk/api_diff/33/changes/android.speech.RecognitionListener)), and on
  `RecognizerIntent` `EXTRA_SEGMENTED_SESSION`, `EXTRA_AUDIO_SOURCE` (+ `_CHANNEL_COUNT`, `_ENCODING`, `_SAMPLING_RATE`),
  `EXTRA_ENABLE_FORMATTING`, `EXTRA_HIDE_PARTIAL_TRAILING_PUNCTUATION`, `EXTRA_MASK_OFFENSIVE_WORDS`, `EXTRA_BIASING_STRINGS`
  ([API 33 diff](https://developer.android.com/sdk/api_diff/33/changes/android.speech.RecognizerIntent)).
- `EXTRA_SEGMENTED_SESSION`: a string naming `EXTRA_AUDIO_SOURCE`, `EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS` or
  `EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS`; when supported, results come in segments through
  `onSegmentResults` and the session ends with `onEndOfSegmentedSession`; "Depending on the recognizer implementation, this
  value may have no effect." [RecognizerIntent](https://developer.android.com/reference/android/speech/RecognizerIntent)
- `EXTRA_AUDIO_SOURCE`: a `ParcelFileDescriptor` of audio the app opened; "The recognition session will end when and only
  when the audio is closed" — the fully app-controlled route, but the app must then run its own `AudioRecord` and pipe.
- `SpeechRecognizer`: "not intended to be used for continuous recognition, which would consume a significant amount of
  battery and bandwidth"; methods only on the main thread; `stopListening`: "clients must wait until onResults or onError
  … before calling startListening again". `createOnDeviceSpeechRecognizer` and `isOnDeviceRecognitionAvailable` are marked
  "Deprecated in API level 10000" (a future release) on the current page.
  [SpeechRecognizer](https://developer.android.com/reference/android/speech/SpeechRecognizer)

Decision: on Android 13+ with the phone's own recogniser (the app's preferred, private route since D10) each turn asks for
a segmented session typed `EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS` (30 s): one session for the whole turn, the
pieces joined, Hudhud's watch stops it. Everywhere else (and where a recogniser ignores the ask) the turn re-opens a
session the recogniser ended early, invisibly. `EXTRA_AUDIO_SOURCE` (own `AudioRecord`) was NOT taken now: it is the
cleanest control and would also give a real level meter, but whether the phones' recognisers accept it is unknown and it
cannot be compiled or tried here; it is the next step if the mic report shows sessions still being cut on 13+.
The deprecation of `createOnDeviceSpeechRecognizer` names no replacement yet; the app keeps using it behind its checks.

## (c) The recogniser's start/stop sound

- There is no API to turn the recogniser's own earcon off. Extras such as `android.speech.extra.BEEP_SOUND=false` are
  "ignored on some devices/engines" (Android 14/15, Samsung and Pixel, Google's engine).
  [android/media-samples #116](https://github.com/android/media-samples/issues/116)
- The usual workaround mutes the music/system/notification streams around `startListening`; it changes the user's other
  apps' sound, a stream muted this way "may lock the phone in this mode", and muting several streams can crash with "Not
  allowed to change Do Not Disturb state".
  [Stack Overflow](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/25538752/how-to-mute-the-beep-sound-for-speechrecognizer)

Decision: no muting of anyone's volume (the owner's rule: nothing done behind his back). The legitimate routes taken: fewer
sessions (the segmented session on 13+; silent re-opens bounded to two a turn and never for a session that ended at once);
Hudhud's own "ready" bird call only on the owner's tap, never when the conversation listens again; the halo says
"listening" instead of a sound. Whether a given phone's recogniser plays its sound per session can only be heard on that
phone; the mic report counts the sessions (MIC_START, REARM_SILENT).

## (d) End-of-turn detection, as the big assistants do it

- Silence alone cuts people off: a VAD-only system "interrupts them anyway" when they pause mid-thought; LiveKit waits
  between 0.5 s (`min_delay`) and 3.0 s (`max_delay`) after speech, longer when its model judges the sentence unfinished.
  [LiveKit turn detector](https://docs.livekit.io/agents/build/turns/turn-detector.md)
- AssemblyAI does "not endpoint on silence alone": after a short silence it checks whether the words read as complete; if
  not, the turn stays open until `max_turn_silence` (640–1280 ms by mode; 2560 ms in one model).
  [AssemblyAI turn detection](https://www.assemblyai.com/docs/universal-streaming/turn-detection)
- OpenAI's Realtime API: `server_vad` with `silence_duration_ms` (its example: 500 ms), or `semantic_vad` whose eagerness
  "low will let the user take their time to speak". [OpenAI VAD](https://developers.openai.com/api/docs/guides/realtime-vad.md)

Decision (offline, no model): content-aware silence (`HudhudVoiceMode.quietFor`). 1.2 s of quiet only after a plainly complete
sentence (`HudhudListen.QUIET_MS`), 2.5 s after a word that joins to more or an amount (`OPEN_QUIET_MS`, "Bilal ko…", "…paanch
sau"), 2.2 s after anything else (`NEUTRAL_QUIET_MS`: "Bilal ka hisaab … batao" — review, 8 Dec 2026), at most 15 s a sentence; a session the
recogniser ended on a plainly complete sentence (a verb, a request, a question word last, a sentence mark —
`HudhudVoiceMode.endsComplete`) is answered at once. Only time the microphone listened counts as silence
(`resumeQuiet`, `deafPause`). The recogniser's level (`onRmsChanged`) is NOT used to judge the end: a shop is noisy, and
energy alone would keep the turn open on a passing motorcycle; it drives the halo only. The recogniser's own
`onBeginningOfSpeech` and partial words are the speech signal. 10 s of total silence ends the conversation calmly.

## (e) Echo and barge-in

- `AcousticEchoCanceler`: an audio pre-processor attached to an `AudioRecord`'s session; `isAvailable()` says whether the
  device has one; some devices insert one by default. [AcousticEchoCanceler](https://developer.android.com/reference/android/media/audiofx/AcousticEchoCanceler)
  It needs the app's own `AudioRecord` — the recogniser's microphone is the recogniser's.

Decision: half duplex — the microphone is never open while Hudhud speaks (as since 7 Dec: `silence()` before every start,
re-open only after his answer ended by itself, `AFTER_SPEECH_MS` after a cut). Barge-in is by TAP: a tap while he speaks stops
him and listens at once; a tap while he works an answer out changes nothing (KEEP — the question is never thrown away; the
button rests dimmed meanwhile). Voice barge-in needs echo cancelling on the app's own audio (the `EXTRA_AUDIO_SOURCE`
route) and is not built.

## (f) Audio focus

- An app that outputs audio "should request audio focus"; from Android 8 with an `AudioFocusRequest`, released with
  `abandonAudioFocusRequest`; `AUDIOFOCUS_GAIN_TRANSIENT` for a short time when the previous holder should pause; automatic
  ducking "is not performed when the user is listening to speech content".
  [Manage audio focus](https://developer.android.com/media/optimize/audio-focus)
- The microphone in use shows Android 12's privacy indicator for at least 5 seconds after each use
  ([Privacy indicators](https://source.android.com/docs/core/permissions/privacy-indicators)), so a session restarted
  within a turn does not blink it.

Decision: `HudhudFocus` holds `AUDIOFOCUS_GAIN_TRANSIENT` (USAGE_ASSISTANT, speech) only with the app in front and while the
conversation lasts, he listens or his voice speaks (never for a typed question only being worked out), and lets it go
otherwise and when the app goes to the background (which also ends the conversation): another app's music pauses and comes
back; no volume is touched.

## What only a phone can confirm

Whether the owner's recogniser honours the segmented session (the mic report shows SEGMENT rows), plays a sound per session,
answers "busy"/"client" when opened again quickly (FRESH rows), and how long it takes to be ready again (the gap in which a
word can be lost, about 0.3–0.6 s after a cut; HudhudVoiceModeTest shows it).
