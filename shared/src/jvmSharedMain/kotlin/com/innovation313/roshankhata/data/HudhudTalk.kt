package com.innovation313.roshankhata.data

/**
 * What a talk is about, kept part by part (23 Dec 2026, BC-3000 to BC-3009).
 *
 * Until now the talk was one field, [HudhudDialogue.State.about]: the last whole reading that carries. Whatever was answered
 * last took the place — an entry that asked "which customer?", a total, a count — and the man or the product spoken of two
 * sentences ago was gone: after "Naveed ka hisaab", "us ne 500 diye" (asked back, as it must be) and then "to ab total?" the
 * answer was the whole shop's money to collect. A fact understood with nobody named ("aakhri paise kab aaye") asked "whose?"
 * though the talk had one man; "kitne pare" after a product counted the customers.
 *
 * The [Frame] holds the parts apart: the one man, the one product, the last question of the whole shop with its days (and the
 * one before it over other days, for "which was better" and "both"), and the list last shown. One place decides what a new
 * turn takes from them ([settle]) and one place writes them ([noted]).
 *
 * The rules:
 *  - a sentence that names its own man or product takes nothing ([settle] reads it once more with no talk behind it);
 *  - a sentence of the whole shop (a word of sales, cash, stock, staff, "sab", "kul") takes no man and no product: a new subject;
 *  - a question of the whole shop, once answered, clears the man and the product (the contract's S7, docs/turnframe-state-contract.md:
 *    "uska number" after "aaj ki sale" asks whose, never the man before it). Only an answer he was sure of clears them: a guess
 *    ("Samjha: ...") is not a change of subject, and an entry, a question back, small talk and a help page never were;
 *  - a pronoun ("us ne", "unhe", "iska", "his") or a sentence with no subject at all ("kab diye the", "total?", "hai kitni") means
 *    the one the frame holds: the man or the product spoken of last;
 *  - the man or product is put where the pronoun stood and the sentence is read again by the reader itself: taken only when
 *    that reading is of him alone and only reads;
 *  - never the shop's total for one man: with a man in the talk, a total read from a sentence with no subject is his balance
 *    when the words point at him, else the two are offered ([Hudhud.Ask.DidYouMean]) — asking is better than a wrong figure;
 *  - an entry never takes its man from the talk (D7 and the owner's open decision): "us ne 3000 diye" asks who, as before;
 *    the man stays in the frame, so the question after it is still his;
 *  - what ends the talk ends the frame: another book, another person or other permissions, ten quiet minutes, a greeting or a
 *    goodbye ([HudhudDialogue.current], [HudhudDialogue.after]). Nothing here reads the book: who may see what is decided where
 *    the answer is made, as for a sentence typed whole.
 */
object HudhudTalk {

    /**
     * The parts of the talk. [turn] counts the questions answered (an entry, a question back, small talk, a detour and a guess at a
     * question of the shop do not count). [person] and [product]: the one last spoken of, and at which turn; both are cleared by a
     * question of the whole shop ([wasMan] keeps the man it cleared for the one turn after, only so that a guessed total is not
     * given in his place without asking).
     * [measure]: the last question of the whole shop; [earlier]: the same question over other days asked just before it.
     * [list]: what a tap on each row of the last card would ask, in the card's order.
     */
    data class Frame(
        val person: Long? = null, val personAt: Int = 0,
        /** The man asked of in the question just before [person]'s: the other of "dono ka" (both). */
        val other: Long? = null,
        val product: Long? = null, val productAt: Int = 0,
        val measure: Hudhud.Ask? = null, val earlier: Hudhud.Ask? = null, val measureAt: Int = 0,
        /** [earlier] and [measure] were just shown side by side (a comparison, "both"): a new measure is shown for both too. */
        val sideBySide: Boolean = false,
        val list: List<Hudhud.Ask> = emptyList(), val listAt: Int = 0,
        val turn: Int = 0,
        val wasMan: Long? = null
    ) {
        /** The man a turn may take: the newer of man and product. [personOnly]: the words can only mean a man ("us ne"). */
        fun man(personOnly: Boolean = false): Long? = person?.takeIf { personOnly || product == null || personAt >= productAt }
        /** The product a turn may take: newer than the man. */
        fun item(): Long? = product?.takeIf { person == null || productAt > personAt }
        /** The shop's question the very last answer was, with its days. */
        fun fresh(): Hudhud.Ask? = measure?.takeIf { measureAt == turn }
    }

    /** The frame after [taken] (a guess already unwrapped; [guessed] says it was one) was answered. */
    fun noted(f: Frame, taken: Hudhud.Ask, guessed: Boolean = false): Frame {
        val a = (taken as? Hudhud.Ask.Now)?.ask ?: taken
        if (a is Hudhud.Ask.Entry || a is Hudhud.Ask.Entries) {
            // An entry that names one man makes him the talk's man; one that asked "who?" changes nothing.
            val one = (a as? Hudhud.Ask.Entry)?.ids?.distinct()?.singleOrNull() ?: return f
            return f.copy(person = one, personAt = f.turn)
        }
        if (a is Hudhud.Ask.DidYouMean || a is Hudhud.Ask.NeedName || a is Hudhud.Ask.NeedGoods || a is Hudhud.Ask.SpanLimit) return f
        val people = peopleOf(a)
        val things = goodsOf(a)
        // A choice of men or of products is a question back: the frame waits for its answer.
        if ((people?.size ?: 0) > 1 || (things?.size ?: 0) > 1) return f
        val t = f.turn + 1
        if (people != null || things != null) {
            // A man picked out of the list shown: the list stays, for "and the second one".
            val picked = people != null && f.listAt == f.turn && f.list.any { (it as? Hudhud.Ask.Parties)?.ids == people }
            return f.copy(
                list = if (picked) f.list else emptyList(), listAt = if (picked) t else f.listAt,
                person = people?.single() ?: f.person, personAt = if (people != null) t else f.personAt,
                other = if (people == null) f.other else f.person?.takeIf { it != people.single() && f.personAt == f.turn },
                // A man and a product in one question ("what did Tahir take of DAP"): the man is the newer.
                product = things?.single() ?: f.product, productAt = if (things != null) (if (people != null) t - 1 else t) else f.productAt,
                turn = t, wasMan = null
            )
        }
        // A guess at a question of the shop is no change of subject: the man and the product stay, and it is no ground for days.
        if (guessed) return f
        // Two spans shown side by side ("which was better", "both days"): the pair stays the talk's days.
        val two = (a as? Hudhud.Ask.Compare)?.let { it.first to it.second } ?: (a as? Hudhud.Ask.Both)?.let { it.first to it.second }
        if (two != null && measureKey(two.first) != null && measureKey(two.first) == measureKey(two.second)) {
            return shop(f, t).copy(measure = two.second, earlier = two.first, sideBySide = true, measureAt = t)
        }
        if (measureKey(a) != null) {
            val pair = f.fresh()?.takeIf { measureKey(it) == measureKey(a) && span(it) != span(a) && span(it) != null }
            return shop(f, t).copy(measure = a, earlier = pair, sideBySide = false, measureAt = t)
        }
        return shop(f, t)
    }

    /** [f] after a question of the whole shop: the man and the product are cleared (S7). */
    private fun shop(f: Frame, t: Int): Frame = f.copy(person = null, other = null, product = null, wasMan = f.man(), turn = t, list = emptyList())

    /**
     * What a tap on each row of [card] would ask, when [asked] showed a list of its own (who has not paid, who owes most, the
     * plans): what "pehla wala", "doosre number par", "the third one" point into. Empty for a choice he asked back (the talk's
     * own question, answered by [HudhudDialogue]) and for the recent customers under a "whose?".
     */
    fun listed(asked: Hudhud.Ask, card: AnswerCard): List<Hudhud.Ask> {
        val a = bare(asked)
        if (a is Hudhud.Ask.DidYouMean || a is Hudhud.Ask.NeedName || a is Hudhud.Ask.NeedGoods || a is Hudhud.Ask.Entry ||
            a is Hudhud.Ask.Entries || a is Hudhud.Ask.SpanLimit || a == Hudhud.Ask.Unknown) return emptyList()
        if ((peopleOf(a)?.size ?: 0) > 1 || (goodsOf(a)?.size ?: 0) > 1 || card.rows.size < 2) return emptyList()
        val rows = card.rows.take(LIST_MAX).map { r -> r.ask ?: r.partyId.takeIf { it > 0L && r.amount == null }?.let { Hudhud.Ask.Parties(listOf(it)) } }
        return if (rows.any { it == null || !HudhudDialogue.safe(it) }) emptyList() else rows.filterNotNull()
    }

    /** [s] with the list of the card just shown ([listed]); none: as it is. */
    fun withList(s: HudhudDialogue.State, list: List<Hudhud.Ask>): HudhudDialogue.State =
        if (list.isEmpty()) s else s.copy(frame = s.frame.copy(list = list, listAt = s.frame.turn))

    /**
     * What a sentence read on its own carries on from: [HudhudDialogue.State.about], except when that holds nobody and nothing (an
     * entry that asked "who?", or nothing yet) while the frame has a man or a product in reach — then him, so "uska number?",
     * "number?", "aur Bashir ka?" after "us ne 500 diye" are read as after his balance.
     */
    fun carried(s: HudhudDialogue.State): Hudhud.Ask? {
        val about = s.about
        val empty = about == null || ((about is Hudhud.Ask.Entry || about is Hudhud.Ask.Entries) && peopleOf(about) == null)
        if (!empty) return about
        s.frame.man()?.let { return Hudhud.Ask.Parties(listOf(it)) }
        s.frame.item()?.let { return Hudhud.Ask.Goods(listOf(it), Hudhud.GoodsFacet.OVERVIEW) }
        return about
    }

    /**
     * The reading of [heard] inside the talk [s], given [plain] (the sentence read on its own, carried on from the talk as before):
     * null to keep [plain]. See the rules at the top.
     */
    fun settle(
        heard: String, plain: Hudhud.Ask, s: HudhudDialogue.State, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>,
        language: String?, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>
    ): Hudhud.Ask? {
        val f = s.frame
        if (f.person == null && f.product == null && f.measure == null && f.list.isEmpty()) return null
        if (writes(plain)) return null
        val inner = bare(plain)
        val ws = words(heard)
        if (ws.isEmpty() || ws.size > LONGEST) return null
        if (HudhudCourtesy.read(ws) != null) return null
        // The sentence's own man, product or worker: it takes nothing from the talk.
        val alone = bare(Hudhud.understand(heard, names, topics, language, goods, null, staff))
        if (peopleOf(alone) != null || goodsOf(alone) != null || writes(alone)) return null
        if (staff.any { n -> words(n.name).any { it in ws } }) return null
        val unknownName = (inner as? Hudhud.Ask.NeedName)?.heard != null || (alone as? Hudhud.Ask.NeedName)?.heard != null

        val p = pointed(ws)
        val shop = !p.person && shopWide(ws, language)

        // 1. A place in the list just shown.
        if (!unknownName) fromList(ws, f, names, topics, language, goods, staff)?.let { return it }

        // 2. The days of the talk, for a new question of the shop that names none; "which was better"; "both".
        if (p.at.isEmpty()) days(heard, ws, inner, f)?.let { return it }
        ranked(ws, inner, f)?.let { return it }
        if (shop || unknownName) return null
        // "Dono ka": the two men asked of one after the other, each by his own balance.
        if (ws.any { it in NOT_ONE } && ws.size <= 5 && !p.thing) {
            val a = f.other; val b = f.man()
            if (a != null && b != null && a != b) return Hudhud.Ask.Both(Hudhud.Ask.Parties(listOf(a)), Hudhud.Ask.Parties(listOf(b)))
        }
        // Two of them ("dono ka"), a sum said ("pandrah hazar de diye": an entry's words, never a question), or a name the book
        // does not hold standing where a name stands ("Zaid Traders ka kitna"): nothing is taken from the talk.
        val mind = HudhudMind.read(ws, language)
        if (ws.any { it in NOT_ONE } || ws.any { w -> w.any { it.isDigit() } || w in SCALE || (w !in GIVE_OR_ONE && VoiceEntry.countWord(w) != null) }) return null
        if (ws.indices.any { i -> i > 0 && ws[i] in GENITIVE && i - 1 !in p.at.keys && ws[i - 1] !in KNOWN_BEFORE_CASE && mind.at(i - 1).isEmpty() }) return null
        // With no pronoun, only a sentence that asks: a question word, a word of a fact, "total", "baqi".
        val asksOfMan = ws.indices.any { i -> ws[i] in RELATIVE_ASK || mind.at(i).any { it in ASKING } } && ws.indices.none { i -> mind.at(i).any { it in OF_GOODS } }
        val asksOfItem = ws.indices.any { i -> ws[i] in RELATIVE_ASK || mind.at(i).any { it in ASKING_ITEM } }

        val data = lazy { Hudhud.kindOf(heard, names, goods, staff)?.data == true }
        val weak = plain is Hudhud.Ask.Guessed || inner == Hudhud.Ask.Unknown || inner is Hudhud.Ask.NeedName || inner is Hudhud.Ask.NeedGoods ||
            (inner is Hudhud.Ask.DidYouMean && inner.unsure == null)
        val pointing = p.at.isNotEmpty()
        // Small talk stays small talk; a guess at it ("... usay ya bas" taken for a goodbye) is as weak as any guess.
        val talk = (inner is Hudhud.Ask.Chat || inner is Hudhud.Ask.Salaam || inner is Hudhud.Ask.Hello) && plain !is Hudhud.Ask.Guessed
        // "Balance", "hisaab", "total", "baqi" with no subject: the account on the table, whatever page the words were given.
        // Only a short one: "hisaab to nahi jayega na" is a sentence of its own about the book.
        val account = ws.count { it !in LEAD && it !in GENITIVE } <= 3 && ws.indices.any { i -> ws[i] in RELATIVE_ASK || HudhudMind.C.ACCOUNT in mind.at(i) }

        // Never the shop's total as a guess while a man was spoken of one question ago (unless the talk has moved to the totals):
        // the two are offered.
        if (plain is Hudhud.Ask.Guessed && owed(inner) && f.person == null && f.fresh()?.let { owed(bare(it)) } != true) {
            f.wasMan?.let { return Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Parties(listOf(it)), inner)) }
        }

        // 3. The man of the talk.
        val man = f.man(p.person)
        val name = man?.let { id -> names.firstOrNull { it.id == id }?.name }
        if (man != null && name != null && !p.thing) {
            val him = listOf(man)
            if (peopleOf(inner) == him) return null
            // A fact understood with nobody named: his.
            if (inner is Hudhud.Ask.NeedName) return inner.facet?.let { Hudhud.Ask.Person(him, it) } ?: Hudhud.Ask.Parties(him)
            val soft = weak || shopFigure(inner) || account && detour(inner)
            if ((pointing || soft && asksOfMan) && !talk && (pointing || data.value || account)) {
                for (text in rewrites(ws, p, name, person = true)) {
                    val again = Hudhud.understand(text, names, topics, language, goods, Hudhud.Ask.Parties(him), staff)
                    val got = bare(again)
                    if (HudhudDialogue.safe(again) && got !is Hudhud.Ask.DidYouMean && peopleOf(got) == him && goodsOf(got) == null) {
                        // His balance for words that were no question of data is a guess of the name alone: not taken.
                        if (got is Hudhud.Ask.Parties && (!soft || !data.value && !owed(inner) && !account)) continue
                        return again
                    }
                }
            }
            // Never the shop's total for one man.
            if (owed(inner)) {
                return if (pointing || ws.any { it in RELATIVE }) Hudhud.Ask.Guessed(Hudhud.Ask.Parties(him))
                else Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Parties(him), inner))
            }
            return null
        }

        // 4. The product of the talk.
        val item = f.item()
        val thing = item?.let { id -> goods.firstOrNull { it.id == id }?.name }
        if (item != null && thing != null && !p.person) {
            val it0 = listOf(item)
            if (goodsOf(inner) == it0 && (inner as? Hudhud.Ask.Goods)?.facet != Hudhud.GoodsFacet.OVERVIEW) return null
            if (inner is Hudhud.Ask.NeedGoods) return Hudhud.Ask.Goods(it0, inner.facet)
            val soft = weak || shopFigure(inner) || goodsOf(inner) == it0
            if ((pointing || soft && asksOfItem) && !talk && (pointing || data.value)) {
                for (text in rewrites(ws, p, thing, person = false)) {
                    val again = Hudhud.understand(text, names, topics, language, goods, Hudhud.Ask.Goods(it0, Hudhud.GoodsFacet.OVERVIEW), staff)
                    val got = bare(again)
                    if (HudhudDialogue.safe(again) && got !is Hudhud.Ask.DidYouMean && goodsOf(got) == it0 && peopleOf(got) == null) {
                        // Everything about it at once, for words that asked one thing the reader did not place: not an answer to them.
                        if ((got as? Hudhud.Ask.Goods)?.facet == Hudhud.GoodsFacet.OVERVIEW && (goodsOf(inner) != it0 && !soft)) continue
                        if (got == inner) return null
                        return again
                    }
                }
            }
        }
        return null
    }

    private fun detour(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Help || a is Hudhud.Ask.About || a == Hudhud.Ask.Abilities

    /**
     * "Top 3", "sab se bara", "top wala kaun" right after the shop's money to collect or to pay: the ranking of that side. To collect:
     * who owes most. To pay: the book has no ranking of suppliers owed, so the total to pay again — never the customers who owe
     * the shop, which is the other side's list.
     */
    private fun ranked(ws: List<String>, inner: Hudhud.Ask, f: Frame): Hudhud.Ask? {
        val m = f.fresh() as? Hudhud.Ask.Figure ?: return null
        if (!owed(m) || ws.size > 6 || ws.any { it in MEASURE_WORDS || it in SIDE_WORDS }) return null
        if (ws.none { it in TOP_WORDS }) return null
        val give = m.kind == VoiceQuestion.Kind.TO_GIVE
        return if (give) m.takeIf { inner != m } else Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST).takeIf { inner != it }
    }

    /**
     * The one of [men] (the men of a choice he asked back) that [said] names, by a word of his name in any script ("बट वाला", "بٹ" for
     * Imran Butt among the Imrans): the book's names are kept in Latin letters, and the answer to "which one?" is one short word. Only
     * among the men offered, and only when exactly one of them holds every word said.
     */
    fun amongOffered(said: List<String>, men: List<Long>, names: List<Hudhud.Name>): Long? {
        val content = said.filter { it !in ONE && it !in GENITIVE && it !in LEAD }
        if (content.isEmpty() || content.size > 3) return null
        val hit = men.distinct().filter { id ->
            val parts = names.firstOrNull { it.id == id }?.let { words(it.name) } ?: return@filter false
            content.all { w -> parts.any { n -> sameWord(w, n) } }
        }
        return hit.singleOrNull()
    }

    private fun sameWord(w: String, n: String): Boolean {
        if (w == n) return true
        if (w.any { it in '\u0600'..'\u06FF' }) {
            if (HudhudNameBridge.meets(w, n)) return true
            val a = HudhudNameBridge.arabicLetters(w); val l = HudhudNameBridge.latinLetters(n)
            return a.length == 2 && HudhudNameBridge.meetsTwoLetters(a, l)
        }
        if (w.any { it in '\u0900'..'\u09FF' }) {
            val a = skeleton(HudhudNameBridge.indicLatin(w)); val b = skeleton(n)
            return a.length >= 2 && a == b
        }
        return false
    }

    /** A Latin spelling without its vowels, doubled letters as one: "butt" and "bat" are both "bt". */
    private fun skeleton(s: String): String {
        val sb = StringBuilder()
        for (c in s.lowercase()) if (c in 'a'..'z' && c !in "aeiou" && (sb.isEmpty() || sb.last() != c)) sb.append(c)
        return sb.toString()
    }

    // ---- the list

    /** The row of the list just shown that [heard] points at ("doosre number par kaun", "pehle wale ka number"); null: not such a turn. */
    internal fun pointedInList(
        heard: String, s: HudhudDialogue.State, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>
    ): Hudhud.Ask? = fromList(words(heard), s.frame, names, topics, language, goods, staff)

    private fun fromList(
        ws: List<String>, f: Frame, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>
    ): Hudhud.Ask? {
        if (f.list.size < 2 || f.listAt != f.turn) return null
        var place: Int? = null
        var at = -1
        for ((i, w) in ws.withIndex()) {
            val n = ORDINAL[w] ?: (if (w in TOP && ws.getOrNull(i + 1) in ONE) 1 else null) ?: (if (w in BOTTOM && ws.getOrNull(i + 1) in ONE) f.list.size else null)
            if (n != null) { if (place != null) return null; place = n; at = i }
        }
        val n = place ?: return null
        val pick = f.list.getOrNull(n - 1) ?: return null
        // "Doosre number par": the "number" beside the place is the place's own word, never a phone.
        val drop = HashSet<Int>().apply { add(at); if (ws.getOrNull(at + 1) in PLACE_WORDS) { add(at + 1); if (ws.getOrNull(at + 2) in ON) add(at + 2) } }
        val rest = ws.filterIndexed { i, w -> i !in drop && w !in ONE && w !in LIST_LITTLE }
        if (rest.isEmpty()) return pick
        // "Doosra Zahid": the other man of that name, not a place in the list.
        if (rest.any { w -> names.any { n -> w in words(n.name) } }) return null
        val man = (pick as? Hudhud.Ask.Parties)?.ids?.singleOrNull() ?: return pick
        val name = names.firstOrNull { it.id == man }?.name ?: return pick
        val again = Hudhud.understand("$name ${caseOf(ws, 0)} ${rest.joinToString(" ")}", names, topics, language, goods, pick, staff)
        return if (HudhudDialogue.safe(again) && peopleOf(bare(again)) == listOf(man)) again else pick
    }

    // ---- the days

    private fun days(heard: String, ws: List<String>, inner: Hudhud.Ask, f: Frame): Hudhud.Ask? {
        val m = f.fresh() ?: return null
        val content = ws.filter { it !in LIST_LITTLE && it !in LEAD }
        // Urdu's "کل" said alone is yesterday after a question over days (alone, it is also "total").
        if (content.size == 1 && content[0] == KAL_UR && span(m) != null) return over(m, VoiceQuestion.Window.YESTERDAY)
        // The same word inside a sentence that names no other day, after a question over days: that question's "yesterday".
        if (KAL_UR in content && span(m) != null && span(inner) == null && VoiceQuestion.windowOf(heard) == null &&
            measureKey(inner) in SPANNED) over(inner, VoiceQuestion.Window.YESTERDAY)?.let { return it }
        val older = f.earlier
        if (older != null && content.size <= 5 && content.any { it in WHICH } && content.any { it in MORE_LESS } &&
            content.none { it in MEASURE_WORDS }) compared(older, m)?.let { return it }
        if (VoiceQuestion.windowOf(heard) != null || VoiceQuestion.datedOf(heard) != null || content.size > 4) return null
        val key = measureKey(inner) ?: return null
        if (key == measureKey(m) || key !in SPANNED || measureKey(m) !in SPANNED) return null
        val w = span(m) ?: return null
        val now = over(inner, w) ?: return null
        // Both spans only where both are on the table: just compared, or the words ask for both ("kis mein zyada", "dono").
        if (older != null) {
            val was = span(older)?.let { w0 -> over(inner, w0) }
            // "Kis mein zyada tha": the two compared, with the difference said. Just compared, or "dono": the two side by side.
            val asked = content.any { it in WHICH } && content.any { it in MORE_LESS }
            if (was != null && asked) compared(was, now)?.let { return it }
            if (was != null && (asked || f.sideBySide || content.any { it in NOT_ONE })) return Hudhud.Ask.Both(was, now)
        }
        return if (now == inner) null else now
    }

    /** The days of a question: [Hudhud.spanOf], and the day or month a plain figure carries in its kind. */
    private fun span(a: Hudhud.Ask): VoiceQuestion.Window? = Hudhud.spanOf(a) ?: when ((bare(a) as? Hudhud.Ask.Figure)?.kind) {
        VoiceQuestion.Kind.SALES_TODAY -> VoiceQuestion.Window.TODAY
        VoiceQuestion.Kind.SALES_MONTH, VoiceQuestion.Kind.PROFIT_MONTH -> VoiceQuestion.Window.THIS_MONTH
        else -> null
    }

    /** The comparison card of two spans, which the book makes for sales and profit over a span only; null: not such a pair. */
    private fun compared(a: Hudhud.Ask, b: Hudhud.Ask): Hudhud.Ask? {
        fun period(x: Hudhud.Ask): Hudhud.Ask.Period? = (bare(x) as? Hudhud.Ask.Period) ?: when (measureKey(x)) {
            "SALES" -> span(x)?.let { Hudhud.Ask.Period(Hudhud.Measure.SALES, it) }
            "PROFIT" -> span(x)?.let { Hudhud.Ask.Period(Hudhud.Measure.PROFIT, it) }
            else -> null
        }
        return Hudhud.Ask.Compare(period(a) ?: return null, period(b) ?: return null)
    }

    /** [a], a question of the shop, over [w]. */
    private fun over(a: Hudhud.Ask, w: VoiceQuestion.Window): Hudhud.Ask? = when (a) {
        is Hudhud.Ask.Figure, is Hudhud.Ask.Period -> when (measureKey(a)) {
            "SALES" -> when (w) {
                VoiceQuestion.Window.TODAY -> Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
                VoiceQuestion.Window.THIS_MONTH -> Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH)
                else -> Hudhud.Ask.Period(Hudhud.Measure.SALES, w)
            }
            "PROFIT" -> if (w == VoiceQuestion.Window.THIS_MONTH) Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH) else Hudhud.Ask.Period(Hudhud.Measure.PROFIT, w)
            else -> null
        }
        is Hudhud.Ask.Collected -> Hudhud.Ask.Collected(w)
        is Hudhud.Ask.Cashbook -> a.copy(window = w)
        is Hudhud.Ask.Count -> a.copy(window = w)
        is Hudhud.Ask.Returns -> Hudhud.Ask.Returns(w)
        is Hudhud.Ask.TopGoods -> Hudhud.Ask.TopGoods(w)
        else -> null
    }

    /** What a question of the whole shop measures; null: not one the frame keeps. */
    private fun measureKey(a: Hudhud.Ask): String? = when (a) {
        is Hudhud.Ask.Figure -> when (a.kind) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> "SALES"
            VoiceQuestion.Kind.PROFIT_MONTH -> "PROFIT"
            else -> a.kind.name
        }
        is Hudhud.Ask.Period -> a.measure.name
        is Hudhud.Ask.Collected -> "COLLECTED"
        is Hudhud.Ask.Cashbook -> "CASHBOOK"
        is Hudhud.Ask.Count -> "COUNT_" + a.thing.name
        is Hudhud.Ask.Returns -> "RETURNS"
        is Hudhud.Ask.TopGoods -> "TOP_GOODS"
        is Hudhud.Ask.Drawer -> "DRAWER"
        is Hudhud.Ask.Trend -> "TREND"
        is Hudhud.Ask.Guessed -> measureKey(a.ask)
        is Hudhud.Ask.Now -> measureKey(a.ask)
        else -> null
    }

    private val SPANNED = setOf("SALES", "PROFIT", "COLLECTED", "CASHBOOK", "RETURNS", "TOP_GOODS")

    // ---- the words

    /** Where a sentence points back: the words to replace ([at], each with the case word that stays), and what they can mean. */
    private class Pointed(val at: Map<Int, String?>, val skip: Set<Int>, val person: Boolean, val thing: Boolean)

    /**
     * The words of [ws] that stand for the one spoken of. "Us", "is", "un", "in" count only before a case word, and never before a
     * word of time ("is mahine", "us ke baad"); English's only in a sentence with no word of Urdu ("kitne gahak he" is "hai").
     */
    private fun pointed(ws: List<String>): Pointed {
        val at = HashMap<Int, String?>()
        val skip = HashSet<Int>()
        var person = false
        var thing = false
        val english = ws.none { it in URDU_MARK }
        var i = 0
        while (i < ws.size) {
            val w = ws[i]
            val next = ws.getOrNull(i + 1)
            val fused = FUSED[w]
            when {
                fused != null && next !in TIME_AFTER -> { at[i] = fused.first; if (fused.second) person = true }
                w in STEM && next != null && next in CASE && ws.getOrNull(i + 2) !in TIME_AFTER -> {
                    at[i] = next; skip += i + 1
                    if (next in PERSON_CASE) person = true
                    if (next in IN_CASE) thing = true
                    i++
                }
                w in LONE && (i == 0 || i == ws.size - 1 || next in CASE) -> at[i] = null
                english && w in EN_PERSON -> { at[i] = if (w in EN_POSSESSIVE) "'s" else null; person = true }
                english && w in EN_THING -> { at[i] = null; thing = true }
            }
            i++
        }
        return Pointed(at, skip, person, thing && !person)
    }

    /** [ws] with [name] where it points back; with no such word, [name] put in front (with "ka" for a man). */
    private fun rewrites(ws: List<String>, p: Pointed, name: String, person: Boolean): List<String> {
        if (p.at.isEmpty()) {
            val rest = ws.dropWhile { it in LEAD }.joinToString(" ")
            return if (person) listOf("$name ${caseOf(ws, 0)} $rest", "$name $rest") else listOf("$name $rest", "$name ${caseOf(ws, 0)} $rest")
        }
        val out = ArrayList<String>()
        for ((i, w) in ws.withIndex()) {
            if (i in p.skip) { out += w; continue }
            if (i !in p.at) { if (!(i == 0 && w in LEAD)) out += w; continue }
            val case = p.at[i]
            when (case) {
                null -> out += name
                "'s" -> out += "$name's"
                else -> { out += name; if (i + 1 !in p.skip) out += case }
            }
        }
        return listOf(out.joinToString(" "))
    }

    /** "Ka" in the script the sentence is written in. */
    private fun caseOf(ws: List<String>, @Suppress("UNUSED_PARAMETER") kind: Int): String = when {
        ws.any { w -> w.any { it in '\u0600'..'\u06FF' } } -> "کا"
        ws.any { w -> w.any { it in '\u0900'..'\u097F' } } -> "का"
        else -> "ka"
    }

    /** True when the sentence names a subject of the whole shop: its sales, cash, stock, staff, customers, "sab", "kul". */
    private fun shopWide(ws: List<String>, language: String?): Boolean {
        if (ws.any { it in MEASURE_WORDS || it in SCOPE }) return true
        val m = HudhudMind.read(ws, language)
        return ws.indices.any { i -> m.at(i).any { it in TOPIC } }
    }

    /** A figure of the whole shop that a sentence with no subject may have been given in place of the one spoken of. */
    private fun shopFigure(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Figure -> owed(a)
        is Hudhud.Ask.Count, is Hudhud.Ask.Cashbook, is Hudhud.Ask.Drawer, is Hudhud.Ask.Status -> true
        else -> false
    }

    /** The shop's money to collect or to pay: the figure one man's balance must never be answered with. */
    private fun owed(a: Hudhud.Ask): Boolean =
        a is Hudhud.Ask.Figure && (a.kind == VoiceQuestion.Kind.TO_GET || a.kind == VoiceQuestion.Kind.TO_GIVE)

    private fun bare(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> bare(a.ask); is Hudhud.Ask.Now -> bare(a.ask); else -> a }

    private fun writes(a: Hudhud.Ask): Boolean = when (a) {
        is Hudhud.Ask.Entry, is Hudhud.Ask.Entries, is Hudhud.Ask.CallMe, is Hudhud.Ask.Remove -> true
        is Hudhud.Ask.Guessed -> writes(a.ask)
        is Hudhud.Ask.Now -> writes(a.ask)
        is Hudhud.Ask.DidYouMean -> a.options.any(::writes)
        is Hudhud.Ask.Both -> writes(a.first) || writes(a.second)
        else -> false
    }

    /** The people a question is about: [HudhudDialogue.peopleOf] and the questions of one man it does not list. */
    internal fun peopleOf(a: Hudhud.Ask): List<Long>? = HudhudDialogue.peopleOf(a) ?: when (a) {
        is Hudhud.Ask.Limit -> a.ids
        is Hudhud.Ask.Cheque -> a.ids
        is Hudhud.Ask.Advise -> a.ids
        is Hudhud.Ask.Paper -> a.ids
        else -> null
    }?.takeIf { it.isNotEmpty() }

    internal fun goodsOf(a: Hudhud.Ask): List<Long>? = HudhudDialogue.goodsOf(a) ?: when (a) {
        is Hudhud.Ask.Cheapest -> a.goods
        else -> null
    }?.takeIf { it.isNotEmpty() }

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ', '?', '؟', ',', '،', '.', '!', '۔').filter { it.isNotEmpty() }

    private fun set(vararg w: String): Set<String> = w.map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }.toSet()

    private const val LONGEST = 12
    private const val LIST_MAX = 10
    private val KAL_UR = VoiceQuestion.normalise("کل")

    /** A pronoun joined to its case word: the case word that stays after the name, and whether it can only be a person. */
    private val FUSED: Map<String, Pair<String, Boolean>> by lazy {
        listOf(
            Triple("usne", "ne", true), Triple("isne", "ne", true), Triple("unhone", "ne", true), Triple("unhonne", "ne", true),
            Triple("inhone", "ne", true), Triple("usko", "ko", false), Triple("isko", "ko", false), Triple("unko", "ko", true),
            Triple("inko", "ko", true), Triple("usay", "ko", false), Triple("usey", "ko", false), Triple("ussay", "se", false),
            Triple("unhe", "ko", true), Triple("unhen", "ko", true), Triple("unhein", "ko", true), Triple("inhe", "ko", true),
            Triple("inhen", "ko", true), Triple("inhein", "ko", true), Triple("usse", "se", false), Triple("isse", "se", false),
            Triple("unse", "se", true), Triple("inse", "se", true),
            Triple("uska", "ka", false), Triple("uski", "ki", false), Triple("uske", "ke", false),
            Triple("iska", "ka", false), Triple("iski", "ki", false), Triple("iske", "ke", false),
            Triple("unka", "ka", false), Triple("unki", "ki", false), Triple("unke", "ke", false),
            Triple("inka", "ka", false), Triple("inki", "ki", false), Triple("inke", "ke", false),
            Triple("اسکا", "کا", false), Triple("اسکی", "کی", false), Triple("اسکے", "کے", false), Triple("اسکو", "کو", false),
            Triple("اسے", "کو", false), Triple("انکا", "کا", false), Triple("انکی", "کی", false), Triple("انکے", "کے", false),
            Triple("انکو", "کو", true), Triple("انہیں", "کو", true), Triple("انھیں", "کو", true), Triple("انہوں", "", true),
            Triple("उसने", "ने", true), Triple("इसने", "ने", true), Triple("उन्होंने", "ने", true), Triple("उसको", "को", false),
            Triple("इसको", "को", false), Triple("उसे", "को", false), Triple("इसे", "को", false), Triple("उन्हें", "को", true),
            Triple("इन्हें", "को", true), Triple("उनको", "को", true), Triple("उसका", "का", false), Triple("उसकी", "की", false),
            Triple("उसके", "के", false), Triple("इसका", "का", false), Triple("इसकी", "की", false), Triple("इसके", "के", false),
            Triple("उनका", "का", false), Triple("उनकी", "की", false), Triple("उनके", "के", false), Triple("उससे", "से", false)
        ).associate { (p, c, person) -> VoiceQuestion.normalise(p) to (VoiceQuestion.normalise(c) to person) }
    }

    private val STEM = set("us", "is", "un", "in", "اس", "ان", "उस", "इस", "उन", "इन")
    private val CASE = set(
        "ne", "ko", "ka", "ki", "ke", "se", "pe", "par", "pr", "mein", "me", "نے", "کو", "کا", "کی", "کے", "سے", "پر", "پہ", "میں",
        "ने", "को", "का", "की", "के", "से", "पर", "पे", "में"
    )
    /** After a pronoun's stem, only a person: "us ne". */
    private val PERSON_CASE = set("ne", "نے", "ने")
    /** "Is mein", "اس میں": inside a thing or a list, never a man. */
    private val IN_CASE = set("mein", "me", "میں", "में")
    /** "That", "this" said alone at an end of the sentence, or before a case word. */
    private val LONE = set("wo", "woh", "ye", "yeh", "وہ", "یہ", "वो", "वह", "ये", "यह")
    private val EN_PERSON = set("he", "him", "his", "she", "her", "hers", "they", "them", "their")
    private val EN_POSSESSIVE = set("his", "her", "hers", "their")
    private val EN_THING = set("it", "its")
    /** After a pronoun: a word of time or of manner, so no man and no thing ("is mahine", "us ke baad", "is tarah", "is liye"). */
    private val TIME_AFTER = set(
        "baad", "bad", "pehle", "pahle", "alawa", "ilawa", "mahine", "mahina", "hafte", "hafta", "saal", "sal", "din", "waqt", "week",
        "month", "year", "baar", "bar", "dafa", "tarah", "liye", "wajah", "دن", "ہفتے", "مہینے", "سال", "وقت", "بار", "دفعہ", "طرح",
        "لیے", "بعد", "پہلے", "علاوہ", "दिन", "हफ्ते", "हफ़्ते", "महीने", "साल", "वक्त", "बार", "तरह", "लिए", "बाद", "पहले", "अलावा"
    )
    /** Words of Roman Urdu no English sentence says: with one of them, "he" is "hai" (BC-1031's rule). */
    private val URDU_MARK = set(
        "ka", "ki", "ke", "ko", "ne", "se", "hai", "hain", "tha", "thi", "mein", "kya", "kitna", "kitni", "kitne", "kis", "kaun", "kab",
        "kahan", "kaise", "aaj", "kal", "nahi", "nahin", "diya", "diye", "liya", "liye", "mila", "mile", "dena", "lena", "hua", "hui",
        "sab", "kul", "aur", "bhi", "abhi", "wala", "wali", "wale", "mera", "meri", "mere", "aap", "batao", "bata", "dikhao", "karo",
        "udhaar", "udhar", "paise", "raqam", "gahak", "baqi", "baki", "jama", "gaya", "gayi", "gai", "ho", "kar", "do"
    )
    /** Words in front that only join the sentence to the talk. */
    private val LEAD = set("aur", "to", "toh", "phir", "fir", "acha", "achha", "accha", "ab", "and", "so", "then", "ok", "okay",
        "اور", "تو", "پھر", "اچھا", "اب", "और", "तो", "फिर", "अच्छा", "अब")
    /** Words that speak of what is already on the table: with one of them a total with no subject is the man's. */
    private val RELATIVE = set(
        "total", "ab", "phir", "to", "baqi", "baki", "bacha", "reh", "rah", "pehle", "ٹوٹل", "اب", "پھر", "تو", "باقی", "بچا", "رہ",
        "टोटल", "अब", "फिर", "तो", "बाकी", "बाक़ी", "बचा", "रह", "now", "then", "left", "remaining"
    )
    /** Words that widen the question to the whole shop. */
    private val SCOPE = set(
        "sab", "sabka", "sabki", "sabke", "sara", "saara", "sari", "saari", "saare", "sare", "kul", "tamam", "poora", "pura", "poori",
        "puri", "dukan", "dukaan", "shop", "overall", "everyone", "everybody", "all", "whole", "market",
        "سب", "سارا", "ساری", "سارے", "تمام", "پورا", "پوری", "دکان", "सब", "सारा", "सारी", "सारे", "कुल", "तमाम", "पूरा", "पूरी", "दुकान"
    )
    /** The shop's own measures, by their plain words. */
    private val MEASURE_WORDS = set(
        "sale", "sales", "sell", "sold", "bikri", "farokht", "bika", "biki", "munafa", "profit", "faida", "fayda", "bachat", "nafa",
        "kharcha", "kharch", "kharche", "expense", "expenses", "cash", "galla", "galle", "naqd", "naqad", "drawer", "cashbook",
        "receivable", "receivables", "payable", "payables", "wasooli", "wusooli", "recovery", "income", "amdani", "aamdani",
        "سیل", "بکری", "فروخت", "منافع", "فائدہ", "بچت", "خرچہ", "خرچ", "خرچے", "کیش", "گلہ", "گلے", "نقد", "وصولی", "آمدنی",
        "सेल", "बिक्री", "मुनाफा", "मुनाफ़ा", "फायदा", "बचत", "खर्चा", "खर्च", "कैश", "गल्ला", "नकद", "वसूली", "आमदनी"
    )
    /** The reader's own concepts that name a page or a subject of the whole shop. */
    private val TOPIC by lazy { setOf(
        HudhudMind.C.SHOP, HudhudMind.C.OWNER, HudhudMind.C.TAX, HudhudMind.C.BANK, HudhudMind.C.GOODS, HudhudMind.C.CUSTOMER,
        HudhudMind.C.SUPPLIER, HudhudMind.C.BILL, HudhudMind.C.INVOICE, HudhudMind.C.CHEQUE, HudhudMind.C.PLAN, HudhudMind.C.STAFF,
        HudhudMind.C.TICKET, HudhudMind.C.CALCULATOR, HudhudMind.C.APP, HudhudMind.C.CASHBOOK, HudhudMind.C.RETURN, HudhudMind.C.REPORT,
        HudhudMind.C.DATA, HudhudMind.C.SALARY, HudhudMind.C.MAKER, HudhudMind.C.LANGUAGE, HudhudMind.C.VERSION, HudhudMind.C.ALL,
        HudhudMind.C.YOU, HudhudMind.C.HEALTH
    ) }

    /** "Hazar", "sau", "lakh": a sum is being said. */
    private val SCALE = set("hazar", "hazaar", "sau", "so", "lakh", "lac", "thousand", "hundred", "ہزار", "سو", "لاکھ", "हजार", "हज़ार", "सौ", "लाख")
    /** "Do" is also "give" ("number do"), "ek" also "a": alone they are no sum. */
    private val GIVE_OR_ONE = set("do", "ek", "aik", "a", "one", "دو", "ایک", "दो", "एक")
    private val TOP_WORDS = set("top", "bara", "bada", "bari", "badi", "zyada", "ziada", "ziyada", "biggest", "most", "highest", "largest",
        "بڑا", "بڑی", "زیادہ", "ٹاپ", "बड़ा", "बड़ी", "ज़्यादा", "ज्यादा", "टॉप")
    /** A side said in the sentence itself: it decides, not the talk. */
    private val SIDE_WORDS = set("lena", "lene", "leni", "dena", "dene", "deni", "customer", "customers", "gahak", "supplier", "suppliers",
        "party", "لینا", "لینے", "دینا", "دینے", "گاہک", "सप्लायर", "लेना", "देना", "ग्राहक")
    private val NOT_ONE = set("dono", "donon", "dono'n", "both", "teeno", "teenon", "دونوں", "دونو", "तीनों", "दोनों", "दोनो")
    private val GENITIVE = set("ka", "ki", "ke", "ko", "کا", "کی", "کے", "کو", "का", "की", "के", "को")
    /** Little words that may stand before "ka" without being a name. */
    private val KNOWN_BEFORE_CASE by lazy { STEM + LONE + LEAD + ONE + RELATIVE + set("kis", "kon", "kaun", "kin", "sab", "kisi", "apne", "mere",
        "aaj", "kal", "ab", "abhi", "pehle", "baad", "کس", "کن", "آج", "کل", "ابھی", "किस", "किन", "आज", "कल", "अभी") }
    /** "Total", "baqi", "reh gaya": words that ask for what is left of the account on the table. */
    private val RELATIVE_ASK = set("total", "baqi", "baki", "bacha", "bachi", "bache", "reh", "rah", "ٹوٹل", "باقی", "بچا", "رہ", "टोटल", "बाकी", "बाक़ी", "बचा", "रह",
        "remaining", "left", "sisanya", "sisa")
    /** The reader's concepts that ask a fact of a man. */
    private val ASKING by lazy { setOf(
        HudhudMind.C.HOW_MANY, HudhudMind.C.WHEN, HudhudMind.C.WHERE, HudhudMind.C.SINCE_WHEN, HudhudMind.C.PHONE, HudhudMind.C.ADDRESS,
        HudhudMind.C.VILLAGE, HudhudMind.C.FATHER, HudhudMind.C.LIMIT, HudhudMind.C.PROMISE, HudhudMind.C.LAST, HudhudMind.C.FIRST,
        HudhudMind.C.PAYMENT, HudhudMind.C.ENTRY, HudhudMind.C.CREDIT, HudhudMind.C.LEFT,
        HudhudMind.C.PENDING, HudhudMind.C.INFO, HudhudMind.C.MONEY, HudhudMind.C.ACCOUNT, HudhudMind.C.TIMES, HudhudMind.C.DATE
    ) }
    /** Words that ask of goods only: with one of them a sentence with no pronoun is never a man's ("stock?" after his balance). */
    private val OF_GOODS by lazy { setOf(HudhudMind.C.PRICE, HudhudMind.C.STOCK, HudhudMind.C.COST, HudhudMind.C.CHEAP, HudhudMind.C.DEAR,
        HudhudMind.C.SUPPLIER, HudhudMind.C.GOODS) }
    /** The reader's concepts that ask a fact of a product. */
    private val ASKING_ITEM by lazy { setOf(
        HudhudMind.C.HOW_MANY, HudhudMind.C.WHEN, HudhudMind.C.WHO, HudhudMind.C.WHICH, HudhudMind.C.PRICE, HudhudMind.C.STOCK, HudhudMind.C.LEFT,
        HudhudMind.C.COST, HudhudMind.C.CHEAP, HudhudMind.C.DEAR, HudhudMind.C.FROM_WHOM, HudhudMind.C.CAME, HudhudMind.C.BOUGHT,
        HudhudMind.C.LAST, HudhudMind.C.DATE, HudhudMind.C.INFO
    ) }
    private val ONE = set("wala", "wali", "wale", "walay", "one", "والا", "والی", "والے", "वाला", "वाली", "वाले")
    private val TOP = set("top", "upar", "ooper", "uper", "اوپر", "ऊपर")
    private val BOTTOM = set("aakhri", "akhri", "last", "neeche", "آخری", "نیچے", "आखिरी", "आख़िरी", "नीचे")
    private val PLACE_WORDS = set("number", "numbar", "nambar", "no", "نمبر", "नंबर", "नम्बर")
    private val ON = set("pe", "par", "pr", "پر", "پہ", "पर", "पे")
    private val LIST_LITTLE = set(
        "in", "un", "is", "us", "mein", "me", "se", "ka", "ki", "ke", "ko", "the", "of", "from", "them", "these", "those", "list",
        "ان", "اس", "میں", "سے", "کا", "کی", "کے", "کو", "इन", "उन", "इस", "में", "से", "का", "की", "के", "को",
        "kaun", "kon", "kya", "hai", "who", "is", "کون", "کیا", "ہے", "कौन", "क्या", "है"
    )
    private val WHICH = set("konsa", "kaunsa", "konsi", "kaunsi", "kis", "kon", "kaun", "which", "کونسا", "کون", "کس", "कौनसा", "कौन", "किस")
    private val MORE_LESS = set(
        "better", "behtar", "acha", "achha", "accha", "zyada", "ziada", "ziyada", "kam", "bara", "bada", "more", "less", "higher",
        "lower", "bigger", "بہتر", "اچھا", "زیادہ", "کم", "بڑا", "बेहतर", "अच्छा", "ज़्यादा", "ज्यादा", "कम", "बड़ा"
    )
    private val ORDINAL: Map<String, Int> by lazy {
        mapOf(
            1 to listOf("pehla", "pahla", "pehli", "pahli", "pehle", "first", "1st", "پہلا", "پہلی", "پہلے", "पहला", "पहली", "पहले"),
            2 to listOf("doosra", "dusra", "doosri", "dusri", "doosre", "dusre", "second", "2nd", "دوسرا", "دوسری", "دوسرے", "दूसरा", "दूसरी", "दूसरे"),
            3 to listOf("teesra", "tisra", "teesri", "tisri", "teesre", "tisre", "third", "3rd", "تیسرا", "تیسری", "تیسرے", "तीसरा", "तीसरी", "तीसरे"),
            4 to listOf("chautha", "chotha", "chauthi", "chauthe", "fourth", "4th", "چوتھا", "چوتھی", "चौथा", "चौथी"),
            5 to listOf("panchwan", "paanchwan", "panchvi", "fifth", "5th", "پانچواں", "पाँचवाँ", "पांचवां")
        ).flatMap { (n, ws) -> ws.map { VoiceQuestion.normalise(it) to n } }.toMap()
    }
}
