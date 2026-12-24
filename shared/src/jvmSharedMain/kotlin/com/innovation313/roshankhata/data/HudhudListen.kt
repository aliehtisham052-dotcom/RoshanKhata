package com.innovation313.roshankhata.data

/**
 * When Hudhud's own microphone takes a question as finished, and what it does with silence (4 Dec 2026, the owner's video
 * of the test build): pure, so a test holds it; the phone's ears (ui/HudhudEars) and sheet (ui/HudhudSheet) follow it.
 *
 * What the video showed, and why:
 * - "I didn't catch that. Please say it again, or type it." was said aloud while "Heard" was still empty, again and again,
 *   while he was thinking. Silence was treated as a mistake to be told off, and the recogniser's own end of a silent
 *   session (Android's ERROR_SPEECH_TIMEOUT / ERROR_NO_MATCH, often a few seconds in) came long before the sheet's own
 *   wait for the first word. Now silence is never said aloud and never opens the microphone again by itself
 *   ([afterSilence]). (A recogniser that gave up early was started again quietly while the wait lasted,
 *   [listenOnAfterSilence]; taken back on 7 Dec 2026, below: each restart showed the microphone switching again.)
 * - An answer came before the whole sentence ("Bilal ko" … "500 diye"). The recogniser itself was asked to end a second
 *   after the last word (EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS and the "possibly complete" one at 1.2 s), so
 *   it closed the session on the pause after "ko" before the sheet's own longer wait for a joining word could apply. Now
 *   the recogniser is asked for [RECOGNISER_SILENCE_MS], longer than either wait, so the sheet's rule decides ([watch]);
 *   and a recogniser that ignores the ask and ends on an unfinished sentence is carried on once ([carryOn], [joined]).
 * - An amount said in words ("paanch … sau") ended on a number word and was taken as finished: a trailing amount, in words
 *   or figures, now waits as a joining word does ([unfinished]).
 *
 * The microphone's own flow (7 Dec 2026, the owner on his phone: "mic 5 second mein 3-4 baar on/off hota hai"; the whole
 * table is docs/hudhud-mic-flow.md):
 * - ONE TAP = ONE RECOGNISER SESSION. A silent session is no longer started again ([SILENT_RESTARTS] is 0): each start
 *   is a new SpeechRecognizer session — the phone's mic-in-use mark and earcon each time — and a recogniser that gives up
 *   after two or three seconds was started twice more, so one tap showed the microphone three times in five seconds.
 *   Nothing heard now ends calmly: one written line, nothing said aloud, the microphone closed; he taps again.
 * - At most ONE carry-on, only when words were heard and the sentence is plainly unfinished ([carryOn]); for the owner it
 *   is the same listening: no second "listening", no second ready call ([MicState], [next] ignores the second OPENED).
 * - The conversation opens the microphone again only after his spoken answer has FINISHED by itself, once per answer, never
 *   after silence, a failure or words he could not place, never with the sheet closed or the app in the background
 *   ([reopen]); and no two sessions are ever closer than [MIN_GAP_MS] ([gapWait]).
 * - What happened is kept in memory as a short report the owner can copy ([MicLog]): times, events and error codes only —
 *   never a word, never sound, never on the disk, never sent.
 *
 * The voice conversation (8 Dec 2026, the owner: "it doesn't cover up… like ChatGPT/Claude voice mode"; [HudhudVoiceMode]):
 * one tap is one TURN, no longer one recogniser session. A session the recogniser closed by itself while the turn is still
 * open (words that go on, a pause shorter than the quiet wait, or silence before the turn's [NOTHING_MS]) is opened again at
 * once and invisibly ([HudhudVoiceMode.afterSessionEnd]; up to [SILENT_RESTARTS] silent ones, each at least
 * [HudhudVoiceMode.MIN_SILENT_SESSION_MS] long): the sheet is told "listening" once and gets one outcome, as before; the
 * look on screen is held steady by [HudhudVoiceMode.Shown]. What 7 Dec fixed stays fixed: nothing re-opens after his voice
 * unless it ended by itself ([reopen]), no new turn inside [MIN_GAP_MS], the report holds no words.
 */
object HudhudListen {

    /** The words have not changed this long: the question is over. */
    const val QUIET_MS = 1200L

    /**
     * The same after a word that joins to more ("Bilal ko…") or an amount not yet followed by its verb ("… paanch sau"):
     * someone thinking of the rest. 2.5 s: a speaker recalling a figure mid-sentence pauses longer than between words, and
     * the wait costs only when the sentence really ends on such a word, which a finished question rarely does.
     */
    const val OPEN_QUIET_MS = 2500L

    /** After he (or the sheet) closes the microphone, how long the recogniser has to hand over its words. */
    const val FINAL_WAIT_MS = 1200L

    /** Nothing heard this long after the microphone first opened: nothing was said (said on the card, never aloud). */
    const val NOTHING_MS = 10_000L

    /** The longest question, counted from its first word. */
    const val LONGEST_MS = 15_000L

    /** Asked of the recogniser as its own end-of-speech silence: longer than Hudhud's waits, so his rule ends the question. */
    const val RECOGNISER_SILENCE_MS = OPEN_QUIET_MS + 500L

    /**
     * A silent recogniser that ended by itself is started again at most this many times in one turn. 0 on 7 Dec 2026 (one
     * tap = one session: each restart then showed on the sheet — a second "listening", the ready call again — and the
     * recogniser's early end of silence ended the listening long before the owner's turn); 2 since the voice conversation
     * (8 Dec 2026, [HudhudVoiceMode]): the restart is invisible on the sheet, the turn lasts until [NOTHING_MS], and a
     * session that ended at once is never restarted ([HudhudVoiceMode.silentRearm]). The phone's own start sound, where its
     * recogniser plays one, may still be heard per session: the mic report counts them (REARM_SILENT).
     *
     * 1 since 22 Dec 2026 (BC-1597, the owner's recording): two silent restarts were five tones in 4.7 seconds for one tap with
     * nothing said — his "irregular mic". One restart keeps a second chance for a slow speaker; the turn may then end before
     * [NOTHING_MS] on a phone whose recogniser gives up after two seconds, calmly and with the note to tap again.
     */
    const val SILENT_RESTARTS = 1

    /** Less of the wait left than this, and a silent recogniser is not started again. */
    const val MIN_LEFT_MS = 1500L

    /** An unfinished sentence the recogniser closed by itself is carried on at most this many times. */
    const val CARRIES = 1

    /** Whether [heard] stops where more is plainly coming: a joining word ([HudhudSpeech.endsOpen]) or an amount. */
    fun unfinished(heard: String): Boolean = HudhudSpeech.endsOpen(heard) || endsOnAmount(heard)

    /** How long the words may stay unchanged before the question counts as over. */
    fun quietFor(heard: String): Long = if (unfinished(heard)) OPEN_QUIET_MS else QUIET_MS

    /** Whether [heard] ends on an amount, in figures of any script or in words ("paanch sau", "पांच हज़ार", "five hundred"). */
    fun endsOnAmount(heard: String): Boolean {
        val last = VoiceQuestion.normalise(heard).split(' ').lastOrNull { it.isNotEmpty() } ?: return false
        return last.all { it.isDigit() } || last in NUMBER_WORDS
    }

    /**
     * Number words, as said in the app's voice languages. Left out on purpose: "do"/"دو"/"दो" (two, but also "give" in
     * "de do", which ends an order), "sat" and "so" (English words).
     */
    private val NUMBER_WORDS: Set<String> by lazy {
        listOf(
            // Roman Urdu and Hindi in Latin letters
            "ek", "teen", "tin", "char", "chaar", "paanch", "panch", "panj", "chhe", "che", "chay", "saat", "aath", "ath",
            "nau", "das", "gyarah", "barah", "pandrah", "bees", "tees", "chalis", "chalees", "pachas", "pachaas", "sattar",
            "assi", "sau", "hazaar", "hazar", "hajar", "lakh", "lac", "crore", "karor", "karod", "dedh", "dhai", "adhai",
            "sawa", "saade", "sadhe",
            // Urdu
            "ایک", "تین", "چار", "پانچ", "چھ", "چھے", "سات", "آٹھ", "نو", "دس", "بیس", "تیس", "چالیس", "پچاس", "سو",
            "ہزار", "لاکھ", "کروڑ", "ڈیڑھ", "ڈھائی", "سوا", "ساڑھے",
            // Hindi
            "एक", "तीन", "चार", "पांच", "पाँच", "छह", "छः", "सात", "आठ", "नौ", "दस", "बीस", "तीस", "चालीस", "पचास", "सौ",
            "हजार", "हज़ार", "लाख", "करोड़", "डेढ़", "ढाई", "सवा", "साढ़े",
            // English
            "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "twenty", "thirty", "forty",
            "fifty", "sixty", "seventy", "eighty", "ninety", "hundred", "thousand", "million"
        ).map { VoiceQuestion.normalise(it) }.toSet()
    }

    /** What the watch does at one tick. */
    enum class Step { KEEP, CLOSE, NOTHING }

    /**
     * One tick of the watch while the microphone is open: [openedAt] when it first opened for this question, [firstWordAt]
     * when the first word came (0 before), [changedAt] when the words last changed, [heard] the words so far (null: none).
     */
    fun watch(now: Long, openedAt: Long, firstWordAt: Long, changedAt: Long, heard: String?): Step = when {
        heard == null -> if (now - openedAt >= NOTHING_MS) Step.NOTHING else Step.KEEP
        now - changedAt >= quietFor(heard) -> Step.CLOSE
        firstWordAt > 0L && now - firstWordAt >= LONGEST_MS -> Step.CLOSE
        else -> Step.KEEP
    }

    /**
     * The recogniser ended by itself with nothing heard: start it again quietly, while the wait lasts and the budget allows
     * ([SILENT_RESTARTS]; the session-length guard is [HudhudVoiceMode.silentRearm], the one caller).
     */
    fun listenOnAfterSilence(sinceOpened: Long, restarts: Int): Boolean =
        restarts < SILENT_RESTARTS && sinceOpened < NOTHING_MS - MIN_LEFT_MS

    /**
     * The recogniser handed over [words] by itself (not closed by Hudhud's watch, whose wait had passed): listen on once
     * when they stop where more is plainly coming and the question is not yet at its longest.
     */
    fun carryOn(words: String, sinceFirstWord: Long, carried: Int, closedByHudhud: Boolean): Boolean =
        !closedByHudhud && carried < CARRIES && sinceFirstWord < LONGEST_MS && unfinished(words)

    /**
     * [before] (words carried on) joined to [words] heard after them, never doubling what the recogniser says again: it
     * may repeat the whole start ("Bilal ko" … "bilal  KO 500"), only its last word ("Bilal ko" … "ko 500"), or not yet
     * have got past the start ("Bilal ko" … "Bilal") — compared word by word as [VoiceQuestion.normalise] reads them, so
     * case, spacing and punctuation do not matter (7 Dec 2026, review: "Bilal ko" + "Bilal" was "Bilal ko Bilal").
     */
    fun joined(before: String?, words: String): String {
        val now = words.trim()
        val first = before?.trim().orEmpty()
        val b = first.split(SPACE).filter { it.isNotEmpty() }
        val w = now.split(SPACE).filter { it.isNotEmpty() }
        val nb = b.map { VoiceQuestion.normalise(it) }
        val nw = w.map { VoiceQuestion.normalise(it) }
        val kb = nb.filter { it.isNotEmpty() }
        val kw = nw.filter { it.isNotEmpty() }
        if (kb.isEmpty()) return now.ifEmpty { first }
        if (kw.isEmpty()) return first
        // Not past the carried words yet (the same words, or their start): what was carried is still the sentence.
        if (kw.size <= kb.size && kb.subList(0, kw.size) == kw) return first
        // The whole carried start said again: the new words are the sentence.
        if (kw.size > kb.size && kw.subList(0, kb.size) == kb) return now
        // The seam said twice ("… ko" + "ko 500"): the longest end of the carried words that the new words begin with.
        for (k in minOf(kb.size, kw.size) downTo 1) {
            if (kb.subList(kb.size - k, kb.size) == kw.subList(0, k)) {
                // Drop the first k words that count (a lone mark such as "," counts for nothing and goes with them).
                var seen = 0
                var cut = 0
                while (cut < w.size && seen < k) {
                    if (nw[cut].isNotEmpty()) seen++
                    cut++
                }
                val rest = w.drop(cut).joinToString(" ")
                return if (rest.isEmpty()) first else "$first $rest"
            }
        }
        return "$first $now"
    }

    private val SPACE = Regex("\\s+")

    /** What the sheet does when nothing was heard: one calm line on the card, nothing said aloud, the microphone closed. */
    class Silence(val aloud: Boolean, val listenAgain: Boolean, val writtenLine: Boolean)

    private val QUIETLY = Silence(aloud = false, listenAgain = false, writtenLine = true)

    /** Silence, at any turn of a conversation: the same quiet line ("tap the microphone when you want to talk"). */
    @Suppress("UNUSED_PARAMETER")
    fun afterSilence(turns: Int): Silence = QUIETLY

    /**
     * Whether the conversation opens the microphone again after an answer: only while it lasts and under [maxTurns], and
     * never after words he could not place ([notUnderstood]) — "I did not understand" is said once, not asked again and again.
     */
    fun listensAgain(conversing: Boolean, turns: Int, maxTurns: Int, notUnderstood: Boolean): Boolean =
        conversing && turns < maxTurns && !notUnderstood

    // ------------------------------------------------------------------------------- the microphone's flow (7 Dec 2026)

    /** A conversation ends after this many answers: the microphone is never left to open again for ever. */
    const val MAX_TURNS = 12

    /** A breath after his voice has gone quiet before the conversation listens again, so it does not hear his last words. */
    const val LISTEN_AGAIN_MS = 450L

    /** No two microphone sessions are ever closer than this, whoever asks (the tap, the conversation, a fault's retry). */
    const val MIN_GAP_MS = 600L

    /**
     * A tap while he speaks stops his voice; the microphone then waits this long so the speaker's last sound (the engine
     * stops a little after it is told) is not heard as the owner's first word.
     */
    const val AFTER_SPEECH_MS = 300L

    /**
     * How long a new session must still wait so it is at least [MIN_GAP_MS] after the last one closed ([lastClosedAt],
     * 0 when none closed yet). 0: it may open now.
     */
    fun gapWait(now: Long, lastClosedAt: Long): Long =
        if (lastClosedAt <= 0L) 0L else (MIN_GAP_MS - (now - lastClosedAt)).coerceAtLeast(0L)

    /**
     * Where one listening stands, for the owner: one tap goes IDLE → ARMING (the ready call, the phone's language check, the
     * online question) → LISTENING (the microphone open) → HEARING (words came) → CLOSING (Hudhud's watch or the owner's
     * stop asked the recogniser for its words) → DONE (one outcome given: words, nothing, or a fault). DONE is IDLE for the
     * next tap.
     */
    enum class MicState { IDLE, ARMING, LISTENING, HEARING, CLOSING, DONE }

    /** What can happen to a listening. */
    enum class MicEvent {
        /** A start: the owner's tap, or the conversation listening again. */
        ARM,
        /** The recogniser is ready for speech (the microphone is open). */
        OPENED,
        /** Words came (a partial result). */
        WORDS,
        /** The recogniser ended its session by itself and the turn goes on in a new one ([HudhudVoiceMode.afterSessionEnd]): the same listening. */
        CARRY,
        /** Hudhud's watch or the owner's stop: the recogniser is asked for what it has. */
        CLOSE,
        /** The words are handed over: the question. */
        HEARD,
        /** Nothing was heard: ended calmly. */
        NOTHING,
        /** A fault (no language, busy, offline, an audio error). */
        FAILED,
        /** Stopped before anything was heard, typing took the turn, or the sheet went. */
        CANCEL
    }

    /**
     * The one table of the microphone's flow: the state after [event] in [state], or null when the event is not allowed
     * there and must be ignored — so the sheet is never told "listening" twice (a carry-on's second OPENED), never given two
     * outcomes for one listening, and a stray callback of an old session changes nothing.
     */
    fun next(state: MicState, event: MicEvent): MicState? = when (state) {
        MicState.IDLE, MicState.DONE -> if (event == MicEvent.ARM) MicState.ARMING else null
        MicState.ARMING -> when (event) {
            MicEvent.OPENED -> MicState.LISTENING
            // A recogniser may send words, or even its final words, before it says it is ready (7 Dec 2026, review of 85cd8d2,
            // BC-790): the microphone was open after all. Ignored, the listening stayed ARMING with a Stop button and the words
            // were lost.
            MicEvent.WORDS -> MicState.HEARING
            MicEvent.HEARD, MicEvent.NOTHING, MicEvent.FAILED, MicEvent.CANCEL -> MicState.DONE
            else -> null
        }
        MicState.LISTENING -> when (event) {
            MicEvent.WORDS -> MicState.HEARING
            // A silent session the recogniser ended by itself, opened again within the turn (8 Dec 2026): the same listening.
            MicEvent.CARRY -> MicState.LISTENING
            MicEvent.CLOSE -> MicState.CLOSING
            MicEvent.HEARD, MicEvent.NOTHING, MicEvent.FAILED, MicEvent.CANCEL -> MicState.DONE
            else -> null
        }
        MicState.HEARING -> when (event) {
            MicEvent.WORDS, MicEvent.CARRY -> MicState.HEARING
            MicEvent.CLOSE -> MicState.CLOSING
            MicEvent.HEARD, MicEvent.FAILED, MicEvent.CANCEL -> MicState.DONE
            else -> null
        }
        MicState.CLOSING -> when (event) {
            MicEvent.WORDS -> MicState.CLOSING
            MicEvent.HEARD, MicEvent.NOTHING, MicEvent.FAILED, MicEvent.CANCEL -> MicState.DONE
            else -> null
        }
    }

    /**
     * Whether an event [next] does not allow in [state] is worth a line in the mic report (7 Dec 2026, review of 85cd8d2, BC-793):
     * a "ready" while the microphone is already open — the carry-on's second session, a recogniser that says it twice, a late
     * one after words came first — is expected and is not written, so the report keeps its thirty rows for what matters; every
     * other refused event is a real anomaly and is written as IGNORED.
     */
    fun reportIgnored(state: MicState, event: MicEvent): Boolean =
        !(event == MicEvent.OPENED && (state == MicState.LISTENING || state == MicState.HEARING || state == MicState.CLOSING))

    /**
     * How long a recogniser that took the start may stay without saying it is ready, or failing, before it is let go (7 Dec 2026,
     * review of 85cd8d2, BC-791): with neither callback the microphone was held for ever and the sheet showed Stop. Longer than a
     * phone's own recogniser takes to load (a second or two), shorter than [NOTHING_MS].
     */
    const val READY_WAIT_MS = 6_000L

    /** Whether the ready wait, run out, lets the recogniser go: only while the listening is still [MicState.ARMING]. */
    fun readyWaitOver(state: MicState): Boolean = state == MicState.ARMING

    /** Whether the microphone is (or is about to be) in use in [state]: a stop then means something. */
    fun busy(state: MicState): Boolean = state != MicState.IDLE && state != MicState.DONE

    /** How a listening ended, for the conversation's next step. */
    enum class MicEnd { HEARD, NOTHING, FAILED, CANCELLED }

    /** The conversation's answer to "listen again now?": [YES], or why not. */
    enum class Reopen {
        YES, NOT_CONVERSING, MAX_TURNS, NOT_UNDERSTOOD, NOT_SPOKEN, ALREADY, AFTER_SILENCE, AFTER_FAILURE, CANCELLED,
        SHEET_CLOSED, BACKGROUND, SPEAKING, BUSY
    }

    /**
     * Whether the conversation opens the microphone again after an answer (7 Dec 2026). Only when every one holds: the
     * conversation lasts and is under [maxTurns]; the question was not words he could not place ([notUnderstood]); his
     * spoken answer FINISHED by itself ([spokeToEnd] — a stop, a failure, an answer not said aloud do not count); this
     * answer has not opened it already ([alreadyForAnswer]); the listening that brought the question ended with words
     * ([lastEnd]: never after silence, a fault or a cancel); the sheet is open ([sheetOpen]) and the app in front
     * ([foreground]); nothing is being said ([speaking]) and nothing is being worked out or typed ([busy]).
     */
    fun reopen(
        conversing: Boolean, turns: Int, maxTurns: Int, notUnderstood: Boolean, spokeToEnd: Boolean, alreadyForAnswer: Boolean,
        lastEnd: MicEnd?, sheetOpen: Boolean, foreground: Boolean, speaking: Boolean, busy: Boolean
    ): Reopen = when {
        !sheetOpen -> Reopen.SHEET_CLOSED
        !conversing -> Reopen.NOT_CONVERSING
        lastEnd == MicEnd.NOTHING -> Reopen.AFTER_SILENCE
        lastEnd == MicEnd.FAILED -> Reopen.AFTER_FAILURE
        lastEnd != MicEnd.HEARD -> Reopen.CANCELLED
        notUnderstood -> Reopen.NOT_UNDERSTOOD
        turns >= maxTurns -> Reopen.MAX_TURNS
        !spokeToEnd -> Reopen.NOT_SPOKEN
        alreadyForAnswer -> Reopen.ALREADY
        !foreground -> Reopen.BACKGROUND
        speaking -> Reopen.SPEAKING
        busy -> Reopen.BUSY
        else -> Reopen.YES
    }

    /**
     * MIC-8 (b), the owner's yes of 24 Dec 2026 (BC-3800): whether he says "Kaunsa?" aloud over a choice of names and then
     * listens once. A choice card is otherwise written only, so a question asked by voice stopped there with the microphone
     * closed. Only when the card waits for a name ([choice]), the question came by voice ([byVoice]) inside a conversation that
     * speaks ([conversing]: voice answers on, his own ears), never over a guess ([guessed]), never a second time in a row
     * ([askedBefore]), and not under a screen reader ([reader]: it reads the names into the open microphone).
     */
    fun asksWhichAloud(choice: Boolean, byVoice: Boolean, conversing: Boolean, guessed: Boolean, askedBefore: Boolean, reader: Boolean): Boolean =
        choice && byVoice && conversing && !guessed && !askedBefore && !reader

    /** How long after his voice went quiet the conversation listens again: a breath, and never inside [MIN_GAP_MS]. */
    fun reopenDelay(now: Long, lastClosedAt: Long): Long = maxOf(LISTEN_AGAIN_MS, gapWait(now, lastClosedAt))

    // ------------------------------------------------------------------------------- his voice and the waits (22 Dec 2026)

    /** How long the phone's voice may take to be made ready before the answer is left written and said to be so (BC-1598). */
    const val VOICE_WAIT_MS = 4_000L

    /** How long the phone may take to say which languages it hears itself; then it is taken as not saying (BC-1599). */
    const val SUPPORT_WAIT_MS = 2_000L

    /**
     * The longest [chars] letters can take to be said at [rate] (1: the voice's own): a voice whose end never comes after this is over
     * (BC-1598: an engine that died in the middle of an answer left "speaking" on the screen). Four times slower than any voice
     * reads, so a real answer is never cut.
     */
    fun speechLongest(chars: Int, rate: Float): Long =
        15_000L + (chars.coerceAtLeast(0) * 300f / rate.coerceIn(0.3f, 3f)).toLong()

    // ------------------------------------------------------------------------------- why nothing was heard (22 Dec 2026)

    /** What went wrong with a listening, as the ears tell it (ui/HudhudEars.Trouble, by the same names). */
    enum class MicTrouble { NOTHING_HEARD, OFFLINE, PACK_MISSING, NOT_OFFLINE_HERE, BUSY, MIC, OTHER }

    /** The card a trouble gets: one for each thing the owner can do about it. */
    enum class TroubleCard {
        /** Nothing said: one calm line. */
        NOTHING,
        /** The microphone is not allowed: say so, with Allow. */
        ALLOW,
        /** Another app holds it. */
        BUSY,
        /** It was allowed and did not work: try again. */
        FAULT,
        /** There is internet and the recogniser did not answer: try again, or the phone's own voice search from a button. */
        SERVICE,
        /** No internet. */
        OFFLINE,
        /** No internet and this phone cannot hear the language by itself. */
        OFFLINE_NONE,
        /** No internet, and the language can be downloaded. */
        PACK,
        /** Kept on this phone by the owner's choice: the language can be downloaded. */
        LOCAL_PACK,
        /** Kept on this phone by the owner's choice: it cannot hear the language. */
        LOCAL_NONE
    }

    /**
     * The one table (BC-1601, 22 Dec 2026): a refused microphone and an audio fault used to be told as "there's no internet" or "this phone
     * can't hear this language", and any other fault opened Google's box unasked. [phoneOnly]: the owner chose to be heard on this
     * phone only; [networkUp]: there is internet now, whatever he chose; [micGranted]: the microphone is allowed.
     */
    fun troubleCard(trouble: MicTrouble, phoneOnly: Boolean, networkUp: Boolean, micGranted: Boolean): TroubleCard = when {
        trouble == MicTrouble.NOTHING_HEARD -> TroubleCard.NOTHING
        !micGranted -> TroubleCard.ALLOW
        trouble == MicTrouble.BUSY -> TroubleCard.BUSY
        trouble == MicTrouble.MIC -> TroubleCard.FAULT
        trouble == MicTrouble.PACK_MISSING -> if (phoneOnly) TroubleCard.LOCAL_PACK else TroubleCard.PACK
        trouble == MicTrouble.NOT_OFFLINE_HERE -> if (phoneOnly) TroubleCard.LOCAL_NONE else TroubleCard.OFFLINE_NONE
        trouble == MicTrouble.OFFLINE -> if (phoneOnly) TroubleCard.LOCAL_NONE else TroubleCard.OFFLINE
        phoneOnly -> TroubleCard.FAULT
        else -> if (networkUp) TroubleCard.SERVICE else TroubleCard.OFFLINE
    }

    // ------------------------------------------------------------------------------- the mic report (7 Dec 2026)

    /** One line of the mic report: what happened. Only names and numbers: there is no field a word could go into. */
    enum class MicNote {
        TAP, REOPEN, REOPEN_REFUSED, ARM, CHIRP_WAIT, GAP_WAIT, ASK_PHONE, MIC_START, READY, SPEECH, FIRST_WORDS, CARRY_ON,
        CLOSE_QUIET, CLOSE_LONGEST, STOP_TAP, RESULTS, ERROR, NOTHING, FINAL_WAIT_OVER, HEARD, TROUBLE, CANCEL, MIC_OFF,
        IGNORED, SPEAK_START, SPEAK_END, SPEAK_STOPPED, SHEET_CLOSED, NO_READY,
        // The voice conversation (8 Dec 2026, [HudhudVoiceMode]); added at the end so earlier numbers keep their meaning.
        /** A silent session opened again within the turn (code: how many this turn). */
        REARM_SILENT,
        /** A segment of a segmented session came (code: how many this turn; never the words). */
        SEGMENT,
        /** The segmented session ended (Android 13+). */
        SEGMENT_END,
        /** A new recogniser was made for the same turn (code: the error that spent the old one). */
        FRESH,
        /** The look on the screen changed (code: [HudhudVoiceMode.Phase] number: 0 idle, 1 listening, 2 thinking, 3 speaking). */
        SHOWN,
        /** The owner's tap was read as (code: [HudhudVoiceMode.Tap] number: 0 start, 1 finish, 2 barge-in, 3 keep). */
        TAP_AS,
        /** The phone's audio focus (code: 1 held, 0 let go, 2 refused). */
        FOCUS,
        /** The conversation ended (code: 0 the owner, 1 silence, 2 a fault, 3 the turn limit, 4 not re-opened). */
        CONVERSATION_END,
        /** The sheet took a question (code: how many guesses; spoken or typed — never the words). */
        QUESTION,
        /** Its answer card was shown (code: [HudhudVoiceMode.AskKind] number; the report names the kind). */
        ANSWER,
        /** How many people (or goods, or choices) that answer matched (code: the count, never who). */
        ANSWER_COUNT,
        /** A question's answer was never shown (code: 0 a new question, 1 a tap, 2 the sheet closed, 3 other). */
        ANSWER_LOST,
        /** A fault or a silent end came after words: the words were answered instead (code: the error or trouble number). */
        WORDS_KEPT,
        /** A question still had no card after HudhudVoiceMode.ANSWER_WAIT_MS: a "still looking" note, nothing cancelled (code: seconds). */
        ANSWER_SLOW,
        /** The phone's voice was not ready in [VOICE_WAIT_MS], or its end never came (code: 0 not ready, 1 no end; 22 Dec 2026). */
        VOICE_LOST,
        /** Another app took the sound while the conversation lasted: it ended (22 Dec 2026). */
        SOUND_TAKEN
    }

    /**
     * The mic report (7 Dec 2026, the owner: prove what happened on the phone): the last [capacity] events (60 since 8 Dec 2026:
     * a conversation's turns, with the look's changes, fill 30 in four or five answers) — milliseconds
     * since the owner's tap, the event, the recogniser's error code (or another small number named in the doc), the session
     * number. In memory only: never written to the disk, never sent; the owner copies it himself. No words, no sound.
     */
    class MicLog(val capacity: Int = 60) {
        class Row(val sinceTap: Long, val note: MicNote, val code: Int, val session: Int)

        private val rows = ArrayDeque<Row>()
        private var tapAt = 0L
        private var session = 0

        /** The owner tapped the microphone: times count from here. */
        @Synchronized fun tap(now: Long) {
            tapAt = now
            add(now, MicNote.TAP, 0)
        }

        /** A new recogniser session begins (a tap or the conversation's reopen); its number. */
        @Synchronized fun newSession(): Int = ++session

        @Synchronized fun note(now: Long, note: MicNote, code: Int = 0) = add(now, note, code)

        private fun add(now: Long, note: MicNote, code: Int) {
            rows.addLast(Row(if (tapAt == 0L) 0L else now - tapAt, note, code, session))
            while (rows.size > capacity) rows.removeFirst()
        }

        @Synchronized fun rows(): List<Row> = rows.toList()

        @Synchronized fun clear() {
            rows.clear()
            tapAt = 0L
            session = 0
        }

        /** The report as plain text, one event a line: "ms  #session  EVENT  code". */
        @Synchronized fun text(): String = buildString {
            append("ms\t#\tevent\tcode\n")
            for (r in rows) {
                append(r.sinceTap).append('\t').append(r.session).append('\t').append(r.note.name).append('\t').append(r.code)
                // An answer's kind is named (a kind of question, never its words), so one copy shows where a turn went.
                if (r.note == MicNote.ANSWER) HudhudVoiceMode.AskKind.values().getOrNull(r.code)?.let { append('\t').append(it.name) }
                append('\n')
            }
        }
    }

    /** The phone's one mic report, while the app runs. */
    val micLog = MicLog()
}
