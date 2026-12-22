package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import java.nio.file.Files

/** A new, empty book for one money test (22 Dec 2026). Every name and figure in these tests is invented. */
internal fun moneyBook(block: suspend (KhataDao, KhataDatabase) -> Unit) = runBlocking {
    val dir = Files.createTempDirectory("rk-money").toFile()
    val db = DesktopDatabase.open(dir.resolve("khata.db"))
    try {
        block(db.khataDao(), db)
    } finally {
        db.close()
        dir.deleteRecursively()
    }
}

/** A day in the past, noon, far enough from midnight for every zone. */
internal const val MONEY_DAY = 1_795_000_000_000L

internal suspend fun KhataDao.party(name: String, customer: Boolean = true): Long = insertParty(Party(name = name, isCustomer = customer))

internal suspend fun KhataDao.gave(party: Long, amount: Double, at: Long = MONEY_DAY, items: List<EntryItem> = emptyList()): Long =
    insertEntryWithItems(LedgerEntry(partyId = party, amount = amount, isGiven = true, entryNumber = "", timestamp = at), items)

internal suspend fun KhataDao.got(party: Long, amount: Double, at: Long = MONEY_DAY, items: List<EntryItem> = emptyList(), method: String? = null): Long =
    insertEntryWithItems(LedgerEntry(partyId = party, amount = amount, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = method), items)

internal fun goods(name: String, quantity: Double, rate: Double?, productId: Long? = null, unit: String? = "bag") =
    EntryItem(entryId = 0, itemName = name, quantity = quantity, unit = unit, rate = rate, productId = productId)

internal suspend fun KhataDao.product(name: String, cost: Double? = null, unit: String? = "bag"): Long =
    insertProduct(Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), costPrice = cost, defaultUnit = unit))
