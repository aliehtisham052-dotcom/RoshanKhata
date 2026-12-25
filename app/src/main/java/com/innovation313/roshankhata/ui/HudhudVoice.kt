package com.innovation313.roshankhata.ui

import java.io.File
import android.os.Bundle
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.HudhudChirp
import com.innovation313.roshankhata.data.HudhudLips
import com.innovation313.roshankhata.data.HudhudPronounce
import com.innovation313.roshankhata.data.HudhudSay
import com.innovation313.roshankhata.data.HudhudSpeech
import com.innovation313.roshankhata.data.PaymentNotice
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Hudhud's voice (12 Nov 2026): the phone's own speech (TextToSpeech), as the payment voice uses it — only a voice
 * that is on the phone speaks, never one that needs the network (it would send a customer's name and an amount to
 * the engine's server: [PaymentNotice.offlineVoice]).
 *
 * 13 Nov 2026, the owner: "English aur Urdu ke ilawa doosri zabanon mein bolta hi nahi… poori statement bole… awaaz
 * professional ho… gap kabhi bahut kam, kabhi bahut zyada":
 *  - **Which voice** ([plan]): the app's language when the phone has a voice for it, and no other (14 Nov 2026,
 *    the owner): Urdu and Roman Urdu are said from the Urdu words (an Urdu voice is made for the Urdu script); a
 *    language the phone has no voice for (Sindhi, on every phone checked) is not spoken in another — the card says
 *    there is no voice for it and where to get one. (13 Nov it fell to the nearest: Sindhi to Urdu, Hindi to Urdu,
 *    the rest to English.)
 *  - **How it sounds**: the owner's style ([HudhudStyle], professional by default: the phone's own pace and pitch)
 *    and the voice he chose among the phone's own ([HudhudPrefs.voiceName]).
 *  - **Even pauses**: the whole answer is one utterance, so the voice keeps its own rhythm between sentences — no
 *    silences of ours between parts, which an engine adds its own pause to, longer or shorter by the punctuation.
 *    His name is said the way he chose for the language ([HudhudSay]), exclamations are said as full stops, and the
 *    shop's rupees in words.
 *
 * An answer the phone took and did not play — an error, or no start at all — is tried once more after a moment, and
 * only then reported ([Listener.onFailed]): he never goes silent without saying so. Played as an assistant's answer
 * (USAGE_ASSISTANT; media before Android 8), so the volume keys set it while the sheet is open. Each answer stops the
 * one before it; the sheet shuts the engine when it closes. Called on the main thread, where its state lives and its
 * answers come; every call into the engine itself (its voices, setVoice, speak, stop, shutdown, its name) runs on the
 * speech line ([LINE], 2 Dec 2026, the ANR audit's M1): each is a binder call into the engine's process, which can wait
 * seconds while that process starts or loads a voice. An answer the engine gives after the voice was let go
 * ([shutdown]) or after another answer took its place is dropped ([engineTurn], [turn]).
 */
class HudhudVoice(context: Context) {

    /** What the sheet hears of the speech, on the main thread. */
    interface Listener {
        fun onStart() {}
        fun onDone() {}
        /** The engine was stopped by something that is not Hudhud (a call, another app): not the end of the answer. */
        fun onInterrupted() = onDone()
        /** The phone took the words and did not play them, twice over. */
        fun onFailed() {}
    }

    /** One of the phone's own voices for Hudhud's language: the engine's name for it, the country it speaks as and the engine's grade ([HudhudVoiceLabel]). */
    data class Choice(val name: String, val country: String = "", val quality: Int = Voice.QUALITY_NORMAL)

    /**
     * Who speaks and in what words: [words] is a context in the language said ([language] its key: "ur", "en"…), with
     * [voice] the phone's voice for it. Always the app's own language: with no voice for it there is no plan at all.
     */
    class Plan internal constructor(
        val voice: Voice,
        val words: Context,
        val language: String
    )

    private val app = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private val waiting = ArrayList<(TextToSpeech?) -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    // What is being said. [current] is this try's id; each of its parts is "$current#n".
    private var current: String? = null
    private var lastPart: String? = null
    private var listener: Listener? = null
    private var started = false
    private var words: String? = null
    private var tries = 0
    private var pending: Runnable? = null

    /** Moves on at every [shutdown]: an engine's answer asked before is for an engine let go, and is dropped. */
    private var engineTurn = 0

    /** Moves on at every stop ([stopNow]) and [shutdown]: a voice set for an answer since stopped or replaced is dropped. */
    private var turn = 0

    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (Build.VERSION.SDK_INT >= 26) AudioAttributes.USAGE_ASSISTANT else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** How far his beak is open while he speaks or calls. */
    val mouth = HudhudLips.Mouth()

    // The engine calls these on a thread of its own: each is handed to the main thread, where the state lives.
    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            val now = SystemClock.uptimeMillis()
            main.post {
                // A start that comes after its answer was stopped opens no beak.
                if (utteranceId != null && ours(utteranceId)) mouth.started(utteranceId, now)
                started(utteranceId)
            }
        }

        override fun onDone(utteranceId: String?) {
            main.post { if (utteranceId != null && utteranceId == lastPart && ours(utteranceId)) finish() }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            main.post { if (ours(utteranceId)) failedTry() }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            main.post { if (ours(utteranceId)) failedTry() }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            // [interrupted]: stopped in the middle by the phone, not said to its end (22 Dec 2026, BC-1599).
            main.post { if (ours(utteranceId)) finish(interrupted) }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            if (utteranceId != null) mouth.word(utteranceId, SystemClock.uptimeMillis(), end - start, frame)
        }

        // The sound itself, a copy of it before it is heard (Android 7+): his beak goes with it ([HudhudLips.Mouth]). Read for its loudness alone, on
        // the engine's own thread, and kept nowhere.
        override fun onBeginSynthesis(utteranceId: String?, sampleRateInHz: Int, audioFormat: Int, channelCount: Int) {
            if (utteranceId != null && !utteranceId.endsWith(WARM)) mouth.begin(utteranceId, sampleRateInHz, channelCount, audioFormat == AudioFormat.ENCODING_PCM_16BIT)
        }

        override fun onAudioAvailable(utteranceId: String?, audio: ByteArray?) {
            if (utteranceId != null && audio != null) mouth.add(utteranceId, audio)
        }
    }

    private fun ours(id: String?): Boolean {
        val c = current ?: return false
        return id != null && id.startsWith("$c#")
    }

    private fun started(id: String?) {
        if (!ours(id) || started) return
        started = true
        cancelPending()
        listener?.onStart()
    }

    /** What was being said is over: its listener hears so once. */
    private fun finish(interrupted: Boolean = false) {
        mouth.clear()
        cancelPending()
        current = null
        lastPart = null
        words = null
        val l = listener
        listener = null
        if (interrupted) l?.onInterrupted() else l?.onDone()
    }

    /**
     * The phone did not play this try: once more after a moment (the engine may have been busy with another app's
     * sound, or still loading the voice), then the listener hears that it failed.
     */
    private fun failedTry() {
        val text = words
        mouth.clear()
        cancelPending()
        current = null
        lastPart = null
        tts?.let { t -> LINE.run { t.stop() } }
        if (tries < RETRIES && text != null && listener != null) {
            tries++
            val again = Runnable {
                pending = null
                val t = tts
                if (t != null && listener != null) play(t, text) else finish()
            }
            pending = again
            main.postDelayed(again, RETRY_MS)
        } else {
            val l = listener
            listener = null
            words = null
            l?.onFailed()
        }
    }

    private fun cancelPending() {
        pending?.let { main.removeCallbacks(it) }
        pending = null
    }

    /**
     * Runs [then] with the engine once it is up, or with null when the phone has none. Main thread. Making the engine
     * only binds to its service (Android answers in [TextToSpeech.OnInitListener], later, on the main thread); nothing
     * here waits for the engine's process.
     */
    private fun withEngine(then: (TextToSpeech?) -> Unit) {
        if (failed) { then(null); return }
        if (ready) { then(tts); return }
        waiting += then
        if (tts != null) return
        // An engine let go while it was still starting answers nobody: its answer made the next one, not started yet, "ready" (R8c-23).
        val mine = engineTurn
        tts = runCatching {
            engineMaker(app, TextToSpeech.OnInitListener { status ->
                main.post {
                    if (mine != engineTurn) return@post
                    ready = status == TextToSpeech.SUCCESS
                    failed = !ready
                    if (ready) runCatching {
                        tts?.setAudioAttributes(attributes)
                        tts?.setOnUtteranceProgressListener(progress)
                    }
                    val all = ArrayList(waiting); waiting.clear()
                    all.forEach { it(if (ready) tts else null) }
                }
            })
        }.getOrNull()
        if (tts == null) {
            failed = true
            val all = ArrayList(waiting); waiting.clear()
            all.forEach { it(null) }
        }
    }

    /**
     * Wakes the engine before the first answer and lets it load the voice he speaks with (22 Dec 2026, BC-1598: only the engine was woken).
     * His name is made into a sound file, never played (25 Dec 2026, BC-3907, the owner's recording: ten seconds before the first
     * greeting was heard): twenty milliseconds of silence asked nothing of the voice itself. Nothing is done over an answer in hand.
     */
    fun warmUp() = plan { p ->
        val t = tts
        if (p == null || t == null || current != null || listener != null) return@plan
        val word = p.words.getString(R.string.hudhud_name)
        LINE.run {
            if (t.setVoice(p.voice) == TextToSpeech.SUCCESS) t.synthesizeToFile(word, Bundle(), File(app.cacheDir, "hudhud_warm.wav"), "hudhud$WARM")
        }
    }

    /** The app's own language key: "ur" for Urdu and Roman Urdu alike (said from the Urdu words). */
    private fun appKey(): String {
        val l = AppLanguage.context(app).resources.configuration.locales[0]
        return when (l.language) {
            "id" -> "in"
            else -> l.language
        }
    }

    /** The voice's locale for a language key, as the engine names its voices. */
    private fun localeOf(key: String): Locale = when (key) {
        "ur" -> Locale("ur", "PK")
        "en" -> Locale.ENGLISH
        else -> Locale(key)
    }

    /** The words of a language key: the app's strings in it. */
    private fun wordsOf(key: String): Context = localized(
        when (key) {
            "en" -> Locale.ENGLISH
            else -> Locale(key)
        }
    )

    /**
     * Which voice speaks and in what words; [then] gets null when the phone has no offline voice for any of them. The
     * engine's voices are read on the speech line; [then] hears on the main thread, and not at all once the engine
     * was let go meanwhile (as words waiting for an engine that is going were always dropped).
     */
    fun plan(then: (Plan?) -> Unit) {
        withEngine { t ->
            if (t == null) { then(null); return@withEngine }
            val want = appKey()
            val asked = engineTurn
            LINE.ask(null, { planOn(t, want) }) { p -> if (asked == engineTurn) then(p) }
        }
    }

    /**
     * [plan]'s choice, on the speech line: a voice of the app's own language [key], or none (14 Nov 2026, the owner: "Sindhi ko Urdu
     * mein na bole" — each language is spoken in its own words and its own voice, or not at all). With none the card says so
     * ([R.string.hudhud_no_voice]) and the answer is read on the screen. Roman Urdu is Urdu ([appKey]).
     */
    private fun planOn(t: TextToSpeech, key: String): Plan? {
        val voices = offlineVoices(t, key)
        val chosenName = HudhudPrefs.voiceName(app, key)
        val v = voices.firstOrNull { it.name == chosenName } ?: voices.firstOrNull() ?: return null
        return Plan(v, wordsOf(key), key)
    }

    /** [plan], waited for. */
    suspend fun plan(): Plan? = suspendCancellableCoroutine { wait -> plan { p -> if (wait.isActive) wait.resume(p) } }

    /**
     * Says [text] with [plan]'s voice, made ready for it ([forVoice]); [listener] hears it start, each word, the end or
     * a failure. [style] overrides the owner's choice (the settings' sample), [nameWay] and [wayOf] the ways he chose
     * to have his name and the words he can choose by ear ([HudhudPronounce]) said. [chirp]: the little call that goes
     * before the answer when the owner has bird calls on — the answer starts when it has ended, not over it; a stop
     * during it cancels the answer like any other.
     */
    fun speak(
        text: String, plan: Plan, listener: Listener, style: HudhudStyle? = null, nameWay: Int? = null,
        wayOf: ((HudhudPronounce.Word) -> Int)? = null, chirp: HudhudChirp.Kind? = null
    ) {
        withEngine { t ->
            if (t == null) { listener.onFailed(); return@withEngine }
            // What was being said ends now (its listener hears the end), and this answer is the one being said: a stop
            // or another answer before the engine has taken the voice ends it the same way.
            stopNow()
            this.listener = listener
            val mine = turn
            val said = forVoice(text, plan, nameWay, wayOf).takeIf { it.isNotBlank() }
            val s = style ?: HudhudPrefs.style(app)
            val rate = s.rate * HudhudPrefs.pace(app)
            val pitch = s.pitch
            // The voice is set on the speech line, and with it the pace and pitch the engine reads at the next speak.
            LINE.ask(false, {
                val usable = runCatching { t.setVoice(plan.voice) == TextToSpeech.SUCCESS }.getOrDefault(false)
                if (usable && said != null) runCatching {
                    t.setSpeechRate(rate)
                    t.setPitch(pitch)
                }
                usable
            }) { usable -> voiceSet(t, mine, usable, said, listener, chirp) }
        }
    }

    /**
     * The engine has taken (or refused) the voice for the answer of [mine]: it is said now, unless a stop, another
     * answer or the engine's end came meanwhile — then that already told its listener, and nothing more is done.
     */
    private fun voiceSet(t: TextToSpeech, mine: Int, usable: Boolean, said: String?, listener: Listener, chirp: HudhudChirp.Kind?) {
        if (mine != turn || this.listener !== listener) return
        if (!usable) { this.listener = null; listener.onFailed(); return }
        if (said == null) { this.listener = null; listener.onDone(); return }
        words = said
        tries = 0
        val lead = chirp?.let { HudhudChirpPlayer.play(app, it) { sounds -> called(it, sounds) } } ?: 0
        if (lead <= 0) {
            play(t, said)
            return
        }
        // [stopNow] takes this wait away with everything else that was pending, so it runs only if nothing stopped it.
        val go = Runnable {
            pending = null
            val engine = tts
            if (engine != null) play(engine, said) else finish()
        }
        pending = go
        callFor = go
        main.postDelayed(go, lead.toLong())
    }

    /** What waits for the call before the words. */
    private var callFor: Runnable? = null

    /** The call [kind] sounds, and his beak opens with it; or the phone would not play it, and the words are not kept waiting for it. */
    private fun called(kind: HudhudChirp.Kind, sounds: Boolean) {
        val go = callFor
        callFor = null
        if (sounds) { if (go != null && pending === go) mouth.call(HudhudChirp.samples(kind), HudhudChirp.SAMPLE_RATE, SystemClock.uptimeMillis()); return }
        if (go == null || pending !== go) return
        main.removeCallbacks(go)
        go.run()
    }

    /**
     * Says what [textIn] writes in the voice's words (the settings' samples, the sheet's own sentences); [noVoice]
     * runs instead when the phone has no offline voice at all. [voiceName] overrides the chosen voice.
     */
    fun speak(
        textIn: (Context) -> String,
        listener: Listener,
        noVoice: () -> Unit,
        style: HudhudStyle? = null,
        voiceName: String? = null,
        nameWay: Int? = null,
        wayOf: ((HudhudPronounce.Word) -> Int)? = null,
        chirp: HudhudChirp.Kind? = null
    ) {
        plan { p ->
            if (p == null) { noVoice(); return@plan }
            val say = { chosen: Voice? ->
                val use = if (chosen != null) Plan(chosen, p.words, p.language) else p
                val text = runCatching { textIn(use.words) }.getOrNull().orEmpty()
                speak(text, use, listener, style, nameWay, wayOf, chirp)
            }
            val t = tts
            if (voiceName == null || t == null) { say(null); return@plan }
            // The voice he picked by name, found among the engine's on the speech line.
            val asked = engineTurn
            LINE.ask(null, { offlineVoices(t, p.language).firstOrNull { it.name == voiceName } }) { chosen ->
                if (asked == engineTurn) say(chosen)
            }
        }
    }

    /**
     * [text] as the voice should get it: the marks for the eye gone, his name his way, the words the owner chose a way
     * for said that way ([wayOf]; his kept choice until given), calm stops, and the shop's money in words in the voice's
     * language — the rupee from the app's own words ("%s روپے", "%s rupees"), every other currency by its name in the
     * language from the phone's own tables ([HudhudMoneyWords]: "1250 UAE dirhams"), a figure counted to the currency's
     * own decimals (a dinar to a thousandth). A sign the owner typed himself, which names no currency, is left as it is.
     */
    fun forVoice(text: String, plan: Plan, nameWay: Int? = null, wayOf: ((HudhudPronounce.Word) -> Int)? = null): String {
        val sign = Currency.symbol
        val rupee = sign == Currency.DEFAULT || sign == "₹"
        val iso = if (rupee) null else HudhudMoneyWords.isoOf(sign)
        val rupees: ((String) -> String)? = when {
            rupee -> { digits -> plan.words.getString(R.string.paisa_rupees, digits) }
            iso != null -> { digits -> HudhudMoneyWords.say(digits, iso, plan.language) ?: "$sign $digits" }
            else -> null
        }
        val clean = HudhudSpeech.clean(text.replace('−', '-').replace(" · ", ", ").replace("·", ","))
            .replace('\n', ' ')
        return HudhudSay.forVoice(
            clean, plan.language, nameWay ?: HudhudPrefs.nameWay(app, plan.language), rupees,
            signs = if (rupee) null else listOf(sign),
            wayOf = wayOf ?: { word -> HudhudPrefs.wayOf(app, word, plan.language) },
            decimals = Currency.decimals(sign)
        )
    }

    /**
     * Plays [text] as one utterance, so the voice keeps its own even pauses between the sentences; only an answer
     * longer than the engine takes at once is cut, at a sentence's end. Watched until it starts.
     */
    private fun play(t: TextToSpeech, text: String) {
        val max = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(4000) - 100
        val parts = if (text.length <= max) listOf(text) else chunks(text, max)
        val id = "hudhud-" + System.nanoTime()
        current = id
        started = false
        lastPart = "$id#${parts.size - 1}"
        // Handed to the engine on the speech line; whether it took them comes back here.
        LINE.ask(false, {
            var ok = true
            parts.forEachIndexed { i, part ->
                if (ok) {
                    val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    ok = t.speak(part, mode, null, "$id#$i") == TextToSpeech.SUCCESS
                }
            }
            ok
        }) { ok -> taken(id, ok) }
    }

    /**
     * The engine took the words of try [id], or refused them. Nothing is done for a try that is no longer the one
     * being said (stopped, finished or replaced meanwhile); one already started needs no watch.
     */
    private fun taken(id: String, ok: Boolean) {
        if (current != id) return
        if (!ok) { failedTry(); return }
        if (started) return
        // A voice that takes the words and never starts them is given up on after a while, as a failed try.
        val watch = Runnable {
            pending = null
            if (current == id && !started) failedTry()
        }
        pending = watch
        main.postDelayed(watch, START_WAIT_MS)
    }

    /** [text] in pieces of at most [max] characters, each ending at a sentence's end where one falls. */
    private fun chunks(text: String, max: Int): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        // A sentence longer than the engine takes is said in pieces, cut at a space; its rest was never said (R8c-24).
        val parts = HudhudSpeech.parts(text).flatMap { s ->
            val left = ArrayList<String>()
            var from = 0
            while (s.length - from > max) {
                val cut = s.lastIndexOf(' ', from + max).takeIf { it > from } ?: (from + max)
                left += s.substring(from, cut)
                from = cut
                while (from < s.length && s[from] == ' ') from++
            }
            if (from < s.length) left += s.substring(from)
            left
        }
        for (s in parts) {
            if (sb.isNotEmpty() && sb.length + 1 + s.length > max) {
                out += sb.toString()
                sb.setLength(0)
            }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(s)
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out.ifEmpty { listOf(text.take(max)) }
    }

    /** Stops what is being said; its listener hears the end. */
    fun stop() {
        stopNow()
    }

    private fun stopNow() {
        mouth.clear()
        cancelPending()
        turn++
        val had = current != null || listener != null
        current = null
        lastPart = null
        words = null
        tts?.let { t -> LINE.run { t.stop() } }
        if (had) {
            val l = listener
            listener = null
            l?.onDone()
        }
    }

    /** Lets the engine go. */
    fun shutdown() {
        mouth.clear()
        cancelPending()
        turn++
        engineTurn++
        current = null
        lastPart = null
        listener = null
        words = null
        val t = tts
        tts = null; ready = false; failed = false
        waiting.clear()
        // After what was given before it (a stop, a speak): the engine hears its end last.
        if (t != null) LINE.run { runCatching { t.stop() }; t.shutdown() }
    }

    /** The phone's own voices for the language he speaks, best first; empty when it has none (or no engine). */
    fun voices(then: (List<Choice>) -> Unit) {
        plan { p ->
            val t = tts
            if (p == null || t == null) { then(emptyList()); return@plan }
            val asked = engineTurn
            LINE.ask(emptyList(), { offlineVoices(t, p.language).map { Choice(it.name, it.locale.country.orEmpty(), it.quality) } }) { list ->
                if (asked == engineTurn) then(list)
            }
        }
    }

    /** The language key his voices are kept under now ([plan]'s: "ur", "en"…); the app's own before the engine wakes. */
    fun languageKey(then: (String) -> Unit) {
        plan { p -> then(p?.language ?: appKey()) }
    }

    /** The phone's speech engine (its package), to open its own voice downloads; null when there is none. */
    fun engine(then: (String?) -> Unit) {
        withEngine { t ->
            if (t == null) { then(null); return@withEngine }
            val asked = engineTurn
            LINE.ask(null, { runCatching { t.defaultEngine }.getOrNull() }) { name -> if (asked == engineTurn) then(name) }
        }
    }

    /** Every voice of [key]'s language on the phone, never one that needs the network, best first. On the speech line. */
    private fun offlineVoices(t: TextToSpeech, key: String): List<Voice> {
        // The engine hands a set: by name first, so voices of one grade keep one order ("Voice 1" stays Voice 1).
        val voices = runCatching { t.voices }.getOrNull()?.sortedBy { it.name } ?: return emptyList()
        val locale = localeOf(key)
        // Indonesian goes by two codes ("in" on older phones, "id"): either is the language.
        val keys = if (key == "in" || key == "id") listOf("in", "id") else listOf(locale.language)
        return runCatching {
            keys.flatMap { k ->
                PaymentNotice.offlineVoices(voices, k, locale.country) { v ->
                    PaymentNotice.VoiceFacts(
                        language = v.locale.language,
                        country = v.locale.country,
                        needsNetwork = v.isNetworkConnectionRequired,
                        notInstalled = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in v.features.orEmpty(),
                        quality = v.quality
                    )
                }
            }.distinct()
        }.getOrDefault(emptyList())
    }

    private fun localized(locale: Locale): Context {
        val config = Configuration(app.resources.configuration)
        config.setLocale(locale)
        return app.createConfigurationContext(config)
    }

    companion object {
        /** The thread every call into the engine runs on, in the order given ([SpeechLine]); answers come to main. */
        private val LINE = SpeechLine("hudhud-speech") { r -> Handler(Looper.getMainLooper()).post(r) }

        /** Makes the engine; a test puts in one of its own (a slow voice list, a refused voice). */
        @androidx.annotation.VisibleForTesting
        internal var engineMaker: (Context, TextToSpeech.OnInitListener) -> TextToSpeech = { c, l -> TextToSpeech(c, l) }

        /** A failed try is tried this many times more. */
        private const val RETRIES = 1

        /** The wait before the one more try. */
        private const val RETRY_MS = 700L

        /** The end of the id of the silent piece that wakes the voice: no beak moves for it. */
        private const val WARM = "-warm"

        /** How long a voice may take to start (a voice loading for the first time takes a second or two). */
        private const val START_WAIT_MS = 8000L

        /**
         * Opens the phone's own place to download voices ([engine]'s, else the phone's speech settings): a voice for
         * a language the phone lacks, or more voices for it. Nothing is added to the app. False when the phone has
         * neither screen.
         */
        fun openVoiceDownloads(activity: Activity, engine: String?): Boolean {
            val ways = listOf(
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply { engine?.let { setPackage(it) } },
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
                Intent("com.android.settings.TTS_SETTINGS")
            )
            for (way in ways) {
                try {
                    activity.startActivity(way.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return true
                } catch (e: ActivityNotFoundException) {
                    // the next way
                } catch (e: SecurityException) {
                    // the next way
                }
            }
            return false
        }
    }
}
