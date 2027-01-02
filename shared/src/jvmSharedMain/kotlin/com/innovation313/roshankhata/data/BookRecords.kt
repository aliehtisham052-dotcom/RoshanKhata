package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first

/**
 * The book's records that are shown, not added up (2 Jan 2027, BC-3961, the owner: "profile photo dikhao" and the like): a picture, a
 * warranty, a repair, who changed what, a price for each kind of buyer, a worker's commission. [BookEngine] works out figures; this
 * only finds what is written. Reads only, writes nothing, and never guesses: what is not kept is an empty [Found.Rows], what may not
 * be seen is [Found.Refused].
 *
 * Who may see: the same as the screens that show them ([AnswerGate]). Repairs and warranties are the counter's own work; pictures,
 * prices by buyer and money need the reports' permission; who changed what, and commission, are the owner's.
 */
object BookRecords {

    sealed class Found<out T> {
        data class Rows<T>(val rows: List<T>) : Found<T>()
        object Refused : Found<Nothing>()
    }

    enum class PictureOf { PERSON, ENTRY, CHEQUE, CASH, BILL }

    /** A picture kept on this device ([path]; pictures do not travel by sync), and what it is of. */
    data class Picture(
        val kind: PictureOf, val id: Long, val path: String, val whoId: Long?, val who: String?, val at: Long?, val amount: Double?,
        /** The khata entry's own number, as its page writes it; null for what has none. */
        val number: String? = null,
        /** [amount] is to come to the shop (he was given it, his cheque is to be cashed: true) or to go from it (false); null: neither. */
        val owed: Boolean? = null
    )

    /** One sold line under a warranty ([KhataDao.recordWarranties]); [till] is its last day ([DayNumber]). */
    data class Warranty(
        val saleItemId: Long, val saleId: Long, val saleNumber: String, val soldAt: Long, val whoId: Long?, val who: String?,
        val item: String, val serials: String?, val till: Int
    ) {
        /** Still good on [now]'s own day: the last day counts. */
        fun holdsOn(now: Long): Boolean = DayNumber.of(now) <= till
    }

    /** What a product sells for to each kind of buyer; null where no such price is written. */
    data class Prices(val productId: Long, val name: String, val unit: String?, val sale: Double?, val credit: Double?, val wholesale: Double?, val dealer: Double?)

    /** Pictures, the newest first. [who] narrows to these people, [kinds] to these sorts, [span] to what was written in it (a person's own picture has no day). */
    suspend fun pictures(dao: KhataDao, kinds: Set<PictureOf> = PictureOf.entries.toSet(), who: Set<Long> = emptySet(), span: BookEngine.Span = BookEngine.Span.ALL): Found<Picture> {
        if (!AnswerGate.reports()) return Found.Refused
        return Found.Rows(dao.recordPictures().filter { p ->
            p.kind in kinds && p.path.isNotBlank() && (who.isEmpty() || p.whoId in who) && (p.at == null || p.at in span)
        }.sortedByDescending { it.at ?: Long.MAX_VALUE })
    }

    /** Sold lines with a warranty, the soonest to end first; [who] narrows to these buyers. */
    suspend fun warranties(dao: KhataDao, who: Set<Long> = emptySet()): Found<Warranty> =
        Found.Rows(dao.recordWarranties().filter { who.isEmpty() || it.whoId in who }.sortedBy { it.till })

    /** Repairs: the open ones, or with [state] those standing at it ([JobCard.STATES]). A billed or closed one is over. */
    suspend fun jobs(dao: KhataDao, who: Set<Long> = emptySet(), state: String? = null): Found<JobRow> =
        Found.Rows(dao.observeJobs().first().filter { j ->
            j.saleId == null && (if (state == null) j.state != JobCard.CLOSED else j.state == state) && (who.isEmpty() || j.partyId in who)
        })

    /** Who did what to one record ("transactions", 12), the newest first. The owner's alone. */
    suspend fun history(dao: KhataDao, table: String, id: Long): Found<AuditLog> =
        if (!AnswerGate.staff()) Found.Refused else Found.Rows(dao.recordHistory(table, id))

    suspend fun prices(dao: KhataDao, items: Set<Long>): Found<Prices> {
        if (!AnswerGate.reports()) return Found.Refused
        return Found.Rows(dao.productsOnce().filter { it.id in items }.map {
            Prices(it.id, it.name, it.defaultUnit, it.salePrice, it.creditPrice, it.wholesalePrice, it.dealerPrice)
        })
    }

    /** What each worker earned on his tickets over [span], by the pay page's own sum ([Commission.between]). The owner's alone. */
    suspend fun commission(dao: KhataDao, span: BookEngine.Span): Found<Pair<Long, Double>> =
        if (!AnswerGate.staff()) Found.Refused else Found.Rows(Commission.between(dao, span.from, span.to).toList().sortedByDescending { it.second })
}
