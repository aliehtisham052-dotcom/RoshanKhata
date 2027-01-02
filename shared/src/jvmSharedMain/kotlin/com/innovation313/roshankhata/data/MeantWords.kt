package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W

/**
 * A [Meaning] said back in one plain line, with its names, in the app's language (2 Jan 2027): "Aslam se kitna lena hai? · Is mahine".
 * It is the row of the option card and the heading of the answer, one line for both, so what was tapped is what is answered. The
 * sentence is a whole one from strings.xml for each kind ([key]): word order and agreement are each language's own, no piece is glued into
 * another. What narrows it (the biggest, a village, the days) follows after the heading's own dot, as every card's heading has its days.
 * Two meanings that read the same are one row ([same]).
 */
object MeantWords {

    /** The names behind the ids, as the book writes them. */
    class Names(val person: (Long) -> String?, val goods: (Long) -> String?, val staff: (Long) -> String?) {
        companion object { val NONE = Names({ null }, { null }, { null }) }
    }

    /** The sentence's word key, and whether its %1$s is the person, the goods, the worker, or none. */
    private enum class Of { NONE, PERSON, GOODS, STAFF }
    private class Said(val key: String, val of: Of = Of.NONE, val pick: Boolean = true)

    fun line(c: AnswerEnv, ask: Hudhud.Ask.Meant, names: Names): String? {
        val m = MeantRoute.settled(ask.meaning, ask.slots)
        val s = ask.slots
        val people = if (s.oneOf) emptyList() else s.people.mapNotNull(names.person)
        val goods = s.goods.mapNotNull(names.goods).ifEmpty { listOfNotNull(s.category ?: s.company) }
        val staff = s.staff.mapNotNull(names.staff)
        // A name that cannot be said is never left out in silence: "how much do people owe you" is no question about one man.
        if (!s.oneOf && people.size < s.people.size || s.goods.isNotEmpty() && goods.size < s.goods.size || staff.size < s.staff.size) return null
        if (m.door == "help") return AnswerBook.PAGES.firstOrNull { it.key == m.card }?.let { c.getString(it.title) }
        if (m.door == "term") return AnswerKnowledge.chipLabel(c, Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = m.card))
        val said = of(m, people.size, if (m.about == "expense") 0 else goods.size, staff.size)
        val one = when (said.of) { Of.PERSON -> people.singleOrNull(); Of.GOODS -> goods.singleOrNull(); Of.STAFF -> staff.singleOrNull(); Of.NONE -> null }
        val text = if (said.of == Of.NONE) c.getString(said.key) else c.getString(said.key, Format.isolate(one ?: return null))
        // Every name said and not in the sentence follows it: nothing that narrows the answer is left unsaid.
        val rest = (people + goods + staff + listOfNotNull(s.village, s.company.takeIf { it !in goods })).let { if (one == null) it else it - one }
        val parts = listOfNotNull(if (rest.isEmpty()) null else rest.joinToString(" / ") { Format.isolate(it) }) +
            (if (said.pick) listOfNotNull(pickWord(m), if (m.want == "count" && m.door == "book" && m.about !in setOf("balance", "customer", "stock", "staff")) W.meant_p_count else null,
                if (m.want == "date" && m.pick != "last" && said.key !in DATED) W.meant_p_date else null,
                if (m.want == "compare") W.meant_p_compare else null).map { c.getString(it) } else emptyList()) +
            listOfNotNull(
                s.by?.let(::byWord)?.takeIf { m.door == "book" && m.want == "which" && said.key != W.meant_people_village }?.let { c.getString(it) },
                s.over?.let { c.getString(W.meant_p_over, AnswerBook.money(it)) }, s.under?.let { c.getString(W.meant_p_under, AnswerBook.money(it)) },
                s.amount?.takeIf { s.over == null && s.under == null && m.door in setOf("book", "do") }?.let { AnswerBook.money(it) },
                if (m.want == "reason") c.getString(W.meant_p_why) else null,
                if (m.door == "book" && m.about !in UNTIMED || m.card in TIMED_CARDS) days(c, m, s) else null)
        return (listOf(text) + parts).dotted()
    }

    /** One and the same line: rows that read alike are one row. */
    fun same(a: String?, b: String?): Boolean = a != null && a.trim().equals(b?.trim(), ignoreCase = true)

    private val UNTIMED = setOf("balance", "stock", "scheme")
    private val TIMED_CARDS = setOf("r_commission", "r_photo", "r_bill_photo", "r_cheque_photo")
    private val DATED = setOf(W.meant_get_old, W.meant_get_old_of, W.meant_give_old, W.meant_give_old_of, W.meant_word_in, W.meant_word_in_of, W.meant_word_out,
        W.meant_expiry_of, W.meant_stock_lasts, W.meant_stock_came, W.meant_stock_counted, W.meant_profit_days, W.meant_expiry)

    /** The days it is answered over, in words, or null where none narrows it. */
    fun days(c: AnswerEnv, m: Meaning, s: MeantSlots): String? = when {
        s.from != null -> {
            val last = s.to?.let { DayMath.startOfDay(it - 1) }
            if (last == null) Format.dateOnly(s.from) + " –" else if (last <= DayMath.startOfDay(s.from)) Format.dateOnly(s.from) else Format.dateOnly(s.from) + " – " + Format.dateOnly(last)
        }
        m.`when` == "season" -> c.getString(W.meant_p_season)
        else -> MeantRoute.windowOf(m.`when`)?.let { c.getString(AnswerBook.windowWord(it)) }
    }

    /** The longest date is the last one, the nearest the first ([MeantRoute]). */
    private fun pickWord(m: Meaning): String? = when (if (m.about == "expiry") mapOf("most" to "last", "least" to "first")[m.pick].takeIf { m.want != "who" } ?: m.pick else m.pick) {
        "most" -> W.meant_p_most; "least" -> W.meant_p_least; "first" -> W.meant_p_first; "last" -> W.meant_p_last
        else -> null
    }

    private fun byWord(by: BookEngine.By): String? = when (by) {
        BookEngine.By.DAY -> W.meant_p_day; BookEngine.By.MONTH -> W.meant_p_month; BookEngine.By.VILLAGE -> W.meant_p_village
        BookEngine.By.COMPANY -> W.meant_p_company; BookEngine.By.CATEGORY -> W.meant_p_category
        else -> null
    }

    private fun of(m: Meaning, people: Int, goods: Int, staff: Int): Said {
        val out = m.side == "out"
        val him = people == 1
        val it = goods == 1
        fun s(key: String, of: Of = Of.NONE, pick: Boolean = true) = Said(key, of, pick)
        if (m.door == "do") return s(if (out) W.meant_do_out else if (m.side == "in") W.meant_do_in else W.meant_do_any, pick = false)
        if (m.door != "book") return s(when (m.card) {
            "r_photo" -> return if (him) s(W.meant_photo_of, Of.PERSON) else s(W.meant_photo)
            "r_bill_photo" -> W.meant_photo_bill; "r_cheque_photo" -> W.meant_photo_cheque; "r_warranty" -> W.meant_warranty; "r_repair" -> W.meant_repair
            "r_history" -> W.meant_history; "r_prices" -> W.meant_buyer_prices; "r_commission" -> W.meant_commission; "r_statement" -> W.meant_statement; "r_qr" -> W.meant_qr
            else -> if (m.door == "outside") W.meant_outside else W.meant_talk
        })
        val who = m.want in setOf("who", "count") || m.want == "which" && m.about == "balance"
        return when (m.about) {
            "balance" -> when {
                m.want == "date" || m.pick == "first" -> if (him) s(if (out) W.meant_give_old_of else W.meant_get_old_of, Of.PERSON, false) else s(if (out) W.meant_give_old else W.meant_get_old, pick = false)
                m.pick == "last" -> s(if (out) W.meant_give_new else W.meant_get_new, pick = false)
                him && m.side == "none" -> s(W.meant_account_of, Of.PERSON)
                him -> s(if (out) W.meant_give_of else W.meant_get_of, Of.PERSON)
                m.not -> s(if (out) W.meant_give_clear else W.meant_get_clear)
                m.side == "none" || m.want == "compare" && people < 2 -> s(W.meant_both, pick = false)
                m.want == "count" -> s(if (out) W.meant_give_count else W.meant_get_count)
                m.pick == "most" -> s(if (out) W.meant_give_most else W.meant_get_most, pick = false)
                m.pick == "least" -> s(if (out) W.meant_give_least else W.meant_get_least, pick = false)
                who || m.want == "list" || people > 1 -> s(if (out) W.meant_give_who else W.meant_get_who)
                else -> s(if (out) W.meant_give_all else W.meant_get_all)
            }
            "payment" -> when {
                him && (m.pick == "last" || m.not) -> s(if (out) W.meant_out_last_of else W.meant_in_last_of, Of.PERSON, false)
                him -> s(if (out) W.meant_out_of else W.meant_in_of, Of.PERSON)
                m.not && m.want != "date" -> s(if (out) W.meant_out_not else W.meant_in_not)
                m.want == "who" || people > 1 -> s(if (out) W.meant_out_who else W.meant_in_who)
                m.want in setOf("list", "which", "date", "count") || m.pick != "none" -> s(if (out) W.meant_out_list else W.meant_in_list)
                else -> s(if (out) W.meant_out_all else W.meant_in_all)
            }
            "sale", "purchase" -> {
                val buy = m.about == "purchase"
                when {
                    him && m.not && m.want in setOf("which", "quantity", "list") -> s(if (buy) W.meant_buy_not_what else W.meant_sale_not_what)
                    him && (m.not || m.pick == "last" && m.want in setOf("date", "amount", "yesno")) -> s(if (buy) W.meant_buy_last_of else W.meant_sale_last_of, Of.PERSON, false)
                    him -> s(if (buy) W.meant_buy_of else W.meant_sale_to, Of.PERSON)
                    m.not && (m.want == "which" || m.want == "quantity" || m.want == "list" || m.want == "reason") -> s(if (buy) W.meant_buy_not_what else W.meant_sale_not_what)
                    m.not && m.want != "date" && m.want != "yesno" -> s(if (buy) W.meant_buy_not_who else W.meant_sale_not_who)
                    (m.want == "who" || people > 1) && it -> s(if (buy) W.meant_buy_who_item else W.meant_sale_who_item, Of.GOODS)
                    m.want == "who" || people > 1 -> s(if (buy) W.meant_buy_who else W.meant_sale_who)
                    it -> s(if (buy) W.meant_buy_item else W.meant_sale_item, Of.GOODS)
                    m.want == "which" -> s(if (buy) W.meant_buy_what else W.meant_sale_what)
                    m.want in setOf("list", "date", "count") || m.pick != "none" -> s(if (buy) W.meant_buy_list else W.meant_sale_list)
                    else -> s(if (buy) W.meant_buy_all else W.meant_sale_all)
                }
            }
            "return" -> s(if (m.want == "who") W.meant_back_who else W.meant_back_what)
            "expense" -> s(if (m.want in setOf("amount", "count", "compare", "yesno", "reason", "date") && m.pick == "none") W.meant_spent_all else W.meant_spent_what)
            "cheque" -> s(if (m.not) (if (out) W.meant_cheque_out_wait else W.meant_cheque_in_wait) else if (out) W.meant_cheque_out else W.meant_cheque_in)
            "instalment" -> s(if (out) W.meant_part_out else if (m.not) W.meant_part_missed else W.meant_part)
            "promise" -> when {
                m.not -> s(if (out) W.meant_word_out_broke else W.meant_word_in_broke)
                out -> s(W.meant_word_out)
                him -> s(W.meant_word_in_of, Of.PERSON)
                else -> s(W.meant_word_in)
            }
            "expiry" -> if (it) s(W.meant_expiry_of, Of.GOODS) else s(W.meant_expiry)
            "order" -> s(if (m.not) W.meant_order_wait else W.meant_order)
            "stock" -> when {
                it && m.want == "date" -> s(if (m.not || m.pick != "none") W.meant_stock_came else W.meant_stock_lasts, Of.GOODS, false)
                it -> s(W.meant_stock_of, Of.GOODS)
                m.not -> s(W.meant_stock_out)
                m.want == "amount" || m.want == "which" && m.pick == "most" -> s(W.meant_stock_worth)
                m.want == "date" && m.pick == "last" -> s(W.meant_stock_counted, pick = false)
                m.pick == "least" || m.want == "date" -> s(W.meant_stock_low, pick = false)
                m.pick == "first" || m.pick == "last" -> s(W.meant_buy_list)
                else -> s(W.meant_stock)
            }
            "price" -> when {
                m.not -> s(W.meant_price_missing)
                out && m.want in setOf("who", "compare") && m.pick != "last" -> s(W.meant_price_cheapest, pick = false)
                !out && m.want == "who" && goods == 0 -> s(W.meant_price_own, pick = false)
                it -> s(if (out) W.meant_cost_of else W.meant_sell_of, Of.GOODS)
                else -> s(if (out) W.meant_cost else W.meant_sell)
            }
            "cash" -> s(when {
                m.not && m.want != "date" -> W.meant_cash_skipped
                !m.not && m.want in setOf("amount", "yesno", "list", "compare") && m.pick == "none" && m.`when` in setOf("none", "today") -> W.meant_cash
                else -> W.meant_cash_count
            })
            "profit" -> s(when {
                m.not -> W.meant_profit_nothing
                m.want == "who" || m.want == "list" -> W.meant_profit_who
                m.want == "date" || m.want == "count" -> W.meant_profit_days
                m.want == "which" || goods > 0 -> W.meant_profit_what
                else -> W.meant_profit
            })
            "scheme" -> s(W.meant_scheme, pick = false)
            "staff" -> when {
                out && staff == 1 -> s(W.meant_staff_pay_of, Of.STAFF)
                out -> s(W.meant_staff_pay)
                !m.not && (m.pick == "first" || m.pick == "last" && m.want != "date") -> s(W.meant_staff_list)
                m.not && m.pick != "none" || m.want in setOf("count", "compare", "date") || m.pick != "none" -> s(W.meant_staff_days, pick = m.not)
                else -> s(W.meant_staff_away)
            }
            "customer" -> when {
                him -> s(W.meant_people_of, Of.PERSON)
                m.not && m.want != "which" -> s(W.meant_people_phone)
                m.want == "which" && m.pick != "last" && m.pick != "first" -> s(W.meant_people_village)
                else -> s(W.meant_people)
            }
            else -> s(W.meant_talk)
        }
    }
}
