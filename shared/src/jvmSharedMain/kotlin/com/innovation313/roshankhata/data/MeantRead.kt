package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudDialogue.meant
import com.innovation313.roshankhata.data.MeantChoice.Choice

/**
 * The one door a sentence comes in by, on the phone's sheet and the computer's panel (2 Jan 2027). The rules read it first
 * ([HudhudAliasRead.read], as always); then it is decided who answers.
 *
 * THE RULES KEEP ([keeps]) every entry, draft and deletion, a name to be called by, the voice's and the look's commands, the notebook, sums,
 * matters of faith, a limit of what may be told (a dose, a tax rate, a ruling), which way the money runs where the words do not say it, a
 * question of their own answered by this turn, a name the book does not hold; and everything where the model is missing or failed.
 *
 * THE MODEL DECIDES every other sentence: sure ([MeantChoice.SURE]) is answered, unsure is two or three rows to tap. Where the rules read the
 * sentence firmly and both mean the same, their tested card answers. Where they differ the model needs [OVER_RULES], else both are offered.
 * Where they differ on the side of the money nothing is answered, whatever the share: both are offered. Where the rules read no side at all, the
 * model's word alone needs [SIDE_ALONE] ([alone]); below it both ways stand first on the card.
 *
 * Nothing here writes. An entry the rules did not draft opens the form, which shows its way, only from [OVER_RULES] up and with one man, a side and
 * an amount ([entry]).
 */
object MeantRead {

    /** The share with which the model is believed against a firm reading of the rules. */
    const val OVER_RULES = 0.90f
    /** The share from which the model's word alone says which way money runs (BC-3965). */
    const val SIDE_ALONE = 0.95f

    /** The words of one sentence, as both platforms hand them in. */
    class Said(val candidates: List<String>, val topics: List<Hudhud.Topic>, val language: String?, val talk: HudhudDialogue.State, val aliases: List<Alias>, val now: Long)

    fun read(said: Said, book: MeantBook, session: MeantSession, sense: MeantSense): HudhudAliasRead.Result {
        val old = HudhudAliasRead.read(said.candidates, book.people, said.topics, said.language, book.goods, book.staff, said.talk, said.aliases)
        return try {
            session.decide(old, said, book, sense)
        } catch (e: Exception) {
            // The rules' answer is always there to fall back on.
            session.leave(old.heard)
            old
        }
    }

    /** A reading of the rules that says one thing outright. */
    internal fun firm(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Now -> firm(a.ask)
        is Hudhud.Ask.Guessed, is Hudhud.Ask.DidYouMean, Hudhud.Ask.Unknown, is Hudhud.Ask.OffTopic, is Hudhud.Ask.NeedName, is Hudhud.Ask.NeedGoods, is Hudhud.Ask.SpanLimit -> false
        else -> true
    }

    private val REVERENT = setOf(Hudhud.AboutTopic.TAWHEED, Hudhud.AboutTopic.HAMD, Hudhud.AboutTopic.RISALAT, Hudhud.AboutTopic.HOOPOE_STORY,
        Hudhud.AboutTopic.NAME_STORY, Hudhud.AboutTopic.PROPHET_ASKED, Hudhud.AboutTopic.PROPHET_SULAIMAN)
    /** Something asked to be done, told where it is done. */
    private val ASKED_TO_DO = setOf(Hudhud.AboutTopic.SETTING_LANGUAGE, Hudhud.AboutTopic.SETTING_PIN, Hudhud.AboutTopic.SETTING_VOICE, Hudhud.AboutTopic.SETTING_ANY,
        Hudhud.AboutTopic.ENTRY_CHANGE, Hudhud.AboutTopic.STOCK_IN, Hudhud.AboutTopic.STOCK_FIX, Hudhud.AboutTopic.STOCK_ALERT, Hudhud.AboutTopic.EXPENSE_ENTRY,
        Hudhud.AboutTopic.STAFF_PAY_ENTRY, Hudhud.AboutTopic.RATE_CHANGE)

    /** What is the rules' alone, whatever the model would say. */
    internal fun keeps(a: Hudhud.Ask): Boolean = HudhudDialogue.writes(a) || when (a) {
        is Hudhud.Ask.Remove, is Hudhud.Ask.CallMe, is Hudhud.Ask.Voice, is Hudhud.Ask.Look, is Hudhud.Ask.LookDone, is Hudhud.Ask.Act, is Hudhud.Ask.Notebook -> true
        is Hudhud.Ask.Reorder -> a.draft
        is Hudhud.Ask.Knowledge -> a.limit != null || a.kind == KnowKind.CALCULATED || a.kind == KnowKind.NEEDS_CLARIFICATION || a.kind == KnowKind.UNSUPPORTED || a.price != null
        is Hudhud.Ask.OffTopic -> a.why == Hudhud.OffTopicWhy.SUM
        is Hudhud.Ask.About -> a.topic in REVERENT || a.topic in ASKED_TO_DO
        // Which man, which way, which sum: the words leave it open, and a likeness never fills it in.
        is Hudhud.Ask.DidYouMean -> a.unsure == Hudhud.Unsure.SIDE || a.unsure == Hudhud.Unsure.PERSON || a.unsure == Hudhud.Unsure.AMOUNT
        // A name the book does not hold: a figure of the whole shop would be no answer to it.
        is Hudhud.Ask.NeedName -> a.heard != null || a.facet == Hudhud.Facet.NOTE
        is Hudhud.Ask.Person -> a.facet == Hudhud.Facet.NOTE
        is Hudhud.Ask.Exists -> a.ids.isEmpty()
        is Hudhud.Ask.Guessed -> keeps(a.ask)
        is Hudhud.Ask.Now -> keeps(a.ask)
        else -> false
    }

    /** "Forget what you learnt": the platform clears [MeantStore] for it, for whoever may teach, and says [MeantAnswer.forgotten] once it is done. */
    fun forgets(a: Hudhud.Ask): Boolean = (a as? Hudhud.Ask.Meant)?.meaning?.card == FORGET
    internal const val FORGET = "t_forget_it"

    private fun set(s: String) = s.split(' ').mapTo(HashSet()) { VoiceQuestion.normalise(it) }
    private val GONE by lazy { set("bhool bhul bhula bhulao forget unlearn lupakan بھول بھلا وسار भूल भुला ভুলে ভোলো انس انسى فراموش") }
    private val TAUGHT by lazy { set("seekha seekhi sikha sikhi sikhaya sikhayi learnt learned learn taught pelajari dipelajari سیکھا سیکھی سکھایا سکيو سيکاريو सीखा सीखी सिखाया শিখেছ শিখেছেন শেখা تعلمت تعلمته آموختی آموخته") }
    private val UNSAID by lazy { set("mat na nahi nahin not dont never kya gaya gaye jangan مت نہ نہیں کیا گئے گیا मत नहीं क्या না কি لا هل نکن آیا") }

    /** The plain words of it in any of the languages: known without the model, which has met few such sentences. Never a "do not" or a question. */
    internal fun saysForget(heard: String): Boolean {
        val w = VoiceQuestion.normalise(heard.replace("'", "")).split(' ')
        return w.size <= 12 && heard.none { it == '?' || it == '؟' } && w.any { it in GONE } && w.any { it in TAUGHT } && w.none { it in UNSAID }
    }

    // ------------------------------------------------------------------------------------------------- the same, or not

    /** What a reading of the rules asks, in the model's own fields; null where it has none that say it. For the same-or-not and for a row's words. */
    internal fun asMeant(a: Hudhud.Ask): Hudhud.Ask.Meant? {
        fun of(m: Meaning, people: List<Long> = emptyList(), goods: List<Long> = emptyList()) = Hudhud.Ask.Meant(m, MeantSlots(people = people, goods = goods, oneOf = people.size > 1))
        fun book(about: String, want: String, pick: String = "none", side: String = "none", not: Boolean = false, w: VoiceQuestion.Window? = null) =
            Meaning("book", about, want, pick, side, not, w?.let { x -> Meaning.WHENS.firstOrNull { MeantRoute.windowOf(it) == x } ?: "other" } ?: "none")
        val month = VoiceQuestion.Window.THIS_MONTH
        return when (a) {
            is Hudhud.Ask.Meant -> a
            is Hudhud.Ask.Now -> asMeant(a.ask)
            is Hudhud.Ask.Figure -> of(when (a.kind) {
                VoiceQuestion.Kind.TO_GET -> book("balance", "amount", side = "in")
                VoiceQuestion.Kind.TO_GIVE -> book("balance", "amount", side = "out")
                VoiceQuestion.Kind.WHO_OWES_MOST -> book("balance", "who", "most", "in")
                VoiceQuestion.Kind.WHO_OWES_LEAST -> book("balance", "who", "least", "in")
                VoiceQuestion.Kind.NOT_PAID -> book("payment", "who", side = "in", not = true, w = month)
                VoiceQuestion.Kind.SALES_TODAY -> book("sale", "amount", w = VoiceQuestion.Window.TODAY)
                VoiceQuestion.Kind.SALES_MONTH -> book("sale", "amount", w = month)
                VoiceQuestion.Kind.PROFIT_MONTH -> book("profit", "amount", w = month)
                VoiceQuestion.Kind.EXPIRING -> book("expiry", "list")
            })
            is Hudhud.Ask.Period -> of(book(if (a.measure == Hudhud.Measure.SALES) "sale" else "profit", "amount", w = a.window))
            is Hudhud.Ask.Parties -> of(book("balance", "amount"), a.ids)
            is Hudhud.Ask.Moved -> of(book("payment", "amount", side = if (a.got) "in" else "out", w = a.window.takeIf { it != VoiceQuestion.Window.ALL_TIME }), a.ids)
            is Hudhud.Ask.Person -> if (a.facet == Hudhud.Facet.LAST_PAYMENT) of(book("payment", "date", "last"), a.ids) else null
            is Hudhud.Ask.Collected -> of(book("payment", "amount", side = "in", w = a.window))
            is Hudhud.Ask.Cashbook -> if (a.spent && a.kind == null) of(book("expense", "amount", w = a.window)) else null
            is Hudhud.Ask.Returns -> of(book("return", "amount", w = a.window))
            is Hudhud.Ask.TopGoods -> of(book("sale", "which", "most", w = a.window))
            is Hudhud.Ask.Goods -> if (a.margin) null else when (a.facet) {
                Hudhud.GoodsFacet.PRICE -> of(book("price", "rate"), goods = a.ids)
                Hudhud.GoodsFacet.STOCK -> of(book("stock", "quantity"), goods = a.ids)
                Hudhud.GoodsFacet.SOLD -> of(book("sale", "quantity", w = a.window), goods = a.ids)
                Hudhud.GoodsFacet.LAST_IN -> of(book("purchase", "date", "last"), goods = a.ids)
                else -> null
            }
            else -> null
        }
    }

    private fun plain(a: Hudhud.Ask): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Now -> plain(a.ask)
        is Hudhud.Ask.Chat -> a.copy(salaam = false)
        is Hudhud.Ask.Knowledge -> Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = a.atom)
        else -> a
    }

    /** Whether the rules' [old] and the model's [new] ask one and the same thing. */
    internal fun same(old: Hudhud.Ask, new: Hudhud.Ask.Meant, now: Long, customer: (Long) -> Boolean?): Boolean {
        val route = MeantRoute.of(new.meaning, new.slots, now, customer)
        if (route is MeantRoute.Route.Same && plain(route.ask) == plain(old)) return true
        val a = asMeant(old) ?: return false
        val x = MeantRoute.settled(a.meaning, a.slots)
        val y = MeantRoute.settled(new.meaning, new.slots)
        // The rules said "as it stands now" because they could not give the days; the model's answer has them.
        if (old is Hudhud.Ask.Now && y.`when` != "none") return false
        if (y.door != "book" || x.about != y.about || x.not != y.not || x.pick != y.pick || asked(x) != asked(y)) return false
        if (x.side != y.side && x.side != "none" && y.side != "none") return false
        // The whole account is the same answer whichever day is said; for the rest the days are part of the question.
        if (x.about !in setOf("balance", "stock", "price") && x.`when` != y.`when`) return false
        return a.slots.people.toSet() == new.slots.people.toSet() && a.slots.goods.toSet() == new.slots.goods.toSet() &&
            new.slots.copy(people = emptyList(), goods = emptyList(), oneOf = false, by = new.slots.by.takeIf { it != BookEngine.By.WHO }) == MeantSlots()
    }

    /** The rules' reading names somebody, some goods or a kind of expense that the model's answer would leave out: a figure of everything is no answer to it. */
    internal fun narrower(old: Hudhud.Ask, new: Hudhud.Ask.Meant): Boolean {
        if (new.meaning.door != "book") return false
        val kind = ((old as? Hudhud.Ask.Now)?.ask ?: old) as? Hudhud.Ask.Cashbook
        return kind?.kind != null && new.slots.category == null || HudhudDialogue.peopleOf(old) != null && new.slots.people.isEmpty() && new.slots.company == null ||
            HudhudDialogue.goodsOf(old) != null && new.slots.goods.isEmpty() && new.slots.company == null
    }

    private fun asked(m: Meaning) = when (m.want) { "who", "which", "list" -> "rows"; "amount", "quantity", "yesno", "rate", "none" -> "figure"; else -> m.want }

    /** Which way the money or the goods go: what stands between two accounts, what moved, and what was traded are each their own. */
    private fun way(m: Meaning): Pair<String, Boolean>? = when (m.about) {
        "balance", "cheque", "promise" -> if (m.side == "none") null else m.about to (m.side == "in")
        "payment" -> if (m.side == "none") null else "moved" to (m.side == "in")
        "expense" -> "moved" to false
        "sale" -> "traded" to true
        "purchase" -> "traded" to false
        else -> null
    }

    /**
     * The same kind of money, the other way. The cashbook tells what came in and what went out together: the rules saw money move and no side they could
     * be sure of, so one side alone from the model is as doubtful ("aaj kitne paise gaye", what went out, read as what came in with .91).
     */
    internal fun opposed(old: Hudhud.Ask, new: Meaning): Boolean {
        if (old is Hudhud.Ask.Cashbook && !old.spent && new.door == "book" && new.about == "payment") return true
        val a = asMeant(old)?.meaning?.let(::way) ?: return false
        val b = way(new) ?: return false
        return a.first == b.first && a.second != b.second
    }

    private val TWO_WAYS = setOf("balance", "payment", "cheque", "promise")

    /**
     * Whether only the model says which way [new]'s money runs: the rules ([old]) read no side of that money, or none that agrees. One man's balance is no
     * such doubt: his card shows the side his account stands on, whichever was asked.
     */
    internal fun alone(old: Hudhud.Ask, new: Hudhud.Ask.Meant): Boolean {
        val m = new.meaning
        if (m.door != "book" || m.about !in TWO_WAYS || m.side != "in" && m.side != "out") return false
        if (m.about == "balance" && new.slots.people.isNotEmpty()) return false
        val read = asMeant((old as? Hudhud.Ask.Guessed)?.ask ?: old)?.meaning
        return read == null || way(read) != way(m)
    }

    /** The same question of the other way. */
    internal fun turned(a: Hudhud.Ask.Meant): Hudhud.Ask.Meant = a.copy(meaning = a.meaning.copy(side = if (a.meaning.side == "in") "out" else "in"))

    // --------------------------------------------------------------------------------------------------------- an entry

    /**
     * The model reads an entry where the rules drafted none. The form opens, never saves, and only with one man, a side and an amount all found by
     * the rules' own readers; a part that is missing is asked back where the rules have a question for it. Where the sentence is a promise, a plan,
     * somebody's word, a "do not write" or a question, the rules' answer stands: they left it undrafted for that reason.
     */
    internal fun entry(old: Hudhud.Ask, m: Meaning, other: Boolean, s: MeantSlots, heard: String): Hudhud.Ask {
        if (VoiceQuestion.saysFuture(heard) || VoiceQuestion.laterMoneyOnly(heard) || VoiceQuestion.saysCondition(heard) || VoiceQuestion.promiseOnly(heard) ||
            VoiceQuestion.moneyNotMoved(heard) || VoiceQuestion.shopWillPay(heard) || VoiceQuestion.saysGuess(heard) || VoiceQuestion.saysNotReceived(heard) ||
            VoiceEntry.asksAboutMoney(heard) || VoiceEntry.saysWaived(heard) || Hudhud.refusesWrite(heard)) return old
        if (s.staff.isNotEmpty() && s.people.isEmpty()) return Hudhud.Ask.About(Hudhud.AboutTopic.STAFF_PAY_ENTRY)
        val sum = s.amount?.takeIf { it > 0.0 } ?: return old
        if (s.people.isEmpty() || s.people.size > 1 && !s.oneOf) return old
        // "Out" is what the shop gave, "in" what it got. The words' own side, where they say one, has to be the same.
        val said = VoiceEntry.parse(heard, emptyList()).isGiven
        val given = when (m.side) { "out" -> true; "in" -> false; else -> said }
        fun form(g: Boolean) = Hudhud.Ask.Entry(sum, g, s.people, emptyList(), day = VoiceQuestion.entryDay(heard))
        if (given == null || other || said != null && said != given) return Hudhud.Ask.DidYouMean(listOf(form(true), form(false)), Hudhud.Unsure.SIDE)
        return Hudhud.personFirst(form(given))
    }
}

/**
 * The talk as the model's side needs it beside [HudhudDialogue.State]: the last sentence, the rows on show, what was refused, and the place of the
 * sentence a tap would teach. One for each sheet or panel, in memory only; another book, another person or ten quiet minutes and it is empty, by
 * [HudhudDialogue.current]'s own rule.
 */
class MeantSession {
    private var key: Pair<Long?, String?>? = null
    private var at = 0L
    private var before = MeantTalk.Before()
    /** His last sentence and what the card under it offered, as the model is told them. */
    private var last = ""
    private var offered = ""
    /** The sentence on show: where it lies, and the names it said. */
    private var vector: FloatArray? = null
    private var words: MeantSaid? = null
    /** The rows of the model's card on show: a tap on any of them teaches, on a second one too. */
    private var rows: List<Hudhud.Ask.Meant> = emptyList()
    /** "None of these" brought the rest once. */
    private var nextGiven = false

    /** What a tap of the owner's taught for a sentence like this one ([MeantStore.of]); null: nothing is read. */
    @Volatile var learnt: ((FloatArray) -> Meaning?)? = null

    private fun clear() { before = MeantTalk.Before(); last = ""; offered = ""; vector = null; words = null; rows = emptyList(); nextGiven = false }

    private fun enter(s: HudhudDialogue.State, now: Long) {
        val who = s.book to s.who
        if (who != key || now < at || now - at > HudhudDialogue.TIME_OUT_MS) clear()
        key = who
        at = now
    }

    /** The rules answered [heard]: the talk goes on from their answer. */
    @Synchronized
    internal fun leave(heard: String) { clear(); last = heard }

    /** What the card that came says to the next sentence: its rows, or its heading. Short: the model reads a few words of it. */
    @Synchronized
    fun shown(card: AnswerCard) {
        offered = (if (card.options.isNotEmpty() && card.optionLabels.isNotEmpty()) card.options.mapNotNull { card.optionLabels[it] }.joinToString(" / ") else card.label.orEmpty()).take(OFFERED)
    }

    @Synchronized
    internal fun decide(old: HudhudAliasRead.Result, said: MeantRead.Said, book: MeantBook, sense: MeantSense): HudhudAliasRead.Result {
        enter(said.talk, said.now)
        val heard = old.heard
        fun rules(): HudhudAliasRead.Result { leave(heard); return old }
        fun give(a: Hudhud.Ask) = if (a == old.ask) old else HudhudAliasRead.Result(heard, a)
        val pending = said.talk.pending as? Hudhud.Ask.DidYouMean
        val rows = pending?.takeIf { meant(it) }
        if (pending != null && rows != null && old.turn) {
            // "The second one", "yes" to one row alone: that row, as its tap. Nothing is taught by a word.
            if (old.ask in rows.options) { picked(old.ask); last = heard; return old }
            if (old.ask == rows) return old
        }
        if (MeantRead.saysForget(heard)) return rules().let { give(Hudhud.Ask.Meant(Meaning("talk", card = MeantRead.FORGET))) }
        val firm = MeantRead.firm(old.ask) && !old.turn
        // The man of the last answer, or of the rows still on show: "and what did he pay?" before any row is tapped.
        val him = (before.last?.slots ?: before.offered.map { it.slots }.distinct().singleOrNull())?.people?.singleOrNull()
        val here by lazy { MeantSaid.of(heard, book, old.ask, firm, said.talk, said.now, him) }
        // "Kot walon" is nobody's name and a village of the book: the rules know people, goods and staff alone.
        if (MeantRead.keeps(old.ask) && !(old.ask is Hudhud.Ask.NeedName && old.ask.heard != null && here.place)) return rules()
        // A question of the rules' own, answered by this turn.
        val nods = old.turn && old.ask == NOD
        val after = said.talk.last is Hudhud.Ask.Meant && old.ask !is Hudhud.Ask.Meant || nods && before.last != null
        if (old.turn && rows == null && (!after || pending != null && (nods || old.ask in pending.options))) {
            leave(heard)
            (old.ask as? Hudhud.Ask.Meant)?.let { before = MeantTalk.Before(last = it) }
            return old
        }
        if (sense.onlyUnsure && firm) return rules()
        val role = (said.talk.person ?: before.last?.slots?.people)?.singleOrNull()?.let(book.customer)?.let { if (it) "customer" else "supplier" }
            ?: if (before.last?.slots?.staff?.isNotEmpty() == true) "staff" else ""
        val r = sense.read(heard, last, offered, role, book.shopNames) ?: return rules()
        if (r.reads.isEmpty()) return rules()
        if (here.muddled || here.whose) return rules()
        // "Acha", "theek" after an answer: he heard it; nothing is asked.
        if (nods && rows == null && r.act != "no" && r.act != "no_but" && r.act != "change") return rules()
        val reads = oneAnswerOnce(r.reads.map { it.copy(meaning = here.timed(it.meaning)) }, here, said.now, book)
        fun ask(m: Meaning) = Hudhud.Ask.Meant(m, here.slots(m))
        last = heard
        fun talk(answer: Hudhud.Ask.Meant?, shown: List<Hudhud.Ask.Meant> = emptyList(), refused: Set<Meaning> = before.refused) {
            vector = r.vector
            words = here
            this.rows = emptyList()
            nextGiven = false
            before = MeantTalk.Before(answer, shown, reads.filter { it.p >= MeantChoice.LEAST }.map { it.meaning }.filter { m -> m != answer?.meaning && shown.none { it.meaning == m } }, refused)
        }
        fun offer(list: List<Hudhud.Ask>): Hudhud.Ask {
            val few = list.distinct().take(MeantChoice.ROWS)
            talk(null, few.filterIsInstance<Hudhud.Ask.Meant>())
            this.rows = before.offered
            return Hudhud.Ask.DidYouMean(few, Hudhud.Unsure.MEANT)
        }

        /** Sure: answered, against the rules' reading. Not sure: rows. [of]: a meaning with the names of this sentence, or of the question it changes. */
        fun decided(known: Meaning?, of: (Meaning) -> Hudhud.Ask.Meant): HudhudAliasRead.Result = give(when (val c = MeantChoice.of(reads, known)) {
            is Choice.Nothing -> return rules()
            is Choice.Straight -> settle(old.ask, firm, of(c.meaning), if (known != null && c.meaning.door != "do") 1f else share(reads), here, heard, said.now, book, ::offer, { talk(it) }, reads)
            is Choice.Offer -> {
                val rowsNow = c.meanings.map(of)
                // The rules read it firmly and the model has it among its likeliest: two witnesses are enough, save for the money's side.
                val side = rowsNow.drop(1).any { MeantChoice.sideOnly(it.meaning, rowsNow[0].meaning) }
                val both = rowsNow.firstOrNull { MeantRead.same(old.ask, it, said.now, book.customer) }
                if (firm && !side && known == null && both != null) { talk(both); old.ask }
                else if (MeantRead.alone(old.ask, rowsNow[0])) offer(listOfNotNull(rowsNow[0], MeantRead.turned(rowsNow[0]), old.ask.takeIf { firm && both == null }) + rowsNow.drop(1))
                else if (firm && both == null) offer(listOf(rowsNow[0], old.ask) + rowsNow.drop(1))
                else offer(rowsNow)
            }
        })

        // What the sentence does to the talk before it.
        val first = reads[0].meaning
        val live = before.last != null || before.offered.isNotEmpty()
        val cross = r.tone == "angry" && live && (first.door == "talk" || before.last?.let { MeantChoice.near(it.meaning, first) && it.slots == here.slots(first) } == true)
        val refusal = live && (r.act == "no" || cross || rows != null && nods && r.act != "stop")
        if (refusal) return give(sorry(before, null))
        if (live && first.card != MeantRead.FORGET) {
            // Rows still on show are about one man or one thing: "and this month?" is about him too.
            val from = if (before.last == null && before.offered.map { it.slots }.distinct().size == 1) before.copy(last = before.offered.first()) else before
            val step = MeantTalk.step(r.act, first, here.slots(first), if (r.act == "change") from else before, HudhudDialogue.placeSaid(heard)?.minus(1))
            val word = first.door == "talk"
            when {
                step is MeantTalk.Step.Ask && (r.act == "yes" || r.act == "pick") -> { talk(step.ask); return give(step.ask) }
                step is MeantTalk.Step.Ask -> return decided(null) { m -> if (m == first) step.ask else MeantTalk.changed(m, here.slots(m), from) ?: ask(m) }
                step is MeantTalk.Step.Sorry -> return give(sorry(before, step))
                step is MeantTalk.Step.Again && word -> return give(Hudhud.Ask.Voice(Hudhud.VoiceChange.AGAIN))
                step is MeantTalk.Step.Stop && word -> { leave(heard); return give(Hudhud.Ask.Chat(Hudhud.Talk.BYE)) }
                step is MeantTalk.Step.More && word -> return give(HudhudExplain.of(said.talk.told))
            }
        }

        // A sentence of its own.
        return decided(learnt?.invoke(r.vector), ::ask)
    }

    /**
     * Readings that come to the very same answer with these names are one, with both shares: a named man's account is told with the side it really
     * stands on, so "how much will I get from him" and "how much do I owe him" are no doubt to be asked about.
     */
    private fun oneAnswerOnce(reads: List<Meaning.Read>, here: MeantSaid, now: Long, book: MeantBook): List<Meaning.Read> {
        val kept = ArrayList<Pair<MeantRoute.Route?, Meaning.Read>>()
        for (r in reads) {
            val route = if (r.meaning.door == "do") null else MeantRoute.of(r.meaning, here.slots(r.meaning), now, book.customer)
            val at = if (route == null) -1 else kept.indexOfFirst { it.first == route }
            if (at < 0) kept += route to r else kept[at] = route to kept[at].second.let { it.copy(p = it.p + r.p) }
        }
        return kept.map { it.second }.sortedByDescending { it.p }
    }

    /** The share of the first reading with its likes. */
    private fun share(reads: List<Meaning.Read>): Float = reads.filter { it.meaning.door != "do" == (reads[0].meaning.door != "do") && MeantChoice.near(it.meaning, reads[0].meaning) }.map { it.p }.sum()

    /** One meaning of the model's against the rules' reading. */
    private fun settle(
        old: Hudhud.Ask, firm: Boolean, new: Hudhud.Ask.Meant, p: Float, here: MeantSaid, heard: String, now: Long, book: MeantBook,
        offer: (List<Hudhud.Ask>) -> Hudhud.Ask, talk: (Hudhud.Ask.Meant) -> Unit, reads: List<Meaning.Read>
    ): Hudhud.Ask {
        if (new.meaning.door == "do") {
            leave(heard)
            val other = reads.any { it.meaning.door == "do" && it.meaning.side != new.meaning.side && it.p >= MeantChoice.LEAST }
            // Not even a form is opened on a doubtful reading.
            return if (p < MeantRead.OVER_RULES) old else MeantRead.entry(old, new.meaning, other, new.slots, heard)
        }
        // Clearing what was learnt cannot be taken back: only where it is sure, or where the rules read it so too.
        if (new.meaning.card == MeantRead.FORGET) {
            leave(heard)
            return if (!firm || p >= MeantRead.OVER_RULES || old == Hudhud.Ask.About(Hudhud.AboutTopic.TEACHING)) new else old
        }
        if (firm) {
            if (MeantRead.opposed(old, new.meaning)) return offer(listOf(new, old))
            if (MeantRead.same(old, new, now, book.customer)) { talk(new); return old }
            if (MeantRead.narrower(old, new)) { leave(heard); return old }
        }
        if (p < MeantRead.SIDE_ALONE && MeantRead.alone(old, new)) return offer(listOfNotNull(new, MeantRead.turned(new), old.takeIf { firm }))
        if (firm && p < MeantRead.OVER_RULES) return offer(listOf(new, old))
        talk(new)
        return new
    }

    /** The short sorry with what else it could have been; with nothing left, the words to say it another way. What was refused never comes again in this talk. */
    private fun sorry(was: MeantTalk.Before, step: MeantTalk.Step.Sorry?): Hudhud.Ask {
        val s = step ?: MeantTalk.step("no", null, MeantSlots(), was) as? MeantTalk.Step.Sorry
        val next = s?.meanings.orEmpty().map { m -> Hudhud.Ask.Meant(m, words?.slots(m) ?: s!!.slots) }
        before = MeantTalk.after(was).copy(offered = next, others = was.others.filter { m -> next.none { it.meaning == m } })
        rows = next
        return Hudhud.Ask.DidYouMean(next, Hudhud.Unsure.MEANT_NEXT)
    }

    private fun picked(a: Hudhud.Ask) {
        val m = a as? Hudhud.Ask.Meant
        before = if (m == null) MeantTalk.Before(refused = before.refused) else MeantTalk.Before(m, others = before.others + before.offered.map { it.meaning }.filter { it != m.meaning }, refused = before.refused)
    }

    /**
     * A chip or a row tapped, [words] its own words. Where it is a row of the model's card, the place of the sentence it answers comes back with it: what
     * [MeantStore.learn] is given, for whoever may teach. Anything else tapped starts the talk from there.
     */
    @Synchronized
    fun tapped(ask: Hudhud.Ask, words: String): Pair<FloatArray, Hudhud.Ask.Meant>? {
        val row = (ask as? Hudhud.Ask.Meant)?.takeIf { it in rows }
        val place = vector
        if (row == null) {
            val m = ask as? Hudhud.Ask.Meant
            leave(words)
            if (m != null) before = MeantTalk.Before(last = m)
            return null
        }
        // The rows stay: the same card can be folded and another row of it tapped, which then takes the first one's place.
        picked(row)
        return if (place == null || row.meaning.door == "do") null else place to row
    }

    /** "None of these" under the model's rows: the rest of what it could have been, once; after that [Hudhud.Ask.Unknown], the card that asks for other words. */
    @Synchronized
    fun none(shown: Hudhud.Ask?): Hudhud.Ask {
        if (!meant(shown) || nextGiven) return Hudhud.Ask.Unknown
        nextGiven = true
        // A row that was opened and folded again is among those he says no to.
        val next = sorry(before.copy(offered = (before.offered + rows).distinct()), null) as Hudhud.Ask.DidYouMean
        return if (next.options.isEmpty()) Hudhud.Ask.Unknown else next
    }

    companion object {
        private const val OFFERED = 120
        /** What the rules make of a "no" or an "all right" that asks nothing. */
        private val NOD: Hudhud.Ask = Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)
    }
}
