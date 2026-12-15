package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W

/**
 * The reply plan (jawab ka andaz; Marhala 6 of the master plan, docs/reply-plan-design-15dec2026.md, the owner's D15-12, built
 * 15 Dec 2026): HOW an answer is given — a short lead line, a short tail line, how much of the card is SAID, and the chips — read
 * from the mood words beside the question (hurry, casual, annoyed, a laugh, thanks, "in detail") and from the talk (the same
 * question again, a miss before).
 *
 * A WRAPPER, never a second writer of the answer: the card on screen (figure, label, lines, rows, names, chips' questions, Open,
 * secrets) is the very card [AnswerBook] made, under every plan. A plan only adds a lead or a tail line ([Frame.lead],
 * [Frame.tails]), chooses what of the card is spoken ([Frame.speak], [said]) and caps or adds chips ([chips]). It reads the RAW
 * sentence beside the engine ([signals]) and never feeds anything back: the reading ([Hudhud.Ask]) is made before it and is never
 * changed by it. Both platforms call the same functions (the phone's sheet, the computer's panel), as they do the talk's.
 *
 * Hard rules (each one a test, HudhudReplyScenarioTest and HudhudReplyCardTest): a figure, a name, a money draft, a refusal, an
 * error, a matter of faith or a quiet card (a guess, a choice) is never changed — a DRAFT, REFUSE or ERROR card, a reverent or
 * quiet card, a change to his voice or the look, and small talk get [PLAIN] with nothing added ([clamped]); the plan's lines hold
 * no figure and no name but the owner's own (`callMe`); Hudhud answers in the respectful form in every language whatever the
 * owner says ("tum", "oye" are read, never mirrored); an insult is never repeated back (no line repeats a word of his).
 *
 * BC-1170 (closed here): "samajh nahi aya" / "phir se" after a MISS (words he could not place, a guess, a choice of meanings, a
 * correction) re-showed the same miss; now it gets [Plan.GUIDE]: the guide line, the last sentence's choices and the help chip.
 * After an answer it is still the last card again, as before.
 *
 * Pure: no book, no Android, no clock but the talk's; a few word-list lookups (well under a millisecond). Time of day is not read
 * (the design's decision: the same question answers the same way at any hour).
 */
object HudhudReply {

    /** The plans, a small fixed set (design section 3). */
    enum class Plan { PLAIN, BRIEF, WARM, LIGHT, CALM, SAME_AGAIN, GUIDE, DETAIL }

    /**
     * What of the card is said aloud: all of it as today ([FULL]); its heading with the figure and the first line ([FIRST]); its
     * heading with the figure only, the first line when it has no figure ([FIGURE]); the plan's lead only ([LEAD_ONLY]). The SCREEN
     * never changes: a shorter card would hide a CARE line or a privacy line.
     */
    enum class Speak { FULL, FIRST, FIGURE, LEAD_ONLY }

    /** The mood words a sentence may carry (shared/hudhud/reply/signals.tsv, nine languages). */
    enum class Signal { HURRY, CASUAL, ANNOYED, JOKE, THANKS, CONFUSED, DETAIL }

    /** A line of the plan: a word key, and the one argument it may take (only the owner's own name, [W.hudhud_reply_ji_named]). */
    data class Line(val key: String, val arg: String? = null)

    /**
     * What the plan reads of one turn: the mood words said ([said]), how many times in a row the same reading was asked inside the
     * live talk ([repeat]: 0 not again, 1 the first time again, 2 the second…), the misses just before it ([misses]: words he
     * could not place, a guess, a choice of meanings, a correction — in a row), whether this turn corrects the one before
     * ([correction]), whether it is the engine's "say it again" ([again]) and whether a light reply was already given in this
     * talk ([laughed]).
     */
    data class Signals(
        val said: Set<Signal> = emptySet(),
        val repeat: Int = 0,
        val misses: Int = 0,
        val correction: Boolean = false,
        val again: Boolean = false,
        val laughed: Boolean = false
    ) {
        /** The turn before was a miss, or this one says so: an apology is owed. */
        val missBefore: Boolean get() = misses > 0 || correction
    }

    /**
     * How one answer is given. [lead] and [tails] are drawn around the card (never inside it); [speak] is what of the card is
     * said; [chipsMax] caps the chips (BRIEF); [chipsFirst] come before the answer's own chips (CALM after a miss: the last
     * choices; GUIDE: the last choices and the help chip); [otherWay] asks "anything else?" over the other readings of the
     * sentence (the second repeat); [why] is the one chip DETAIL may add (the figure's own "why", by its own rules and role
     * gate). [replaces]: GUIDE only — the card shown is the guide's ([guideCard]), not the miss again.
     */
    data class Frame(
        val plan: Plan,
        val lead: Line? = null,
        val tails: List<Line> = emptyList(),
        val speak: Speak = Speak.FULL,
        val chipsMax: Int? = null,
        val chipsFirst: List<Hudhud.Ask> = emptyList(),
        val otherWay: Boolean = false,
        val why: Hudhud.Ask.Why? = null,
        val replaces: Boolean = false
    )

    /** Today's answer, nothing added: every clamp's plan. */
    val PLAIN: Frame = Frame(Plan.PLAIN)

    /** BRIEF's chips: at most this many. */
    const val BRIEF_CHIPS = 2

    /** The help chip GUIDE offers: what he can do. */
    val HELP: Hudhud.Ask = Hudhud.Ask.Abilities

    // ------------------------------------------------------------------------------------------------------------- signals

    /**
     * What [heard] (the recogniser's first guess, or the typed words) says beside its reading [ask], inside the talk [s] as it
     * stands for this turn ([HudhudDialogue.current], before [HudhudDialogue.after]). [typed]: punctuation counts ("??" is hurry,
     * "!!" and capitals are annoyance) — the recogniser's own "?" never does. [language]: the recogniser's or the app's tag; a
     * word that is another language's ordinary word is read only in its own ([HudhudReplyWords]).
     */
    fun signals(heard: String, ask: Hudhud.Ask, s: HudhudDialogue.State, typed: Boolean, language: String?): Signals {
        val said = found(heard, language).toMutableSet()
        if (typed) {
            if (heard.contains("??") || heard.contains("؟؟") || heard.contains("?؟") || heard.contains("؟?")) said += Signal.HURRY
            if (heard.contains("!!") || shouted(heard)) said += Signal.ANNOYED
        }
        val taken = taken(ask)
        val repeat = if (s.last != null && s.at > 0L && taken == s.last && ask !is Hudhud.Ask.Voice) s.same + 1 else 0
        return Signals(
            said = said,
            repeat = repeat,
            misses = s.misses,
            correction = HudhudDialogue.corrects(heard, s),
            again = (ask as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN,
            laughed = s.laughed
        )
    }

    /**
     * The mood words [heard] says (whole words and phrases, with the small pieces a language joins to a word, as the readers find
     * theirs: [VoiceQuestion.saysAny]); never a word removed, never a reading made. A word marked '=' counts only when [language]
     * is its own (Farsi's "تو" is Urdu's "to"); one marked '^' only as the first word ("bhai, …", never "Danish bhai ka"); one
     * ending in "?" only as the whole sentence asked; an emoji wherever it stands.
     */
    internal fun found(heard: String, language: String?): Set<Signal> {
        val lang = languageOf(language)
        val text = VoiceQuestion.normalise(heard)
        val first = text.substringBefore(' ')
        val asked = heard.trim().let { it.endsWith("?") || it.endsWith("\u061F") }
        val out = LinkedHashSet<Signal>()
        for ((signal, words) in WORDS) {
            val plain = ArrayList<String>()
            for (w in words) {
                if (w.own != null && w.own != lang) continue
                val hit = when {
                    w.whole -> asked && text == w.text
                    w.emoji -> heard.contains(w.raw)
                    w.front -> first == w.text
                    else -> { plain += w.raw; false }
                }
                if (hit) { out += signal; break }
            }
            if (signal !in out && text.isNotEmpty() && plain.isNotEmpty() && VoiceQuestion.saysAny(text, plain)) out += signal
        }
        return out
    }

    /** The table's language for a recogniser's or app's tag: "ur-Latn" (Roman Urdu, "b+ur+Latn" too), "in" (Indonesian, "id" too). */
    internal fun languageOf(tag: String?): String? {
        val t = tag?.trim()?.lowercase()?.replace('_', '-')?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            t.startsWith("b+ur+latn") || (t.startsWith("ur") && "latn" in t) -> "ur-Latn"
            t == "in" || t.startsWith("in-") || t == "id" || t.startsWith("id-") -> "in"
            else -> t.substringBefore('-').substringBefore('+')
        }
    }

    /** A word of the table: as written ([raw]), as the sentence is read ([text]), its own language when marked, where it counts. */
    private class Word(val raw: String, val own: String?, val front: Boolean) {
        val text: String = VoiceQuestion.normalise(raw)
        val whole: Boolean = raw.endsWith("?") || raw.endsWith("\u061F")
        val emoji: Boolean = raw.none { it.isLetterOrDigit() }
    }

    private val WORDS: Map<Signal, List<Word>> by lazy {
        val out = LinkedHashMap<Signal, MutableList<Word>>()
        for ((key, words) in HudhudReplyWords.TABLE) {
            val lang = key.substringBefore(' ')
            val signal = Signal.valueOf(key.substringAfter(' '))
            val list = out.getOrPut(signal) { ArrayList() }
            for (w in words) list += when (w.first()) {
                '=' -> Word(w.drop(1), lang, front = false)
                '^' -> Word(w.drop(1), null, front = true)
                else -> Word(w, null, front = false)
            }
        }
        out
    }

    /** Typed in capitals: three words or more of Latin capitals (two letters each at least), half the Latin words or more. */
    private fun shouted(text: String): Boolean {
        val latin = Regex("[A-Za-z]{2,}").findAll(text).map { it.value }.toList()
        val caps = latin.count { w -> w.all { it in 'A'..'Z' } }
        return caps >= 3 && caps * 2 >= latin.size
    }

    private fun taken(a: Hudhud.Ask): Hudhud.Ask = (a as? Hudhud.Ask.Guessed)?.ask ?: a

    // --------------------------------------------------------------------------------------------------------------- frame

    /**
     * The plan for one answer: [sig] (from [signals]), the reading [ask], the card [card] the book made of it and its [outcome]
     * ([HudhudCoordinator.outcomeOf]). [callMe]: the owner's own name for himself, or null. [reports]: whether the one asking may
     * see the shop's figures ([AnswerGate.reports]; DETAIL's "why" chip only then). [before]: the chips under the card before
     * this one (the last sentence's choices).
     *
     * Order (design section 5): the clamps first — then GUIDE > CALM > SAME_AGAIN > DETAIL > BRIEF > LIGHT > WARM > PLAIN; the
     * thanks tail joins any plan but CALM and GUIDE; LIGHT once per talk, never on a CARE card or a missing record.
     */
    fun frame(
        sig: Signals, ask: Hudhud.Ask, card: AnswerCard, outcome: HudhudCoordinator.Outcome, callMe: String?, reports: Boolean,
        before: List<Hudhud.Ask> = emptyList()
    ): Frame {
        // BC-1170: "say it again" after a miss is no repeat of the miss. The card it would show is the miss itself, so this is
        // decided before the card's clamps.
        if (sig.again && sig.missBefore) {
            return Frame(Plan.GUIDE, lead = Line(W.hudhud_reply_guide), speak = Speak.LEAD_ONLY,
                chipsFirst = (before + HELP).distinct(), replaces = true)
        }
        if (clamped(ask, card, outcome)) return PLAIN
        val said = sig.said
        val care = card.mood == AnswerCard.Mood.CARE || outcome == HudhudCoordinator.Outcome.NO_DATA
        val plan = when {
            Signal.ANNOYED in said || (sig.correction && sig.misses > 0) -> Frame(
                Plan.CALM, lead = Line(if (sig.missBefore) W.hudhud_reply_sorry else W.hudhud_reply_ji), speak = Speak.FIRST,
                chipsFirst = if (sig.missBefore) before else emptyList()
            )
            sig.repeat > 0 && (outcome == HudhudCoordinator.Outcome.ACCEPT || outcome == HudhudCoordinator.Outcome.NO_DATA) -> Frame(
                Plan.SAME_AGAIN, lead = Line(W.hudhud_reply_same), speak = Speak.FIGURE,
                tails = if (sig.repeat > 1) listOf(Line(W.hudhud_reply_other_way)) else emptyList(), otherWay = sig.repeat > 1
            )
            Signal.DETAIL in said -> Frame(
                Plan.DETAIL, speak = Speak.FULL,
                tails = if (card.open != null || card.openParty != null) listOf(Line(W.hudhud_reply_detail_open)) else emptyList(),
                why = if (reports && outcome == HudhudCoordinator.Outcome.ACCEPT) whyOf(ask) else null
            )
            Signal.HURRY in said -> Frame(Plan.BRIEF, speak = Speak.FIGURE, chipsMax = BRIEF_CHIPS)
            Signal.JOKE in said && !sig.laughed && !care -> Frame(Plan.LIGHT, lead = Line(W.hudhud_reply_light))
            Signal.CASUAL in said && !care -> Frame(
                Plan.WARM, lead = callMe?.trim()?.takeIf { it.isNotEmpty() }?.let { Line(W.hudhud_reply_ji_named, it) } ?: Line(W.hudhud_reply_ji)
            )
            else -> PLAIN
        }
        if (Signal.THANKS !in said || plan.plan == Plan.CALM) return plan
        return plan.copy(tails = plan.tails + Line(W.hudhud_chat_thanks))
    }

    /**
     * The answers a plan never touches (design section 5.1 and the hard rules): a draft, a refusal, an error; a matter of faith
     * or his story; a quiet card (a guess, a choice of names); a change to his voice, the look or one of his acts; small talk
     * and greetings (the engine's own replies: "shukriya" alone is its THANKS, "jaldi bolo" its pace).
     */
    fun clamped(ask: Hudhud.Ask, card: AnswerCard, outcome: HudhudCoordinator.Outcome): Boolean =
        outcome == HudhudCoordinator.Outcome.DRAFT || outcome == HudhudCoordinator.Outcome.REFUSE ||
            outcome == HudhudCoordinator.Outcome.ERROR ||
            card.reverent || card.quiet || card.voice != null || card.look != null || card.lookUndo != null || card.act != null ||
            card.voiceSettings || engineOwn(taken(ask))

    private fun engineOwn(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Voice, is Hudhud.Ask.Look, is Hudhud.Ask.LookDone, is Hudhud.Ask.Act, is Hudhud.Ask.Chat, is Hudhud.Ask.CallMe,
        Hudhud.Ask.Salaam, Hudhud.Ask.Hello, is Hudhud.Ask.Entry, is Hudhud.Ask.Entries -> true
        is Hudhud.Ask.Now -> engineOwn(a.ask)
        else -> false
    }

    /**
     * The figure's own "why" ([Hudhud.Ask.Why], answered by [AnswerWhy] by its own rules): for the sales, the profit, the money
     * that came in, over a span the comparison has a span before ([HudhudWhyAsk.spans]: never "all time"). Null for anything else.
     */
    fun whyOf(a: Hudhud.Ask): Hudhud.Ask.Why? {
        val why = when (a) {
            is Hudhud.Ask.Figure -> when (a.kind) {
                VoiceQuestion.Kind.SALES_TODAY -> Hudhud.Ask.Why(Hudhud.WhyOf.SALES, VoiceQuestion.Window.TODAY)
                VoiceQuestion.Kind.SALES_MONTH -> Hudhud.Ask.Why(Hudhud.WhyOf.SALES, VoiceQuestion.Window.THIS_MONTH)
                VoiceQuestion.Kind.PROFIT_MONTH -> Hudhud.Ask.Why(Hudhud.WhyOf.PROFIT, VoiceQuestion.Window.THIS_MONTH)
                else -> null
            }
            is Hudhud.Ask.Period -> Hudhud.Ask.Why(if (a.measure == Hudhud.Measure.SALES) Hudhud.WhyOf.SALES else Hudhud.WhyOf.PROFIT, a.window)
            is Hudhud.Ask.Collected -> a.window?.let { Hudhud.Ask.Why(Hudhud.WhyOf.COLLECTED, it) }
            is Hudhud.Ask.Trend -> Hudhud.Ask.Why(Hudhud.WhyOf.SALES, a.window)
            is Hudhud.Ask.Now -> return whyOf(a.ask)
            is Hudhud.Ask.Guessed -> return whyOf(a.ask)
            else -> null
        }
        return why?.takeIf { it.window != VoiceQuestion.Window.ALL_TIME }
    }

    // --------------------------------------------------------------------------------------------------- what is said, chips

    /** What of a card is said under a plan: its lines, and how many of its rows. */
    data class Said(val lines: List<String>, val rows: Int)

    /**
     * What of a card is said under [speak] (the card's [figure], [lines] and [rows] count): FULL — everything, as today; FIGURE —
     * the heading and figure, or, with no figure, the first line (or the first row when it has no line); FIRST — the heading and
     * figure and the first line (or the first row). LEAD_ONLY says nothing of the card. The heading, the figure and the secrets
     * filter are the speech's own ([AnswerBook.speechOf]): a phone number is never said under any plan.
     */
    fun said(speak: Speak, figure: String?, lines: List<String>, rows: Int): Said = when (speak) {
        Speak.FULL -> Said(lines, rows)
        Speak.LEAD_ONLY -> Said(emptyList(), 0)
        Speak.FIGURE -> if (figure != null) Said(emptyList(), 0) else first(lines, rows)
        Speak.FIRST -> first(lines, rows)
    }

    private fun first(lines: List<String>, rows: Int) = if (lines.isNotEmpty()) Said(lines.take(1), 0) else Said(emptyList(), minOf(rows, 1))

    /**
     * The card cut for its SPEECH under [frame] (never drawn): the same card with only the lines and rows that are said, every
     * other field — the secrets, the money flag, its own spoken words — kept, so the speech is made by the one rule. Null under
     * LEAD_ONLY (nothing of the card is said).
     */
    fun spoken(card: AnswerCard, frame: Frame): AnswerCard? {
        if (frame.speak == Speak.LEAD_ONLY) return null
        if (frame.speak == Speak.FULL) return card
        val s = said(frame.speak, card.figure, card.lines, card.rows.size)
        return card.copy(lines = s.lines, rows = card.rows.take(s.rows))
    }

    /**
     * The chips under the card under [frame]: [chipsFirst] in front of the answer's own [chips], DETAIL's "why" first of all, each
     * once, cut to [Frame.chipsMax]. Nothing is removed from a choice the card itself offers: BRIEF's cap never cuts the card's
     * own options ([AnswerCard.options]), only what follows them.
     */
    fun chips(frame: Frame, chips: List<Hudhud.Ask>, options: List<Hudhud.Ask> = emptyList()): List<Hudhud.Ask> {
        val all = (listOfNotNull(frame.why) + frame.chipsFirst + chips).distinct()
        val max = frame.chipsMax ?: return all
        return all.take(maxOf(max, options.distinct().size))
    }

    /**
     * The card GUIDE shows instead of the miss again: the guide line only ([text] looks a word up in the app's language). It holds
     * no question ([AnswerCard.ask] null), so no platform answers it again in the voice's language: what is said is the plan's
     * lead ([Speak.LEAD_ONLY]), made in the voice's own words.
     */
    fun guideCard(text: (String) -> String): AnswerCard = AnswerCard(AnswerCard.Mood.CALM, lines = listOf(text(W.hudhud_reply_guide)))

    // ------------------------------------------------------------------------------------------------ what the screens draw

    /**
     * What a screen draws for one answer: the [card] (the book's own, untouched — or GUIDE's [guideCard]), the [lead] line over it
     * and the [tail] line under it, each in the app's language. Both platforms draw exactly this.
     */
    data class Shown(val card: AnswerCard, val lead: String?, val tail: String?)

    /** A plan's line in some language: [say] looks a word up by its key, with its one argument when it has one. */
    fun text(line: Line, say: (String, String?) -> String): String = say(line.key, line.arg)

    /** What the screen draws for [card] under [frame] ([say]: the app's language). */
    fun shown(frame: Frame, card: AnswerCard, say: (String, String?) -> String): Shown {
        if (frame.replaces) return Shown(guideCard { say(it, null) }, null, null)
        return Shown(card, frame.lead?.let { text(it, say) }, frame.tails.takeIf { it.isNotEmpty() }?.joinToString(" ") { text(it, say) })
    }

    /**
     * What is said aloud: the lead, the card's own speech ([cardSpeech]: the platform's one speech rule over [spoken]), the tails —
     * each in the voice's language ([say]). Nothing when the card itself says nothing (a quiet card, every amount hidden): a lead
     * alone is never said over a silence, except GUIDE's, which is all it says.
     */
    fun speech(frame: Frame, cardSpeech: String?, say: (String, String?) -> String): String? {
        val own = cardSpeech?.takeIf { it.isNotBlank() }
        if (own == null && frame.speak != Speak.LEAD_ONLY) return null
        return (listOfNotNull(frame.lead?.let { text(it, say) }, own) + frame.tails.map { text(it, say) })
            .joinToString(" ").takeIf { it.isNotBlank() }
    }

    /** The talk after the turn: [HudhudDialogue.after] (a correction counted as a miss) and LIGHT given, once per talk. */
    fun after(s: HudhudDialogue.State, asked: Hudhud.Ask, reverent: Boolean, now: Long, sig: Signals, frame: Frame): HudhudDialogue.State =
        HudhudDialogue.after(s, asked, reverent, now, corrected = sig.correction)
            .let { if (frame.plan == Plan.LIGHT) it.copy(laughed = true) else it }
}
