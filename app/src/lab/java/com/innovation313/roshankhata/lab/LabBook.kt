package com.innovation313.roshankhata.lab

import android.content.Context
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.data.get

/** A small invented book for Khata Lab, written only into an EMPTY book and only when the owner taps for it. ONLY in the lab build. */
object LabBook {
    private const val DAY = 24L * 60 * 60 * 1000

    private class Line(val daysAgo: Int, val amount: Double, val given: Boolean, val item: String? = null)
    private class Who(val name: String, val phone: String?, val customer: Boolean, val lines: List<Line>)

    private val PEOPLE = listOf(
        Who("Karim Bakhsh", "0300 1234567", true, listOf(Line(40, 5000.0, true, "cheeni"), Line(12, 2000.0, false), Line(0, 1500.0, true, "cooking oil"))),
        Who("Nadeem", "0300 7654321", true, listOf(Line(25, 3200.0, true), Line(3, 3200.0, false))),
        Who("Shabana", "0300 0000001", true, listOf(Line(60, 7500.0, true, "chawal"), Line(1, 500.0, false))),
        Who("Ghulam Rasool", "0300 0000002", true, listOf(Line(15, 12000.0, true))),
        Who("Yasin", null, true, listOf(Line(8, 900.0, true), Line(8, 400.0, false))),
        Who("Tariq Traders", "0300 0000003", false, listOf(Line(20, 20000.0, false), Line(5, 8000.0, true)))
    )
    private val GOODS = listOf(Triple("cheeni", "kg", 150.0), Triple("cooking oil", "litre", 520.0), Triple("chawal", "kg", 320.0), Triple("sabun", "pcs", 90.0))

    /** People and goods written; null when the book is not empty. On a background thread. */
    suspend fun fill(c: Context): Pair<Int, Int>? {
        val dao = KhataDatabase.get(c.applicationContext).khataDao()
        if (dao.partiesWithBalanceOnce().isNotEmpty()) return null
        val now = System.currentTimeMillis()
        for ((name, unit, price) in GOODS) {
            dao.insertProduct(Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), defaultUnit = unit, salePrice = price))
        }
        for (p in PEOPLE) {
            val id = dao.insertParty(Party(name = p.name, phone = p.phone, isCustomer = p.customer, createdAt = now - 90 * DAY))
            for (l in p.lines) {
                dao.insertEntry(LedgerEntry(partyId = id, amount = l.amount, isGiven = l.given, entryNumber = "", itemName = l.item, timestamp = now - l.daysAgo * DAY))
            }
        }
        return PEOPLE.size to GOODS.size
    }
}
