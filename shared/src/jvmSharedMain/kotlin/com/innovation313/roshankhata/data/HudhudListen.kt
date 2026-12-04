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
 *   ([afterSilence]); a recogniser that gives up early is started again quietly while the wait lasts ([listenOnAfterSilence]),
 *   so the wait for the first word is really [NOTHING_MS].
 * - An answer came before the whole sentence ("Bilal ko" … "500 diye"). The recogniser itself was asked to end a second
 *   after the last word (EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS and the "possibly complete" one at 1.2 s), so
 *   it closed the session on the pause after "ko" before the sheet's own longer wait for a joining word could apply. Now
 *   the recogniser is asked for [RECOGNISER_SILENCE_MS], longer than either wait, so the sheet's rule decides ([watch]);
 *   and a recogniser that ignores the ask and ends on an unfinished sentence is carried on once ([carryOn], [joined]).
 * - An amount said in words ("paanch … sau") ended on a number word and was taken as finished: a trailing amount, in words
 *   or figures, now waits as a joining word does ([unfinished]).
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

    /** A silent recogniser that ended by itself is started again at most this many times in one listening. */
    const val SILENT_RESTARTS = 2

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

    /** The recogniser ended by itself with nothing heard: start it again quietly, while the wait lasts and the budget allows. */
    fun listenOnAfterSilence(sinceOpened: Long, restarts: Int): Boolean =
        restarts < SILENT_RESTARTS && sinceOpened < NOTHING_MS - MIN_LEFT_MS

    /**
     * The recogniser handed over [words] by itself (not closed by Hudhud's watch, whose wait had passed): listen on once
     * when they stop where more is plainly coming and the question is not yet at its longest.
     */
    fun carryOn(words: String, sinceFirstWord: Long, carried: Int, closedByHudhud: Boolean): Boolean =
        !closedByHudhud && carried < CARRIES && sinceFirstWord < LONGEST_MS && unfinished(words)

    /**
     * [before] (words carried on) joined to [words] heard after them. A recogniser that repeats the start of the sentence
     * in its new words is not doubled.
     */
    fun joined(before: String?, words: String): String {
        val now = words.trim()
        val first = before?.trim().orEmpty()
        if (first.isEmpty()) return now
        if (now.isEmpty()) return first
        val n = VoiceQuestion.normalise(now)
        val f = VoiceQuestion.normalise(first)
        if (n == f || n.startsWith("$f ")) return now
        return "$first $now"
    }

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
}
