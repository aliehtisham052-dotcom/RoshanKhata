package com.innovation313.roshankhata.data

/**
 * What a talk with Hudhud is about, and the turns that only make sense inside one (26 Nov 2026, Marhala 7 of the master plan:
 * "conversation: memory, 'no, the other Ali', follow-ups"; exit gate: stale-memory mistakes 0).
 *
 * Before this the phone's sheet and the computer's panel each kept one field, `before` (the last question carried on), and
 * nothing ever cleared it but closing the sheet: a business switched or a cashier signed in under the panel still carried the
 * owner's last figure; "nahi, doosra Ali" was read as the list of who has not paid ("nahi" is also "not paid"); "haan" to a
 * question he had just asked was "can you hear me"; a name said in answer to "whose number?" opened that man's balance, not
 * his number. One [State] now holds the talk, both platforms keep it the same way, and one reader ([read]) answers the turns
 * that belong to the talk before the sentence is read on its own ([Hudhud.understand], with [State.about] as its `before`).
 *
 * Nothing here writes (D7): "haan" takes only a reading that answers ([safe]) — never an entry form, a saved name or a change
 * to the look; to a choice it does not pick one, it asks the choice again.
 *
 * What clears the talk ([current], [after]): another business's book, another person signed in or other permissions (a cashier
 * must never be handed the owner's carried figure), ten quiet minutes, a greeting or a goodbye. A new person, product or
 * question replaces the old by itself: the talk is always the last question that carries ([carries]).
 */
object HudhudDialogue {

    /** Ten quiet minutes and the talk is over: "aur pichle mahine?" next morning is not about last night's figure. */
    const val TIME_OUT_MS = 10 * 60_000L

    /**
     * The talk: [book] and [who] it belongs to, when it last moved ([at]: a question of the shop asked and answered — never a change
     * to his voice or the look, nor a detour, BC-1034), what it is about ([about]: the question the next
     * one carries on from — its person, product, figure and span), the question he asked back ([pending]: a choice offered,
     * whose, which way the money runs, a guess) and the last question answered ([last], whatever it was: a correction mends
     * only the turn just before it).
     */
    data class State(
        val book: Long? = null,
        val who: String? = null,
        val at: Long = 0L,
        val about: Hudhud.Ask? = null,
        val pending: Hudhud.Ask? = null,
        val last: Hudhud.Ask? = null,
        /**
         * The reply plan's counts (15 Dec 2026, D15-12, [HudhudReply]): how many answers in a row asked the reading before ([last])
         * again ([same]); the misses in a row just before the next turn ([misses]: words he could not place, a guess, a choice of
         * meanings, a correction; 0 after an answer not corrected); whether a light reply was given in this talk ([laughed], once
         * per talk). Only counts: no word of his is kept. All three start again with the talk.
         */
        val same: Int = 0,
        val misses: Int = 0,
        val laughed: Boolean = false,
        /**
         * "I only read; this screen does it" was said in this talk (S17's REQUEST_ACTION lead, [HudhudReply.after]): said once per talk,
         * never again until the talk starts over. A flag only, no word of his.
         */
        val toldReadOnly: Boolean = false,
        /** The last thing he told, a detour too (a meaning, a help page): what "explain it more" is about (BC-2680, [HudhudExplain.of]). */
        val told: Hudhud.Ask? = null,
        /** The figure of the last answer as its card wrote it (R8a-18): "same answer" is said only when it is the same. In memory only. */
        val figure: String? = null,
        /**
         * The talk part by part (23 Dec 2026, [HudhudTalk]): the one man, the one product, the shop's last question with its days and
         * the list last shown — each kept until another takes its place, so an entry asked back or a total in between does not
         * lose the man. Ids and readings only: no word of his.
         */
        val frame: HudhudTalk.Frame = HudhudTalk.Frame()
    ) {
        /** The customers or suppliers the talk is about. */
        val person: List<Long>? get() = about?.let { peopleOf(it) }
        /** The product the talk is about. */
        val product: List<Long>? get() = about?.let { goodsOf(it) }
        /** The span of days the talk is about. */
        val span: VoiceQuestion.Window? get() = about?.let { Hudhud.spanOf(it) }
    }

    /**
     * Who asks, as the talk knows him: the account signed in and what he may see. A change of any part ends the talk ([current]).
     * The platforms pass `Access.account(Access.current)` and the gate's answers (AnswerGate), the same way on both.
     */
    fun who(account: String, reports: Boolean, staff: Boolean): String = "$account|r=$reports|s=$staff"

    /**
     * The talk as it stands for a question asked now in [book] by [who]: the same talk, or a new one when the book or the person
     * changed or it lay quiet longer than [TIME_OUT_MS]. Never a talk of another book or person.
     */
    fun current(s: State, book: Long, who: String, now: Long): State =
        if (s.book != book || s.who != who || (s.at > 0L && now - s.at > TIME_OUT_MS) || now < s.at) State(book, who, now) else s

    /**
     * The talk after [asked] was answered ([reverent]: a matter of faith or his story, which is a detour — the shop's talk goes on
     * from where it was). A greeting or a goodbye starts it again; a change to his voice ("dobara bolo") leaves it as it was, so a
     * question he asked back can still be answered after it is said again.
     *
     * BC-1034 (14 Dec 2026, the independent review of Marhala 6): a change to his voice or the look, and a detour, no longer move the
     * talk's clock ([State.at]). They did, so a question he asked back never went stale: "Kamran ke khate mein 700 likho" (which
     * way?), "dobara bolo" every nine minutes, and "diye" 27 minutes later still drafted 700 GAVE; and the talk's man outlived ten
     * minutes of meanings and small talk. Now ten minutes after the last question of the shop the talk is over, whatever was said
     * between (words he could not place included). A change to the look also drops the question back: the screen it stood on is rebuilt.
     */
    fun after(s: State, asked: Hudhud.Ask, reverent: Boolean, now: Long, corrected: Boolean = false): State {
        val taken = (asked as? Hudhud.Ask.Guessed)?.ask ?: asked
        if (taken is Hudhud.Ask.Voice) return s
        if (taken is Hudhud.Ask.Look || taken is Hudhud.Ask.LookDone) return s.copy(pending = null)
        // Today's account is offered under a "good morning" (BC-2912): "haan" takes it, as the tap does.
        if (taken is Hudhud.Ask.Chat && taken.talk == Hudhud.Talk.MORNING)
            return State(s.book, s.who, now).copy(pending = Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Today)))
        // A goodbye only guessed ("... ya bas") does not throw the talk's man away (BC-3001): the guess may be wrong.
        if (ends(taken)) return State(s.book, s.who, now).let { if (asked is Hudhud.Ask.Guessed) it.copy(about = s.about, frame = s.frame) else it }
        // The reply plan's counts ([State.same], [State.misses]): a detour was answered, so no miss is owed after it.
        if (reverent || detour(taken)) return s.copy(pending = null, same = 0, misses = 0,
            told = if (reverent || taken is Hudhud.Ask.Chat || taken == HudhudExplain.WHAT) s.told else taken)
        val same = if (s.last != null && taken == s.last) s.same + 1 else 0
        val misses = if (corrected || missed(asked)) s.misses + 1 else 0
        // Words he could not place are no question of the shop either: the clock stays; the turn is still the last one said.
        if (taken == Hudhud.Ask.Unknown) return s.copy(pending = null, last = taken, same = same, misses = misses, told = null)
        return s.copy(
            at = now,
            about = if (carries(taken, reverent)) taken else s.about,
            pending = asksBack(asked),
            last = taken,
            told = taken,
            same = same,
            misses = misses,
            frame = HudhudTalk.noted(s.frame, taken, guessed = asked is Hudhud.Ask.Guessed)
        )
    }

    /**
     * A miss (the reply plan, BC-1170): words he could not place, a guess ("taken as"), a choice of meanings nothing decided. A
     * choice of men, a side or a sum asked back is a question, not a miss: the sentence was understood.
     */
    internal fun missed(asked: Hudhud.Ask): Boolean = asked == Hudhud.Ask.Unknown || asked is Hudhud.Ask.Guessed ||
        (asked is Hudhud.Ask.DidYouMean && asked.unsure == null)

    /**
     * Whether [heard] corrects the turn before it in the talk [s] (the reply plan's "a correction"): a "no" or "wrong" in front
     * ("nahi, doosra", "galat, Tahir ka", "no, the other one") while the talk has a last turn. Read beside the engine for the
     * plan's apology only; it changes no reading.
     */
    fun corrects(heard: String, s: State): Boolean {
        if (s.last == null) return false
        val said = words(heard).filter { it !in FILLERS }
        // "phir ghalat", "phir se galat bata diya", "wrong again" (BC-1203): an "again" in front of the "wrong" is a correction too.
        return said.size > 1 && said.first() in NO_FRONT || said.size == 1 && said.first() in NO ||
            said.size > 1 && said.first() in AGAIN && said.any { it in NO_FRONT }
    }

    /** "Again" in front of a "wrong" ([corrects], BC-1203). */
    private val AGAIN = set("phir", "fir", "dobara", "dubara", "again", "پھر", "دوبارہ", "फिर", "दोबारा", "আবার", "دوباره", "lagi")

    /**
     * Whether a question is what the next one carries on from (16 Nov 2026, the phone's and the computer's one rule, moved here
     * from AnswerBook.carriesOn): not a question back, a choice, a change to his voice or the look, a name to call the owner by,
     * a span he cannot give, a matter of faith.
     */
    fun carries(taken: Hudhud.Ask, reverent: Boolean): Boolean =
        !reverent && taken !is Hudhud.Ask.DidYouMean && taken != Hudhud.Ask.Unknown &&
            taken !is Hudhud.Ask.NeedName && taken !is Hudhud.Ask.Voice && taken !is Hudhud.Ask.NeedGoods &&
            taken !is Hudhud.Ask.CallMe && taken !is Hudhud.Ask.Look && taken !is Hudhud.Ask.LookDone &&
            taken !is Hudhud.Ask.SpanLimit

    /**
     * A detour (Marhala 3, the owner's O5, 14 Dec 2026; contract rule S3): a meaning, business knowledge, what he can do, a help page,
     * small talk, about himself or the app, a question off the book — the shop's talk goes on from where it was, as after a matter of
     * faith: "Danish ka balance?" — "barkat ka matlab?" — "aur us ka number?" is still Danish's number. The question back is dropped.
     */
    internal fun detour(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Knowledge, Hudhud.Ask.Abilities, is Hudhud.Ask.Help, is Hudhud.Ask.About, is Hudhud.Ask.OffTopic,
        Hudhud.Ask.NoHistory -> true
        is Hudhud.Ask.Chat -> !ends(a)
        else -> false
    }

    /** A greeting or a goodbye: the talk before is over. */
    private fun ends(a: Hudhud.Ask): Boolean =
        a == Hudhud.Ask.Salaam || a == Hudhud.Ask.Hello || (a is Hudhud.Ask.Chat && (a.talk == Hudhud.Talk.BYE || a.talk == Hudhud.Talk.MORNING || a.salaam))

    /** The question an answer asks back, which the next turn may answer: a choice, "whose?", which way, a guess. */
    private fun asksBack(a: Hudhud.Ask): Hudhud.Ask? = when (a) {
        is Hudhud.Ask.DidYouMean, is Hudhud.Ask.NeedName, is Hudhud.Ask.NeedGoods, is Hudhud.Ask.Guessed -> a
        is Hudhud.Ask.Parties, is Hudhud.Ask.Person, is Hudhud.Ask.Moved, is Hudhud.Ask.WhenPays ->
            a.takeIf { (peopleOf(it)?.size ?: 0) > 1 }
        is Hudhud.Ask.Goods -> a.takeIf { it.ids.size > 1 }
        else -> null
    }

    /**
     * What [candidates] (the recogniser's guesses, best first) ask inside the talk [s]: a turn of the talk itself — yes, no,
     * cancel, the first or second of a choice, a correction, a name given to "whose?" — when the first guess is one; else the
     * sentence read on its own, carried on from [State.about].
     */
    fun read(
        candidates: List<String>, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name> = emptyList(), staff: List<Hudhud.Name> = emptyList(), s: State,
        /**
         * The shop's confirmed words usable now ([AliasStore.usable], plan section 15.5); none: read as always. Used only for a
         * sentence read on its own — a turn of the talk (yes, no, "the other one", a name given to "whose?") is answered without them.
         */
        aliases: List<Alias> = emptyList()
    ): Pair<String, Hudhud.Ask> = heard(candidates, names, topics, language, goods, staff, s, aliases).let { it.said to it.ask }

    /** [read], and whether the sentence was a turn of the talk itself ([turn]: yes, the second one, "no, the other Ali") and no question of its own. */
    internal class Heard(val said: String, val ask: Hudhud.Ask, val turn: Boolean)

    internal fun heard(
        candidates: List<String>, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: State, aliases: List<Alias> = emptyList()
    ): Heard {
        val first = candidates.firstOrNull() ?: return Heard("", Hudhud.Ask.Unknown, false)
        // The turns of the talk see the book as the sentence does: a contact called "Munafa" is not the man of "aur munafa?" (BC-2683).
        turn(first, Hudhud.saidBook(names, first, goods), topics, language, Hudhud.saidBook(goods, first, people = names), staff, s)?.let { return Heard(first, it, true) }
        val before = before(first, s)
        val (said, ask) = Hudhud.understand(candidates, names, topics, language, goods, before, staff, aliases)
        val pointed = pointedBack(said, ask, names, topics, language, goods, staff, s) ?: ask
        // The talk's own parts (BC-3000): the man, the product, the days or the list a sentence with no subject of its own means.
        return Heard(said, HudhudTalk.settle(said, pointed, s, names, topics, language, goods, staff) ?: pointed, false)
    }

    /**
     * What a sentence read on its own carries on from, one rule for [read] and for the screens' alias reading ([HudhudAliasRead]):
     * the talk's [State.about], except "us ke baad kya hua", "us se pehle" (BC-953): "after that", "before that" — the talk's man
     * is not carried into it. [first]: the recogniser's first guess.
     */
    internal fun before(first: String, s: State): Hudhud.Ask? = if (thatTime(words(first))) null else HudhudTalk.carried(s)

    /** "Us ke baad", "uske pehle", "اس کے بعد", "उसके बाद": a pronoun of a time, not of a man. */
    private fun thatTime(ws: List<String>): Boolean = ws.indices.any { i ->
        val w = ws[i]
        (FUSED_PRONOUN[w] != null || w in IS_FUSED) && ws.getOrNull(i + 1)?.let { it in NOT_A_MAN_AFTER } == true ||
            (w in BARE_PRONOUN || w in IS_THIS) && ws.getOrNull(i + 1)?.let { it in CASE_AFTER } == true &&
            ws.getOrNull(i + 2)?.let { it in NOT_A_MAN_AFTER } == true
    }

    /**
     * BC-953 (Marhala 6, 14 Dec 2026): "he", "him", "his" for the one man the talk is about read as his name would. After "Kamran ka
     * balance", "usko pichle mahine kitna diya" was what Kamran PAID last month (the follow-up reader took the way from the answer before,
     * never from the sentence's own "ko"); "usne is mahine kitna jama karaya" was the whole shop's money in; "us ne pichle hafte kitna
     * diya" and "what did he pay last week" were his last payment with the span dropped — while "Kamran ko pichle mahine kitna diya",
     * "Kamran ne is mahine kitna jama karaya" and "what did Kamran pay last week" were read right. The sentence is now read once more with
     * his name in the pronoun's place ([withMan]) and that reading is taken when it asks of him alone and reads only: never an entry
     * (a pronoun's entry keeps asking whose, as before: the man is never put into a draft by a pronoun), never a meaning or talk
     * (the kind gate's own decision on the sentence said), never a question of somebody else or of a product. Null: as read.
     */
    private fun pointedBack(
        heard: String, read: Hudhud.Ask, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: State
    ): Hudhud.Ask? {
        val man = s.person?.singleOrNull() ?: return null
        val name = names.firstOrNull { it.id == man }?.name ?: return null
        val inner = (read as? Hudhud.Ask.Guessed)?.ask ?: read
        if (writes(read) || detour(inner) || inner is Hudhud.Ask.DidYouMean || inner is Hudhud.Ask.Chat) return null
        if (peopleOf(inner)?.let { it != listOf(man) } == true || goodsOf(inner) != null) return null
        // The cheap look first: most sentences have no such pronoun, and pay for no second reading.
        val named = withMan(heard, name) ?: return null
        // BC-1031: an English "he/him/his" never turns a complete question of the whole shop into one man's ("cash kitna he" is the
        // drawer, "kul udhaar kitna he" the money to collect — Roman Urdu's "he" is "hai"); only an Urdu or Hindi pronoun may.
        if (shopWide(inner) && withMan(heard, name, english = false) == null) return null
        if (Hudhud.kindOf(heard, names, goods, staff)?.data != true) return null
        val again = Hudhud.understand(named, names, topics, language, goods, s.about, staff)
        val taken = (again as? Hudhud.Ask.Guessed)?.ask ?: again
        if (again == read || writes(again) || taken is Hudhud.Ask.DidYouMean || taken == Hudhud.Ask.Unknown || !safe(again)) return null
        if (peopleOf(taken) != listOf(man) || goodsOf(taken) != null) return null
        return again
    }

    /** A complete question of the whole shop: a figure, the drawer, a count, the cashbook, the status, the rankings (BC-1031). */
    private fun shopWide(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Figure, is Hudhud.Ask.Drawer, is Hudhud.Ask.Count, is Hudhud.Ask.Cashbook, is Hudhud.Ask.Status,
        is Hudhud.Ask.Qarz, is Hudhud.Ask.Rank, is Hudhud.Ask.Tally, is Hudhud.Ask.TopGoods -> true
        is Hudhud.Ask.Now -> shopWide(a.ask)
        else -> false
    }

    /** Whether a reading opens a form to save, anywhere in it (an entry, a choice of entries). */
    internal fun writes(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Entry, is Hudhud.Ask.Entries -> true
        is Hudhud.Ask.Guessed -> writes(a.ask)
        is Hudhud.Ask.Now -> writes(a.ask)
        is Hudhud.Ask.DidYouMean -> a.options.any(::writes)
        is Hudhud.Ask.Both -> writes(a.first) || writes(a.second)
        else -> false
    }

    /**
     * [heard] with [name] in the place of the third person that stands for him ("usko" → "Kamran ko", "us ne" → "Kamran ne", "his" →
     * "Kamran's"), in Roman Urdu, Urdu, Hindi and English; null when it has no such word. "Is" and "us" are a man only before a case
     * word ("is mahine" is this month).
     */
    internal fun withMan(heard: String, name: String, english: Boolean = true): String? {
        val ws = words(heard)
        // BC-1031: "he" is Roman Urdu's "hai" in a sentence of Roman Urdu ("kitne gahak he"): the English pronouns only in English.
        val en = english && ws.none { it in URDU_MARK }
        val out = ArrayList<String>()
        var hit = false
        for ((i, w) in ws.withIndex()) {
            val fused = FUSED_PRONOUN[w]
            val next = ws.getOrNull(i + 1)
            // "Us ke baad", "uske pehle": after or before that, no man.
            val time = (if (fused != null) next else ws.getOrNull(i + 2))?.let { it in NOT_A_MAN_AFTER } == true
            when {
                time -> out += w
                fused != null -> { out += name; out += fused; hit = true }
                w in BARE_PRONOUN && next != null && next in CASE_AFTER -> { out += name; hit = true }
                w in IS_THIS && next != null && next in IS_CASE -> { out += name; hit = true }
                en && w in EN_HE -> { out += name; hit = true }
                en && w in EN_HIS -> { out += "$name's"; hit = true }
                else -> out += w
            }
        }
        if (!hit) return null
        val asked = heard.any { it == '?' || it == '؟' }
        return out.joinToString(" ") + if (asked) "?" else ""
    }

    /** [read] for one sentence. */
    fun read(
        heard: String, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name> = emptyList(), staff: List<Hudhud.Name> = emptyList(), s: State,
        aliases: List<Alias> = emptyList()
    ): Hudhud.Ask = read(listOf(heard), names, topics, language, goods, staff, s, aliases).second

    /** A turn that belongs to the talk, or null for a sentence to be read on its own. */
    private fun turn(
        heard: String, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: State
    ): Hudhud.Ask? {
        val said = words(heard).filter { it !in FILLERS }
        if (said.isEmpty()) return null
        // The way the money ran as the case word after a name says it ("Tahir ko", "Tahir se", "to Tahir"), BC-1032/BC-1033.
        val side by lazy { caseSide(words(heard), names, language) }
        // "Explain it more", "in simple words", "give an example": of the last answer (BC-2680); with none he asks what.
        // "Shamil hai", "on top" to his question about a tax (B-12).
        HudhudTaxAsk.answered(heard, s.told)?.let { return it }
        if (HudhudExplain.asked(heard)) return HudhudExplain.of(s.told)
        val pending = s.pending
        val talking = pending != null || s.last != null
        val alone = said.joinToString(" ")
        if (pending != null) {
            if (alone in YES) return yes(pending)
            if (alone in NO) return no(pending)
            // Which man, one sum or two, which way (BC-951): the answer is the option he names, as his tap would be.
            firmAnswer(heard, said, pending, names, language) { side }?.let { return it }
            ordinal(said)?.let { n -> nth(pending, n)?.let { return it } }
        }
        if (talking && (alone in NO || alone in CANCEL)) return CANCELLED
        // A greeting, a thanks, "how are you" inside a talk (23 Dec 2026, BC-2652): never a name given to "whose?", though the book holds a
        // "Salam" or a "Shukria". A longer yes ("haan ji theek hai") answers his question as "haan" does.
        val heardWords = words(heard)
        if (pending != null && HudhudCourtesy.yes(heardWords)) return yes(pending)
        // A "yes" with no question of his open (BC-3008): he agrees with what he heard; nothing is asked. Never read as a question.
        if (pending == null && s.last != null && (alone in YES || HudhudCourtesy.yes(heardWords))) return CANCELLED
        if (HudhudCourtesy.read(heardWords) != null) return null
        // "Acha", "acha acha", "theek", "hmm" inside a talk (BC-3008): he heard the answer; nothing is asked, least of all of the talk's man.
        if (pending == null && s.last != null && said.all { it in ACK }) return CANCELLED
        // "Nahi, doosra Ali", "no, the other Ali", "nahi, Ali Hassan", "doosra Ali": only the part corrected changes.
        val last = s.last
        // A place in the list just shown ("doosre number par kaun"): before "doosra" is read as "the other man" (BC-3005).
        if (pending == null) HudhudTalk.pointedInList(heard, s, names, topics, language, goods, staff)?.let { return it }
        if (last != null) {
            // "Nahi 3500" after an entry (BC-3007): the same entry with that sum — still only a form, and still asking whose if it did.
            amountCorrected(said, last)?.let { return it }
            corrected(said, last, names, topics, language, goods, staff, s) { side }?.let { return it }
        }
        // A name, or a product, given to the question he asked back: "Ali Raza" after "whose number?".
        if (pending != null) answered(heard, pending, names, topics, language, goods, staff)?.let { return it }
        // "Nahi, November", "aur 15 tareekh ki?", "nahi, bank" (BC-952): a day or a month, or a way of paying, said alone in a talk.
        if (talking || s.about != null) slotAlone(said, s, names, topics, language, goods, staff)?.let { return it }
        // "Aur Bashir ka?", "اور بشیر کا؟", "وبشير؟", "Bashir?": the same question asked of another man.
        return andAnother(said, s.about, names, language) { side }
    }

    /**
     * "And <name>?" (or the name alone) after a question asked of one man — his number, when he pays, what he paid over some days:
     * the same question of the man named (Roman Urdu and English already read so; Urdu and Hindi script gave the new man's balance,
     * Arabic's joined "و" nothing at all). Only "and", the name and the little words that link it: anything else is a question of its
     * own. Never after an entry or another kind of question: "aur Bashir?" after "Ali ko 500 diye" opens no form in his name.
     */
    private fun andAnother(
        said: List<String>, about: Hudhud.Ask?, names: List<Hudhud.Name>, language: String?, side: () -> Boolean?
    ): Hudhud.Ask? {
        about ?: return null
        if (about !is Hudhud.Ask.Person && about !is Hudhud.Ask.WhenPays && about !is Hudhud.Ask.Moved) return null
        val before = peopleOf(about)?.takeIf { it.size == 1 } ?: return null
        var ws = said.flatMap { w -> if (w.length > 3 && w.startsWith(JOINED_AND) && peopleIn(w, names, language).isEmpty()) listOf(JOINED_AND, w.drop(1)) else listOf(w) }
        if (ws.firstOrNull() in AND) ws = ws.drop(1)
        // English's "what about Tahir?", "how about Tahir?" (BC-954): the same "and Tahir?", as Indonesian's "bagaimana" already was.
        if (ws.size > 2 && ws[0] in WHAT_HOW && ws[1] == "about") ws = ws.drop(2)
        val rest = ws.filter { it !in LINKS && it !in ONE_WORDS && it !in EN_CASE }
        if (rest.isEmpty() || !onlyName(rest, names, language)) return null
        val ids = peopleIn(rest.joinToString(" "), names, language).takeIf { it.isNotEmpty() && it != before } ?: return null
        // BC-1033: "aur Faisal ko?" after what Kamran paid is what the shop gave Faisal — the case word said, not the one before.
        return sided(withPeople(about, ids), side())
    }

    /**
     * BC-951 (Marhala 6, 14 Dec 2026): the answer to a firm question he asked back — which man of a shared first name ([Hudhud.Unsure.PERSON],
     * BC-930), one sum or two ([Hudhud.Unsure.AMOUNT], BC-931), which way an entry's money ran ([Hudhud.Unsure.SIDE], D44.1). The card's
     * rows and chips answer it by a tap; said aloud, the answer fell to the sentence read on its own: "doosra" and "pehla" were nothing
     * (an entry is no reading "haan" may take, so [nth] refused it), "Saleem Butt" opened his balance instead of the entry asked, "ek"
     * was a hop of the screen, "liye" the app's own page, "I got" the owner's name. Now the answer is the option it names, exactly
     * as the tap: by its place ("pehla", "the second"), by the man's own name among those offered ("Saleem Butt", "Butt wala"), by the
     * question's own words ("ek raqam" / "do", "diye" / "liye") or the sums said again. Nothing is written: an option is the same draft
     * the tap opens, the form still waiting for Save (D7); "haan" still picks none ([yes]). A name of none of the men, or of more than one,
     * picks nothing; a figure answer of another sum picks nothing.
     */
    private fun firmAnswer(
        heard: String, said: List<String>, p: Hudhud.Ask, names: List<Hudhud.Name>, language: String?, side: () -> Boolean?
    ): Hudhud.Ask? {
        val d = p as? Hudhud.Ask.DidYouMean ?: return null
        val rest = said.filter { it !in ONE_WORDS }
        if (rest.isEmpty()) return null
        val alone = rest.joinToString(" ")
        val place = ordinal(said)
        return when (d.unsure) {
            Hudhud.Unsure.PERSON -> {
                if (place != null) return d.options.getOrNull(place - 1)
                // "Nahi, Butt" (BC-1036): the "no" in front of the man's name is the answer's own, never a name.
                val named = said.dropWhile { it in NO_FRONT }
                if (d.men.size != d.options.size || !onlyName(named, names, language)) return null
                val content = named.filter { it !in LINKS && it !in ONE_WORDS && it !in EN_CASE }
                val hit = peopleIn(content.joinToString(" "), names, language).filter { it in d.men }.distinct()
                // A name of two of the men ("Saleem") asks the same question again; of none, it is no answer to it.
                // BC-1032: the man's case word against the entry's way ("Raza se" to "which Saleem did you give 500?") drafts nothing:
                // which way the money ran is asked of him.
                when (hit.size) { 0 -> null; 1 -> against(d.options[d.men.indexOf(hit.single())], side()) ?: d; else -> d }
            }
            Hudhud.Unsure.AMOUNT -> {
                if (d.options.size < 2) return null
                if (place != null) return d.options.getOrNull(place - 1)
                val parts = d.figures.drop(1)
                val figures = rest.mapNotNull { w -> Digits.toLatin(w).replace(",", "").replace("٬", "").toDoubleOrNull() }
                when {
                    alone in ONE_SUM -> d.options[0]
                    alone in APART || (alone in TWO_SUMS && parts.size == 2) -> d.options[1]
                    figures.isNotEmpty() && figures.size == rest.count { it !in AND_LINKS } &&
                        d.figures.firstOrNull()?.let { one -> figures.size == 1 && Money.same(figures[0], one) } == true -> d.options[0]
                    figures.isNotEmpty() && figures.size == rest.count { it !in AND_LINKS } && figures.size == parts.size &&
                        figures.zip(parts).all { (a, b) -> Money.same(a, b) } -> d.options[1]
                    else -> null
                }
            }
            Hudhud.Unsure.SIDE -> {
                // "Mila?", "diya?" (BC-1035): a question asked back is no answer to "diye ya liye?" — read on its own, nothing drafted.
                if (heard.any { it == '?' || it == '؟' }) return null
                // Only the entry's own question (each option the same entry, given or got); the D15 figure question reads its own words.
                val sides = d.options.map { o -> ((o as? Hudhud.Ask.Entry) ?: (o as? Hudhud.Ask.Entries)?.entries?.firstOrNull())?.isGiven }
                if (sides.any { it == null } || sides.toSet().size != 2) return null
                if (place != null) return d.options.getOrNull(place - 1)
                when (alone) {
                    in GAVE -> d.options[sides.indexOf(true)]
                    in GOT -> d.options[sides.indexOf(false)]
                    else -> null
                }
            }
            else -> null
        }
    }

    /**
     * BC-952 (Marhala 6, 14 Dec 2026): a day or a month said alone in a talk — "nahi, November" (the contract's E1), "aur 15 tareekh
     * ki?", "November ki?" — is the question before over that day: what Kamran paid in November, November's sale. The days of a
     * talk were carried only as a span the book has a window for ("pichle mahine"); a month or a date named was read on its own, and
     * the "nahi" in front of it was "not paid": "nahi, November" after the month's sale was the list of who has not paid, "nahi, 15
     * tareekh" dropped the man. A "nahi" in front of a way of paying with no question of its own to fill ("nahi, bank", the contract's
     * E2 with no method asked) was the same list. In a talk that "nahi" is the talk's "no", never "not paid": the day goes into the
     * question it corrects ([Hudhud.datedAsk], the reader's own rule for a day said in the sentence), and anything else after it is
     * read on its own — "bank" is the shop's bank, never a draft touched. Null: not such a sentence.
     */
    private fun slotAlone(
        said: List<String>, s: State, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>
    ): Hudhud.Ask? {
        var i = 0
        while (i < said.size && said[i] in NO_FRONT) i++
        val marked = i > 0
        val rest = said.drop(i).let { r -> if (!marked && r.firstOrNull() in AND) r.drop(1) else r }
        if (rest.isEmpty()) return null
        val text = rest.joinToString(" ")
        val isName = { w: String -> namePart(w, names) || namePart(w, goods) }
        val dated = VoiceQuestion.datedOf(text, isName)?.takeIf { rest.all { w -> dateWord(w, isName) } }
        if (dated != null) {
            val base = (if (marked) s.last else s.about) ?: s.about
            base?.let { b -> ((b as? Hudhud.Ask.Guessed)?.ask ?: b).let { q -> (q as? Hudhud.Ask.OnDays)?.copy(days = dated) ?: Hudhud.datedAsk(q, dated) } }
                ?.let { return it }
            // A day the question before has no days for: after "nahi" still never "not paid"; the day read on its own.
            return if (marked) Hudhud.understand(text, names, topics, language, goods, s.about, staff) else null
        }
        if (marked && rest.all { it in METHOD || it in METHOD_LINKS } && rest.any { it in METHOD }) {
            return Hudhud.understand(text, names, topics, language, goods, s.about, staff)
        }
        return null
    }

    /** A word of a day or a month said alone: the month, the day's figure, "tareekh", and the little words around them. */
    private fun dateWord(w: String, isName: (String) -> Boolean): Boolean =
        w in DATE_LITTLE || DAY_FIGURE.matches(Digits.toLatin(w)) || (!isName(w) && VoiceQuestion.datedOf(w) != null)

    private val DAY_FIGURE = Regex("\\d{1,2}(st|nd|rd|th)?|\\d{4}")

    /** The talk's own answer to "cancel" or a "no" with nothing else: the question back is dropped, he waits for the next. */
    private val CANCELLED = Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)

    /**
     * "Haan" to the question he asked: the reading he took when it was a guess, the first meaning of a choice of meanings when it
     * answers ([safe]); to a choice of people, which way, or "whose?" — the same question again (yes picks none of them).
     */
    private fun yes(p: Hudhud.Ask): Hudhud.Ask = when {
        p is Hudhud.Ask.Guessed && safe(p.ask) -> p.ask
        p is Hudhud.Ask.DidYouMean && (p.unsure == null || meant(p)) && p.options.size == 1 && safe(p.options.first()) -> p.options.first()
        p is Hudhud.Ask.DidYouMean && p.unsure == null && p.options.firstOrNull()?.let(::safe) == true -> p.options.first()
        else -> p
    }

    /** "Nahi" to a choice of meanings: the next meaning, the rest still offered; to anything else, the question is dropped. */
    private fun no(p: Hudhud.Ask): Hudhud.Ask =
        if (p is Hudhud.Ask.DidYouMean && p.unsure == null && p.options.size > 1 && p.options.drop(1).all(::safe))
            Hudhud.Ask.DidYouMean(p.options.drop(1)) else CANCELLED

    /** The model's rows ([MeantRead]): which of these was asked. */
    internal fun meant(a: Hudhud.Ask?): Boolean = a is Hudhud.Ask.DidYouMean && (a.unsure == Hudhud.Unsure.MEANT || a.unsure == Hudhud.Unsure.MEANT_NEXT)

    /** A reading "haan" may take: one that only reads. Never an entry form, a name to keep, the look, his voice (D7). */
    internal fun safe(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Entry, is Hudhud.Ask.Entries, is Hudhud.Ask.CallMe, is Hudhud.Ask.Look, is Hudhud.Ask.LookDone,
        is Hudhud.Ask.Voice, is Hudhud.Ask.Act, Hudhud.Ask.Unknown -> false
        is Hudhud.Ask.Guessed -> safe(a.ask)
        is Hudhud.Ask.Now -> safe(a.ask)
        is Hudhud.Ask.DidYouMean -> false
        is Hudhud.Ask.Meant -> a.meaning.door != "do"
        else -> true
    }

    /** The [n]th (from 1) of a choice: of people as the card lists them, of meanings as the chips offer them. */
    private fun nth(p: Hudhud.Ask, n: Int): Hudhud.Ask? {
        if (p is Hudhud.Ask.DidYouMean) return p.options.getOrNull(n - 1)?.takeIf(::safe)
        if (p is Hudhud.Ask.Goods && p.ids.size > 1) return p.ids.getOrNull(n - 1)?.let { p.copy(ids = listOf(it)) }
        val ids = peopleOf(p)?.takeIf { it.size > 1 } ?: return null
        return ids.getOrNull(n - 1)?.let { withPeople(p, listOf(it)) }
    }

    /**
     * A correction of the question just answered ([last]): a "no" or "wrong" in front, or "the other …", and then a name, a
     * product or "the other one". Only what is corrected changes — the facet, the span, which way — the rest stays.
     *  - "the other Ali" / "nahi, doosra": the people the name (or the last man's first name) could be, less the ones just answered;
     *  - "nahi, Ali Hassan" / "no, DAP": that man, that product, asked the same thing;
     *  - anything else ("nahi, pichle mahine"): not a turn of the talk; the whole sentence is read on its own, carried on from it.
     */
    private fun corrected(
        said: List<String>, last: Hudhud.Ask, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: State, side: () -> Boolean?
    ): Hudhud.Ask? {
        var i = 0
        while (i < said.size && said[i] in NO_FRONT) i++
        // "Tahir nahi Zahid", "oho Tahir nahi, Zahid ne" (BC-3007): the "no" stands between the wrong name and the right one.
        val mid = if (i > 0) -1 else said.indexOfFirst { it in NO_FRONT }
        val swapped = mid > 0 && mid < said.size - 1 && said.take(mid).filter { it !in MENDING }.let { it.isNotEmpty() && onlyName(it, names, language) } &&
            onlyName(said.drop(mid + 1), names, language)
        val marked = i > 0 || swapped
        val rest = if (swapped) said.drop(mid + 1) else said.drop(i)
        if (rest.isEmpty()) return null
        val other = rest.any { it in OTHER }
        if (!marked && !other) return null
        val people = peopleOf(last)
        val things = goodsOf(last)
        if (other) {
            val nameWords = rest.filter { it !in OTHER && it !in ONE_WORDS }
            // "The other one" after a choice he showed: the second of it.
            if ((people?.size ?: 0) > 1 || (things?.size ?: 0) > 1) return nth(last, 2)
            if (people != null) {
                val words = nameWords.ifEmpty { firstNameOf(people, names)?.let { listOf(it) } ?: return askWhose(last) }
                val all = peopleIn(words.joinToString(" "), names, language)
                val left = all.filter { it !in people }
                return if (left.isEmpty()) askWhose(last) else retarget(last, left, emptyList(), side())
            }
            if (things != null) {
                val words = nameWords.ifEmpty { firstNameOf(things, goods)?.let { listOf(it) } ?: return null }
                val left = goodsIn(words.joinToString(" "), goods, language).filter { it !in things }
                return if (left.isEmpty()) Hudhud.Ask.NeedGoods((last as? Hudhud.Ask.Goods)?.facet ?: Hudhud.GoodsFacet.OVERVIEW)
                else withGoods(last, left)
            }
            return null
        }
        // Marked: the rest read on its own, from the talk. A bare name or product puts itself in the last question's place.
        val read = Hudhud.understandInternal(rest.joinToString(" "), names, topics, language, goods, s.about, staff)
        val inner = (read as? Hudhud.Ask.Guessed)?.ask ?: read
        if (people != null && onlyName(rest, names, language)) {
            peopleOf(inner)?.let { ids -> return retarget(last, ids, rest.filter { it !in LINKS && it !in ONE_WORDS && it !in EN_CASE }, side()) }
        }
        if (things != null && inner is Hudhud.Ask.Goods && inner.facet == Hudhud.GoodsFacet.OVERVIEW && inner.window == null) {
            return withGoods(last, inner.ids)
        }
        // After an entry that asked "which customer?": the man now NAMED is its man (a name said, never a pronoun), by [retarget]'s rules.
        if (last is Hudhud.Ask.Entry && people == null && onlyName(rest, names, language)) {
            peopleOf(inner)?.let { ids -> return retarget(last, ids, rest.filter { it !in LINKS && it !in ONE_WORDS && it !in EN_CASE }, side()) }
        }
        // A name alone after the "no", where the question before had no man in it: that man, as his name alone would be read.
        if (people == null && things == null && onlyName(rest, names, language) && peopleOf(inner) != null && !writes(read)) return read
        // Anything else after a "no" is not taken as a correction — the "no" may be the sentence's own ("nahi bika maal" is the dead
        // stock); the whole sentence is read on its own, carried on from the talk ("nahi, pichle mahine" is the same figure over it).
        return null
    }

    /** [last], an entry, with the one sum said after a "no" ("nahi 3500", "no, 3,500 rupay"); null: not such a sentence. */
    private fun amountCorrected(said: List<String>, last: Hudhud.Ask): Hudhud.Ask? {
        val e = last as? Hudhud.Ask.Entry ?: return null
        if (said.size < 2 || (said.first() !in NO_FRONT && said.first() !in MENDING)) return null
        val rest = said.dropWhile { it in NO_FRONT || it in MENDING }.filter { it !in MONEY_WORDS }
        val sum = rest.singleOrNull()?.let { Digits.toLatin(it).replace(",", "").replace("٬", "").toDoubleOrNull() } ?: return null
        return if (sum > 0.0 && !Money.same(sum, e.amount)) e.copy(amount = sum) else null
    }

    /** Words in front of a thing said again, right this time: "wait 4500", "sorry, 4500", "arey Tahir nahi Zahid". */
    private val MENDING = set("wait", "sorry", "oops", "oh", "oho", "ohho", "ho", "arey", "are", "arre", "balke", "bulke", "matlab", "i", "mean",
        "اوہو", "اوہ", "ارے", "بلکہ", "مطلب", "معاف", "अरे", "ओहो", "ओह", "बल्कि", "मतलब", "सॉरी")

    /** Words of money beside a sum. */
    private val MONEY_WORDS = set("rs", "rupay", "rupaye", "rupees", "rupee", "rupe", "روپے", "روپیہ", "रुपये", "रुपए", "the", "tha", "تھے", "थे")

    /** He heard the answer: words that ask nothing. */
    private val ACK = set("acha", "achha", "accha", "achcha", "hmm", "hm", "hmmm", "oh", "ok", "okay", "theek", "thik", "sahi", "chalo", "chal",
        "samajh", "gaya", "samjha", "i", "see", "alright", "fine", "got", "it", "اچھا", "ٹھیک", "صحیح", "چلو", "سمجھ", "گیا", "अच्छा", "ठीक", "सही", "चलो", "समझ", "गया")

    /**
     * A name or a product given in answer to the question he asked back: "Ali Raza" after "whose number?" is Ali Raza's number;
     * "Ali Hassan" after a choice of Alis is the question asked of him; "DAP" after "which product's price?" is its price.
     */
    private fun answered(
        heard: String, p: Hudhud.Ask, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>
    ): Hudhud.Ask? {
        val read = Hudhud.understandInternal(heard, names, topics, language, goods, null, staff)
        if (p is Hudhud.Ask.NeedGoods) {
            return (read as? Hudhud.Ask.Goods)?.takeIf { it.facet == Hudhud.GoodsFacet.OVERVIEW && it.window == null && it.ids.isNotEmpty() }
                ?.let { Hudhud.Ask.Goods(it.ids, p.facet) }
        }
        val said = words(heard).filter { it !in FILLERS }
        // One word of the man's name in the owner's own script ("बट वाला" among the Imrans): only among the men offered.
        peopleOf(p)?.takeIf { it.size > 1 }?.let { men -> HudhudTalk.amongOffered(said, men, names)?.let { return withPeople(p, listOf(it)) } }
        if (!onlyName(said, names, language)) return null
        // "Rashid Ahmad wala" (Marhala 6): the little words around the name read the fragment as his details, not him; the name alone
        // finds him as the choice's own rows do.
        val ids = (read as? Hudhud.Ask.Parties)?.ids?.takeIf { it.isNotEmpty() }
            ?: peopleIn(said.filter { it !in LINKS && it !in ONE_WORDS }.joinToString(" "), names, language).takeIf { it.isNotEmpty() }
            ?: return null
        return when {
            p is Hudhud.Ask.NeedName -> p.facet?.let { Hudhud.Ask.Person(ids, it) } ?: Hudhud.Ask.Parties(ids)
            (peopleOf(p)?.size ?: 0) > 1 -> withPeople(p, ids)
            else -> null
        }
    }

    /**
     * The question just answered asked of [ids] instead (a correction): the same question, with the case word said ([side]) where
     * it says which way. An entry (BC-1032): drafted only when its way agrees with the case word — "nahi, Tahir ko" after "Iqbal ko
     * 500 diye" is 500 given to Tahir, but "nahi, Tahir se" and "nahi, Iqbal ne" ask which way the 500 ran, for him, and draft
     * nothing (it was 500 GIVEN to Tahir); two or more men ("nahi, Saleem ko" with two Saleems, BC-1036) ask which man first, as a
     * sentence that names them does ([Hudhud.personFirst]). The name words the entry keeps are the correction's own [nameWords]
     * ("tahir", never "iqbal" or "nahi"). Anything else: [withPeople], its way set by [sided].
     */
    private fun retarget(last: Hudhud.Ask, ids: List<Long>, nameWords: List<String>, side: Boolean?): Hudhud.Ask {
        val e = last as? Hudhud.Ask.Entry ?: return sided(withPeople(last, ids), side)
        val moved = e.copy(ids = ids, nameWords = nameWords.ifEmpty { e.nameWords })
        if (side != null && side != moved.isGiven) {
            return Hudhud.Ask.DidYouMean(listOf(moved.copy(isGiven = true), moved.copy(isGiven = false)), Hudhud.Unsure.SIDE)
        }
        return if (ids.distinct().size > 1) Hudhud.personFirst(moved) else moved
    }

    /** [option] of a which-man question, or the way asked of its man when the case word said runs the other way (BC-1032). */
    private fun against(option: Hudhud.Ask, side: Boolean?): Hudhud.Ask? {
        if (side == null) return option
        val e = option as? Hudhud.Ask.Entry ?: return if (option is Hudhud.Ask.Entries) null else option
        return if (e.isGiven == side) e
        else Hudhud.Ask.DidYouMean(listOf(e.copy(isGiven = true), e.copy(isGiven = false)), Hudhud.Unsure.SIDE)
    }

    /** A read-only question of money moved, its way set by the case word said ([side]: true = the shop gave, BC-1033); else as it is. */
    private fun sided(a: Hudhud.Ask, side: Boolean?): Hudhud.Ask = when {
        side == null -> a
        a is Hudhud.Ask.Moved -> a.copy(got = !side)
        a is Hudhud.Ask.Now -> Hudhud.Ask.Now(sided(a.ask, side))
        else -> a
    }

    /**
     * Which way the money ran, as the case word beside a name says it: "Tahir ko", "تاہر کو", "ताहिर को", "to Tahir" — the shop gave
     * (true); "Tahir se", "Tahir ne", "from Tahir" — the shop got (false); null when none is said, or both. A word is a case word
     * only right after a name (Roman Urdu, Urdu, Hindi) or right before one (English "to", "from"): Roman Urdu's "to" after a name
     * ("Faisal to?") is "what about", never "to".
     */
    private fun caseSide(ws: List<String>, names: List<Hudhud.Name>, language: String?): Boolean? {
        fun isName(w: String?) = w != null && w !in LINKS && w !in FILLERS && w !in NO_FRONT && w !in AND &&
            (namePart(w, names) || peopleIn(w, names, language).isNotEmpty())
        var gave = false
        var got = false
        for ((i, w) in ws.withIndex()) {
            when {
                w in TO_CASE && isName(ws.getOrNull(i - 1)) -> gave = true
                w in FROM_CASE && isName(ws.getOrNull(i - 1)) -> got = true
                w in EN_TO && isName(ws.getOrNull(i + 1)) -> gave = true
                w in EN_FROM && isName(ws.getOrNull(i + 1)) -> got = true
            }
        }
        return if (gave == got) null else gave
    }

    /** "Whose?" for a correction that left nobody: the question's own fact, or the balance. */
    private fun askWhose(last: Hudhud.Ask): Hudhud.Ask = Hudhud.Ask.NeedName((last as? Hudhud.Ask.Person)?.facet)

    /** True when [said] is a name and the little words around a name, nothing that asks a thing of its own. */
    private fun onlyName(said: List<String>, names: List<Hudhud.Name>, language: String?): Boolean {
        val content = said.filter { it !in LINKS && it !in FILLERS && it !in ONE_WORDS && it !in EN_CASE }
        if (content.isEmpty()) return false
        return content.all { w -> peopleIn(w, names, language).isNotEmpty() || namePart(w, names) }
    }

    private fun namePart(w: String, names: List<Hudhud.Name>): Boolean = names.any { n -> w in words(n.name) }

    /** The people [text] (a name, in any script) could be, as the sheet would find them. */
    private fun peopleIn(text: String, names: List<Hudhud.Name>, language: String?): List<Long> {
        val local = words(text)
        val byWords = if (local.isEmpty()) emptyList() else names.filter { n -> local.all { it in words(n.name) } }.map { it.id }
        if (byWords.isNotEmpty()) return byWords
        val read = Hudhud.understandInternal(text, names, emptyList(), language, emptyList(), null)
        return peopleOf((read as? Hudhud.Ask.Guessed)?.ask ?: read).orEmpty()
    }

    private fun goodsIn(text: String, goods: List<Hudhud.Name>, language: String?): List<Long> {
        val local = words(text)
        val byWords = if (local.isEmpty()) emptyList() else goods.filter { n -> local.all { it in words(n.name) } }.map { it.id }
        if (byWords.isNotEmpty()) return byWords
        val read = Hudhud.understandInternal(text, emptyList(), emptyList(), language, goods, null)
        return ((read as? Hudhud.Ask.Guessed)?.ask ?: read).let { goodsOf(it) }.orEmpty()
    }

    /** The first word of the one name [ids] holds: "Ali" of Ali Raza, so "the other one" finds the other Alis. */
    private fun firstNameOf(ids: List<Long>, list: List<Hudhud.Name>): String? =
        ids.singleOrNull()?.let { id -> list.firstOrNull { it.id == id } }?.let { words(it.name).firstOrNull() }

    /** The people a question is about (Hudhud's own list of asks that name somebody). */
    internal fun peopleOf(a: Hudhud.Ask): List<Long>? = when (a) {
        is Hudhud.Ask.Parties -> a.ids
        is Hudhud.Ask.Person -> a.ids
        is Hudhud.Ask.WhenPays -> a.ids
        is Hudhud.Ask.Moved -> a.ids
        is Hudhud.Ask.Entry -> a.ids
        is Hudhud.Ask.OnDays -> a.ids
        is Hudhud.Ask.Took -> a.ids
        // Asked whether his account exists (track A): "uska balance?" next is his; with two of that name, neither is assumed.
        is Hudhud.Ask.Exists -> a.ids.takeIf { it.size == 1 }
        is Hudhud.Ask.Meant -> a.slots.people.takeIf { it.size == 1 }
        is Hudhud.Ask.Guessed -> peopleOf(a.ask)
        is Hudhud.Ask.Now -> peopleOf(a.ask)
        else -> null
    }?.takeIf { it.isNotEmpty() }

    internal fun goodsOf(a: Hudhud.Ask): List<Long>? = when (a) {
        is Hudhud.Ask.Goods -> a.ids
        is Hudhud.Ask.Took -> a.goods
        is Hudhud.Ask.Meant -> a.slots.goods
        is Hudhud.Ask.Guessed -> goodsOf(a.ask)
        is Hudhud.Ask.Now -> goodsOf(a.ask)
        else -> null
    }?.takeIf { it.isNotEmpty() }

    /** The same question asked of [ids]: every other part of it — the fact, the span, which way — as it was. */
    internal fun withPeople(a: Hudhud.Ask, ids: List<Long>): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Parties -> Hudhud.Ask.Parties(ids)
        is Hudhud.Ask.Person -> a.copy(ids = ids)
        is Hudhud.Ask.WhenPays -> a.copy(ids = ids)
        is Hudhud.Ask.Moved -> a.copy(ids = ids)
        is Hudhud.Ask.Entry -> a.copy(ids = ids)
        is Hudhud.Ask.OnDays -> a.copy(ids = ids)
        is Hudhud.Ask.Took -> a.copy(ids = ids)
        is Hudhud.Ask.Meant -> a.copy(slots = a.slots.copy(people = ids, oneOf = ids.size > 1))
        is Hudhud.Ask.Guessed -> withPeople(a.ask, ids)
        is Hudhud.Ask.Now -> Hudhud.Ask.Now(withPeople(a.ask, ids))
        else -> Hudhud.Ask.Parties(ids)
    }

    private fun withGoods(a: Hudhud.Ask, ids: List<Long>): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Goods -> a.copy(ids = ids)
        is Hudhud.Ask.Took -> a.copy(goods = ids)
        is Hudhud.Ask.Meant -> a.copy(slots = a.slots.copy(goods = ids))
        is Hudhud.Ask.Guessed -> withGoods(a.ask, ids)
        is Hudhud.Ask.Now -> Hudhud.Ask.Now(withGoods(a.ask, ids))
        else -> Hudhud.Ask.Goods(ids, Hudhud.GoodsFacet.OVERVIEW)
    }

    /** "Pehla", "the second", "تیسرا" alone (with "wala", "one" around it): the place in a choice, from 1. */
    private fun ordinal(said: List<String>): Int? {
        val rest = said.filter { it !in ONE_WORDS }
        if (rest.size != 1) return null
        return ORDINALS.entries.firstOrNull { (_, ws) -> rest[0] in ws }?.key
    }

    /** The place said alone ("the second one"), from 1, in any of the languages; null: not such a sentence. */
    internal fun placeSaid(heard: String): Int? = ordinal(words(heard).filter { it !in FILLERS })

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }

    private fun set(vararg w: String): Set<String> = w.map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }.toSet()

    // Word lists by language. Roman Urdu, English, Urdu and Hindi from the app's own usage; Sindhi, Bengali, Farsi and Arabic
    // are for a native read (D17), Indonesian from common use.

    /** Words around a dialogue turn that change nothing: "ji", "please", "bhai", his own name. */
    private val FILLERS = set(
        "ji", "jee", "please", "plz", "bhai", "yaar", "hudhud", "sir", "janab", "to", "na", "sirf", "only", "just", "صرف", "सिर्फ", "सिर्फ़",
        "جی", "بھائی", "ہدہد", "یار", "जी", "भाई", "हुदहुद", "ভাই", "জি", "يا", "لطفا", "لطفاً", "tolong", "dong", "deh", "pak"
    )

    /** A whole "yes" (the sentence is nothing else). */
    private val YES = set(
        "haan", "han", "haa", "haan ji", "ji haan", "jee haan", "theek hai", "thik hai", "theek", "sahi", "sahi hai", "bilkul", "hanji",
        "yes", "yeah", "yep", "ok", "okay", "sure", "right", "correct", "yes please",
        "ہاں", "ہاں جی", "جی ہاں", "ٹھیک ہے", "ٹھیک", "درست", "بالکل", "صحیح",
        "हाँ", "हां", "हा", "हाँ जी", "जी हाँ", "ठीक है", "सही", "बिल्कुल",
        "হ্যাঁ", "হাঁ", "ঠিক আছে", "ঠিক", "জি হ্যাঁ",
        "نعم", "أجل", "ايوه", "صح", "تمام", "طيب",
        "بله", "آره", "باشه", "درسته", "آری",
        "ها", "هائو", "جي ها", "ٺيڪ", "ٺيڪ آهي",
        "ya", "iya", "betul", "benar", "oke", "baik"
    )

    /** A whole "no". */
    private val NO = set(
        "nahi", "nahin", "nai", "nahi ji", "ji nahi", "jee nahi", "galat", "ghalat", "galat hai",
        "no", "nope", "nah", "wrong", "not that", "not this", "no no",
        "نہیں", "نہیں جی", "جی نہیں", "غلط", "غلط ہے",
        "नहीं", "नही", "जी नहीं", "गलत", "गलत है",
        "না", "ভুল", "না না",
        "لا", "خطأ", "غلط", "ليس هذا",
        "نه", "نخیر", "اشتباه", "اشتباهه",
        "نہ", "نه نه", "غلط آهي",
        "tidak", "bukan", "salah", "bukan itu", "nggak", "gak"
    )

    /** A "no" or "wrong" said in front of a correction. */
    private val NO_FRONT = set(
        "nahi", "nahin", "nai", "galat", "ghalat", "no", "nope", "wrong", "not",
        "نہیں", "غلط", "नहीं", "नही", "गलत", "না", "ভুল", "لا", "خطأ", "نه", "نخیر", "اشتباه", "نہ",
        "tidak", "bukan", "salah"
    )

    /** A whole "cancel", "leave it". */
    private val CANCEL = set(
        "cancel", "cancel karo", "cancel kar do", "rehne do", "rehne dein", "rahne do", "chhoro", "chhor do", "choro", "chodo", "chod do",
        "jane do", "jaane do", "koi baat nahi", "never mind", "nevermind", "forget it", "leave it", "skip",
        "کینسل", "کینسل کرو", "رہنے دو", "رہنے دیں", "چھوڑو", "چھوڑ دو", "جانے دو", "کوئی بات نہیں",
        "कैंसल", "रहने दो", "छोड़ो", "छोड़ दो", "जाने दो", "कोई बात नहीं",
        "বাদ দাও", "থাক", "বাতিল", "বাতিল করো",
        "إلغاء", "الغ", "انس الأمر", "دعه",
        "لغو", "ولش کن", "بیخیال", "بی خیال",
        "ڇڏيو", "ڇڏ", "رهڻ ڏيو",
        "batal", "batalkan", "lupakan", "tidak jadi", "gak jadi", "nggak jadi"
    )

    /** "Other", "another": "doosra Ali", "the other Ali", "علی دیگر". */
    private val OTHER = set(
        "doosra", "dusra", "doosri", "dusri", "doosre", "dusre", "aur koi",
        "other", "another", "different",
        "دوسرا", "دوسری", "دوسرے",
        "दूसरा", "दूसरी", "दूसरे",
        "অন্য", "আরেক", "আরেকজন",
        "الآخر", "غيره", "الثاني",
        "دیگر", "دیگه", "دیگری",
        "ٻيو", "ٻي", "ٻيا",
        "lain", "lainnya", "satunya"
    )

    /** "Wala", "one", "the": words around an ordinal or "the other" that name nothing. */
    private val ONE_WORDS = set(
        "wala", "wali", "wale", "walay", "one", "the", "that", "this", "ko", "ka", "ki", "ke",
        "والا", "والی", "والے", "वाला", "वाली", "वाले", "টা", "জন", "واحد", "یکی", "وارو", "yang"
    )

    /** Little words that link a name and ask nothing ("Ali Hassan ka", "علی حسن کا"). */
    private val LINKS = set("ka", "ki", "ke", "ko", "se", "کا", "کی", "کے", "کو", "का", "की", "के", "को", "এর", "জو", "جو", "جي")

    /** "And": "aur Bashir ka?", "and Bashir's?", "اور", "और", "আর", Arabic and Farsi "و", Sindhi "۽", Indonesian "dan"/"kalau". */
    private val AND = set("aur", "and", "اور", "और", "আর", "و", "۽", "dan", "kalau", "bagaimana")

    /**
     * "One sum" in answer to "ek raqam ya do?" (BC-951), in the question's own words in the app's nine languages (hudhud_ask_one_or_two).
     * Bengali, Arabic, Farsi and Sindhi for a native read (D17).
     */
    private val ONE_SUM = set(
        "ek", "ek raqam", "ek hi raqam", "ek hi", "aik", "aik raqam", "one", "one amount", "one sum", "single", "just one",
        "ایک", "ایک رقم", "ایک ہی", "एक", "एक रक़म", "एक रकम", "একটা", "একটা অঙ্ক", "এক", "مبلغ واحد", "واحد", "یک", "یک مبلغ", "هڪ", "هڪ رقم",
        "satu", "satu jumlah"
    )

    /** "Two sums" — only when the figure splits into two ([firmAnswer]); "do" alone is also "give", so only in answer to this question. */
    private val TWO_SUMS = set(
        "do", "do raqam", "do raqamen", "do raqmein", "two", "two amounts", "two sums",
        "دو", "دو رقم", "دو رقمیں", "दो", "दो रक़म", "दो रकम", "দুটো", "দুই", "مبلغان", "اثنان", "دو مبلغ", "ٻه", "ٻه رقمون", "dua", "dua jumlah"
    )

    /** "Apart", "separately": every sum on its own, however many the figure splits into. */
    private val APART = set(
        "alag", "alag alag", "alag se", "sab alag", "separate", "separately", "apart", "each separately",
        "الگ", "الگ الگ", "अलग", "अलग अलग", "আলাদা", "منفصل", "جدا", "جدا جدا", "ڌار", "ڌار ڌار", "terpisah", "masing masing"
    )

    /** A third person joined to its case word ("usko", "उसने", "اسکا"): the case word that stays after his name ([withMan], BC-953). */
    private val FUSED_PRONOUN: Map<String, String> by lazy {
        listOf(
            "usne" to "ne", "isne" to "ne", "unhone" to "ne", "unhonne" to "ne", "usko" to "ko", "isko" to "ko", "unko" to "ko",
            "usse" to "se", "uska" to "ka", "uski" to "ki", "uske" to "ke",
            "unka" to "ka", "unki" to "ki", "unke" to "ke",
            "اسکا" to "کا", "اسکی" to "کی", "اسکے" to "کے", "اسے" to "کو", "انکا" to "کا", "انکی" to "کی", "انکے" to "کے",
            "उसने" to "ने", "इसने" to "ने", "उन्होंने" to "ने", "उसको" to "को", "इसको" to "को", "उसे" to "को", "उन्हें" to "को",
            "उनको" to "को", "उसका" to "का", "उसकी" to "की", "उसके" to "के",
            "उनका" to "का", "उनकी" to "की", "उनके" to "के", "उससे" to "से"
        ).associate { (p, c) -> VoiceQuestion.normalise(p) to VoiceQuestion.normalise(c) }
    }

    /**
     * "Us", "un", "اس", "उस" before a case word ("us ne", "اس کا"); "is"/"इस" only before ne/ko ("is ka" may be "this one's", "iska rate"
     * a product's: the fused "iska" is left to the follow-up reader, as before).
     */
    private val BARE_PRONOUN = set("us", "un", "unhon", "اس", "ان", "انہوں", "उस", "उन")
    private val CASE_AFTER = set("ne", "ko", "ka", "ki", "ke", "se", "نے", "کو", "کا", "کی", "کے", "سے", "ने", "को", "का", "की", "के", "से")
    private val IS_THIS = set("is", "इस")
    private val IS_FUSED = set("iske", "isse", "iske", "इसके", "इससे", "اسکے", "اسسے")
    private val IS_CASE = set("ne", "ko", "ने", "को")
    private val EN_HE = set("he", "him")
    private val EN_HIS = set("his")

    /**
     * Words of Roman Urdu that no English sentence says (BC-1031): one of them in the sentence and "he" is "hai". Words English also
     * has ("me", "is", "the", "do", "to") are left out.
     */
    private val URDU_MARK = set(
        "ka", "ki", "ke", "ko", "ne", "se", "hai", "hain", "tha", "thi", "mein", "kya", "kitna", "kitni", "kitne", "kis", "kaun", "kab",
        "kahan", "kaise", "aaj", "kal", "nahi", "nahin", "diya", "diye", "liya", "liye", "mila", "mile", "dena", "lena", "dene", "lene",
        "hua", "hui", "hue", "sab", "kul", "aur", "bhi", "abhi", "wala", "wali", "wale", "mera", "meri", "mere", "aap", "tum", "batao",
        "bata", "dikhao", "karo", "kiya", "udhaar", "udhar", "paise", "raqam", "gahak", "graahak", "bara", "mahine", "hafte", "pari",
        "pada", "padi", "baqi", "baki", "wasooli", "jama"
    )

    /** Case words after a name: "ko" (the shop gave him); "se", "ne" (the shop got from him) — BC-1032/BC-1033. */
    private val TO_CASE = set("ko", "کو", "को")
    private val FROM_CASE = set("se", "ne", "سے", "نے", "से", "ने")
    /** English case words before a name. */
    private val EN_TO = set("to")
    private val EN_FROM = set("from")
    /** Case words around a name that name nothing, beside [LINKS] (left out where a name alone is looked for): "Faisal ne", "from Faisal". */
    private val EN_CASE = set("ne", "نے", "ने", "from")

    /** "Us ke baad", "اس سے پہلے": "after that", "before that" — no man. */
    private val NOT_A_MAN_AFTER = set(
        "baad", "bad", "pehle", "pahle", "alawa", "elawa", "ilawa", "ilaawa", "alaawa", "بعد", "پہلے", "علاوہ", "बाद", "पहले", "अलावा"
    )

    /** "And" between the sums said again ("500 aur 600"). */
    private val AND_LINKS = set("aur", "and", "اور", "और", "আর", "و", "۽", "dan", "+")

    /**
     * "I gave" in answer to "500 — diye ya liye?" (BC-951): the question's own word for giving and the chip's own words (W.i_gave) in the
     * nine languages, a first-person form beside them. No other doer: "us ne diye" is no answer to it and is read on its own.
     * Bengali, Arabic, Farsi and Sindhi for a native read (D17).
     */
    private val GAVE = set(
        "diye", "diya", "diye the", "de diye", "de diya", "maine diye", "maine diya", "main ne diye", "main ne diya", "mainay diye",
        "mene diye", "mene diya", "hum ne diye", "humne diye",
        "gave", "i gave", "given", "i have given", "i paid",
        "دیے", "دیئے", "دیا", "میں نے دیا", "میں نے دیے", "میں نے دیئے", "ہم نے دیے",
        "दिए", "दिये", "दिया", "मैंने दिए", "मैंने दिया", "मैंने दिये",
        "দিয়েছি", "আমি দিয়েছি", "দিয়েছেন",
        "أعطيت", "اعطيت", "دفعت",
        "دادم", "دادید", "من دادم",
        "ڏنا", "مون ڏنا",
        "beri", "saya beri", "memberi", "saya memberi"
    )

    /** "I got" in answer to the same question: the question's own word for taking and the chip's (W.i_got), a first-person form beside. */
    private val GOT = set(
        "liye", "liya", "liye the", "le liye", "le liya", "maine liye", "maine liya", "main ne liye", "main ne liya", "mainay liye",
        "mene liye", "mene liya", "mile", "mila", "mujhe mile", "mujhe mila", "hum ne liye", "humne liye",
        "got", "i got", "received", "i received", "i have received",
        "لیے", "لئے", "لیا", "میں نے لیا", "میں نے لیے", "میں نے لئے", "مجھے ملے", "ملے", "ہم نے لیے",
        "लिए", "लिये", "लिया", "मैंने लिए", "मैंने लिया", "मुझे मिले", "मिले",
        "পেয়েছি", "আমি পেয়েছি", "পেয়েছেন",
        "استلمت", "أخذت", "اخذت",
        "گرفتم", "گرفتید", "من گرفتم",
        "ورتا", "مون ورتا",
        "terima", "saya terima", "menerima", "saya menerima"
    )

    /** A way of paying said alone ("nahi, bank", BC-952). */
    private val METHOD = set(
        "cash", "naqd", "naqad", "bank", "online", "cheque", "check", "wallet", "jazzcash", "easypaisa", "raast", "card", "transfer",
        "کیش", "نقد", "بینک", "آن لائن", "چیک", "والٹ", "कैश", "नकद", "नक़द", "बैंक", "ऑनलाइन", "चेक", "ক্যাশ", "নগদ", "ব্যাংক",
        "نقدا", "بنك", "شيك", "نقدی", "بانک", "چک", "نقد", "بئنڪ", "tunai", "bank", "transfer"
    )

    /** Little words around a way of paying ("bank se", "bank mein", "by bank", "through bank"). */
    private val METHOD_LINKS = set("se", "mein", "me", "main", "say", "by", "through", "via", "in", "from", "to", "ka", "ki", "ke",
        "سے", "میں", "से", "में", "দিয়ে", "এ", "عبر", "از", "با", "کان", "۾", "lewat", "melalui", "dari", "pakai")

    /** Words around a day or a month said alone ("15 tareekh ki", "November mein", "on the 15th"). */
    private val DATE_LITTLE = set(
        "tareekh", "tarikh", "taareekh", "tarik", "date", "ko", "ki", "ka", "ke", "mein", "me", "main", "wali", "wala", "wale", "kya",
        "of", "on", "in", "the", "for", "month", "mahine", "mahina",
        "تاریخ", "کو", "کی", "کا", "کے", "میں", "والی", "والا", "مہینے", "तारीख", "तारीख़", "को", "की", "का", "के", "में", "महीने",
        "তারিখ", "এ", "তারিখে", "التاريخ", "في", "تاريخ", "ماه", "در", "تاريخ", "۾", "tanggal", "bulan", "pada"
    )

    private val WHAT_HOW = set("what", "how")

    /** Arabic's and Farsi's "and" is one letter joined to the next word ("وبشير"). */
    private val JOINED_AND = VoiceQuestion.normalise("و")

    private val ORDINALS: Map<Int, Set<String>> by lazy {
        mapOf(
            1 to set("pehla", "pahla", "pehli", "pahli", "first", "پہلا", "پہلی", "पहला", "पहली", "প্রথম", "الأول", "اول", "اولی", "پهريون", "pertama"),
            2 to set("doosra", "dusra", "doosri", "dusri", "second", "دوسرا", "دوسری", "दूसरा", "दूसरी", "দ্বিতীয়", "الثاني", "دوم", "ٻيو", "kedua"),
            3 to set("teesra", "tisra", "teesri", "tisri", "third", "تیسرا", "تیسری", "तीसरा", "तीसरी", "তৃতীয়", "الثالث", "سوم", "ٽيون", "ketiga")
        )
    }
}
