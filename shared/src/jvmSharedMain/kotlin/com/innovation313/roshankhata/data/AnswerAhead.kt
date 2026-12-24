package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.AnswerCard.Row
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP

/**
 * Forecast and recommendation answers (master plan v2 track E, 19 Dec 2026; docs/forecast-recommendation-rules-19dec2026.md). Each
 * card is the app's OWN computation for one of its screens, read through the very function that screen uses, never re-ranked and
 * never a figure of its own:
 *
 *  - [remind]: whom to remind today; no question comes here now (Ask.Remind is told by AnswerAdvisor's chase card). Follow-up's list ([Automations.collect]: [FollowUpRank.order] and [FollowUpRank.remindToday]).
 *  - [reorder]: what to order, the Orders screen's "order the low stock" lines ([Automations.reorder]); with [Hudhud.Ask.Reorder.draft]
 *    the first order of them ([Automations.firstOrder]), with a button that opens that very draft for the owner to check and save.
 *
 * A quantity worked from the last 30 days' sales is an estimate for the next 30 days: its card says "andaza" (each language's word) in
 * its title and in its note line. Both are the shop's figures (the sales behind a quantity, a supplier's name, who owes): REPORTS.
 */
object AnswerAhead {

    /** At most this many lines of the order list on the card (the rest are on the Orders screen). */
    const val TOP = 5

    /**
     * Whom to remind today: Follow-up's own list, the first three by its order with each one's balance, who is in his usual paying
     * days (the Radar, where it is on), and how many there are in all. Nothing is sent: the Follow-up page sends, one by one.
     */
    suspend fun remind(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.hudhud_t_remind)
        if (!AnswerGate.reports()) return AnswerFacts.ownerOnly(c, label)
        val now = c.now()
        // The morning notice's and Today's own read (radar only where it is this person's to see and switched on).
        val collect = Automations.collect(dao, c.remindedToday(now), now, radar = c.radarOn())
        if (collect.count == 0) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_remind_none)), open = ScreenId.FOLLOW_UP)
        }
        val rows = collect.top.map {
            Row(it.id, it.name, AnswerBook.money(it.balance), if (it.id in collect.likelyIds) c.getString(W.radar_likely_now) else null)
        }
        return AnswerCard(
            Mood.CARE, label = label,
            lines = listOf(c.quantity(WP.hudhud_greet_remind, collect.count, collect.count), c.getString(W.hudhud_remind_note)),
            rows = rows, open = ScreenId.FOLLOW_UP, money = true
        )
    }

    /**
     * What to order: the low shelf less what an open order already carries, each with the quantity the Orders screen's own button would
     * put in its draft and the supplier it came from last. [Hudhud.Ask.Reorder.draft]: the first order of them, one supplier, as that
     * button makes it; its button opens the draft (unsaved) on the Orders screen, never by itself.
     */
    suspend fun reorder(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Reorder, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(if (ask.draft) W.hudhud_t_order_draft else W.hudhud_t_reorder)
        if (!AnswerGate.reports()) return AnswerFacts.ownerOnly(c, label)
        // A failed read goes up (Automations.reorder's own rule, BC-256): no "nothing to order" made of an error.
        val lines = Automations.reorder(dao, c.now())
        if (lines.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_reorder_none)), open = ScreenId.ORDERS)
        }
        // A supplier as the Orders screen takes him: one of the book's suppliers, never a customer.
        val suppliers = parties.filter { !it.isCustomer }.associate { it.id to it.name }
        if (!ask.draft) {
            return AnswerCard(
                Mood.CARE, label = label,
                lines = listOf(c.getString(W.hudhud_reorder_note)),
                rows = lines.take(TOP).map { Row(0, it.name, Format.qty(it.qty, it.unit), it.supplierId?.let(suppliers::get), open = ScreenId.ORDERS) },
                open = ScreenId.ORDERS
            )
        }
        val (supplier, picked) = Automations.firstOrder(lines)
        val who = supplier?.let(suppliers::get)
        val rest = lines.size - picked.size
        return AnswerCard(
            Mood.CALM, label = if (who != null) label dot who else label,
            lines = listOfNotNull(
                c.getString(W.hudhud_draft_note),
                if (rest > 0) c.getString(W.hudhud_draft_rest, rest) else null
            ),
            rows = picked.map { Row(0, it.name, Format.qty(it.qty, it.unit), null) },
            open = ScreenId.ORDERS, openWith = OpenWith.LowOrder, openLabel = W.hudhud_draft_open
        )
    }
}
