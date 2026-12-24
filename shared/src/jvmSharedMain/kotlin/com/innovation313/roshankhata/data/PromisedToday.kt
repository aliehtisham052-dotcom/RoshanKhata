package com.innovation313.roshankhata.data

import java.util.TimeZone

/**
 * Who is to pay today and how much of it (R6a-55, 24 Dec 2026, the owner: "sirf aaj ki qist"). A customer who named today as his
 * day promised what he owes, all of it. One whose payment plan has its day today promised that instalment and no more: Home on the
 * computer counted his whole balance (50,000 for an instalment of 1,000). ONE rule for that figure and for the assistant's line
 * about a promise, so the two never differ. The instalment is the bell's: the plan's own, or what is left of the plan if less.
 */
object PromisedToday {

    /** [byDate]: he named the day himself ([amount] is his balance); else it is today's instalment. */
    data class Row(val partyId: Long, val amount: Double, val byDate: Boolean)

    /** Every one of them once, the biggest first; nobody who owes nothing, and never more than he owes. */
    suspend fun of(dao: KhataDao, parties: List<PartyWithBalance>, now: Long, tz: TimeZone = TimeZone.getDefault()): List<Row> {
        val (from, until) = DaySpans.calendarDay(now, tz)
        val named = dao.cashFlowHarvestsOnce().filter { it.at in from until until }.map { it.partyId }.toSet()
        val instalments = dao.openPlansOnce().filter { p -> p.leftToPay && (p.nextDueDate ?: return@filter false) in from until until }
            .groupBy { it.partyId }.mapValues { (_, plans) ->
                plans.sumOf { p -> minOf(p.installmentAmount?.takeIf { Money.isPositive(it) } ?: p.remaining, p.remaining) }
            }
        return parties.filter { Money.isPositive(it.balance) }.mapNotNull { p ->
            when {
                p.id in named -> Row(p.id, p.balance, byDate = true)
                else -> instalments[p.id]?.let { Row(p.id, minOf(it, p.balance), byDate = false) }
            }
        }.sortedWith(compareByDescending<Row> { it.amount }.thenBy { it.partyId })
    }
}
