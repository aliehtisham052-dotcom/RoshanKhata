package com.innovation313.roshankhata.data

/**
 * What a sentence does to the talk before it (2 Jan 2027), by plain rules over the model's [Meaning.Reading.act]: yes and "the second
 * one" take the card's own rows, "no" never brings the same answer again, and a changed question keeps all that was not changed.
 * Pure: it opens, writes and remembers nothing.
 */
object MeantTalk {

    /** The talk as it stands: the last question answered, the rows a card still offers, and what was refused since. */
    data class Before(
        val last: Hudhud.Ask.Meant? = null,
        /** The rows the card on the screen offers, in their order. */
        val offered: List<Hudhud.Ask.Meant> = emptyList(),
        /** The model's other readings of the last sentence, not shown, the likeliest first. */
        val others: List<Meaning> = emptyList(),
        /** Answers he said no to in this talk. */
        val refused: Set<Meaning> = emptySet()
    )

    sealed class Step {
        /** Answer this. */
        data class Ask(val ask: Hudhud.Ask.Meant) : Step()
        /** Say sorry, and offer these (one alone is offered too, never answered unasked). Empty: ask him to say it another way. */
        data class Sorry(val meanings: List<Meaning>, val slots: MeantSlots) : Step()
        /** Say the last answer again. */
        object Again : Step()
        /** Open what the last answer left out (its page). */
        object More : Step()
        object Stop : Step()
        /** Clear what was learnt ([MeantStore.forget]), then [MeantAnswer.forgotten]. */
        object Forget : Step()
        /** Nothing here decides: the sentence is read as a new one. */
        object New : Step()
    }

    /** [pick]: which row was said ("the second": 1), from 0; null: not said. [slots]: the names of this sentence. */
    fun step(act: String, now: Meaning?, slots: MeantSlots, before: Before, pick: Int? = null): Step {
        if (now?.card == "t_forget_it") return Step.Forget
        return when (act) {
            "stop" -> Step.Stop
            "again" -> if (before.last != null) Step.Again else Step.New
            "more" -> if (before.last != null) Step.More else Step.New
            // One row alone is what a yes means; of several, a yes says nothing of which.
            "yes" -> before.offered.singleOrNull()?.let { Step.Ask(it) } ?: Step.New
            "pick" -> pick?.let { before.offered.getOrNull(it) }?.let { Step.Ask(it) } ?: named(slots, before) ?: Step.New
            "no" -> no(before)
            // "No, last month": what follows the no is the question.
            "no_but" -> if (now == null || now.door == "talk") no(before) else changed(now, slots, before)?.takeIf { it.meaning !in before.refused || it.slots != before.last?.slots }?.let { Step.Ask(it) } ?: no(before)
            "change" -> if (now == null) Step.New else changed(now, slots, before)?.let { Step.Ask(it) } ?: Step.New
            else -> Step.New
        }
    }

    /** A row taken by the man or the goods only it holds. */
    private fun named(slots: MeantSlots, before: Before): Step? {
        if (slots.people.isEmpty() && slots.goods.isEmpty()) return null
        return before.offered.filter { o -> o.slots.people.any { it in slots.people } || o.slots.goods.any { it in slots.goods } }.singleOrNull()?.let { Step.Ask(it) }
    }

    /** The other readings, likeliest first, with nothing that was answered or refused, nor its like, among them. */
    private fun no(before: Before): Step {
        val gone = before.refused + listOfNotNull(before.last?.meaning) + before.offered.map { it.meaning }
        val left = ArrayList<Meaning>()
        for (m in before.others) if (m.door != "do" && gone.none { MeantChoice.near(it, m) } && left.none { MeantChoice.near(it, m) }) left += m
        val slots = before.last?.slots ?: before.offered.firstOrNull()?.slots ?: MeantSlots()
        if (before.last == null && before.offered.isEmpty() && before.others.isEmpty()) return Step.New
        return Step.Sorry(left.take(MeantChoice.ROWS), slots)
    }

    /** The talk after a "no": what was refused is kept so it never comes again. */
    fun after(before: Before): Before = before.copy(last = null, offered = emptyList(), refused = before.refused + listOfNotNull(before.last?.meaning) + before.offered.map { it.meaning })

    /**
     * The last question with only what this sentence says changed: a name in place of a name ("and Bashir's?"), other days, the other
     * side, another want. Goods named where a man was asked of join him; a man takes a man's place. Null with nothing before it.
     */
    fun changed(now: Meaning, slots: MeantSlots, before: Before): Hudhud.Ask.Meant? {
        val last = before.last ?: before.offered.singleOrNull() ?: return null
        if (last.meaning.door != "book" && !(last.meaning.card?.startsWith("r_") ?: false)) return null
        // An entry is never made by a change of a question, nor a question by a change of an entry.
        if (now.door == "do") return null
        val m = last.meaning
        val days = slots.from != null || now.`when` != "none"
        // The model's fields of a broken sentence ("and last month?") are the whole question as it understands it after the one before;
        // what the sentence itself cannot have said (no subject of its own) stays the last one's.
        val said = now.door == "book" && now.about != "none"
        // "And how much did we pay him?": another question; its own fields stand together, never one side on another subject.
        val next = if (said && now.about != m.about) now.copy(`when` = if (days) now.`when` else m.`when`)
            else if (!said) m.copy(`when` = if (days) now.`when` else m.`when`)
            else m.copy(want = if (now.want != "none") now.want else m.want, pick = now.pick, side = if (now.side != "none") now.side else m.side, not = now.not, `when` = if (days) now.`when` else m.`when`)
        val s = last.slots
        val merged = s.copy(
            people = slots.people.ifEmpty { s.people }, oneOf = if (slots.people.isEmpty()) s.oneOf else slots.oneOf,
            goods = slots.goods.ifEmpty { s.goods }, company = slots.company ?: s.company, village = slots.village ?: s.village, category = slots.category ?: s.category,
            staff = slots.staff.ifEmpty { s.staff }, amount = slots.amount, over = slots.over ?: s.over, under = slots.under ?: s.under,
            from = if (days) slots.from else s.from, to = if (days) slots.to else s.to, spans = slots.spans.ifEmpty { s.spans }, by = slots.by ?: s.by)
        return Hudhud.Ask.Meant(next, merged)
    }
}
