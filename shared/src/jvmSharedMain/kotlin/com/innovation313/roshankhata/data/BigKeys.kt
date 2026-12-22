package com.innovation313.roshankhata.data

/**
 * What a backup's big tables point at, and nothing else (17 Nov 2026, the audit's L001): the ids and pointers of its
 * entries, goods lines, counter tickets and their lines and payments, as numbers. A restore that reads a big file a
 * page at a time ([BackupCodec.readPages]) cannot hold the rows to check them; it keeps these instead, and the list
 * path feeds the very same keys from its lists ([BackupCodec]'s parseRoot), so the two can never judge a file apart.
 *
 * Two rules live here. [orphans]: a row whose PARENT the file does not carry (an entry with no party, a goods line with
 * no entry, a ticket's line with no ticket) is a hole, and a file with holes is refused. [pairKept], [productKept] and
 * [billLineKept]: a note a row stands without — the other half of a cash sale (3 Nov 2026 audit, C1), and since
 * 22 Dec 2026 (B-01) the product or the batch it names — is cleared when it leads nowhere, never counted as a hole.
 * Until then a supplier bill deleted for good left its sold batches' numbers on the sales, and every copy of such a
 * book was refused whole. Plain Kotlin on purpose: the shared harness runs its test.
 */
class BigKeys {
    private var entryIds = LongArray(1024)
    private var entryCount = 0
    private var sorted = true
    private val saleIds = HashSet<Long>()

    // How many rows point at each id: a hole is counted once per row, as the lists counted it.
    private val entryParty = HashMap<Long, Int>()
    private val entryProduct = HashMap<Long, Int>()
    private val entryBillItem = HashMap<Long, Int>()
    private val itemEntry = HashMap<Long, Int>()
    private val itemProduct = HashMap<Long, Int>()
    private val itemBillItem = HashMap<Long, Int>()
    private val lineSale = HashMap<Long, Int>()
    private val lineProduct = HashMap<Long, Int>()
    private val lineBillItem = HashMap<Long, Int>()
    private var products: Set<Long> = emptySet()
    private var billLines: Set<Long> = emptySet()

    /** How many entries were taken. */
    val entries: Int get() = entryCount

    private fun bump(m: HashMap<Long, Int>, id: Long) { m[id] = (m[id] ?: 0) + 1 }

    /** One khata entry: its id, its party and the product and bill line it may name. */
    fun entry(id: Long, partyId: Long, productId: Long?, billItemId: Long?) {
        if (entryCount == entryIds.size) entryIds = entryIds.copyOf(entryIds.size * 2)
        if (entryCount > 0 && id < entryIds[entryCount - 1]) sorted = false
        entryIds[entryCount++] = id
        bump(entryParty, partyId)
        productId?.let { bump(entryProduct, it) }
        billItemId?.let { bump(entryBillItem, it) }
    }

    /** One goods line: the entry it belongs to and the product and bill line it may name. */
    fun entryItem(entryId: Long, productId: Long?, billItemId: Long?) {
        bump(itemEntry, entryId)
        productId?.let { bump(itemProduct, it) }
        billItemId?.let { bump(itemBillItem, it) }
    }

    /** One counter ticket. */
    fun sale(id: Long) { saleIds += id }

    /** One line or payment of a ticket, by the ticket it belongs to. */
    fun saleLine(saleId: Long, productId: Long? = null, billItemId: Long? = null) {
        bump(lineSale, saleId)
        productId?.let { bump(lineProduct, it) }
        billItemId?.let { bump(lineBillItem, it) }
    }

    /** The products and bill lines the file carries, read before [productKept], [billLineKept] and [lostLinks] are asked. */
    fun carries(productIds: Set<Long>, billItemIds: Set<Long>) {
        products = productIds
        billLines = billItemIds
    }

    /** A row's product as the restore writes it: kept when the file carries it, else cleared (B-01). */
    fun productKept(id: Long?): Long? = id?.takeIf { it in products }

    /** A row's batch (the bill line it came from) as the restore writes it: kept when the file carries it, else cleared (B-01). */
    fun billLineKept(id: Long?): Long? = id?.takeIf { it in billLines }

    /** Whether the file carries the entry [id]. */
    fun hasEntry(id: Long): Boolean {
        if (!sorted) {
            java.util.Arrays.sort(entryIds, 0, entryCount)
            sorted = true
        }
        return java.util.Arrays.binarySearch(entryIds, 0, entryCount, id) >= 0
    }

    /** A cash-sale pairing as the restore writes it: kept when its other half is in the file, else cleared (C1). */
    fun pairKept(paired: Long?): Long? = paired?.takeIf { hasEntry(it) }

    private fun missing(m: Map<Long, Int>, has: (Long) -> Boolean) = m.entries.sumOf { (id, n) -> if (has(id)) 0 else n }

    /**
     * The rows of the big tables whose parent the file does not carry: an entry's party, a goods line's entry, a
     * ticket's line's or payment's ticket. [partyIds] are the file's own parties.
     */
    fun orphans(partyIds: Set<Long>): Int =
        missing(entryParty) { it in partyIds } + missing(itemEntry) { hasEntry(it) } + missing(lineSale) { it in saleIds }

    /** How many product and batch numbers of the big tables lead nowhere in the file, and are cleared ([carries] first). */
    fun lostLinks(): Int =
        listOf(entryProduct, itemProduct, lineProduct).sumOf { m -> missing(m) { it in products } } +
            listOf(entryBillItem, itemBillItem, lineBillItem).sumOf { m -> missing(m) { it in billLines } }
}
