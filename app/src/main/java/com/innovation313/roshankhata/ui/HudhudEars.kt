package com.innovation313.roshankhata.ui

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.data.HudhudListen
import com.innovation313.roshankhata.data.HudhudVoiceMode
import com.innovation313.roshankhata.data.VoiceLanguage

/**
 * Hudhud's own ears (13 Nov 2026, the owner: "Google ke baghair, direct Hudhud se poochhein, Hudhud khud bataye"):
 * the phone's speech service through [SpeechRecognizer], without the voice-search box, while his sheet shows him
 * listening and the words as they are heard.
 *
 * Where the words are made out: on the phone itself when it has the language (Android 12+,
 * createOnDeviceSpeechRecognizer; Android 13+ asks first which languages it has, and can download one: [downloadPack]
 * — the phone's own pack, nothing added to the app); else through the phone's speech service while there is internet,
 * as the voice-search box does. Without internet and without the language on the phone he says so ([Trouble]) instead
 * of opening a box that fails. Nothing is recorded or kept: the words come back as text.
 *
 * When the question is over is his to judge too (13 Nov 2026, the owner: "recognizer chalta hi rehta hai… response
 * bahut late"): a phone's recogniser may keep listening for seconds after the last word. He watches the words as they
 * come; once they have not changed for [QUIET_MS] (longer, [OPEN_QUIET_MS], when the last word joins to more or is an
 * amount: "Ali ka…", "… paanch sau", [HudhudListen.unfinished]) he closes the microphone himself, and if the recogniser
 * does not then hand over its words within [FINAL_WAIT_MS] the last words heard are the question. Nothing heard for
 * [NOTHING_MS] is nothing heard; no question runs past [LONGEST_MS] from its first word. A recogniser that ends in an
 * error after words were heard has still been heard. The rules are [HudhudListen]'s (4 Dec 2026, the owner's video):
 * the recogniser is asked for a longer silence than his own waits so it never ends the sentence first; one that ends by
 * itself on an unfinished sentence ("Bilal ko") is listened on once and the words joined.
 *
 * One tap = one listening = one recogniser session (7 Dec 2026, the owner: "mic 5 second mein 3-4 baar on/off hota hai";
 * docs/hudhud-mic-flow.md): a session that ends with nothing heard is not started again (each start is a new session, the
 * phone's mic-in-use mark again); every change of where the listening stands goes through [HudhudListen.next] ([state]),
 * so the sheet is told "listening" once and given one outcome; no session opens within [HudhudListen.MIN_GAP_MS] of the last
 * one's close; and each step is noted in the in-memory mic report ([HudhudListen.micLog]) — times, events and the
 * recogniser's error codes, never a word.
 *
 * One tap is one TURN (8 Dec 2026, the voice conversation, [HudhudVoiceMode]; docs/hudhud-mic-flow.md): the APP ends the
 * owner's sentence, not the recogniser. A session the recogniser closed by itself while the turn is still open is opened
 * again at once and invisibly ([turnGoesOn]: words that go on, a pause shorter than the quiet wait, or silence early in the
 * turn — HudhudListen.listenOnAfterSilence through [HudhudVoiceMode.afterSessionEnd]); its words are joined to the turn's
 * ([HudhudListen.joined]); the time the microphone was not listening between two sessions is not counted as silence
 * ([HudhudVoiceMode.resumeQuiet]). A recogniser that answers "busy" or loses its service when opened again is made anew once
 * ([freshAgain]). Android 13+ with the phone's own recogniser asks for a segmented session ([segmentedIntent]): one session
 * for the whole turn, its pieces through onSegmentResults, ended by Hudhud's watch. The sheet hears "listening" once and one
 * outcome per turn, as before.
 *
 * The class needs RECORD_AUDIO (Android's rule for SpeechRecognizer); without it the sheet uses the voice-search box
 * as before. Main thread only; [destroy] when the sheet closes.
 *
 * "Only listen on this phone (never online)" (16 Nov 2026, audit T14): while it is on the online recogniser is never
 * created, whatever the network — the words are made out on the phone or not at all ([ListenRoute]), and [online]
 * answers false so the sheet does not reach for the voice-search box either.
 *
 * Audio goes online only after the owner's yes (25 Nov 2026, D10, [ListenChoice]): where the phone has the language's
 * pack the words are made out there, silently; where it has none and nothing was chosen yet he asks once ([askOnline],
 * [ListenAsk]: Google's online recogniser — "your voice goes to Google" — or type instead) and the phone remembers the
 * answer ([ListenChoiceStore]); the voice settings' switch changes it later. Nothing chosen counts as "only on this
 * phone" everywhere ([phoneOnly], [online]). A "type instead", or a question closed unanswered, never blocks typing: the
 * sheet is told [Trouble.NOT_OFFLINE_HERE], which points at typing.
 */
class HudhudEars(private val context: Context, private val heard: Callbacks) {

    interface Callbacks {
        /** The microphone is open: he can be spoken to. */
        fun onListening()
        /** The words so far, as they are heard. */
        fun onPartial(words: String)
        /** How loud the voice is, 0 to 1. */
        fun onLevel(level: Float)
        /** The recogniser heard the speech end ([ended]), or hears it again after all. Only for the word on the sheet. */
        fun onSpeechEnd(ended: Boolean) {}
        /** The recogniser's guesses, best first. */
        fun onHeard(guesses: List<String>)
        fun onTrouble(trouble: Trouble)
    }

    /** Why nothing was heard. */
    enum class Trouble {
        /** Silence, or nothing it could make out. */
        NOTHING_HEARD,
        /** No internet, and this phone cannot hear on its own. */
        OFFLINE,
        /** No internet; the phone can hear this language on its own once its pack is downloaded ([downloadPack]). */
        PACK_MISSING,
        /** No internet; the phone cannot hear this language on its own. */
        NOT_OFFLINE_HERE,
        /** The microphone is in use elsewhere. */
        BUSY,
        /** The microphone could not be used (no permission after all, or an audio fault). */
        MIC,
        /** Anything else: the recogniser did not answer. */
        OTHER;

        /** The same trouble in the shared rule's words ([HudhudListen.troubleCard]). */
        val shared: HudhudListen.MicTrouble
            get() = when (this) {
                NOTHING_HEARD -> HudhudListen.MicTrouble.NOTHING_HEARD
                OFFLINE -> HudhudListen.MicTrouble.OFFLINE
                PACK_MISSING -> HudhudListen.MicTrouble.PACK_MISSING
                NOT_OFFLINE_HERE -> HudhudListen.MicTrouble.NOT_OFFLINE_HERE
                BUSY -> HudhudListen.MicTrouble.BUSY
                MIC -> HudhudListen.MicTrouble.MIC
                OTHER -> HudhudListen.MicTrouble.OTHER
            }
    }

    private var recognizer: SpeechRecognizer? = null
    private var downloader: SpeechRecognizer? = null
    private var packTag: String? = null

    // The app's language of the listening in hand, for the question about going online (it asks, then starts again).
    private var appTagNow: String = ""

    // The question about going online, while it is on the screen; [askId] tells a stale answer from the present one.
    private var asking: Dialog? = null
    private var askId = 0

    // His own end of speech: what was heard last, when it last changed, and whether he has closed the microphone.
    private val main = Handler(Looper.getMainLooper())
    private var heardSoFar: String? = null
    private var changedAt = 0L
    private var readyAt = 0L
    private var closingAt = 0L
    private var watch: Runnable? = null

    // One question across the recogniser's own sessions (4 Dec 2026, [HudhudListen]): when the microphone first opened, when
    // the first word came, how often a silent session was started again (at most HudhudListen.SILENT_RESTARTS), how often
    // unfinished words were carried on, the words carried, and the request to start the recogniser again with.
    private var openedAt = 0L
    private var firstWordAt = 0L
    private var restarts = 0
    private var carried = 0
    private var before: String? = null
    private var lastIntent: Intent? = null

    // The voice conversation's turn (8 Dec 2026, [HudhudVoiceMode]): how many sessions this turn opened, when the one in hand
    // started, the silence really heard before the last one closed (-1: none to carry), fresh recognisers made, segments
    // come, whether the turn listens on the phone itself, and when the recogniser last said the speech ended.
    private var sessions = 0
    private var sessionAt = 0L
    private var heardQuiet = -1L
    private var fresh = 0
    private var segments = 0
    private var onDeviceNow = false
    private var speechEndAt = 0L
    private var rearmAt = 0L

    // Review of 8 Dec 2026. [autoTurn]: this turn is the conversation's own listening (the owner did not tap for it), so a fault
    // with nothing heard ends calmly. [turnId] moves on with every new turn: a fresh recogniser's delayed start for an older
    // turn does nothing ([freshAgain]). [freshPending] is that delayed start, taken away by [cancel]. [rearming]: a session was
    // opened again and its start is still posted — a second end callback of the old session (onResults then onError, as some
    // phones send) is ignored until it ran, so one end never re-opens twice.
    private var autoTurn = false
    private var turnId = 0
    private var freshPending: Runnable? = null
    private var rearming = false

    /**
     * Where this listening stands (7 Dec 2026, [HudhudListen.MicState]): every change goes through [step], which follows
     * [HudhudListen.next]'s table and ignores (and reports) an event not allowed in the state — so the sheet hears
     * "listening" once per listening and one outcome per listening, however the recogniser's callbacks come.
     */
    var state = HudhudListen.MicState.IDLE
        private set

    /** How the last listening ended (the conversation listens again only after words: [HudhudListen.reopen]). */
    var lastEnd: HudhudListen.MicEnd? = null
        private set

    /** When the microphone was last let go (uptime ms; 0: never): no new session opens within [HudhudListen.MIN_GAP_MS]. */
    var lastClosedAt = 0L
        private set

    // The recogniser in hand was asked to listen (the microphone was really in use), so its release counts as a close.
    private var micInUse = false

    // The wait for the recogniser's first word of itself after startListening (ready, words or a fault), BC-791: run out while
    // still ARMING, the recogniser is let go and the listening fails; taken away on every way out ([stopReadyWait]).
    private var readyWait: Runnable? = null

    // The phone's one mic report, in memory only ([HudhudListen.MicLog]): times, events and codes, never a word.
    private val log = HudhudListen.micLog

    private fun now() = SystemClock.uptimeMillis()

    /** One step of the table; false (and a line in the report) when [event] is not allowed now. */
    private fun step(event: HudhudListen.MicEvent): Boolean {
        val to = HudhudListen.next(state, event)
        if (to == null) {
            // An expected duplicate (a second "ready" while open) is not written: the report keeps its rows for anomalies (BC-793).
            if (HudhudListen.reportIgnored(state, event)) log.note(now(), HudhudListen.MicNote.IGNORED, event.ordinal)
            return false
        }
        state = to
        return true
    }

    /** Whether he is listening, or getting ready to (a second tap stops it). */
    val listening: Boolean
        get() = HudhudListen.busy(state)

    /** Whether the microphone is open and taking the voice: a stop then makes out what was said; before, nothing was. */
    val open: Boolean
        get() = state == HudhudListen.MicState.LISTENING || state == HudhudListen.MicState.HEARING ||
            state == HudhudListen.MicState.CLOSING

    // The wait before the microphone opens when a little call plays first, or the gap after the last session (see [start]).
    private var lead: Runnable? = null

    /**
     * Starts ONE listening in the app's language ([appTag]): on the phone when it has it, else online, else says why.
     * [leadMillis]: a little call ([HudhudChirp.Kind.READY]) is playing, so the microphone opens when it has ended and
     * does not hear it. The microphone also waits until [HudhudListen.MIN_GAP_MS] has passed since the last session closed
     * ([HudhudListen.gapWait]), whoever asks. During that wait he counts as getting ready to listen ([listening], not
     * [open]): a stop in it cancels, as a stop before the microphone opens always did. [again]: the conversation listening
     * again by itself, for the report.
     */
    fun start(appTag: String, leadMillis: Long = 0L, again: Boolean = false) {
        cancel()
        // A new turn starts with no words: the last turn's words must never be answered again by this one's fault or silence
        // (the outcome's rule is "words win", [HudhudVoiceMode.wordsWin]).
        heardSoFar = null
        before = null
        autoTurn = again
        turnId++
        val t = now()
        val session = log.newSession()
        log.note(t, if (again) HudhudListen.MicNote.REOPEN else HudhudListen.MicNote.ARM, session)
        step(HudhudListen.MicEvent.ARM)
        val gap = HudhudListen.gapWait(t, lastClosedAt)
        if (leadMillis > 0L) log.note(t, HudhudListen.MicNote.CHIRP_WAIT, leadMillis.toInt())
        if (gap > leadMillis) log.note(t, HudhudListen.MicNote.GAP_WAIT, gap.toInt())
        val wait = maxOf(leadMillis, gap)
        if (wait <= 0L) {
            begin(appTag)
            return
        }
        val go = Runnable {
            lead = null
            if (state == HudhudListen.MicState.ARMING) begin(appTag)
        }
        lead = go
        main.postDelayed(go, wait)
    }

    /** The call the microphone waited for does not sound: it opens now, but never sooner after the last listening than it must. [least]: what else it waits for. */
    fun hurry(least: Long = 0L) {
        val go = lead ?: return
        main.removeCallbacks(go)
        val gap = maxOf(least, HudhudListen.gapWait(now(), lastClosedAt))
        if (gap > 0L) main.postDelayed(go, gap) else go.run()
    }

    private fun begin(appTag: String) {
        appTagNow = appTag
        // [online] already answers false until the owner said yes to the online recogniser (and while the switch keeps
        // listening on this phone): the online recogniser is never a way here then ([ListenRoute], [ListenChoice]).
        val keepOnPhone = phoneOnly(context)
        val online = online(context)
        val tag = VoiceLanguage.preferred(appTag).firstOrNull()
        when (ListenRoute.first(Build.VERSION.SDK_INT, offlineCapable(context), online, keepOnPhone)) {
            ListenRoute.Way.ASK_PHONE -> if (Build.VERSION.SDK_INT >= 33) startChecked(appTag, tag, online)
            ListenRoute.Way.ON_PHONE -> {
                val r = if (Build.VERSION.SDK_INT >= 31) runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull() else null
                if (r != null) {
                    recognizer = r
                    listen(r, intent(tag), onDevice = true)
                } else startOnline(tag, online)
            }
            ListenRoute.Way.ONLINE, ListenRoute.Way.NOT_HERE -> startOnline(tag, online)
        }
    }

    /** Android 13+: the phone says which languages it has on itself; one it has is heard there, privately. */
    @RequiresApi(33)
    private fun startChecked(appTag: String, tag: String?, online: Boolean) {
        val r = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        if (r == null) {
            startOnline(tag, online)
            return
        }
        recognizer = r
        log.note(now(), HudhudListen.MicNote.ASK_PHONE)
        // One answer is taken, and no answer is one too (22 Dec 2026, BC-1599: a speech service being updated never answered, and the sheet
        // said "listening" until it was closed): after [HudhudListen.SUPPORT_WAIT_MS] it is taken as not able to say.
        var answered = false
        fun cannotSay() {
            // The service cannot say what it has: online it is asked as before; offline (or on this phone only) it is tried on the
            // phone anyway.
            if (ListenRoute.supportUnknown(online) == ListenRoute.Next.GO_ONLINE) { drop(r); startOnline(tag, true) }
            else listen(r, intent(tag), onDevice = true)
        }
        main.postDelayed({
            if (!answered && recognizer === r) {
                answered = true
                log.note(now(), HudhudListen.MicNote.NO_READY, 1)
                cannotSay()
            }
        }, HudhudListen.SUPPORT_WAIT_MS)
        val callback = object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                if (answered || recognizer !== r) return
                answered = true
                val installed = exact(appTag, support.installedOnDeviceLanguages)
                val downloadable = exact(appTag, support.supportedOnDeviceLanguages + support.pendingOnDeviceLanguages)
                packTag = downloadable ?: installed
                when (ListenRoute.afterSupport(installed != null, downloadable != null, online)) {
                    ListenRoute.Next.LISTEN_HERE -> listen(r, intent(installed ?: tag), onDevice = true)
                    ListenRoute.Next.GO_ONLINE -> { drop(r); startOnline(tag, true) }
                    // No pack on the phone and no yes to the online recogniser: asked once when there is internet to use it
                    // (D10), else said as before.
                    ListenRoute.Next.PACK_MISSING -> { drop(r); if (!askedInstead()) failed(Trouble.PACK_MISSING) }
                    ListenRoute.Next.NOT_HERE -> { drop(r); if (!askedInstead()) failed(Trouble.NOT_OFFLINE_HERE) }
                }
            }

            override fun onError(error: Int) {
                if (answered || recognizer !== r) return
                answered = true
                cannotSay()
            }
        }
        // Some phones' services throw instead of answering.
        if (runCatching { r.checkRecognitionSupport(intent(tag), ContextCompat.getMainExecutor(context), callback) }.isFailure && !answered) {
            answered = true
            cannotSay()
        }
    }

    /** The online recogniser; [online] is false while the owner keeps listening on this phone, so it is never made then. */
    private fun startOnline(tag: String?, online: Boolean) {
        if (!online) {
            if (askedInstead()) return
            // On this phone only, with internet or without: "this phone can't hear this language" is the truth, not "no
            // internet".
            val keepOnPhone = phoneOnly(context)
            failed(if (offlineCapable(context) || keepOnPhone) Trouble.NOT_OFFLINE_HERE else Trouble.OFFLINE)
            return
        }
        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (r == null) {
            failed(Trouble.OTHER)
            return
        }
        recognizer = r
        listen(r, intent(tag), onDevice = false)
    }

    // ---------------------------------------------------------------------------------------------- the one outcome

    /** The words are the question: the listening's one outcome. */
    private fun heardWords(words: List<String>) {
        // Words handed over straight from a session that showed none as it went (or that never said it was ready, BC-790):
        // they were heard all the same.
        if (state == HudhudListen.MicState.LISTENING || state == HudhudListen.MicState.ARMING) step(HudhudListen.MicEvent.WORDS)
        stopReadyWait()
        if (!step(HudhudListen.MicEvent.HEARD)) return
        lastEnd = HudhudListen.MicEnd.HEARD
        log.note(now(), HudhudListen.MicNote.HEARD, words.size)
        heard.onHeard(words)
    }

    /** Nothing was heard: ended calmly (the sheet writes one line, says nothing, opens nothing). */
    private fun nothing() {
        // Words on the screen always get their answer (8 Dec 2026): a silent end after words is the words.
        heardSoFar?.takeIf { HudhudVoiceMode.wordsWin(it) }?.let { so ->
            log.note(now(), HudhudListen.MicNote.WORDS_KEPT, -1)
            heardWords(listOf(so))
            return
        }
        stopReadyWait()
        if (!step(HudhudListen.MicEvent.NOTHING)) return
        lastEnd = HudhudListen.MicEnd.NOTHING
        log.note(now(), HudhudListen.MicNote.NOTHING)
        heard.onTrouble(Trouble.NOTHING_HEARD)
    }

    /** Why nothing could be heard: the listening's one outcome. */
    private fun failed(trouble: Trouble) {
        if (trouble == Trouble.NOTHING_HEARD) { nothing(); return }
        // Words on the screen always get their answer (8 Dec 2026, the owner: "words written on top, no result follows"): a
        // fault after words (network, server, audio, a recogniser that could not start again) ends the turn with them.
        heardSoFar?.takeIf { HudhudVoiceMode.wordsWin(it) }?.let { so ->
            log.note(now(), HudhudListen.MicNote.WORDS_KEPT, trouble.ordinal)
            heardWords(listOf(so))
            return
        }
        stopReadyWait()
        if (!step(HudhudListen.MicEvent.FAILED)) return
        lastEnd = HudhudListen.MicEnd.FAILED
        log.note(now(), HudhudListen.MicNote.TROUBLE, trouble.ordinal)
        heard.onTrouble(trouble)
    }

    /** What was heard so far is the question, or nothing was heard. */
    private fun endWith(so: String?) {
        if (so != null) heardWords(listOf(so)) else nothing()
    }

    /**
     * Opens [r] for a new turn ([newTurn], the tap's or the conversation's listening) or for the same turn with a recogniser
     * made anew ([freshAgain]: nothing of the turn is forgotten). A new turn on Android 13+ with the phone's own recogniser asks
     * for a segmented session ([segmentedIntent]).
     */
    private fun listen(r: SpeechRecognizer, intent: Intent, onDevice: Boolean, newTurn: Boolean = true) {
        val request = if (newTurn && HudhudVoiceMode.segmented(Build.VERSION.SDK_INT, onDevice) && Build.VERSION.SDK_INT >= 33) {
            segmentedIntent(intent)
        } else intent
        if (newTurn) {
            heardSoFar = null
            openedAt = 0L
            firstWordAt = 0L
            restarts = 0
            carried = 0
            before = null
            sessions = 0
            heardQuiet = -1L
            fresh = 0
            segments = 0
            speechEndAt = 0L
        }
        closingAt = 0L
        onDeviceNow = onDevice
        lastIntent = request
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer !== r) return
                stopReadyWait()
                readyAt = now()
                log.note(readyAt, HudhudListen.MicNote.READY)
                if (openedAt == 0L) openedAt = readyAt
                // A session's length is counted from ready, not from startListening (review, 8 Dec 2026: the recogniser's
                // warm-up counted as listening, so a session's real silence was misjudged).
                sessionAt = readyAt
                // Before words the quiet clock is the turn's own (the watch reads openedAt). After words, a session opened
                // again goes on from the silence really heard before the last one closed: the time between them heard nothing.
                if (heardSoFar == null) changedAt = readyAt
                else if (heardQuiet >= 0L) changedAt = HudhudVoiceMode.resumeQuiet(readyAt, heardQuiet)
                heardQuiet = -1L
                heard.onSpeechEnd(false)
                // Once per listening: the carry-on's session is ready again in HEARING, which the table ignores — the sheet
                // is not told "listening" a second time and no ready call plays.
                if (step(HudhudListen.MicEvent.OPENED)) heard.onListening()
                startWatch(r)
            }

            override fun onBeginningOfSpeech() {
                if (recognizer !== r) return
                changedAt = now()
                log.note(changedAt, HudhudListen.MicNote.SPEECH)
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Roughly -2 dB (quiet) to 10 dB (a voice close by), made 0 to 1.
                if (recognizer === r) heard.onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (recognizer !== r) return
                speechEndAt = now()
                heard.onSpeechEnd(true)
            }

            override fun onError(error: Int) {
                if (recognizer !== r || rearming) return
                val so = heardSoFar
                val t = now()
                log.note(t, HudhudListen.MicNote.ERROR, error)
                // One rule for every phone's error codes ([HudhudVoiceMode.afterError]).
                val closing = closingAt > 0L
                when (HudhudVoiceMode.afterError(error, closing, so != null, sessions > 1 || autoTurn, HudhudVoiceMode.FRESH_RETRIES - fresh)) {
                    HudhudVoiceMode.ErrorWay.ENDED -> {
                        // The recogniser ended its session by itself (silence, no match, a phone's "client" end): the turn goes
                        // on in a new session while it is open, else ends with what was heard, or calmly with nothing.
                        if (!closing && turnGoesOn(r, so, t)) return
                        drop(r)
                        endWith(so)
                        return
                    }
                    HudhudVoiceMode.ErrorWay.FRESH -> {
                        freshAgain(r, error)
                        return
                    }
                    HudhudVoiceMode.ErrorWay.WORDS -> {
                        // A real fault after words: they are the question (never a fault card over words on the screen).
                        drop(r)
                        log.note(t, HudhudListen.MicNote.WORDS_KEPT, error)
                        endWith(so)
                        return
                    }
                    HudhudVoiceMode.ErrorWay.NOTHING -> {
                        // A session the owner did not ask for himself failed with nothing heard: ended calmly, never a fault
                        // card or the voice-search box in the middle of a conversation (review, 8 Dec 2026).
                        drop(r)
                        nothing()
                        return
                    }
                    HudhudVoiceMode.ErrorWay.FAULT -> Unit
                }
                drop(r)
                // Words were heard and then it ended in silence or a fault of its own: those words are the question.
                if (so != null && error in HEARD_THEN_ENDED) heardWords(listOf(so))
                // The phone's own recogniser lacks the language (12, 13), no yes to the online one yet: asked once (D10).
                else if (onDevice && (error == 12 || error == 13) && askedInstead()) Unit
                else failed(troubleOf(error, onDevice))
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== r || rearming) return
                val guesses = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    .map { it.trim() }.filter { it.isNotEmpty() }.map { HudhudListen.joined(before, it) }.distinct()
                val so = heardSoFar
                val t = now()
                log.note(t, HudhudListen.MicNote.RESULTS, guesses.size)
                val best = guesses.firstOrNull() ?: so
                if (closingAt == 0L) {
                    // Ended by the recogniser, not by Hudhud's watch or the owner's stop: the turn may go on in a new session.
                    if (best != null && so == null) {
                        // Words only in the results (no partials came, maybe no ready either): they were heard, and the owner
                        // has been quiet since the recogniser heard his speech end.
                        if (state == HudhudListen.MicState.LISTENING || state == HudhudListen.MicState.ARMING) {
                            step(HudhudListen.MicEvent.WORDS)
                        }
                        changedAt = if (speechEndAt > 0L) speechEndAt else t
                        if (firstWordAt == 0L) firstWordAt = changedAt
                    }
                    if (turnGoesOn(r, best, t)) return
                }
                drop(r)
                when {
                    guesses.isNotEmpty() -> heardWords(guesses)
                    else -> endWith(so)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== r) return
                val said = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
                // Before the ready call too (BC-790): the recogniser was listening after all.
                val beforeReady = state == HudhudListen.MicState.ARMING
                val firstWords = state == HudhudListen.MicState.LISTENING || beforeReady
                if (!step(HudhudListen.MicEvent.WORDS)) return
                if (beforeReady) {
                    stopReadyWait()
                    if (openedAt == 0L) openedAt = now()
                    // No ready call came, so the watch that ends the question was never started: it starts with the words.
                    startWatch(r)
                }
                val words = HudhudListen.joined(before, said)
                if (words != heardSoFar) {
                    heardSoFar = words
                    changedAt = now()
                    if (firstWordAt == 0L) firstWordAt = changedAt
                }
                // The first words of a listening are noted (when, not what); later ones are not, so the report keeps room.
                if (firstWords) log.note(changedAt, HudhudListen.MicNote.FIRST_WORDS)
                heard.onPartial(words)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}

            /**
             * Android 13+, a segmented session ([segmentedIntent]): one piece of the turn, said and finished by a pause. Joined
             * to the turn's words like a session's ([HudhudListen.joined]); the turn goes on — Hudhud's watch ends it.
             */
            override fun onSegmentResults(segmentResults: Bundle) {
                if (recognizer !== r) return
                val seg = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
                segments++
                log.note(now(), HudhudListen.MicNote.SEGMENT, segments)
                val beforeReady = state == HudhudListen.MicState.ARMING
                if (state == HudhudListen.MicState.LISTENING || beforeReady) step(HudhudListen.MicEvent.WORDS)
                if (beforeReady) {
                    stopReadyWait()
                    if (openedAt == 0L) openedAt = now()
                    startWatch(r)
                }
                val words = HudhudListen.joined(before, seg)
                before = words
                if (words != heardSoFar) {
                    heardSoFar = words
                    changedAt = now()
                    if (firstWordAt == 0L) firstWordAt = changedAt
                }
                heard.onPartial(words)
            }

            /** The segmented session is over (Hudhud's watch stopped it, or the recogniser's own limit): the turn's words. */
            override fun onEndOfSegmentedSession() {
                if (recognizer !== r || rearming) return
                val so = heardSoFar
                val t = now()
                log.note(t, HudhudListen.MicNote.SEGMENT_END)
                if (closingAt == 0L && turnGoesOn(r, so, t)) return
                drop(r)
                endWith(so)
            }
        })
        try {
            val code = when {
                !newTurn -> 4
                request !== intent -> 3
                onDevice -> 1
                else -> 0
            }
            log.note(now(), HudhudListen.MicNote.MIC_START, code)
            micInUse = true
            sessions++
            sessionAt = now()
            r.startListening(request)
        } catch (e: Exception) {
            drop(r)
            // A recogniser made anew for the same turn ([freshAgain]) that cannot start: the words heard are still the question.
            if (newTurn) failed(Trouble.OTHER) else endWith(heardSoFar)
            return
        }
        // Neither ready nor a fault may ever come (BC-791): the microphone is not held for ever with a Stop button on the sheet.
        stopReadyWait()
        // A recogniser made after he was asked starts while the state is still "listening" from the first one (R8a-21).
        val again = madeAfterAsk
        madeAfterAsk = false
        val wait = Runnable {
            readyWait = null
            if (recognizer === r && (again || HudhudListen.readyWaitOver(state))) {
                log.note(now(), HudhudListen.MicNote.NO_READY)
                drop(r)
                failed(Trouble.OTHER)
            }
        }
        readyWait = wait
        main.postDelayed(wait, HudhudListen.READY_WAIT_MS)
    }

    private fun stopReadyWait() {
        readyWait?.let { main.removeCallbacks(it) }
        readyWait = null
    }

    /** Every tenth of a second or so while he listens: has the question ended, though the recogniser listens on? */
    private fun startWatch(r: SpeechRecognizer) {
        stopWatch()
        val tick = object : Runnable {
            override fun run() {
                if (recognizer !== r) return
                val t = now()
                val so = heardSoFar
                if (closingAt > 0L) {
                    // Closed by him (or a stop): the recogniser's words did not come in time — his own are the question.
                    if (t - closingAt >= FINAL_WAIT_MS) {
                        log.note(t, HudhudListen.MicNote.FINAL_WAIT_OVER)
                        drop(r)
                        endWith(so)
                        return
                    }
                } else if (HudhudVoiceMode.deafPause(heardQuiet >= 0L, t - rearmAt)) {
                    // A session opened again after words is still starting: its deaf moment is no silence of the owner's.
                } else when (HudhudVoiceMode.watch(t, openedAt, firstWordAt, changedAt, so)) {
                    // Nothing said: the microphone closes; the sheet writes one calm line and says nothing aloud.
                    HudhudListen.Step.NOTHING -> {
                        drop(r)
                        nothing()
                        return
                    }
                    HudhudListen.Step.CLOSE -> {
                        val longest = firstWordAt > 0L && t - firstWordAt >= LONGEST_MS
                        log.note(t, if (longest) HudhudListen.MicNote.CLOSE_LONGEST else HudhudListen.MicNote.CLOSE_QUIET)
                        close(r)
                    }
                    HudhudListen.Step.KEEP -> Unit
                }
                main.postDelayed(this, WATCH_MS)
            }
        }
        watch = tick
        main.postDelayed(tick, WATCH_MS)
    }

    private fun stopWatch() {
        watch?.let { main.removeCallbacks(it) }
        watch = null
    }

    /**
     * The words so far are kept, and what is heard next is joined to them ([HudhudListen.joined]). The quiet clock is NOT
     * restarted (it was until 8 Dec 2026): the silence really heard so far is kept for the next session ([heardQuiet]).
     */
    private fun carry(words: String, t: Long) {
        carried++
        before = words
        heardSoFar = words
        if (firstWordAt == 0L) firstWordAt = t
        heardQuiet = (t - changedAt).coerceAtLeast(0L)
        rearmAt = t
        log.note(t, HudhudListen.MicNote.CARRY_ON, carried)
    }

    /**
     * The recogniser ended its session by itself with [words] (null: none) at [t]: whether the turn goes on in a new session
     * ([HudhudVoiceMode.afterSessionEnd]; silence uses HudhudListen.listenOnAfterSilence's budget and deadline through it). On
     * REARM the listening stays one for the sheet (the table's CARRY), and [again] opens the next session; false: the caller
     * ends the turn as before.
     */
    private fun turnGoesOn(r: SpeechRecognizer, words: String?, t: Long): Boolean {
        val next = HudhudVoiceMode.afterSessionEnd(
            words, closedByHudhud = false, quietSoFar = t - changedAt,
            sinceFirstWord = if (firstWordAt > 0L) t - firstWordAt else 0L,
            sinceOpened = if (openedAt > 0L) t - openedAt else 0L, sessionLength = t - sessionAt,
            kept = carried, silentRearms = restarts
        )
        if (next != HudhudVoiceMode.Next.REARM || !step(HudhudListen.MicEvent.CARRY)) return false
        if (words != null) carry(words, t) else {
            restarts++
            log.note(t, HudhudListen.MicNote.REARM_SILENT, restarts)
        }
        return again(r)
    }

    /**
     * The recogniser in hand answered "busy" or lost its service when the turn opened it again ([HudhudVoiceMode.afterError]):
     * it is let go (the microphone really closes) and, after [HudhudVoiceMode.FRESH_RETRY_MS], a new one of the same kind
     * listens on for the same turn. Cancelled meanwhile, nothing starts; one that cannot be made ends the turn with its words.
     */
    private fun freshAgain(old: SpeechRecognizer, error: Int) {
        fresh++
        log.note(now(), HudhudListen.MicNote.FRESH, error)
        val request = lastIntent
        val onDevice = onDeviceNow
        val turn = turnId
        val quiet = heardQuiet
        drop(old)
        freshPending?.let { main.removeCallbacks(it) }
        val go = Runnable go@{
            freshPending = null
            // Cancelled meanwhile (cancel takes this away), another turn begun, or stopped: nothing starts.
            if (turn != turnId || !HudhudListen.busy(state) || recognizer != null || closingAt > 0L) return@go
            val r = if (request == null) null else runCatching {
                if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrNull()
            if (r == null || request == null) {
                endWith(heardSoFar)
                return@go
            }
            recognizer = r
            // The silence really heard is kept from [carry]; the time without a recogniser is no silence of his (R8a-19).
            heardQuiet = if (heardSoFar == null) -1L else if (quiet >= 0L) quiet else (now() - changedAt).coerceAtLeast(0L)
            rearmAt = now()
            listen(r, request, onDevice, newTurn = false)
            // The turn's watch goes on with the new recogniser at once (the ready wait is only the first session's): one
            // that never says ready still ends the turn at the quiet wait or at NOTHING_MS.
            if (recognizer === r) startWatch(r)
        }
        freshPending = go
        main.postDelayed(go, HudhudVoiceMode.FRESH_RETRY_MS)
    }

    /**
     * Android 13 (API 33): the request as a segmented session — results come in pieces through onSegmentResults and the
     * session lasts until Hudhud's watch stops it (asked not to end before [HudhudVoiceMode.SEGMENT_SESSION_MS]). A recogniser
     * that does not support it ignores the ask (RecognizerIntent: "this value may have no effect") and ends as before.
     */
    @RequiresApi(33)
    private fun segmentedIntent(base: Intent): Intent = Intent(base).apply {
        putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, HudhudVoiceMode.SEGMENT_SESSION_MS)
    }

    /**
     * The recogniser, ended by itself, listens again for the same question (no new listener, nothing told to the sheet,
     * no ready call: the state stays HEARING). False when it cannot: the caller then ends as it would have.
     */
    private fun again(r: SpeechRecognizer): Boolean {
        val request = lastIntent ?: return false
        closingAt = 0L
        rearming = true
        // A breath first: a recogniser asked again inside its own callback may answer "busy".
        main.postDelayed({
            rearming = false
            // Cancelled meanwhile, or closed by him (a stop): nothing is started; the watch hands over what was heard.
            if (recognizer !== r || closingAt > 0L) return@postDelayed
            log.note(now(), HudhudListen.MicNote.MIC_START, 2)
            sessions++
            sessionAt = now()
            if (runCatching { r.startListening(request) }.isFailure) {
                val so = heardSoFar
                drop(r)
                endWith(so)
            }
        }, HudhudVoiceMode.REARM_GAP_MS)
        return true
    }

    /** He closes the microphone: the recogniser makes out what it has. */
    private fun close(r: SpeechRecognizer) {
        if (closingAt > 0L) return
        if (!step(HudhudListen.MicEvent.CLOSE)) return
        closingAt = now()
        runCatching { r.stopListening() }
    }

    private fun troubleOf(error: Int, onDevice: Boolean): Trouble = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Trouble.NOTHING_HEARD
        // ERROR_SERVER_DISCONNECTED is 11 (Android 12).
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, 11 ->
            if (online(context)) Trouble.OTHER
            else if (offlineCapable(context)) Trouble.NOT_OFFLINE_HERE else Trouble.OFFLINE
        // ERROR_LANGUAGE_NOT_SUPPORTED (12) and ERROR_LANGUAGE_UNAVAILABLE (13), Android 12.
        12 -> if (onDevice) Trouble.NOT_OFFLINE_HERE else Trouble.OTHER
        13 -> if (onDevice) Trouble.PACK_MISSING else Trouble.OTHER
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> Trouble.BUSY
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, SpeechRecognizer.ERROR_AUDIO -> Trouble.MIC
        else -> Trouble.OTHER
    }

    /**
     * The microphone stops and what was said is made out (a second tap on the microphone). Between two recognisers of one turn
     * ([freshAgain]'s wait) there is none to ask: the words heard so far are the question, or nothing was heard.
     */
    fun stop() {
        val r = recognizer
        if (r == null) {
            if (HudhudListen.busy(state) && state != HudhudListen.MicState.ARMING) {
                log.note(now(), HudhudListen.MicNote.STOP_TAP)
                stopWatch()
                endWith(heardSoFar)
            }
            return
        }
        log.note(now(), HudhudListen.MicNote.STOP_TAP)
        close(r)
    }

    /**
     * Stops listening and forgets it: no outcome is told (the caller already knows why). [why] goes to the mic report with the
     * CANCEL line: 0 a new listening, 1 the owner typed, 2 a new question took the turn, 3 the owner's stop before the
     * microphone opened, 4 the sheet closed, 5 the app went to the background before the microphone opened, 6 his voice,
     * his settings or another app's sound took the turn.
     */
    fun cancel(why: Int = 0) {
        lead?.let { main.removeCallbacks(it) }
        lead = null
        freshPending?.let { main.removeCallbacks(it) }
        freshPending = null
        rearming = false
        stopReadyWait()
        // A question about going online is withdrawn with the listening: its answer, if it came, is stale ([askId]).
        askId++
        asking?.let { d -> asking = null; runCatching { d.dismiss() } }
        recognizer?.let { drop(it) }
        if (HudhudListen.busy(state) && step(HudhudListen.MicEvent.CANCEL)) {
            lastEnd = HudhudListen.MicEnd.CANCELLED
            log.note(now(), HudhudListen.MicNote.CANCEL, why)
        }
    }

    private fun drop(r: SpeechRecognizer) {
        if (recognizer === r) recognizer = null
        stopWatch()
        stopReadyWait()
        closingAt = 0L
        if (micInUse) {
            micInUse = false
            lastClosedAt = now()
            log.note(lastClosedAt, HudhudListen.MicNote.MIC_OFF)
        }
        runCatching { r.cancel() }
        runCatching { r.destroy() }
    }

    /**
     * The phone cannot hear the language itself: when nothing was chosen yet and there is internet, asks once whether
     * to use Google's online recogniser (D10) and answers true — the listening waits for the answer (still ARMING); false
     * means the caller says what it said before ([ListenChoice.lacking]). A yes is kept and he starts again, now online;
     * "type instead" is kept as "only on this phone" and says [Trouble.NOT_OFFLINE_HERE]; a question closed unanswered
     * keeps nothing and says the same. Never a way to hear online without that yes.
     */
    private var madeAfterAsk = false

    private fun askedInstead(): Boolean {
        val activity = context as? Activity ?: return false
        if (ListenChoice.lacking(ListenChoiceStore.mode(context), networkUp(context), canHear(context)) != ListenChoice.Lacking.ASK) return false
        val mine = ++askId
        val appTag = appTagNow
        val dialog = ListenAsk.show(
            activity,
            onYes = {
                if (mine == askId) {
                    asking = null
                    ListenChoiceStore.set(context, ListenChoice.answered(yesOnline = true))
                    madeAfterAsk = true
                    begin(appTag)
                }
            },
            onNo = {
                if (mine == askId) {
                    asking = null
                    ListenChoiceStore.set(context, ListenChoice.answered(yesOnline = false))
                    failed(Trouble.NOT_OFFLINE_HERE)
                }
            },
            onCancel = {
                if (mine == askId) {
                    asking = null
                    failed(Trouble.NOT_OFFLINE_HERE)
                }
            }
        ) ?: return false
        asking = dialog
        return true
    }

    /**
     * Android 13+: asks the phone to download its own pack for the app's language, so he can listen without internet.
     * The phone does the download (its own notice); nothing is added to the app. False when the phone cannot.
     */
    fun downloadPack(appTag: String): Boolean {
        if (Build.VERSION.SDK_INT < 33 || !offlineCapable(context)) return false
        val tag = packTag ?: VoiceLanguage.preferred(appTag).firstOrNull() ?: return false
        return runCatching {
            downloader?.let { runCatching { it.destroy() } }
            val d = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            downloader = d
            d.triggerModelDownload(intent(tag))
            true
        }.getOrDefault(false)
    }

    /** Lets everything go: the sheet closed. */
    fun destroy() {
        cancel(CANCEL_SHEET_CLOSED)
        downloader?.let { runCatching { it.destroy() } }
        downloader = null
    }

    private fun intent(tag: String?) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        tag?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // Asked of the recogniser: a silence LONGER than his own waits (4 Dec 2026). At 1.2 s, as before, a recogniser that
        // honours it ended the session on the pause after "Bilal ko" and the half sentence was answered; his own watch
        // ([HudhudListen.watch]) closes the microphone when the question is over.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, HudhudListen.RECOGNISER_SILENCE_MS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, HudhudListen.RECOGNISER_SILENCE_MS)
    }

    /** What the phone can do for the settings (Android 13+ checks; older phones are taken at their word). */
    enum class Status { NO_MIC, READY_OFFLINE, NEEDS_PACK, ONLINE_ONLY }

    companion object {
        /** Why a listening was cancelled ([cancel]'s code in the mic report). */
        const val CANCEL_TYPED = 1
        const val CANCEL_NEW_QUESTION = 2
        const val CANCEL_OWNER_STOP = 3
        const val CANCEL_SHEET_CLOSED = 4
        const val CANCEL_BACKGROUND = 5
        /** His voice, his settings or another app's sound takes the turn from the microphone (22 Dec 2026). */
        const val CANCEL_SOUND = 6

        /** The words have not changed this long: the question is over ([HudhudListen.QUIET_MS]). */
        const val QUIET_MS = HudhudListen.QUIET_MS

        /** The same after a word that joins to more ("Ali ka…") or an amount ("… paanch sau"): someone thinking of the rest. */
        const val OPEN_QUIET_MS = HudhudListen.OPEN_QUIET_MS

        /** After he closes the microphone, how long the recogniser has to hand over its words. */
        const val FINAL_WAIT_MS = HudhudListen.FINAL_WAIT_MS

        /** Nothing heard this long after the microphone first opened: nothing was said. */
        const val NOTHING_MS = HudhudListen.NOTHING_MS

        /** The longest question, from its first word. */
        const val LONGEST_MS = HudhudListen.LONGEST_MS

        private const val WATCH_MS = 120L

        /** Errors that end a recognition which had already heard words: no match, a timeout, the client's own end. */
        private val HEARD_THEN_ENDED = setOf(
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_CLIENT
        )

        /** The app holds the microphone permission. */
        fun micGranted(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        /** The phone has a speech service at all. */
        fun canHear(context: Context): Boolean = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

        /** The phone has a speech service that works on the phone itself (Android 12+). */
        fun offlineCapable(context: Context): Boolean =
            Build.VERSION.SDK_INT >= 31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        /**
         * Whether the online recogniser may be used: a network that reaches the internet ([networkUp]) and the owner has
         * not kept listening on this phone only ([ListenChoice.mayGoOnline], D10: nothing online without the owner's yes). The sheet asks this
         * before it opens the voice-search box, so the switch keeps that box closed too.
         */
        fun online(context: Context): Boolean = ListenChoice.mayGoOnline(ListenChoiceStore.mode(context), networkUp(context))

        /**
         * Whether listening is kept on this phone: everything but the owner's yes ([ListenChoice.phoneOnly]) — a phone
         * where nothing was chosen yet is "only on this phone" until it is asked. What the voice settings' switch shows.
         */
        fun phoneOnly(context: Context): Boolean = ListenChoice.phoneOnly(ListenChoiceStore.mode(context))

        /**
         * Whether the phone itself has the language's pack, for the one-shot users of the voice-search box (Khata's voice
         * entry). Android 13+ only, and no microphone permission is asked for it; anything that cannot say — an older
         * phone, no on-device recogniser, an error — answers false, which is the side that asks or types, never the one
         * that goes online. [then] runs on the main thread.
         */
        fun hasPack(context: Context, appTag: String, then: (Boolean) -> Unit) {
            if (Build.VERSION.SDK_INT < 33 || !offlineCapable(context)) { then(false); return }
            // A phone that never answers is a phone without the pack: the answer is taken once, at most 2 s from now.
            var told = false
            val once = { have: Boolean -> if (!told) { told = true; then(have) } }
            Handler(Looper.getMainLooper()).postDelayed({ once(false) }, HAS_PACK_WAIT_MS)
            checkStatus(context, appTag) { status -> once(status == Status.READY_OFFLINE) }
        }

        private const val HAS_PACK_WAIT_MS = 2000L

        /** A network that reaches the internet. */
        fun networkUp(context: Context): Boolean = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)

        /** The phone's tag for the app's language among [have], by VoiceLanguage's rule, only when it is that language. */
        internal fun exact(appTag: String, have: List<String>): String? {
            if (have.isEmpty()) return null
            val choice = VoiceLanguage.choose(appTag, have)
            return if (choice.exact) choice.tag else null
        }

        /**
         * How he listens on this phone, for his voice settings: [then] runs on the main thread. Android 13+ asks the
         * phone (with the microphone allowed); older phones listen online and, without internet, only if the phone
         * happens to have the language.
         */
        fun status(context: Context, appTag: String, then: (Status) -> Unit) {
            if (!micGranted(context)) { then(Status.NO_MIC); return }
            if (Build.VERSION.SDK_INT < 33 || !offlineCapable(context)) { then(Status.ONLINE_ONLY); return }
            checkStatus(context, appTag, then)
        }

        @RequiresApi(33)
        private fun checkStatus(context: Context, appTag: String, then: (Status) -> Unit) {
            val r = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
            if (r == null) { then(Status.ONLINE_ONLY); return }
            val tag = VoiceLanguage.preferred(appTag).firstOrNull()
            val probe = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                tag?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
            }
            // A speech service that never answers: told as online only after the same 2 s, and the recogniser is let go (R8a-20).
            var told = false
            val done = { s: Status ->
                if (!told) {
                    told = true
                    runCatching { r.destroy() }
                    then(s)
                }
            }
            Handler(Looper.getMainLooper()).postDelayed({ done(Status.ONLINE_ONLY) }, HAS_PACK_WAIT_MS)
            try {
                r.checkRecognitionSupport(probe, ContextCompat.getMainExecutor(context), object : RecognitionSupportCallback {
                    override fun onSupportResult(support: RecognitionSupport) {
                        done(
                            when {
                                exact(appTag, support.installedOnDeviceLanguages) != null -> Status.READY_OFFLINE
                                exact(appTag, support.supportedOnDeviceLanguages + support.pendingOnDeviceLanguages) != null ->
                                    Status.NEEDS_PACK
                                else -> Status.ONLINE_ONLY
                            }
                        )
                    }

                    override fun onError(error: Int) = done(Status.ONLINE_ONLY)
                })
            } catch (e: Exception) {
                done(Status.ONLINE_ONLY)
            }
        }
    }
}

/**
 * Where his ears make out the words (16 Nov 2026, audit T14): pure, so a test holds it. [online] here is
 * [HudhudEars.online] — already false until the owner said yes to the online recogniser, and while the owner keeps
 * listening on this phone ([ListenChoice], D10) — so no branch can reach the online recogniser then; [phoneOnly] also keeps an Android 12 phone with internet on its own recogniser.
 */
object ListenRoute {

    /**
     * The 16 Nov rule: the online recogniser (or the voice-search box) only with internet and [phoneOnly] off. Since D10
     * [HudhudEars.online] reads [ListenChoice.mayGoOnline] (a yes is needed); this stays as the second guard of [first].
     */
    fun mayGoOnline(networkUp: Boolean, phoneOnly: Boolean): Boolean = networkUp && !phoneOnly

    /** The first step. */
    enum class Way {
        /** Android 13+ with an on-device recogniser: ask it which languages it has ([afterSupport]). */
        ASK_PHONE,
        /** Android 12: listen on the phone (it cannot say beforehand). */
        ON_PHONE,
        /** The online recogniser. */
        ONLINE,
        /** Neither: the online step, which says why ([HudhudEars.Trouble]) without opening anything. */
        NOT_HERE
    }

    fun first(sdk: Int, onDeviceAvailable: Boolean, online: Boolean, phoneOnly: Boolean): Way = when {
        sdk >= 33 && onDeviceAvailable -> Way.ASK_PHONE
        sdk >= 31 && onDeviceAvailable && (!online || phoneOnly) -> Way.ON_PHONE
        // [phoneOnly] here too, whatever [online] a caller passes: this rule alone never says ONLINE on this phone only.
        online && !phoneOnly -> Way.ONLINE
        else -> Way.NOT_HERE
    }

    /** After an Android 13+ phone said which languages it has. */
    enum class Next { LISTEN_HERE, GO_ONLINE, PACK_MISSING, NOT_HERE }

    fun afterSupport(installed: Boolean, downloadable: Boolean, online: Boolean): Next = when {
        installed -> Next.LISTEN_HERE
        online -> Next.GO_ONLINE
        downloadable -> Next.PACK_MISSING
        else -> Next.NOT_HERE
    }

    /** The phone could not say what it has: online it is asked as before, else tried on the phone anyway. */
    fun supportUnknown(online: Boolean): Next = if (online) Next.GO_ONLINE else Next.LISTEN_HERE
}
