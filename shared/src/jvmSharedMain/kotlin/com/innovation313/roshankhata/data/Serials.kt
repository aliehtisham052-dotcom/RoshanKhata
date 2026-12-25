package com.innovation313.roshankhata.data

/**
 * The number of the very piece sold — a phone's IMEI, a fan's serial, a battery's code (schema 47). A sale line keeps the
 * numbers of its pieces as text, one to a line ([SaleItem.serials]); a return names the ones that came back.
 *
 * A number is kept in one spelling: 0-9 whatever keyboard typed it, capitals, no spaces or dashes inside. So the number read
 * off the box, typed or scanned, finds the piece.
 */
object Serials {
    /** The one spelling of a number. */
    fun key(s: String): String = Digits.toLatin(s).filter { it.isLetterOrDigit() }.uppercase(java.util.Locale.ROOT)

    /** The numbers in [text], one to a line or parted by commas, each once. */
    fun of(text: String?): List<String> = parts(text).distinct()

    private fun parts(text: String?): List<String> = text.orEmpty().split('\n', '\r', ',', '،', ';', '؛', '|').map { key(it) }.filter { it.isNotEmpty() }

    /** [text] as the book keeps it; null when it holds no number. */
    fun kept(text: String?): String? = of(text).takeIf { it.isNotEmpty() }?.joinToString("\n")

    /** The first number standing twice among [texts] (one ticket's lines); null when each piece has its own. */
    fun twice(texts: List<String?>): String? {
        val seen = HashSet<String>()
        return texts.flatMap { parts(it) }.firstOrNull { !seen.add(it) }
    }

    /** [all] without [back], in their order. */
    fun less(all: String?, back: Collection<String>): List<String> = of(all).filter { it !in back }

    /** [line]'s numbers dealt out over the parts it was split into by batch ([parts], [Fefo.split]), as many to each as its pieces. */
    fun spread(line: SaleItem, parts: List<SaleItem>, product: Product?): List<SaleItem> {
        val all = of(line.serials)
        if (all.isEmpty() || parts.size < 2) return parts
        var at = 0
        return parts.mapIndexed { i, p ->
            val room = if (i == parts.lastIndex) all.size - at else (p.quantity * Units.factor(product, p.unit) + 1e-9).toInt().coerceAtMost(all.size - at)
            val mine = all.subList(at, at + room); at += room
            p.copy(serials = mine.takeIf { it.isNotEmpty() }?.joinToString("\n"))
        }
    }

    /**
     * The numbers a returned line brings back: those named, which must be [sold]'s own and still with the customer; none named, and it is all
     * that is left of the line, all of them. A part of a line with none named keeps none — nobody said which piece it was.
     */
    suspend fun back(dao: KhataDao, sold: SaleItem, line: SaleReturnItem): String? {
        if (sold.serials == null) return null
        val left = less(sold.serials, dao.serialsBackOf(sold.id).flatMap { of(it) }.toSet())
        val named = of(line.serials)
        val one = Units.factor(sold.productId?.let { dao.productById(it) }, sold.unit)
        val pieces = line.quantity * one
        // Three batteries and one number written: one battery back is not that one unless it is said (BC-3844).
        val out = (sold.quantity - dao.returnedOfLine(sold.id)) * one
        if (named.isEmpty()) return left.takeIf { it.isNotEmpty() && pieces + 1e-9 >= out }?.joinToString("\n")
        if (named.any { it !in left } || named.size > pieces + 1e-9) throw ReturnMath.Refused(ReturnMath.Problem.BAD_SERIAL)
        return named.joinToString("\n")
    }

    /** Of a ticket's lines, the numbers already back, by line: what the return form leaves out. */
    suspend fun backOf(dao: KhataDao, items: List<SaleItem>): Map<Long, List<String>> =
        items.filter { it.serials != null }.associate { i -> i.id to dao.serialsBackOf(i.id).flatMap { of(it) } }

    /** How many pieces one of each line's unit is (a box of 12), for the lines that carry numbers: the return form counts the ticks by it. */
    suspend fun piecesOf(dao: KhataDao, items: List<SaleItem>): Map<Long, Double> =
        items.filter { it.serials != null }.associate { i -> i.id to Units.factor(i.productId?.let { dao.productById(it) }, i.unit) }

    /** One piece the shop sold: which ticket and line, to whom, till when it is covered, and how it stands. */
    data class Sold(
        val serial: String,
        val saleId: Long,
        val saleNumber: String,
        val soldAt: Long,
        val partyId: Long?,
        val customer: String?,
        val phone: String?,
        val itemName: String,
        val rate: Double,
        val warrantyTill: Int?,
        /** The return that brought it back, and when; null while the customer has it. */
        val returnNumber: String? = null,
        val returnedAt: Long? = null
    ) {
        val isBack: Boolean get() = returnedAt != null

        /** Still covered on [today] ([DayNumber]); null when no warranty was given or the piece came back. */
        fun covered(today: Int): Boolean? = if (isBack) null else warrantyTill?.let { it >= today }
    }

    /**
     * Every time the shop sold the piece [typed] names, newest first ("whose phone is this, is it still under warranty").
     * The whole number, or at least [MIN_PART] of its characters: the last six are what is read aloud over a phone.
     */
    suspend fun find(dao: KhataDao, typed: String): List<Sold> {
        val want = key(typed)
        if (want.length < MIN_PART) return emptyList()
        // The number typed whole stands before those that only hold it.
        return read(dao, want, FOUND) { want in it }.sortedWith(compareByDescending<Sold> { it.serial == want }.thenByDescending { it.soldAt })
    }

    private suspend fun read(dao: KhataDao, part: String, limit: Int, wanted: (String) -> Boolean): List<Sold> {
        val rows = dao.soldSerialLines(part, limit)
        val back = if (rows.isEmpty()) emptyList() else dao.returnedSerialLines(part)
        val out = ArrayList<Sold>()
        for (r in rows) for (n in of(r.serials)) {
            if (!wanted(n)) continue
            val b = back.firstOrNull { it.saleItemId == r.saleItemId && n in of(it.serials) }
            out += Sold(n, r.saleId, r.saleNumber, r.timestamp, r.partyId, r.customer, r.phone, r.itemName, r.rate, r.warrantyTill, b?.returnNumber, b?.timestamp)
        }
        return out
    }

    /**
     * The newest sale one of [numbers] still stands on: sold and not back. Of any length, and however many sales hold a like number; a long
     * ticket's numbers are looked for in one read of the lines that carry any, not one read each (BC-3848).
     */
    suspend fun standing(dao: KhataDao, numbers: Set<String>): Sold? = when {
        numbers.isEmpty() -> null
        numbers.size <= ONE_BY_ONE -> numbers.flatMap { n -> read(dao, n, Int.MAX_VALUE) { it == n } }
        else -> read(dao, "", Int.MAX_VALUE) { it in numbers }
    }?.filter { !it.isBack }?.maxByOrNull { it.soldAt }

    private const val ONE_BY_ONE = 3
    private const val FOUND = 200

    const val MIN_PART = 4

    /** A ticket sells a piece the book says a customer has: a slip of the scanner, or a piece bought back. The owner says which. */
    class AlreadySold(val piece: Sold) : IllegalArgumentException("sale refused: ${piece.serial} was sold on ${piece.saleNumber}")
}

/** A sold line that carries numbers ([KhataDao.soldSerialLines]). */
data class SerialLine(
    val saleItemId: Long, val saleId: Long, val saleNumber: String, val timestamp: Long, val partyId: Long?, val customer: String?,
    val phone: String?, val itemName: String, val rate: Double, val serials: String?, val warrantyTill: Int?
)

/** A returned line that names pieces ([KhataDao.returnedSerialLines]). */
data class SerialBack(val saleItemId: Long?, val returnNumber: String, val timestamp: Long, val serials: String?)
