package com.innovation313.roshankhata.data

/**
 * The ACT of a turn (communication skills S17, docs/hudhud-communication-skills-19dec2026.md; design RV1 6.2,
 * docs/hudhud-review-engine-19dec2026.md, 19 Dec 2026): beside WHAT was asked (the reading, [Hudhud.Ask]) the KIND of turn it was —
 * a figure asked, a yes/no, a "how do I", a "can I", a request to do something, an opinion or idea, a correction, a comparison, small
 * talk. The act changes only HOW the answer is framed (a short lead line, [HudhudReply.framed]) and never the reading: it is computed
 * after the reading, from the reading and two cue lists of the reply plan's words ([HudhudReply.Signal.CAN], [HudhudReply.Signal.OPINION],
 * shared/hudhud/reply/signals.tsv), so the frozen sets cannot move. No classifier, no bank label, no sense.
 *
 * Check and balance (spec S17 steps 2-3): the act must agree with the meaning. A request cue with a read-only figure stays a figure
 * asked ("baqaya bata do" is ASK_FIGURE, never REQUEST_ACTION); a "can I" cue counts only on a how-to, what-he-can-do or not-understood
 * reading ("Kya Ali ka baqaya dekh sakte hain?" is the figure). A turn the kind gate found both asking and ordering is already asked back
 * by [HudhudKind] ("poochna ya karwana?"): no second question mechanism here. Pure: a label, nothing opened, written or read.
 */
object HudhudAct {

    /** The kinds of turn (spec S17's table). */
    enum class Act { ASK_FIGURE, ASK_YESNO, ASK_HOWTO, ASK_CAN, ASK_ADVICE, REQUEST_ACTION, SUGGEST_OR_TELL, CORRECT, COMPARE, SOCIAL }

    /**
     * The act of the turn [heard] read as [ask]; [said]: the reply plan's signals found in it ([HudhudReply.found]); [correction]: it
     * corrects the turn before ([HudhudDialogue.corrects]). First match wins, in this order: a correction; small talk or a thanks alone;
     * an existence question; advice (what to do, whom to chase, what to order); a comparison; a request to do something (an act, a
     * change of the look, an entry said, "kar do"); a "can I" cue on a how-to / abilities / not-understood reading; an opinion cue; a
     * how-to; else a figure or fact asked.
     */
    fun of(heard: String, ask: Hudhud.Ask, said: Set<HudhudReply.Signal>, correction: Boolean): Act {
        val a = inner(ask)
        return when {
            correction -> Act.CORRECT
            social(a) || (HudhudReply.Signal.THANKS in said && a == Hudhud.Ask.Unknown) -> Act.SOCIAL
            a is Hudhud.Ask.Exists -> Act.ASK_YESNO
            a is Hudhud.Ask.Meant -> meant(a.meaning)
            a is Hudhud.Ask.Advise || a == Hudhud.Ask.Remind || a is Hudhud.Ask.Reorder -> Act.ASK_ADVICE
            a is Hudhud.Ask.Trend || a is Hudhud.Ask.Compare || a is Hudhud.Ask.Why -> Act.COMPARE
            request(a) -> Act.REQUEST_ACTION
            HudhudReply.Signal.CAN in said && canReading(a) -> Act.ASK_CAN
            HudhudReply.Signal.OPINION in said && a !is Hudhud.Ask.Help -> Act.SUGGEST_OR_TELL
            a is Hudhud.Ask.Help -> Act.ASK_HOWTO
            // An order said to a reading that only reads ("bhej do" with nothing the book can show): asked to DO it.
            (a == Hudhud.Ask.Unknown || a == Hudhud.Ask.Abilities) && Hudhud.saysOrderDo(heard) -> Act.REQUEST_ACTION
            else -> Act.ASK_FIGURE
        }
    }

    /** The understanding model says the kind of turn itself (2 Jan 2027). */
    private fun meant(m: Meaning): Act = when {
        m.door == "do" -> Act.REQUEST_ACTION
        m.door == "help" -> Act.ASK_HOWTO
        m.door == "talk" -> if (m.card?.startsWith("t_advice") == true) Act.ASK_ADVICE else Act.SOCIAL
        m.want == "compare" || m.want == "reason" -> Act.COMPARE
        m.want == "yesno" -> Act.ASK_YESNO
        else -> Act.ASK_FIGURE
    }

    /** The reading inside the wrappers that only add a note ("taken as", "as it stands now"). */
    private fun inner(a: Hudhud.Ask): Hudhud.Ask = when (a) {
        is Hudhud.Ask.Guessed -> inner(a.ask)
        is Hudhud.Ask.Now -> inner(a.ask)
        else -> a
    }

    private fun social(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Chat || a == Hudhud.Ask.Hello || a == Hudhud.Ask.Salaam

    /** A request to do something: one of his acts, a change of the look, an entry or entries said as a fact. */
    private fun request(a: Hudhud.Ask): Boolean =
        a is Hudhud.Ask.Act || a is Hudhud.Ask.Look || a is Hudhud.Ask.Entry || a is Hudhud.Ask.Entries || a is Hudhud.Ask.Remove

    /** The readings a "can I / is it possible" cue may turn into ASK_CAN: a how-to page, what he can do, words not placed. */
    private fun canReading(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Help || a == Hudhud.Ask.Abilities || a == Hudhud.Ask.Unknown
}
