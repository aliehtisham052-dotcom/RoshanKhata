package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A purchase written with no unit keeps its quantity and rate on both registers (BC-2502, 23 Dec 2026). */
class RegisterGoodsWithNoUnitTest {

    @Test
    fun `only the added sums hide their quantity`() = moneyBook { dao, _ ->
        val supplier = dao.party("Test Supplier Co.", customer = false)
        val at = MONEY_DAY
        dao.insertSupplierBill(
            LedgerEntry(partyId = supplier, amount = 650.0, isGiven = false, entryNumber = "", timestamp = at),
            SupplierBill(partyId = supplier, totalAmount = 650.0, billDate = at, dueDate = null, isPaidInFull = false, createdAt = at),
            listOf(BillItem(billId = 0, productName = "Demo Seed", quantity = 24.0, unit = null, rate = 25.0))
        )
        dao.gave(supplier, 50.0, items = listOf(goods("Demo Seed", 2.0, 25.0)))
        val sums = setOf("difference", "no items", "sent back")
        val rows = dao.registerPurchases(at - 1, at + 1, "difference", "no items", "sent back")
        assertEquals(setOf("Demo Seed" to false, "difference" to true, "sent back" to true), rows.map { it.itemName to it.isSum(sums) }.toSet())
        assertEquals("goods sent back are taken off in a row of their own", 600.0, rows.sumOf { it.lineAmount ?: 0.0 }, 0.0)
        assertEquals(-50.0, rows.single { it.itemName == "sent back" }.lineAmount!!, 0.0)
    }

    @Test
    fun `the phone and the computer read the one rule`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() || File(it, "settings.gradle").exists() }
        val desk = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop")
        val phone = File(root, "app/src/main/java/com/innovation313/roshankhata/data/RegisterReport.kt").readText()
        assertTrue(phone.contains("row.isSum(amountWords)"))
        for (f in listOf("RegisterPane.kt", "RegisterPrint.kt")) {
            val text = File(desk, f).readText()
            assertTrue(f, text.contains("p.isSum(sumWords)"))
            assertFalse("$f hides goods with no unit", text.contains("p.unit != null") || text.contains("p.unit?.let"))
        }
    }
}
