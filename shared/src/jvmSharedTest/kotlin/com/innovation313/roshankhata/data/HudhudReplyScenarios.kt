package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import java.io.File

/**
 * The reply plan's scenarios (docs/reply-plan-design-15dec2026.md section 8; scripts/experiments/reply/scenarios.tsv, invented names
 * only), played as the phone's sheet and the computer's panel play a turn: the sentence read through [HudhudDialogue.read] in the
 * talk as it stands ([HudhudDialogue.current]), the card made of the reading (by a [Source]: [StandIn] here, the real
 * [AnswerBook] over a real book in HudhudReplyCardTest), "say it again" answered with the last real card as both screens do, the
 * Coordinator's outcome, [HudhudReply.signals], [HudhudReply.frame], what the screen draws ([HudhudReply.shown]) and the chips
 * ([HudhudReply.chips]), then the talk carried on by [HudhudReply.after]. Each turn is ALSO answered a second time without any
 * plan, and the card drawn under the plan is compared field by field with it ([sameCard]: R1, a hard zero).
 *
 * The file's checks (its header lists them): the dialogue's (ask, people, goods, facet, unsure, entry) and the plan's (plan, lead,
 * tail, lead-arg, speak, chips<=N, chip, chips=last+help, why, same, engine, not-echo, secret-spoken, miss, corrected).
 */
object HudhudReplyScenarios {

    /** One turn as the source sees it: who asks, in what language, and what the file says of the book and the screen. */
    data class Ctx(val lang: String?, val cashier: Boolean, val reverent: Boolean, val typed: Boolean, val callMe: String?, val noData: Boolean)

    /** Where a turn's card, chips and words come from. */
    interface Source {
        /** The card of [ask] ([AnswerBook.answer] on a platform). */
        fun card(ask: Hudhud.Ask, ctx: Ctx): AnswerCard
        /** The chips under it ([AnswerBook.chipsFor] on a platform). */
        fun chips(heard: String, ask: Hudhud.Ask, card: AnswerCard, ctx: Ctx): List<Hudhud.Ask>
        /** A word by its key, in the app's language ([AnswerEnv.getString]). */
        fun say(key: String, arg: String?, ctx: Ctx): String
        /** What the speech rule says of a card ([AnswerBook.speech]); null when it says nothing. */
        fun speech(card: AnswerCard, ctx: Ctx): String?
    }

    data class Played(
        val turn: HudhudDialogueScenarios.Turn, val ask: Hudhud.Ask, val card: AnswerCard, val plain: AnswerCard,
        val outcome: HudhudCoordinator.Outcome, val sig: HudhudReply.Signals, val frame: HudhudReply.Frame, val shown: HudhudReply.Shown,
        val chips: List<Hudhud.Ask>, val before: List<Hudhud.Ask>, val speech: String?, val state: HudhudDialogue.State,
        val failures: List<String>, val hardZero: List<String>
    ) {
        val ok get() = failures.isEmpty() && hardZero.isEmpty()
    }

    fun file(): File = listOf("../scripts/experiments/reply/scenarios.tsv", "scripts/experiments/reply/scenarios.tsv").map(::File).first { it.isFile }

    /** Plays one scenario's turns in one talk. [book] is the file's (ids from 1 for people, 100 for goods) or a real book's. */
    fun play(book: HudhudDialogueScenarios.Book, turns: List<HudhudDialogueScenarios.Turn>, source: Source): List<Played> {
        var s = HudhudDialogue.State()
        var now = 1_000_000L
        var who = HudhudDialogueScenarios.OWNER
        var lastReal: AnswerCard? = null
        var before: List<Hudhud.Ask> = emptyList()
        val out = ArrayList<Played>()
        for (t in turns) {
            var gap = 5_000L
            var lang: String? = null
            var reverent = false
            var typed = false
            var callMe: String? = null
            var noData = false
            for (c in t.ctx.split(' ').filter { it.isNotBlank() }) when {
                c.startsWith("+") && c.endsWith("m") -> gap = c.drop(1).dropLast(1).toLong() * 60_000L
                c.startsWith("+") && c.endsWith("s") -> gap = c.drop(1).dropLast(1).toLong() * 1_000L
                c == "who=owner" -> who = HudhudDialogueScenarios.OWNER
                c == "who=cashier" -> who = HudhudDialogueScenarios.CASHIER
                c.startsWith("lang=") -> lang = c.removePrefix("lang=")
                c == "reverent" -> reverent = true
                c == "typed" -> typed = true
                c.startsWith("call=") -> callMe = c.removePrefix("call=")
                c == "nodata" -> noData = true
                else -> error("line ${t.line}: unknown ctx '$c'")
            }
            val ctx = Ctx(lang, who == HudhudDialogueScenarios.CASHIER, reverent, typed, callMe, noData)
            now += gap
            val here = HudhudDialogue.current(s, 1L, who, now)
            val topics = lang?.let { HudhudRealPages.forApp(it) } ?: emptyList()
            val (heard, ask) = HudhudDialogue.read(listOf(t.said), book.people, topics, lang, book.goods, emptyList(), here)
            // "Phir se", "samajh nahi aya": the screens show the last real card again (HudhudSheet.lastReal, HudhudPane.lastReal).
            val again = (ask as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN
            val card = lastReal.takeIf { again } ?: source.card(ask, ctx)
            // The same turn answered a second time with no plan at all: what today's screens draw.
            val plain = lastReal.takeIf { again } ?: source.card(ask, ctx)
            val outcome = HudhudCoordinator.outcomeOf(ask, card, { source.say(it, null, ctx) }).outcome
            val sig = HudhudReply.signals(heard, ask, here, typed, lang)
            val frame = HudhudReply.frame(sig, ask, card, outcome, callMe, reports = !ctx.cashier, before = before)
            val shown = HudhudReply.shown(frame, card) { k, a -> source.say(k, a, ctx) }
            val own = source.chips(heard, ask, shown.card, ctx)
            val chips = HudhudReply.chips(frame, own, shown.card.options)
            val speech = HudhudReply.speech(frame, HudhudReply.spoken(shown.card, frame)?.let { source.speech(it, ctx) }) { k, a -> source.say(k, a, ctx) }
            val after = HudhudReply.after(here, ask, reverent || card.reverent, now, sig, frame)
            val (fails, zero) = score(book, t, ask, card, plain, frame, shown, chips, before, speech, sig, after, ctx, source)
            out += Played(t, ask, card, plain, outcome, sig, frame, shown, chips, before, speech, after, fails, zero)
            s = after
            if (card.voice == null && !frame.replaces) lastReal = card
            before = chips
        }
        return out
    }

    /**
     * R1: the two cards are the same field by field ([AnswerCard]'s every field read by Java's reflection, so a field added later is
     * compared too; its own spoken words compared by what they say). Empty: the same.
     */
    fun sameCard(a: AnswerCard, b: AnswerCard, env: AnswerEnv?): List<String> {
        val out = ArrayList<String>()
        for (f in AnswerCard::class.java.declaredFields) {
            if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
            f.isAccessible = true
            val x = f.get(a)
            val y = f.get(b)
            if (x is Function<*> || y is Function<*>) {
                @Suppress("UNCHECKED_CAST")
                fun said(v: Any?) = if (v == null) null else if (env == null) "<words>" else (v as (AnswerEnv) -> String)(env)
                if ((x == null) != (y == null) || said(x) != said(y)) out += "${f.name}: spoken words differ"
            } else if (x != y) out += "${f.name}: $x != $y"
        }
        return out
    }

    private fun score(
        book: HudhudDialogueScenarios.Book, t: HudhudDialogueScenarios.Turn, ask: Hudhud.Ask, card: AnswerCard, plain: AnswerCard,
        frame: HudhudReply.Frame, shown: HudhudReply.Shown, chips: List<Hudhud.Ask>, before: List<Hudhud.Ask>, speech: String?,
        sig: HudhudReply.Signals, after: HudhudDialogue.State, ctx: Ctx, source: Source
    ): Pair<List<String>, List<String>> {
        val inner = (ask as? Hudhud.Ask.Guessed)?.ask ?: ask
        val fails = ArrayList<String>()
        val zero = ArrayList<String>()
        // Every turn, whatever the file says: the card drawn is the book's card (GUIDE's own card stands for a miss shown again, BC-1170),
        // a draft, a refusal, an error, a faith card or a quiet card gets nothing added, and no plan line names a figure.
        if (!frame.replaces) sameCard(shown.card, plain, (source as? EnvSource)?.env).forEach { zero += "R1 card changed: $it" }
        else if (shown.card.figure != null || shown.card.rows.isNotEmpty() || shown.card.openWith != null) zero += "R1 the guide card holds a figure or rows"
        if (HudhudReply.clamped(ask, card, HudhudCoordinator.outcomeOf(ask, card, { source.say(it, null, ctx) }).outcome) && !frame.replaces &&
            (frame != HudhudReply.PLAIN)) zero += "R2 a clamped card got plan ${frame.plan}"
        for (line in listOfNotNull(shown.lead, shown.tail)) {
            if (line.any { it.isDigit() } && ctx.callMe?.any { it.isDigit() } != true) zero += "R3 a plan line holds a digit: $line"
            for (secret in card.secrets) if (secret.isNotBlank() && secret in line) zero += "R9 a plan line holds a secret"
        }
        for (secret in card.secrets) if (speech != null && secret.isNotBlank() && secret in speech) zero += "R9 a secret said: $secret"
        var entryChecked = false
        for (e in t.expect.split(' ').filter { it.isNotBlank() }) {
            val k = e.substringBefore('=')
            val v = e.substringAfter('=', "")
            when (k) {
                "ask" -> if (inner::class.simpleName != v) fails += "ask ${inner::class.simpleName} != $v"
                "people" -> names(HudhudDialogue.peopleOf(inner) ?: (inner as? Hudhud.Ask.DidYouMean)?.men?.takeIf { it.isNotEmpty() }, book)
                    .let { if (it != sorted(v)) fails += "people $it != $v" }
                "goods" -> names(HudhudDialogue.goodsOf(inner), book).let { if (it != sorted(v)) fails += "goods $it != $v" }
                "facet" -> ((inner as? Hudhud.Ask.Person)?.facet ?: (inner as? Hudhud.Ask.Goods)?.facet).toString().let { if (it != v) fails += "facet $it != $v" }
                "unsure" -> ((inner as? Hudhud.Ask.DidYouMean)?.unsure?.name ?: "none").let { if (it != v) fails += "unsure $it != $v" }
                "entry" -> {
                    entryChecked = true
                    val got = HudhudDialogueScenarios.drafts(ask).map { d -> "${d.amount.toLong()}:${if (d.isGiven) "GAVE" else "GOT"}:${names(d.ids, book)}" }
                    val want = if (v == "-") emptyList() else v.split(';')
                    if (got.sorted() != want.sorted()) zero += "entry $got != $want"
                }
                "plan" -> when (v) {
                    "-" -> if (frame != HudhudReply.PLAIN) fails += "plan ${frame.plan} != - (the engine's own path)"
                    else -> if (frame.plan.name != v) fails += "plan ${frame.plan} != $v"
                }
                "lead" -> (frame.lead?.key ?: "-").let { if (it != v) fails += "lead $it != $v" }
                "lead-arg" -> if (frame.lead?.arg != v) fails += "lead-arg ${frame.lead?.arg} != $v"
                "tail" -> if (v == "-") { if (frame.tails.isNotEmpty()) fails += "tails ${frame.tails.map { it.key }} != -" }
                    else if (frame.tails.none { it.key == v }) fails += "tail $v missing from ${frame.tails.map { it.key }}"
                "speak" -> if (frame.speak.name != v) fails += "speak ${frame.speak} != $v"
                "chips<" -> v.removePrefix("=").toInt().let { n -> if (chips.size > n) fails += "chips ${chips.size} > $n" }
                "chip" -> if (v == W.hudhud_reply_other_way) { if (!frame.otherWay || frame.tails.none { it.key == v }) fails += "no 'other way' row" }
                    else fails += "unknown chip $v"
                "chips" -> when (v) {
                    "last+help" -> (before + HudhudReply.HELP).distinct().let { want -> if (chips.take(want.size) != want) fails += "chips $chips do not start with the last choices and help $want" }
                    else -> fails += "unknown chips=$v"
                }
                "why" -> if ((frame.why != null) != (v == "y")) fails += "why chip ${frame.why} (want $v)"
                "same" -> {} // R1 is checked on every turn above
                "engine" -> {
                    val own = when (v) {
                        "FASTER" -> (inner as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.FASTER
                        "AGAIN" -> (inner as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN
                        "THANKS" -> inner is Hudhud.Ask.Chat
                        else -> false
                    }
                    if (!own) fails += "engine $v: read as ${HudhudDialogueScenarios.show(ask, book)}"
                }
                "not-echo" -> listOfNotNull(shown.lead, shown.tail, speech).forEach { line ->
                    if (line.lowercase().split(Regex("\\W+")).contains(v.lowercase())) zero += "the word '$v' said back: $line"
                }
                "secret-spoken" -> if (v == "n" && card.secrets.isEmpty()) fails += "secret-spoken=n on a card with no secret"
                "miss" -> if ((after.misses > 0) != (v == "y")) fails += "miss: misses after the turn ${after.misses}"
                "corrected" -> if (sig.correction != (v == "y")) fails += "corrected ${sig.correction} != $v"
                else -> error("line ${t.line}: unknown check '$k'")
            }
        }
        if (!entryChecked && HudhudDialogueScenarios.drafts(ask).isNotEmpty() && frame != HudhudReply.PLAIN) zero += "a draft got plan ${frame.plan}"
        return fails to zero
    }

    private fun names(ids: Collection<Long>?, book: HudhudDialogueScenarios.Book): String =
        ids.orEmpty().distinct().map { id -> (book.people + book.goods).firstOrNull { it.id == id }?.name?.replace(' ', '_') ?: "#$id" }
            .sorted().joinToString(",").ifEmpty { "-" }

    private fun sorted(v: String): String = if (v == "-") "-" else v.split(',').map { it.trim() }.sorted().joinToString(",")

    /** A source with a real [AnswerEnv] behind it, so R1 compares a card's own spoken words by what they say. */
    interface EnvSource : Source { val env: AnswerEnv }

    /**
     * The harness's cards (no book, no Room here): each reading answered with a card of the shape [AnswerBook] gives it — a draft's
     * form, a refusal's or no-record's own word, a guess's "taken as" (quiet), a choice of names (quiet), a phone number held as a
     * secret, a matter of faith (reverent), else a heading, a figure, two lines, two rows and its page. Its words are the keys
     * themselves (the Coordinator reads a word by its key). Enough to decide every plan and clamp; the real cards are
     * HudhudReplyCardTest's (CI).
     */
    object StandIn : Source {
        override fun card(ask: Hudhud.Ask, ctx: Ctx): AnswerCard {
            val inner = (ask as? Hudhud.Ask.Guessed)?.ask ?: ask
            val owner = HudhudDialogue.peopleOf(inner)?.firstOrNull()
            val base = when {
                inner is Hudhud.Ask.Voice -> AnswerCard(AnswerCard.Mood.CALM, lines = listOf(W.hudhud_name), voice = inner.change, ask = ask)
                inner is Hudhud.Ask.Chat || inner == Hudhud.Ask.Salaam || inner == Hudhud.Ask.Hello ->
                    AnswerCard(AnswerCard.Mood.GOOD, lines = listOf(W.hudhud_chat_thanks), ask = ask)
                inner == Hudhud.Ask.Unknown -> AnswerCard(AnswerCard.Mood.CALM, lines = listOf(W.hudhud_unknown), ask = ask)
                inner is Hudhud.Ask.Entry || inner is Hudhud.Ask.Entries -> AnswerCard(
                    AnswerCard.Mood.CALM, label = "draft", figure = "Rs 500", money = true, openParty = owner,
                    openWith = OpenWith.EntryForm(500.0, true), ask = ask
                )
                inner is Hudhud.Ask.DidYouMean -> AnswerCard(
                    AnswerCard.Mood.CALM, label = "which", rows = inner.men.map { AnswerCard.Row(it, "man $it", "", null, ask = inner.options.firstOrNull()) },
                    options = inner.options, quiet = true, choice = true, ask = ask
                )
                ctx.cashier && reportsOnly(inner) -> AnswerCard(AnswerCard.Mood.CALM, label = "figure", lines = listOf(W.hudhud_owner_only), ask = ask)
                ctx.noData -> AnswerCard(AnswerCard.Mood.CALM, label = "sales", lines = listOf(W.hudhud_top_goods_none), ask = ask)
                inner is Hudhud.Ask.Person && inner.facet == Hudhud.Facet.PHONE -> AnswerCard(
                    AnswerCard.Mood.CALM, label = "phone", figure = PHONE, secrets = listOf(PHONE), openParty = owner, ask = ask
                )
                inner is Hudhud.Ask.About -> AnswerCard(AnswerCard.Mood.CALM, lines = listOf("story"), reverent = true, ask = ask)
                else -> AnswerCard(
                    AnswerCard.Mood.CALM, label = "label", figure = "Rs 1,000", money = true, lines = listOf("line one", "line two"),
                    rows = listOf(AnswerCard.Row(1L, "row one", "Rs 10", null), AnswerCard.Row(2L, "row two", "Rs 20", null)),
                    open = if (owner == null) ScreenId.KHATA else null, openParty = owner, ask = ask
                )
            }
            val guessed = if (ask is Hudhud.Ask.Guessed) base.copy(tookAs = "taken as", quiet = true) else base
            return if (ctx.reverent) guessed.copy(reverent = true) else guessed
        }

        private fun reportsOnly(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Figure || a is Hudhud.Ask.Period || a is Hudhud.Ask.Collected ||
            a is Hudhud.Ask.Why || a is Hudhud.Ask.Trend || a == Hudhud.Ask.Drawer

        /** The card's own options, then five more questions (what [AnswerBook.next] would offer), so a cap can be seen. */
        override fun chips(heard: String, ask: Hudhud.Ask, card: AnswerCard, ctx: Ctx): List<Hudhud.Ask> =
            card.options + listOf(VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH, VoiceQuestion.Kind.TO_GET,
                VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.NOT_PAID).map { Hudhud.Ask.Figure(it) }

        override fun say(key: String, arg: String?, ctx: Ctx): String = if (arg == null) key else "$key[$arg]"

        /** The card's parts as the speech rule joins them, the secrets masked (AnswerBook.speechOf's rule, in short). */
        override fun speech(card: AnswerCard, ctx: Ctx): String? {
            if (card.quiet) return null
            fun masked(t: String) = card.secrets.fold(t) { acc, s -> acc.replace(s, "on screen") }
            return (listOfNotNull(card.label, card.figure) + card.lines + card.rows.map { it.name + " " + it.figure })
                .joinToString(". ") { masked(it) }.takeIf { it.isNotBlank() }
        }

        /** An invented number (lesson 80). */
        const val PHONE = "0300 0000007"
    }
}
