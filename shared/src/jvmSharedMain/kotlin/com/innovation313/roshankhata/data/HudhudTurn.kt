package com.innovation313.roshankhata.data

/**
 * What the app knows around a question (S18 layer 2, RV1 6.3, 19 Dec 2026): the screen the assistant was opened on, the customer it
 * was opened for (none yet: no screen opens it with one — measured, RV1 6.3), the hour of the day, and the questions the bell has now
 * ([AnswerBook.suggested], role-filtered at its source). Ids and enums only, never a figure; read once when the sheet or panel opens.
 * Last turns are not here: [HudhudDialogue.State] already holds them. It re-ranks the chips ([AnswerBook.ranked]) and never the
 * reading.
 */
data class HudhudContext(
    val screen: Screen,
    val party: Long? = null,
    /** 0..23 on the phone's or computer's clock; -1 when not known (no evening lean). */
    val hour: Int,
    val alerts: List<Hudhud.Ask> = emptyList()
) {
    /** Where the assistant was opened: the phone's Home or Insights, or the computer's desk. */
    enum class Screen { HOME, INSIGHTS, DESK }
}

/**
 * One turn of the assistant, planned the same way on the phone's sheet and the computer's panel (RV1 4.10 and 6.1, 19 Dec 2026): both
 * ran these steps by hand — the outcome of the card, the reply signals, what was understood, the one offer, the frame, the words around
 * the card, the chips — and every new skill (S5, S7, S17, S18) would have had to be added twice. Now [plan] and [chips] hold them;
 * each platform keeps only its threads (the book read on IO, the plan on Default), drawing and voice.
 *
 * Pure: no book, no Android, no AnswerEnv (the shared harness compiles it alone): what the book's side gives a turn comes through [Env],
 * which [AnswerBook.turnEnv] makes from a platform's AnswerEnv, and the chips through [AnswerBook.turnChips]. The certainty of the
 * reading ([HudhudCertainty.of], cheap, without the sense) is wired into the outcome (its weak parts), and [Sure] says which calibrated
 * word the answer stands on (S5): "pakka" for a typed figure, "andaza" for a forecast, "shayad" for a guess.
 */
object HudhudTurn {

    /** The calibrated word an answer stands on (S5). */
    enum class Sure { PAKKA, ANDAZA, SHAYAD }

    /** What the book's side gives one turn: a word by its key, the owner's name for himself, the role, the one offer, the words around the card. */
    interface Env {
        fun text(key: String): String
        fun callMe(): String?
        val reports: Boolean
        fun offer(ask: Hudhud.Ask, card: AnswerCard): Hudhud.Ask?
        fun extras(ask: Hudhud.Ask, frame: HudhudReply.Frame): HudhudReply.Extras?
    }

    /**
     * The plan of one answer: the reply signals ([HudhudReply.signals], with the act), the frame, what the screen draws ([HudhudReply.Shown]:
     * the card, the lead and the tail in the app's language), the outcome with its weak parts, and the calibrated word.
     */
    data class Plan(
        val sig: HudhudReply.Signals,
        val frame: HudhudReply.Frame,
        val shown: HudhudReply.Shown,
        val verdict: HudhudCoordinator.Verdict,
        val sure: Sure
    ) {
        val outcome: HudhudCoordinator.Outcome get() = verdict.outcome
    }

    /**
     * The plan for [ask] answered with [book] ([book] null: "say it again", answered with the last card; only whether that was a miss is
     * planned). [said]: the words to read the mood and the act from ("" for a chip or a row tapped); [here]: the talk as it stands for this
     * turn; [before]: the chips under the card before; [names] and [products]: the book's, for the restate line's resolved name; [manual]:
     * the manual route's chips after a third miss (S7; [AnswerBook.manualChips]); [say]: a word in the app's language.
     */
    fun plan(
        env: Env, said: String, typed: Boolean, ask: Hudhud.Ask, book: AnswerCard?, here: HudhudDialogue.State,
        before: List<Hudhud.Ask>, names: List<Hudhud.Name>, products: List<Hudhud.Name>, language: String?,
        manual: List<Hudhud.Ask> = emptyList(), say: (String, String?) -> String
    ): Plan {
        val c = book ?: AnswerCard(AnswerCard.Mood.CALM)
        val certainty = runCatching { HudhudCertainty.of(said, ask, names, products, language = language) }.getOrNull()
        val verdict = HudhudCoordinator.outcomeOf(ask, c, env::text, certainty)
        val outcome = verdict.outcome
        // Asked again and the figure moved meanwhile (a bill rung up): not "the same answer" (R8a-18).
        val sig = HudhudReply.signals(said, ask, here, typed, language).let { if (it.repeat > 0 && here.figure != null && c.figure != null && here.figure != c.figure) it.copy(repeat = 0) else it }
        // Track A: what was understood, said first, and the one next step — only on a card the book made for this question.
        val understood = if (book == null) null else HudhudReply.understood(ask, c, outcome,
            { id -> names.firstOrNull { it.id == id }?.name }, { id -> products.firstOrNull { it.id == id }?.name })
        val offer = if (book == null) null else env.offer(ask, c)
        val frame = HudhudReply.frame(sig, ask, c, outcome, env.callMe(), env.reports, before, understood, offer, manual)
            .let { if (book == null) it else it.copy(listed = HudhudTalk.listed(ask, c)) }
        val extras = env.extras(ask, frame)
        return Plan(sig, frame, HudhudReply.shown(frame, c, extras, say), verdict, sureOf(ask, verdict))
    }

    /**
     * The calibrated word (S5): a forecast or an estimate of the app's own rules is "andaza" (who usually pays now, a customer's paying
     * window, what to order, how long the shelf lasts, the next 30 days); a guessed reading, or a meaning the certainty marks weak, is
     * "shayad"; else the typed figure is "pakka".
     */
    fun sureOf(ask: Hudhud.Ask, verdict: HudhudCoordinator.Verdict): Sure = when {
        forecast(ask) -> Sure.ANDAZA
        ask is Hudhud.Ask.Guessed || verdict.outcome == HudhudCoordinator.Outcome.SAFE_GUESS ||
            HudhudCertainty.Part.MEANING in verdict.weak -> Sure.SHAYAD
        else -> Sure.PAKKA
    }

    /** The readings whose answer is a forecast or an estimate of the app's own rules. */
    fun forecast(ask: Hudhud.Ask): Boolean = when (ask) {
        is Hudhud.Ask.Now -> forecast(ask.ask)
        is Hudhud.Ask.WhenPays, is Hudhud.Ask.Reorder -> true
        is Hudhud.Ask.Goods -> ask.facet == Hudhud.GoodsFacet.COVER
        is Hudhud.Ask.Advise -> ask.of == Hudhud.AdviseOf.NEXT_30
        else -> false
    }
}
