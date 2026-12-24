package com.innovation313.roshankhata.data

/**
 * Hudhud's voice conversation, as the owner sees and hears it (8 Dec 2026, the owner on the APK of e73c382: "mic ajeeb
 * behave karta hai… pata nahi chalta kab sun raha hai, kab chalega, kahan kya sun raha hai"; he wants it like the big
 * assistants' voice mode: it hears the WHOLE sentence and answers when he has finished). Pure, so tests hold it; the phone
 * follows it in ui/HudhudEars (the recogniser) and ui/HudhudSheet (the sheet). Research and sources:
 * docs/hudhud-voice-mode-research.md; the flow: docs/hudhud-mic-flow.md.
 *
 * Three things the 7 Dec flow ([HudhudListen]) got wrong for a conversation, each settled here:
 *
 * 1. WHO ENDS THE SENTENCE. Android's recogniser ends its own session on its own endpointer; the extras that ask it to wait
 *    longer "may have no effect" on a given recogniser (RecognizerIntent's own words). One tap was one session, so a
 *    recogniser that closed on the pause after "Bilal ka hisaab…" answered half a sentence, and one that gave up on two or
 *    three seconds of silence ended the listening long before the owner had started. Now the APP ends the turn: a session
 *    the recogniser closed by itself is opened again at once, invisibly, while the turn is still open ([afterSessionEnd]);
 *    the words of all its sessions are one sentence ([HudhudListen.joined]); the turn ends only after a trailing silence
 *    ([HudhudListen.watch]: 1.2 s, 2.5 s after a word that joins to more), at its longest, or when the recogniser ended
 *    on a plainly complete sentence ([endsComplete]). Android 13+ with the phone's own recogniser is asked for a segmented
 *    session ([segmented]): one session for the whole turn, the pieces come as segments, the app stops it.
 * 2. WHAT THE OWNER SEES. One indicator, four looks ([Phase]: idle, listening, thinking, speaking), held steady by
 *    [Shown]: a look must hold [SETTLE_MS] before it shows and stays at least [MIN_SHOW_MS] once shown, so a session
 *    restarted underneath, a quick answer, or the breath between his voice and the next listening never flickers it.
 *    The owner's own tap shows at once.
 * 3. WHAT A TAP MEANS. Read from what he SEES ([tap]): listening → "that is all" (the conversation ends, words heard are
 *    answered); speaking → he wants to talk (his voice stops, the microphone opens at once: barge-in by tap); thinking, or
 *    any time a question is being answered → nothing is thrown away (KEEP; the button is dimmed meanwhile); idle → a
 *    conversation starts.
 *
 * Nothing here records words: the mic report ([HudhudListen.MicLog]) gets times, events and numbers only.
 */
object HudhudVoiceMode {

    /** What the indicator shows. */
    enum class Phase { IDLE, LISTENING, THINKING, SPEAKING }

    /**
     * The look the facts call for now. [speaking]: his voice is saying an answer, or about to (the voice being got ready, the
     * wait for the screen); [micBusy]: the recogniser is getting ready or open (or the phone's voice-search box is up);
     * [working]: a question is being answered; [rearming]: the conversation will listen again in a moment (the breath after
     * his voice). Speaking first: the microphone is never open while he speaks, and a tap then is a barge-in.
     */
    fun phase(conversing: Boolean, micBusy: Boolean, working: Boolean, speaking: Boolean, rearming: Boolean): Phase = when {
        speaking -> Phase.SPEAKING
        micBusy -> Phase.LISTENING
        working -> Phase.THINKING
        conversing && rearming -> Phase.LISTENING
        else -> Phase.IDLE
    }

    /** What a tap on the round button does. */
    enum class Tap {
        /** Start a conversation: listen. */
        START,
        /** "That is all": the conversation ends; what was heard so far is answered, nothing more is listened for. */
        FINISH,
        /** He wants to talk now: his voice stops (an answer being worked out is kept, [Tap.KEEP]) and the microphone opens at once. */
        BARGE_IN,
        /** The microphone is already open (what he saw was a moment old): it stays open; only the look catches up. */
        KEEP
    }

    /**
     * A tap, judged by the look the owner saw ([shown]), whether the microphone is in use ([micBusy]) and whether a question is
     * being answered right now ([working]). While he THINKS — and whenever an answer is being worked out, whatever the look
     * still shows (a tap within the look's settle time after a typed question or a chip) — the tap changes nothing (KEEP): the
     * question is never thrown away (8 Dec 2026, the owner: "the words are written on top, but no result follows" — a tap of
     * impatience while the answer was worked out cancelled it, and the heard words stood there with no card); the answer
     * comes, and a tap while it is spoken cuts in.
     */
    fun tap(shown: Phase, micBusy: Boolean, working: Boolean = false): Tap = if (working && !micBusy) Tap.KEEP else when (shown) {
        Phase.LISTENING -> Tap.FINISH
        Phase.THINKING -> Tap.KEEP
        Phase.SPEAKING -> if (micBusy) Tap.KEEP else Tap.BARGE_IN
        Phase.IDLE -> if (micBusy) Tap.FINISH else Tap.START
    }

    /** The one short word of what he is doing (22 Dec 2026, BC-1602). */
    enum class Status { NONE, READY, LISTENING, HEARD, THINKING, VOICE_COMING, SPEAKING }

    /**
     * The status word for the look on the screen: "listening" only while the microphone really hears ([armed]) and the recogniser has not
     * yet said the speech ended ([heardEnd]); "speaking" only once his voice is heard ([sounding]). Before, the first word of a quick
     * speaker was lost under "listening", and three and a half seconds of silence stood under "speaking".
     */
    fun status(shown: Phase, armed: Boolean, heardEnd: Boolean, sounding: Boolean): Status = when (shown) {
        Phase.IDLE -> Status.NONE
        Phase.LISTENING -> if (heardEnd) Status.HEARD else if (armed) Status.LISTENING else Status.READY
        Phase.THINKING -> Status.THINKING
        Phase.SPEAKING -> if (sounding) Status.SPEAKING else Status.VOICE_COMING
    }

    /** What the hint under the status says a tap will do (0: no hint), so the button never surprises him. */
    enum class Hint { NONE, TAP_TO_STOP, TAP_TO_TALK }

    fun hint(shown: Phase): Hint = when (shown) {
        Phase.IDLE -> Hint.NONE
        Phase.LISTENING -> Hint.TAP_TO_STOP
        Phase.THINKING -> Hint.NONE
        Phase.SPEAKING -> Hint.TAP_TO_TALK
    }

    /** The round button shows Stop only while the look is "listening" (its tap then stops); otherwise the microphone. */
    fun showsStop(shown: Phase): Boolean = shown == Phase.LISTENING

    // ------------------------------------------------------------------------------------------- the steady look

    /** A new look must hold this long before it is shown: a quick answer's "thinking" or a breath's "idle" never flash. */
    const val SETTLE_MS = 250L

    /** A look, once shown, stays at least this long. */
    const val MIN_SHOW_MS = 600L

    /**
     * The look on the screen, held steady. [offer] is told the look the facts call for each time they change; it answers how
     * many milliseconds to wait before asking again (0: nothing to wait for — the look shown is now [shown]). Time is passed
     * in, so a test plays any order of events.
     */
    class Shown {
        var shown: Phase = Phase.IDLE
            private set
        private var shownAt = Long.MIN_VALUE / 2
        private var target: Phase = Phase.IDLE
        private var targetAt = 0L

        /** [want] is what the facts call for now; [byTap] the owner's own tap: shown at once. */
        fun offer(want: Phase, now: Long, byTap: Boolean = false): Long {
            if (want != target) {
                target = want
                targetAt = now
            }
            if (want == shown) return 0L
            if (byTap) return show(want, now)
            val wait = maxOf(shownAt + MIN_SHOW_MS - now, targetAt + SETTLE_MS - now)
            return if (wait <= 0L) show(want, now) else wait
        }

        private fun show(p: Phase, now: Long): Long {
            shown = p
            shownAt = now
            return 0L
        }
    }

    /**
     * Whether a wanted look skips the steadying ([Shown.offer]'s atOnce): the owner's own tap, and idle once the conversation
     * is over — a microphone that has stopped must never go on looking like it listens (BC-794's Stop over nothing). Idle
     * WITHIN a conversation (a breath, a quick change) is steadied like any other look.
     */
    fun showAtOnce(byTap: Boolean, want: Phase, conversing: Boolean): Boolean = byTap || (want == Phase.IDLE && !conversing)

    // ------------------------------------------------------------------------------------------- one turn of listening

    /**
     * A session the recogniser ended by itself after words is opened again at most this many times in one turn. 1 since
     * 8 Dec 2026 (BC-863, the owner: "2 marataba beep ... phir reply"): every startListening plays the system's chime, so
     * each re-open was a beep in the middle of his question and a pause before the answer. Where the recogniser keeps one
     * session for the whole turn (Android 13+, segmented) no re-open happens at all and Hudhud's own waits apply silently.
     */
    const val KEEPS_PER_TURN = 1

    /**
     * A silent session shorter than this is not opened again: a recogniser that gives up at once (a fault that looks like
     * silence) would otherwise loop, and the owner would hear its start sound again and again. Counted from the moment the
     * session was READY (8 Dec 2026 review: from startListening it included the recogniser's warm-up), so a phone whose
     * recogniser gives up after a second or so of real listening still gets its silent re-open.
     */
    const val MIN_SILENT_SESSION_MS = 1000L

    /** The breath between a session the recogniser closed and the next one of the same turn (asked inside its own callback, it may answer "busy"). */
    const val REARM_GAP_MS = 150L

    /** A recogniser that answered "busy" or lost its service when opened again is made anew after this long, once a turn. */
    const val FRESH_RETRY_MS = 500L

    /** Fresh recognisers in one turn. */
    const val FRESH_RETRIES = 1

    /** Android 13+ asks for a segmented session ([segmented]): the recogniser is asked not to end it before this. */
    const val SEGMENT_SESSION_MS = 30_000

    /** Set false to stop asking for segmented sessions on every phone with one change (the mic report shows MIC_START 3). */
    const val SEGMENTED = true

    /**
     * Whether this listening asks the recogniser for a segmented session (RecognizerIntent.EXTRA_SEGMENTED_SESSION, Android 13,
     * API 33): only on Android 13+ and only with the phone's own recogniser — the private route the app prefers, whose
     * session then lasts the whole turn without a new start. A recogniser that does not support it ignores the ask and ends
     * its session as before; [afterSessionEnd] then opens the next one.
     */
    fun segmented(sdk: Int, onDevice: Boolean): Boolean = SEGMENTED && sdk >= 33 && onDevice

    /**
     * Whether words the recogniser handed over when it ended its session BY ITSELF stop where a sentence plainly stops: a
     * sentence mark (". ? ! ۔ ؟ ।"), or a last word that ends a Roman Urdu / Urdu / Hindi / English sentence — a verb or its
     * helper ("hai", "diye", "batao"), or a question word said last ("kitna", "kya"). Never when the last word joins to more
     * or is an amount ([HudhudListen.unfinished]).
     */
    fun endsComplete(words: String): Boolean {
        val t = words.trim()
        if (t.isEmpty() || HudhudListen.unfinished(t)) return false
        if (t.last() in SENTENCE_MARKS) return true
        val last = VoiceQuestion.normalise(t).split(' ').lastOrNull { it.isNotEmpty() } ?: return false
        return last in COMPLETE_ENDS
    }

    private const val SENTENCE_MARKS = ".?!۔؟।"

    /** Last words that end a sentence (a verb, its helper, a request, a question word said last). */
    private val COMPLETE_ENDS: Set<String> by lazy {
        listOf(
            // Roman Urdu and Hindi in Latin letters
            "hai", "hain", "hay", "he", "tha", "thi", "the", "hoga", "hogi", "honge", "ho", "hua", "hui", "hue",
            "diya", "diye", "di", "dia", "dein", "dena", "liya", "liye", "lie", "li", "lena", "lo",
            "batao", "bataen", "bataein", "bataiye", "bataye", "dikhao", "dikhaen", "dikhaiye", "suno", "sunao",
            "karo", "karein", "kariye", "kardo", "kar", "do", "chahiye", "kitna", "kitne", "kitni", "kya", "kab",
            "kaun", "kon", "kahan", "kyun", "kaise", "please", "shukriya", "bas", "theek",
            // Urdu
            "ہے", "ہیں", "ہوا", "ہوئی", "تھا", "تھی", "تھے", "ہوگا", "ہو", "دیا", "دیے", "دیئے", "دی", "دیں", "لیا", "لیے", "لئے", "لی",
            "بتاؤ", "بتائیں", "بتائیے", "دکھاؤ", "دکھائیں", "کرو", "کریں", "چاہیے", "کتنا", "کتنے", "کتنی", "کیا", "کب",
            "کون", "کہاں", "کیوں", "کیسے", "شکریہ", "بس",
            // Hindi
            "है", "हैं", "हुआ", "हुई", "था", "थी", "थे", "होगा", "हो", "दिया", "दिए", "दी", "दें", "लिया", "लिए", "ली", "बताओ",
            "बताइए", "बताएं", "दिखाओ", "दिखाइए", "करो", "करें", "चाहिए", "कितना", "कितने", "कितनी", "क्या", "कब",
            "कौन", "कहाँ", "क्यों", "कैसे", "शुक्रिया", "बस",
            // English
            "please", "thanks", "today", "yesterday", "now", "balance", "total", "due"
        ).map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }.toSet()
    }

    /**
     * The recogniser ended its session BY ITSELF after [words] (not closed by Hudhud's watch or the owner's stop): whether the
     * turn stays open and the next session starts at once. Only when the words plainly go on ([HudhudListen.carryOn]: a joining
     * word such as "ko", "aur", or a trailing amount), never past the longest question, never after [KEEPS_PER_TURN] such
     * sessions. A neutral phrase ("Asghar Ali ka khata") the recogniser itself judged finished is the question (BC-863): the
     * re-open to wait out [quietFor] cost a system chime each time and a pause before the answer. [quietSoFar] is kept for
     * the caller's log shape; the rule no longer reads it.
     */
    @Suppress("UNUSED_PARAMETER")
    fun keepOpen(words: String, quietSoFar: Long, sinceFirstWord: Long, kept: Int, closedByHudhud: Boolean): Boolean {
        if (closedByHudhud || kept >= KEEPS_PER_TURN || sinceFirstWord >= HudhudListen.LONGEST_MS) return false
        if (words.isBlank()) return false
        return HudhudListen.carryOn(words, sinceFirstWord, 0, closedByHudhud = false)
    }

    /**
     * The recogniser ended a SILENT session by itself ([HudhudListen.listenOnAfterSilence] holds the budget and the deadline):
     * opened again only when the session lasted at least [MIN_SILENT_SESSION_MS] ([sessionLength]) — one that ended at once is
     * a fault, not silence.
     */
    fun silentRearm(sinceOpened: Long, sessionLength: Long, rearms: Int): Boolean =
        sessionLength >= MIN_SILENT_SESSION_MS && HudhudListen.listenOnAfterSilence(sinceOpened, rearms)

    /**
     * Only time the microphone LISTENED counts as the owner's silence. Between a session the recogniser closed and the next
     * one being ready (the breath, the recogniser's start: a few hundred milliseconds) nothing is heard, so that time is not
     * silence: when the new session is ready at [readyAt], the quiet clock goes on from the [heardQuiet] milliseconds that
     * were really heard before the old one closed. Without this a short pause the recogniser cut was answered just as the
     * owner went on, before the new session could hear him.
     */
    fun resumeQuiet(readyAt: Long, heardQuiet: Long): Long = readyAt - heardQuiet.coerceAtLeast(0L)

    /**
     * Whether Hudhud's watch holds its count now: a session opened again after words is not yet ready ([waitingForReady]) — its
     * deaf start is no silence of the owner's — for at most [HudhudListen.READY_WAIT_MS] since it was asked ([sinceRearm]); a
     * recogniser that never says ready is then judged by the quiet wait as before.
     */
    fun deafPause(waitingForReady: Boolean, sinceRearm: Long): Boolean = waitingForReady && sinceRearm < HudhudListen.READY_WAIT_MS

    /**
     * The quiet wait after neither a plainly complete sentence nor a word that joins to more (8 Dec 2026, review: "Bilal ka
     * hisaab … (2 s) … batao" was answered half-way at 1.2 s): long enough for a thinking pause in the middle of a sentence.
     */
    const val NEUTRAL_QUIET_MS = 2_200L

    /**
     * How long the words may stay unchanged before the turn is over, in the voice conversation: [HudhudListen.QUIET_MS] (1.2 s)
     * only after a plainly complete sentence ([endsComplete]), [HudhudListen.OPEN_QUIET_MS] (2.5 s) after a joining word or an
     * amount, else [NEUTRAL_QUIET_MS].
     */
    fun quietFor(words: String): Long = when {
        HudhudListen.unfinished(words) -> HudhudListen.OPEN_QUIET_MS
        endsComplete(words) -> HudhudListen.QUIET_MS
        else -> NEUTRAL_QUIET_MS
    }

    /**
     * Hudhud's watch over an open turn ([HudhudListen.watch]'s shape, with this file's [quietFor]): nothing heard for
     * [HudhudListen.NOTHING_MS] since the microphone first opened is nothing; the words unchanged for [quietFor] end the turn;
     * so does the longest question.
     */
    fun watch(now: Long, openedAt: Long, firstWordAt: Long, changedAt: Long, heard: String?): HudhudListen.Step = when {
        heard == null -> if (now - openedAt >= HudhudListen.NOTHING_MS) HudhudListen.Step.NOTHING else HudhudListen.Step.KEEP
        now - changedAt >= quietFor(heard) -> HudhudListen.Step.CLOSE
        firstWordAt > 0L && now - firstWordAt >= HudhudListen.LONGEST_MS -> HudhudListen.Step.CLOSE
        else -> HudhudListen.Step.KEEP
    }

    /** After a session ended: the turn goes on in a new session, or ends with words, or ends with nothing heard. */
    enum class Next { REARM, END_WORDS, END_NOTHING }

    /**
     * The one rule for a session that ended: [words] the turn's words so far (null: none), [closedByHudhud] whether Hudhud's
     * watch or the owner's stop closed it (then the turn is over), [quietSoFar] since the words last changed, [sinceFirstWord],
     * [sinceOpened] since the turn's microphone first opened, [sessionLength] this session's own length, [kept] and
     * [silentRearms] how many sessions this turn already opened again after words / after silence.
     */
    fun afterSessionEnd(
        words: String?, closedByHudhud: Boolean, quietSoFar: Long, sinceFirstWord: Long, sinceOpened: Long, sessionLength: Long,
        kept: Int, silentRearms: Int
    ): Next = when {
        words != null && words.isNotBlank() ->
            if (keepOpen(words, quietSoFar, sinceFirstWord, kept, closedByHudhud)) Next.REARM else Next.END_WORDS
        closedByHudhud -> Next.END_NOTHING
        silentRearm(sinceOpened, sessionLength, silentRearms) -> Next.REARM
        else -> Next.END_NOTHING
    }

    // ------------------------------------------------------------------------------------------- the recogniser's errors

    /** SpeechRecognizer's error codes (android.speech.SpeechRecognizer.ERROR_*), as numbers: this file knows no Android. */
    const val ERROR_NETWORK_TIMEOUT = 1
    const val ERROR_NETWORK = 2
    const val ERROR_AUDIO = 3
    const val ERROR_SERVER = 4
    const val ERROR_CLIENT = 5
    const val ERROR_SPEECH_TIMEOUT = 6
    const val ERROR_NO_MATCH = 7
    const val ERROR_RECOGNIZER_BUSY = 8
    const val ERROR_INSUFFICIENT_PERMISSIONS = 9
    const val ERROR_TOO_MANY_REQUESTS = 10
    const val ERROR_SERVER_DISCONNECTED = 11
    const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
    const val ERROR_LANGUAGE_UNAVAILABLE = 13

    /** How a session that ended in an error is taken. */
    enum class ErrorWay {
        /** As the recogniser ending its session by itself: [afterSessionEnd] decides (silence, or the end of what was said). */
        ENDED,
        /** The recogniser in hand is spent: a new one is made for the same turn ([FRESH_RETRY_MS]), once. */
        FRESH,
        /** A real fault AFTER words: the turn ends now and the words heard are the question ([wordsWin]). */
        WORDS,
        /**
         * A fault with nothing heard in a session the owner did not ask for himself (one opened again within the turn, or the
         * conversation's own listening after an answer): ended calmly as nothing heard — never a fault card or the voice-search
         * box in the middle of a conversation.
         */
        NOTHING,
        /** A real fault with nothing heard, on the owner's own tap: said as before. */
        FAULT
    }

    /**
     * [code] ended a session. [closing]: Hudhud or the owner had asked for the words (any error then ends the turn with what
     * was heard); [haveWords]: words came this turn; [reopened]: this session was one the turn opened again (not the tap's
     * first, or the conversation's own listening after an answer: anything the owner did not ask for himself); [freshLeft]:
     * fresh recognisers still allowed this turn.
     * - "no speech" (6) and "no match" (7) are the recogniser ending by itself, on every phone.
     * - "client" (5) comes from some phones' recognisers when a session ends or is opened again quickly: an end, once words came
     *   or the turn was already going; on the tap's first silent session it stays a fault (the sheet falls back as before).
     * - "busy" (8) and "server disconnected" (11) on a session opened again: the recogniser in hand is spent — a new one, once.
     *   On the tap's first session "busy" means another app holds the microphone: a fault, said.
     * - everything else (network, audio, permission, language, too many requests) is a fault — but once words were heard the
     *   turn ends with them (WORDS): words on the screen always get their answer (8 Dec 2026).
     */
    fun afterError(code: Int, closing: Boolean, haveWords: Boolean, reopened: Boolean, freshLeft: Int): ErrorWay = when {
        closing -> ErrorWay.ENDED
        code == ERROR_SPEECH_TIMEOUT || code == ERROR_NO_MATCH -> ErrorWay.ENDED
        code == ERROR_CLIENT -> if (haveWords || reopened) ErrorWay.ENDED else ErrorWay.FAULT
        (code == ERROR_RECOGNIZER_BUSY || code == ERROR_SERVER_DISCONNECTED) && (reopened || haveWords) ->
            if (freshLeft > 0) ErrorWay.FRESH else if (haveWords) ErrorWay.WORDS else ErrorWay.NOTHING
        haveWords -> ErrorWay.WORDS
        // 8 Dec 2026 review: a session the owner never asked for (re-opened, or the conversation's own listening) that fails
        // with nothing heard ends calmly — 2, 3, 4, 9, 10, 12 and 13 too.
        reopened -> ErrorWay.NOTHING
        else -> ErrorWay.FAULT
    }

    // ------------------------------------------------------------------------------------------- words always get an answer

    /**
     * The one rule of a turn's outcome (8 Dec 2026, the owner: "the mic hears, the words are written on top, but no result
     * follows"): once words were heard in a turn ([heard], the turn's words so far), the turn's one outcome is those words —
     * whatever ended it (a fault, a silent end, the watch's give-up, a recogniser made anew that could not start). Only a
     * turn with no words ends as "nothing heard" or as a fault.
     */
    fun wordsWin(heard: String?): Boolean = !heard.isNullOrBlank()

    /**
     * A question still without its card this long gets a short written note under it ("looking in your book…"); the answer is
     * NOT cancelled (8 Dec 2026 review: a slow answer on a big book would have succeeded) and clears the note when it comes. Only
     * a real failure of the read shows the failure card. One final card, never none, never two.
     */
    const val ANSWER_WAIT_MS = 8_000L

    /** What kind of question was answered, for the mic report: a kind, never the words (the report's numbers only). */
    enum class AskKind {
        ERROR, UNKNOWN, PARTIES, PERSON, NEED_NAME, DID_YOU_MEAN, FIGURE, PERIOD, GOODS, ENTRY, ENTRIES, COUNT, STATUS, SHOP,
        ABOUT, TODAY, CHAT, HELP, VOICE, LOOK, OTHER
    }

    /** [ask]'s kind ([Hudhud.Ask.Guessed] and [Hudhud.Ask.Now] by what they stand for); null is a failed read. */
    fun askKind(ask: Hudhud.Ask?): AskKind = when (ask) {
        null -> AskKind.ERROR
        is Hudhud.Ask.Guessed -> askKind(ask.ask)
        is Hudhud.Ask.Now -> askKind(ask.ask)
        Hudhud.Ask.Unknown -> AskKind.UNKNOWN
        is Hudhud.Ask.Parties -> AskKind.PARTIES
        is Hudhud.Ask.Person -> AskKind.PERSON
        is Hudhud.Ask.NeedName -> AskKind.NEED_NAME
        is Hudhud.Ask.DidYouMean -> AskKind.DID_YOU_MEAN
        is Hudhud.Ask.Figure -> AskKind.FIGURE
        is Hudhud.Ask.Period -> AskKind.PERIOD
        is Hudhud.Ask.Goods -> AskKind.GOODS
        is Hudhud.Ask.Entry -> AskKind.ENTRY
        is Hudhud.Ask.Entries -> AskKind.ENTRIES
        is Hudhud.Ask.Count -> AskKind.COUNT
        is Hudhud.Ask.Status -> AskKind.STATUS
        is Hudhud.Ask.Shop -> AskKind.SHOP
        is Hudhud.Ask.About -> AskKind.ABOUT
        Hudhud.Ask.Today -> AskKind.TODAY
        is Hudhud.Ask.Chat -> AskKind.CHAT
        is Hudhud.Ask.Help -> AskKind.HELP
        is Hudhud.Ask.Voice -> AskKind.VOICE
        is Hudhud.Ask.Look, is Hudhud.Ask.LookDone -> AskKind.LOOK
        else -> AskKind.OTHER
    }

    /** How many people (or goods, or choices) [ask] matched: a count for the report, never who. */
    fun matched(ask: Hudhud.Ask?): Int = when (ask) {
        null -> 0
        is Hudhud.Ask.Guessed -> matched(ask.ask)
        is Hudhud.Ask.Now -> matched(ask.ask)
        is Hudhud.Ask.Parties -> ask.ids.size
        is Hudhud.Ask.Person -> ask.ids.size
        is Hudhud.Ask.Goods -> ask.ids.size
        is Hudhud.Ask.DidYouMean -> ask.options.size
        else -> 0
    }

    // ------------------------------------------------------------------------------------------- the conversation

    /**
     * Whether the phone's audio focus is held (others' music paused, their sounds out of the microphone): only with the app in
     * front ([resumed]) and while the conversation lasts, the microphone listens, or his voice speaks — never for a typed
     * question only being worked out (thinking, with the voice off), never in the background (8 Dec 2026 review) but for one case:
     * while his voice is really heard ([sounding]) the sound stays his, or the owner's music would play over him (BC-2741).
     */
    fun holdsFocus(shown: Phase, conversing: Boolean, resumed: Boolean, sounding: Boolean = false): Boolean =
        sounding || (resumed && (conversing || shown == Phase.SPEAKING || shown == Phase.LISTENING))

    /**
     * Whether his voice counts as speaking for the look ([phase]'s speaking): the voice is saying an answer ([talking]) or being
     * got ready ([voiceJob]), or an answer waits to be said — but that wait ([speakJob]) waits for the screen to be in front
     * again, so with the app in the background ([resumed] false) it is not speaking (8 Dec 2026 review: it held SPEAKING, and
     * the audio focus, while the owner was in another app).
     */
    fun speakingNow(talking: Boolean, voiceJob: Boolean, speakJob: Boolean, resumed: Boolean): Boolean =
        talking || voiceJob || (speakJob && resumed)

    /** Whether the little "I am listening" call plays: only on the owner's own tap that starts a conversation, never when it re-opens. */
    fun readyCall(again: Boolean, birdCallsOn: Boolean): Boolean = birdCallsOn && !again
}
