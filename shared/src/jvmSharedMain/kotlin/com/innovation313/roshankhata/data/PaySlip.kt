package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * A worker's salary slip for one month, every figure on its own line (R4-14, 24 Dec 2026): the phone sends these lines as a
 * message, the computer puts the same lines on a sheet to print or keep as a PDF, so the two never differ. The figures are
 * [Payroll.month]'s, as the Staff page shows them.
 */
object PaySlip {
    /** The slip's heading: whose, and which month ([from]: the month's first moment). */
    fun title(words: Words, person: Staff, from: Long): String =
        words.text(W.staff_slip_title, Format.isolate(person.name), DateWords.format("MMMM yyyy", from))

    /** The lines under the heading. */
    fun lines(words: Words, person: Staff, m: Payroll.Month): List<String> = listOfNotNull(
        words.text(W.staff_salary_line, Format.moneyLtr(person.monthlySalary)),
        words.text(W.staff_counts, m.absent.toString(), m.half.toString(), m.leave.toString()),
        if (m.commission == 0.0) null else words.text(W.staff_commission_line, Format.moneyLtr(m.commission)),
        words.text(W.staff_money, Format.moneyLtr(m.earned), Format.moneyLtr(m.advances), Format.moneyLtr(m.paid)),
        when {
            m.due > Money.halfCoin -> words.text(W.staff_due, Format.moneyLtr(m.due))
            m.due < -Money.halfCoin -> words.text(W.staff_overpaid, Format.moneyLtr(-m.due))
            else -> words.text(W.staff_settled)
        }
    )

    /** The whole slip as a message, the shop's name on top when it has one. */
    fun message(words: Words, shop: String, person: Staff, m: Payroll.Month, from: Long): String =
        (listOf(shop.trim(), title(words, person, from)) + lines(words, person, m)).filter { it.isNotBlank() }.joinToString("\n")
}
