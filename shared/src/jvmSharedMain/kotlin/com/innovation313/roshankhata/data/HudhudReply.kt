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

    /**
     * The mood words a sentence may carry (shared/hudhud/reply/signals.tsv, nine languages). [CAN] and [OPINION] (S17, 19 Dec 2026)
     * are no mood: they are the two cues of the turn's act ([HudhudAct]) — "kya ... ho sakta hai" / "is it possible", "mera khayal hai"
     * / "I think" — read by the same whole-word finder, never a reading.
     */
    enum class Signal { HURRY, CASUAL, ANNOYED, JOKE, THANKS, CONFUSED, DETAIL, CAN, OPINION }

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
        val laughed: Boolean = false,
        /** The kind of turn (S17, [HudhudAct.of]): changes only the lead line of the answer, never the reading. */
        val act: HudhudAct.Act = HudhudAct.Act.ASK_FIGURE,
        /** "I only read" was already said in this talk ([HudhudDialogue.State.toldReadOnly]): said once per talk. */
        val toldReadOnly: Boolean = false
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
        val replaces: Boolean = false,
        /** What was understood, said first (track A, restate-first): drawn before the card, never inside it ([understood]). */
        val understood: Understood? = null,
        /** What a tap on each row of the card would ask ([HudhudTalk.listed]): kept by the talk for "the first one", "the second". */
        val listed: List<Hudhud.Ask> = emptyList(),
        /**
         * The one next step offered after the answer (track A): a question the app answers by its own reader ([AnswerBook.offerFor]),
         * shown first among the chips with a short tail asking whether to give it; "haan" takes it only while it is the one offer
         * pending ([after]).
         */
        val offer: Hudhud.Ask? = null,
        /** GUIDE only: the line its card shows ([guideCard]): the guide, or after a third miss the manual route (S7). */
        val guide: String = W.hudhud_reply_guide,
        /** The card holds no figure ("nothing was sold"): there is nothing for a line on what a figure rests on ([Extras.basis]). */
        val bare: Boolean = false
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
        val correction = HudhudDialogue.corrects(heard, s)
        return Signals(
            said = said,
            repeat = repeat,
            misses = s.misses,
            correction = correction,
            again = (ask as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN,
            laughed = s.laughed,
            act = HudhudAct.of(heard, ask, said, correction),
            toldReadOnly = s.toldReadOnly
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

    // ----------------------------------------------------------------------------------------------- restate-first (track A)

    /**
     * The restate templates (master plan v2 track A, 19 Dec 2026: "Aap Adnan ke baqaye ka pooch rahe hain."), one word key each, keyed
     * by the kind of reading the engine already makes — no new meaning, no sense, no bank. [BALANCE]: one man's balance ([Hudhud.Ask.Parties]);
     * [ABOUT]: one man's or one product's fact with the fact's own chip words ([Hudhud.Ask.Person], [Hudhud.Ask.Goods]…); [NAME]: the same
     * when the fact has no chip words; [TOPIC]: a figure or a page of the book by its chip words ([Hudhud.Ask.Figure], [Hudhud.Ask.Period]…);
     * [EXISTS]: whether his account exists ([Hudhud.Ask.Exists]).
     */
    enum class Restate(val key: String) {
        BALANCE(W.hudhud_restate_balance), ABOUT(W.hudhud_restate_about), NAME(W.hudhud_restate_name),
        TOPIC(W.hudhud_restate_topic), EXISTS(W.hudhud_restate_exists)
    }

    /**
     * What was understood, to be said first: the template ([kind]), the RESOLVED display name ([name], as the book writes it — never
     * the words as heard) and the reading whose chip words name what was asked ([topic], put in words by each platform in its own
     * language: [AnswerBook.restateText]).
     */
    data class Understood(
        val kind: Restate, val name: String? = null, val topic: Hudhud.Ask? = null,
        /** The card's own heading, for a topic with no chip words ([AnswerBook.restateText]; S1.1, 19 Dec 2026). */
        val label: String? = null
    )

    /**
     * The restate line for [ask] answered with [card] ([outcome]), or null when the meaning is not safe to assert: a guess (its card
     * already says "Samjha: …"), a choice of men or meanings, a question asked back, a refusal, a draft, an error, small talk, a matter
     * of faith — and any reading of a man or a product the book does not name outright as ONE ([person], [goods]: the display name of
     * an id, null when the book has none). Pure: no book, no words; the registry is the [Restate] table and [TOPICS].
     */
    fun understood(
        ask: Hudhud.Ask, card: AnswerCard, outcome: HudhudCoordinator.Outcome,
        person: (Long) -> String?, goods: (Long) -> String?
    ): Understood? {
        if (outcome != HudhudCoordinator.Outcome.ACCEPT && outcome != HudhudCoordinator.Outcome.NO_DATA) return null
        if (clamped(ask, card, outcome) || card.choice || card.tookAs != null) return null
        fun one(ids: List<Long>, of: (Long) -> String?): String? = ids.distinct().singleOrNull()?.let(of)?.trim()?.takeIf { it.isNotEmpty() }
        return when (ask) {
            is Hudhud.Ask.Now -> understood(ask.ask, card, outcome, person, goods)
            is Hudhud.Ask.Exists -> one(ask.ids, person)?.let { Understood(Restate.EXISTS, it) }
            is Hudhud.Ask.Parties -> one(ask.ids, person)?.let { Understood(Restate.BALANCE, it) }
            is Hudhud.Ask.Person -> one(ask.ids, person)?.let { Understood(Restate.ABOUT, it, ask) }
            is Hudhud.Ask.WhenPays -> if (ask.ids.isEmpty()) Understood(Restate.TOPIC, topic = ask)
                else one(ask.ids, person)?.let { Understood(Restate.ABOUT, it, ask) }
            is Hudhud.Ask.Moved -> one(ask.ids, person)?.let { Understood(Restate.NAME, it) }
            is Hudhud.Ask.Goods -> one(ask.ids, goods)?.let { Understood(Restate.ABOUT, it, ask) }
            // S1.1 (19 Dec 2026): the records, a man's days, his limit, his cheques, what he took. One man of the book named outright: his
            // name (the fact's words, or the bare name when the fact has none); else the card's own heading as the topic. A staff record's
            // ids are the staff's, never a customer's: topic only.
            is Hudhud.Ask.Record -> if (ask.facet in STAFF_RECORDS) topicOf(ask, card) else aboutOr(one(ask.ids, person), ask, card)
            is Hudhud.Ask.OnDays -> aboutOr(one(ask.ids, person), ask, card)
            is Hudhud.Ask.Limit -> aboutOr(one(ask.ids, person), ask, card)
            is Hudhud.Ask.Cheque -> aboutOr(one(ask.ids, person), ask, card)
            is Hudhud.Ask.Took -> aboutOr(one(ask.ids, person), ask, card)
            // The understanding model's reading: of one man his name, else the card's heading, which is the question said back ([MeantWords]).
            is Hudhud.Ask.Meant -> if (ask.meaning.door != "book") null else aboutOr(one(ask.slots.people, person), ask, card)
            // The topics with chip words are said by them (no heading carried); the new ones without (S1.1) by the card's heading.
            else -> if (!TOPICS.any { it.isInstance(ask) }) null
                else if (ask::class in BY_HEADING) topicOf(ask, card)
                else Understood(Restate.TOPIC, topic = ask)
        }
    }

    private val STAFF_RECORDS = setOf(Hudhud.RecordFacet.STAFF_PAY, Hudhud.RecordFacet.STAFF_PAID, Hudhud.RecordFacet.ATTENDANCE,
        Hudhud.RecordFacet.STAFF_PERSON)

    private fun topicOf(ask: Hudhud.Ask, card: AnswerCard) = Understood(Restate.TOPIC, topic = ask, label = card.label)

    private fun aboutOr(name: String?, ask: Hudhud.Ask, card: AnswerCard) =
        if (name != null) Understood(Restate.NAME, name) else topicOf(ask, card)

    /**
     * The readings of the book said as a topic ("Aap ye pooch rahe hain: Aaj ki sale."): a figure, a span's sale or profit, a count, a
     * page's standing, the money in, the cashbook, returns, deliveries, the day's dealings, the drawer, the backup, the day's summary,
     * the trend. Each is put in words by its own chip words; with none, no line.
     */
    val TOPICS: List<kotlin.reflect.KClass<out Hudhud.Ask>> = listOf(
        Hudhud.Ask.Figure::class, Hudhud.Ask.Period::class, Hudhud.Ask.Count::class, Hudhud.Ask.Status::class,
        Hudhud.Ask.Collected::class, Hudhud.Ask.Cashbook::class, Hudhud.Ask.Returns::class, Hudhud.Ask.Deliveries::class,
        Hudhud.Ask.Activity::class, Hudhud.Ask.Drawer::class, Hudhud.Ask.BackupStatus::class, Hudhud.Ask.Today::class,
        Hudhud.Ask.Trend::class, Hudhud.Ask.TopGoods::class,
        // Track E (19 Dec 2026): whom to remind today, what to order.
        Hudhud.Ask.Remind::class, Hudhud.Ask.Reorder::class,
        // S1.1 (19 Dec 2026): advice, the goods' counts, two figures side by side (by their chip words or the card's heading).
        Hudhud.Ask.Advise::class, Hudhud.Ask.Tally::class, Hudhud.Ask.Compare::class, Hudhud.Ask.Cheapest::class,
        // 22 Dec 2026 (BC-2103): a ranking, the interest-free loans, the counter's books, a "why": figures answered with no word on what was read.
        Hudhud.Ask.Rank::class, Hudhud.Ask.Qarz::class, Hudhud.Ask.Counter::class, Hudhud.Ask.Why::class
    )

    /** Of [TOPICS], those with no chip words of their own: said by the card's heading. */
    private val BY_HEADING: Set<kotlin.reflect.KClass<out Hudhud.Ask>> = setOf(
        Hudhud.Ask.Tally::class, Hudhud.Ask.Compare::class, Hudhud.Ask.Cheapest::class,
        Hudhud.Ask.Rank::class, Hudhud.Ask.Qarz::class, Hudhud.Ask.Counter::class, Hudhud.Ask.Why::class
    )

    /**
     * The words a screen adds around the card for [Frame.understood] and [Frame.offer], in one language: the restate line ([restate])
     * and the offer's tail ([offer]). Made by [AnswerBook.extras] (the chip words are the book's); null words, no line.
     */
    data class Extras(
        val restate: String? = null, val offer: String? = null,
        /** What the figure rests on, in one line with no figure in it ([AnswerBook.basisOf]); said after the card, before the offer. */
        val basis: String? = null
    )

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
        before: List<Hudhud.Ask> = emptyList(),
        /** What was understood ([understood]); null: no restate line. */
        understood: Understood? = null,
        /** The one next step the app can answer ([AnswerBook.offerFor]); null: none. */
        offer: Hudhud.Ask? = null,
        /** The manual route's chips after a third miss (S7: the screen's and the day's questions); empty: only the help chip. */
        manual: List<Hudhud.Ask> = emptyList()
    ): Frame = framed(sig, ask, card, outcome, callMe, reports, before, manual).let { f ->
        // Restate-first and the one offer (track A) ride on the plans that answer: never on a clamp (PLAIN returned early has no
        // extras), the guide, or a repeat ("Wohi jawab:" says the same thing). The offer only after an ACCEPT, and not when the
        // owner is in a hurry or annoyed.
        if (f.replaces || clamped(ask, card, outcome)) return@let f
        val say = understood.takeIf { f.plan != Plan.SAME_AGAIN && f.plan != Plan.GUIDE }
        val next = offer.takeIf {
            outcome == HudhudCoordinator.Outcome.ACCEPT && f.plan in OFFER_PLANS && HudhudDialogue.safe(it ?: Hudhud.Ask.Unknown)
        }
        if (say == null && next == null) f else f.copy(understood = say, offer = next, bare = card.figure == null)
    }

    /** The plans an offer may follow: an answer given in full, never in a hurry, annoyed, a repeat or the guide. */
    private val OFFER_PLANS = setOf(Plan.PLAIN, Plan.WARM, Plan.LIGHT, Plan.DETAIL)

    private fun framed(
        sig: Signals, ask: Hudhud.Ask, card: AnswerCard, outcome: HudhudCoordinator.Outcome, callMe: String?, reports: Boolean,
        before: List<Hudhud.Ask>, manual: List<Hudhud.Ask>
    ): Frame {
        // BC-1170: "say it again" after a miss is no repeat of the miss. The card it would show is the miss itself, so this is
        // decided before the card's clamps.
        if (sig.again && sig.missBefore) {
            return Frame(Plan.GUIDE, lead = Line(W.hudhud_reply_guide), speak = Speak.LEAD_ONLY,
                chipsFirst = (before + HELP).distinct(), replaces = true)
        }
        // S7 step 3 (RV1 4.5, 19 Dec 2026): a third miss in a row is never the same "not understood" again. Guessing stops: the
        // manual route — the screens' own questions as chips ([manual], the day's and the usual ones) and a line that says to look there.
        if (taken(ask) == Hudhud.Ask.Unknown && sig.misses >= MISSES_TO_MANUAL) {
            return Frame(Plan.GUIDE, lead = Line(W.hudhud_guide_manual), speak = Speak.LEAD_ONLY,
                chipsFirst = (manual + HELP).distinct(), replaces = true, guide = W.hudhud_guide_manual)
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
            else -> actLead(sig, card, outcome)
        }
        if (Signal.THANKS !in said || plan.plan == Plan.CALM) return plan
        return plan.copy(tails = plan.tails + Line(W.hudhud_chat_thanks))
    }

    /** S7: misses in a row before this one that turn the next "not understood", the third in a row, into the manual route. */
    const val MISSES_TO_MANUAL = 2

    /**
     * The act's own lead on a plain answer (S17, RV1 6.2), one short line and only where it adds something true: a "can I" answered by
     * a how-to page ("Ji haan, is tarah:"); an opinion or idea answered by the book's own figure ("Khate ke mutabiq:", no flattery); a
     * request to DO something answered by a screen that does it — "I only read, this screen does it" once per talk. Every other act
     * keeps today's plain answer. A refusal, a draft or a quiet card never reaches here ([clamped]).
     */
    private fun actLead(sig: Signals, card: AnswerCard, outcome: HudhudCoordinator.Outcome): Frame {
        if (outcome != HudhudCoordinator.Outcome.ACCEPT) return PLAIN
        val key = when (sig.act) {
            HudhudAct.Act.ASK_CAN -> if (card.ask is Hudhud.Ask.Help) W.hudhud_act_can_yes else null
            HudhudAct.Act.SUGGEST_OR_TELL -> if (card.figure != null) W.hudhud_act_book_says else null
            HudhudAct.Act.REQUEST_ACTION ->
                if (!sig.toldReadOnly && (card.open != null || card.openParty != null)) W.hudhud_act_read_only else null
            else -> null
        } ?: return PLAIN
        return Frame(Plan.PLAIN, lead = Line(key))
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
        val all = (listOfNotNull(frame.why, frame.offer) + frame.chipsFirst + chips).distinct()
        val max = frame.chipsMax ?: return all
        return all.take(maxOf(max, options.distinct().size))
    }

    /**
     * The card GUIDE shows instead of the miss again: the guide line only ([text] looks a word up in the app's language). It holds
     * no question ([AnswerCard.ask] null), so no platform answers it again in the voice's language: what is said is the plan's
     * lead ([Speak.LEAD_ONLY]), made in the voice's own words.
     */
    fun guideCard(key: String = W.hudhud_reply_guide, text: (String) -> String): AnswerCard =
        AnswerCard(AnswerCard.Mood.CALM, lines = listOf(text(key)))

    // ------------------------------------------------------------------------------------------------ what the screens draw

    /**
     * What a screen draws for one answer: the [card] (the book's own, untouched — or GUIDE's [guideCard]), the [lead] line over it
     * and the [tail] line under it, each in the app's language. Both platforms draw exactly this.
     */
    data class Shown(val card: AnswerCard, val lead: String?, val tail: String?)

    /** A plan's line in some language: [say] looks a word up by its key, with its one argument when it has one. */
    fun text(line: Line, say: (String, String?) -> String): String = say(line.key, line.arg)

    /** What the screen draws for [card] under [frame] ([say]: the app's language). */
    fun shown(frame: Frame, card: AnswerCard, extras: Extras? = null, say: (String, String?) -> String): Shown {
        if (frame.replaces) return Shown(guideCard(frame.guide) { say(it, null) }, null, null)
        // The plan's lead, then what was understood (restate-first); the plan's tails, then the offer.
        val lead = listOfNotNull(frame.lead?.let { text(it, say) }, extras?.restate.takeIf { frame.understood != null })
        val basis = extras?.basis.takeIf { frame.understood != null && !frame.bare }
        val tail = frame.tails.map { text(it, say) } + listOfNotNull(basis, extras?.offer.takeIf { frame.offer != null })
        // Live sync's freshness line (F1) on its own line, last: what the figure may not hold yet.
        val said = tail.filter { it.isNotBlank() }.joinToString(" ").ifEmpty { null }
        val sync = card.syncNote?.takeIf { it.isNotBlank() }
        return Shown(card, lead.filter { it.isNotBlank() }.joinToString(" ").ifEmpty { null },
            if (sync == null) said else listOfNotNull(said, sync).joinToString("\n"))
    }

    /**
     * What is said aloud: the lead, the card's own speech ([cardSpeech]: the platform's one speech rule over [spoken]), the tails —
     * each in the voice's language ([say]). Nothing when the card itself says nothing (a quiet card, every amount hidden): a lead
     * alone is never said over a silence, except GUIDE's, which is all it says.
     */
    fun speech(
        frame: Frame, cardSpeech: String?, extras: Extras? = null, say: (String, String?) -> String
    ): String? {
        val own = cardSpeech?.takeIf { it.isNotBlank() }
        if (own == null && frame.speak != Speak.LEAD_ONLY) return null
        // What was understood is said before the card when the card is said in full or by its first line; the offer only after
        // the whole card (a hurried or cut answer offers nothing aloud).
        val restate = extras?.restate?.takeIf { frame.understood != null && (frame.speak == Speak.FULL || frame.speak == Speak.FIRST) }
        val offer = extras?.offer?.takeIf { frame.offer != null && frame.speak == Speak.FULL }
        val basis = extras?.basis?.takeIf { frame.understood != null && frame.speak == Speak.FULL && !frame.bare }
        return (listOfNotNull(frame.lead?.let { text(it, say) }, restate, own) + frame.tails.map { text(it, say) } + listOfNotNull(basis, offer))
            .filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() }
    }

    /** The talk after the turn: [HudhudDialogue.after] (a correction counted as a miss) and LIGHT given, once per talk. */
    fun after(s: HudhudDialogue.State, asked: Hudhud.Ask, reverent: Boolean, now: Long, sig: Signals, frame: Frame, figure: String? = null): HudhudDialogue.State =
        HudhudDialogue.after(s, asked, reverent, now, corrected = sig.correction).copy(figure = figure)
            .let { if (frame.plan == Plan.LIGHT) it.copy(laughed = true) else it }
            .let { if (frame.lead?.key == W.hudhud_act_read_only) it.copy(toldReadOnly = true) else it }
            .let { offered(it, frame.offer) }
            .let { HudhudTalk.withList(it, frame.listed) }

    /**
     * The one offer made pending (track A): "haan" next takes exactly it, "nahi" drops it ([HudhudDialogue.read]'s own yes and no of a
     * choice of one). Only when the answer asked nothing back itself (a question back stays the one pending) and the offer only reads.
     */
    internal fun offered(s: HudhudDialogue.State, offer: Hudhud.Ask?): HudhudDialogue.State {
        if (offer == null || s.pending != null || !HudhudDialogue.safe(offer)) return s
        return s.copy(pending = Hudhud.Ask.DidYouMean(listOf(offer)))
    }
}
