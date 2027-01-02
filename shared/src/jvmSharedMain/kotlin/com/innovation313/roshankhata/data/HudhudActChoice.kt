package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Thought

/**
 * Which act goes with an answer, and what he looks like while he looks it up (wp33, 23 Dec 2026; the owner: "the act must belong to what was asked,
 * so that smartness shows"). Read from what was asked and from the card itself, never from the words:
 *  - a card that says no (not allowed, not known, nothing in the book) shows no act of its subject: with no figure and no row there is
 *    nothing he looked up;
 *  - debt, a loss, a warning, a matter of faith and a sad owner never get joy; joy is for one thing, a whole month or more that did better than the
 *    one before;
 *  - what is not plainly one of these is plainly said.
 */
object HudhudActChoice {

    /** What the card shows, as far as the act needs it. */
    class Card(
        val mood: AnswerCard.Mood, val figure: String? = null, val rows: Int = 0, val choice: Boolean = false,
        val reverent: Boolean = false, val greets: Boolean = false,
        /** The card holds rows to choose from, or pictures: he points to it with his wing. */
        val points: Boolean = false
    ) {
        /** He really found something. */
        val told: Boolean get() = !figure.isNullOrBlank() || rows > 0
    }

    fun of(ask: Hudhud.Ask?, card: Card): Act {
        if (card.reverent) return Act.PLAIN
        val what = bare(ask)
        if (what is Hudhud.Ask.Act) return when (what.move) {
            Hudhud.Move.FLY -> Act.FLY
            Hudhud.Move.DANCE -> Act.DANCE
            Hudhud.Move.JUMP -> Act.HOP
        }
        if (card.points) return Act.SHOW
        if (card.choice) return Act.ASK
        return when (what) {
            null -> if (card.greets) Act.SALAAM else if (card.mood == AnswerCard.Mood.CARE) Act.SORRY else Act.PLAIN
            is Hudhud.Ask.Salaam, is Hudhud.Ask.Hello -> Act.SALAAM
            is Hudhud.Ask.Chat -> talk(what)
            is Hudhud.Ask.Unknown -> Act.SORRY
            is Hudhud.Ask.OffTopic -> if (what.why == Hudhud.OffTopicWhy.GENERAL) Act.SORRY else Act.PLAIN
            is Hudhud.Ask.DidYouMean, is Hudhud.Ask.NeedName, is Hudhud.Ask.NeedGoods, is Hudhud.Ask.SpanLimit -> Act.ASK
            is Hudhud.Ask.Entry, is Hudhud.Ask.Entries -> if (card.told) Act.NOTE else Act.PLAIN
            is Hudhud.Ask.Help -> Act.SHOW
            is Hudhud.Ask.BackupStatus -> if (card.mood == AnswerCard.Mood.CARE) Act.WARN else Act.PLAIN
            else -> if (card.told) subject(what, card) else Act.PLAIN
        }
    }

    /** What he looks like while the answer to [ask] is worked out; the answer never waits for it. */
    fun thought(ask: Hudhud.Ask?): Thought = when (val what = bare(ask)) {
        null, is Hudhud.Ask.Chat, is Hudhud.Ask.Salaam, is Hudhud.Ask.Hello, is Hudhud.Ask.Voice, is Hudhud.Ask.Look, is Hudhud.Ask.LookDone, is Hudhud.Ask.Act -> Thought.ANY
        is Hudhud.Ask.Unknown, is Hudhud.Ask.OffTopic, is Hudhud.Ask.DidYouMean, is Hudhud.Ask.NeedName, is Hudhud.Ask.NeedGoods, is Hudhud.Ask.SpanLimit -> Thought.PUZZLED
        is Hudhud.Ask.Help, is Hudhud.Ask.Advise, is Hudhud.Ask.Knowledge, is Hudhud.Ask.Why, is Hudhud.Ask.About, is Hudhud.Ask.Abilities -> Thought.PONDER
        is Hudhud.Ask.Period, is Hudhud.Ask.Trend, is Hudhud.Ask.Compare, is Hudhud.Ask.Drawer, is Hudhud.Ask.Cashbook, is Hudhud.Ask.Collected, is Hudhud.Ask.Counter,
        is Hudhud.Ask.Tally, is Hudhud.Ask.Count -> Thought.ADD
        is Hudhud.Ask.Figure -> when (what.kind) {
            VoiceQuestion.Kind.PROFIT_MONTH, VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> Thought.ADD
            VoiceQuestion.Kind.EXPIRING -> Thought.SHELF
            else -> Thought.READ
        }
        is Hudhud.Ask.Cheque, is Hudhud.Ask.Clock, is Hudhud.Ask.Remind, is Hudhud.Ask.WhenPays, is Hudhud.Ask.OnDays, is Hudhud.Ask.Today -> Thought.DAY
        is Hudhud.Ask.Status -> when (what.of) {
            Hudhud.StatusOf.CHEQUES, Hudhud.StatusOf.PLANS, Hudhud.StatusOf.BILLS, Hudhud.StatusOf.INVOICES -> Thought.DAY
            Hudhud.StatusOf.LOW_STOCK -> Thought.SHELF
            Hudhud.StatusOf.BOOK, Hudhud.StatusOf.STAFF -> Thought.READ
        }
        is Hudhud.Ask.Record -> if (what.facet == Hudhud.RecordFacet.CHEQUE || what.facet == Hudhud.RecordFacet.PLAN) Thought.DAY else Thought.READ
        is Hudhud.Ask.Goods, is Hudhud.Ask.Reorder, is Hudhud.Ask.Cheapest, is Hudhud.Ask.TopGoods, is Hudhud.Ask.Deliveries -> Thought.SHELF
        else -> Thought.READ
    }

    private fun talk(c: Hudhud.Ask.Chat): Act = when (c.talk) {
        Hudhud.Talk.LOW -> Act.SOFT
        Hudhud.Talk.BYE -> Act.BYE
        Hudhud.Talk.MORNING, Hudhud.Talk.WISH -> Act.SALAAM
        // Scolded, he is sorry and says so quietly; he does not shrug at the owner.
        Hudhud.Talk.SCOLD -> Act.PLAIN
        else -> if (c.salaam) Act.SALAAM else Act.PLAIN
    }

    private fun subject(what: Hudhud.Ask, card: Card): Act {
        val care = card.mood == AnswerCard.Mood.CARE
        return when (what) {
            is Hudhud.Ask.Figure -> when (what.kind) {
                VoiceQuestion.Kind.NOT_PAID, VoiceQuestion.Kind.WHO_OWES_MOST, VoiceQuestion.Kind.WHO_OWES_LEAST, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.TO_GET -> Act.LEDGER
                VoiceQuestion.Kind.EXPIRING -> Act.STOCK
                // The card names one figure and compares it with nothing: neither up nor down, but a loss is a loss.
                VoiceQuestion.Kind.PROFIT_MONTH, VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> if (care) Act.DOWN else Act.PLAIN
            }
            is Hudhud.Ask.Period -> if (care) Act.DOWN else Act.PLAIN
            is Hudhud.Ask.Trend -> when (card.mood) {
                AnswerCard.Mood.GOOD -> if (what.window in MONTHS) Act.JOY else Act.UP
                AnswerCard.Mood.CARE -> Act.DOWN
                AnswerCard.Mood.CALM -> Act.PLAIN
            }
            is Hudhud.Ask.Compare -> if (care) Act.DOWN else if (card.figure.orEmpty().startsWith("+")) Act.UP else Act.PLAIN
            // Why expenses or dues went up is no good news, and why something fell is not a cheerful question.
            is Hudhud.Ask.Why -> when {
                what.of == Hudhud.WhyOf.EXPENSES || what.of == Hudhud.WhyOf.DUES -> if (care) Act.WARN else Act.PLAIN
                care -> Act.DOWN
                else -> Act.PLAIN
            }
            is Hudhud.Ask.Parties, is Hudhud.Ask.Moved, is Hudhud.Ask.WhenPays, is Hudhud.Ask.Person, is Hudhud.Ask.Took, is Hudhud.Ask.Limit, is Hudhud.Ask.Qarz,
            is Hudhud.Ask.Advise -> Act.LEDGER
            is Hudhud.Ask.Drawer, is Hudhud.Ask.Cashbook, is Hudhud.Ask.Collected -> if (care) Act.WARN else Act.CASH
            is Hudhud.Ask.Counter -> when (what.facet) {
                Hudhud.CounterFacet.DAY_COUNT, Hudhud.CounterFacet.SHIFTS, Hudhud.CounterFacet.SHIFT_SHORT, Hudhud.CounterFacet.PAY_WAYS -> if (care) Act.WARN else Act.CASH
                else -> Act.PLAIN
            }
            is Hudhud.Ask.Cheque -> Act.DUE
            is Hudhud.Ask.Status -> when (what.of) {
                Hudhud.StatusOf.CHEQUES -> if (what.cheques == Hudhud.ChequeState.CLEARED) Act.LEDGER else Act.DUE
                Hudhud.StatusOf.BILLS, Hudhud.StatusOf.PLANS, Hudhud.StatusOf.INVOICES -> Act.DUE
                Hudhud.StatusOf.LOW_STOCK -> Act.STOCK
                Hudhud.StatusOf.BOOK, Hudhud.StatusOf.STAFF -> Act.PLAIN
            }
            is Hudhud.Ask.Record -> when (what.facet) {
                Hudhud.RecordFacet.CHEQUE, Hudhud.RecordFacet.PLAN -> Act.DUE
                else -> Act.LEDGER
            }
            is Hudhud.Ask.Goods -> if (care && what.facet in SHELF) Act.STOCK else Act.PLAIN
            is Hudhud.Ask.Reorder -> if (care) Act.STOCK else Act.PLAIN
            else -> if (care) Act.WARN else Act.PLAIN
        }
    }

    /** What was asked, under a guess or a repeat of it. */
    private fun bare(a: Hudhud.Ask?): Hudhud.Ask? = when (a) {
        is Hudhud.Ask.Guessed -> bare(a.ask)
        is Hudhud.Ask.Now -> bare(a.ask)
        else -> a
    }

    private val MONTHS = setOf(
        VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.Window.LAST_MONTH, VoiceQuestion.Window.LAST_6_MONTHS, VoiceQuestion.Window.THIS_YEAR, VoiceQuestion.Window.LAST_YEAR
    )
    private val SHELF = setOf(Hudhud.GoodsFacet.OVERVIEW, Hudhud.GoodsFacet.STOCK, Hudhud.GoodsFacet.COVER, Hudhud.GoodsFacet.BATCHES)
}
