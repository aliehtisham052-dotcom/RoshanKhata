package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** BC-3016: two copies of one shop brought together after a product was renamed, or a person or product deleted, on one. */
class MergeRenamedAndBinnedTest {
    private lateinit var dir: File
    private lateinit var pcDb: KhataDatabase
    private lateinit var phoneDb: KhataDatabase
    private val pc get() = pcDb.khataDao()
    private val phone get() = phoneDb.khataDao()

    @Before fun open() = runBlocking {
        dir = Files.createTempDirectory("rk-merge").toFile()
        pcDb = DesktopDatabase.open(dir.resolve("pc.db")); phoneDb = DesktopDatabase.open(dir.resolve("phone.db"))
        val hina = pc.insertParty(Party(name = "Hina")); pc.insertParty(Party(name = "Bilal"))
        val soap = pc.findOrCreateProduct("Soap"); pc.findOrCreateProduct("Old Tea")
        sell(pc, hina, soap.id, 2.0)
        BackupCodec.restoreLedger(phone, copyOf(pc))
    }

    @After fun close() { runCatching { pcDb.close() }; runCatching { phoneDb.close() }; dir.deleteRecursively() }

    private suspend fun copyOf(dao: KhataDao) = BackupCodec.parseText(java.io.StringWriter()
        .also { BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), it) }.toString()).second!!

    private suspend fun sell(dao: KhataDao, party: Long, product: Long, n: Double) = dao.insertEntryWithItems(
        LedgerEntry(partyId = party, amount = n * 100, isGiven = true, entryNumber = ""),
        listOf(EntryItem(entryId = 0, itemName = "Soap", quantity = n, rate = 100.0, productId = product)))

    private suspend fun rename(dao: KhataDao, from: String, to: String) = dao.allProductsForBackup().single { it.name == from }
        .let { dao.updateProduct(it.copy(name = to, nameKey = ProductName.key(to), normalisedName = ProductName.normalised(to))) }

    private suspend fun sold(dao: KhataDao, name: String): Double {
        val id = dao.allProductsForBackup().single { it.name == name }.id
        return dao.allEntryItemsForBackup().filter { it.productId == id }.sumOf { it.quantity ?: 0.0 }
    }

    @Test fun `renamed here, sold there, one product with both sales`() = runBlocking {
        rename(pc, "Soap", "Soap 100g")
        sell(phone, phone.allPartiesForBackup().single { it.name == "Hina" }.id, phone.allProductsForBackup().single { it.name == "Soap" }.id, 3.0)
        val plan = BookMerge.plan(pc, copyOf(phone), "Al-Noor")
        assertEquals(listOf(1, 0), listOf(plan.entries, plan.products))
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(setOf("Soap 100g", "Old Tea"), pc.allProductsForBackup().map { it.name }.toSet())
        assertEquals("2 here + 3 there", 5.0, sold(pc, "Soap 100g"), 0.0)
    }

    @Test fun `renamed there is this book's own name still, and nothing is new`() = runBlocking {
        rename(phone, "Soap", "Soap 100g")
        assertTrue(BookMerge.plan(pc, copyOf(phone), "Al-Noor").none)
    }

    @Test fun `a new product of the same name on both is one, as before`() = runBlocking {
        pc.findOrCreateProduct("Rice"); phone.findOrCreateProduct("Rice")
        assertEquals(0, BookMerge.plan(pc, copyOf(phone), "Al-Noor").products)
    }

    @Test fun `what was deleted here does not come back by itself`() = runBlocking {
        pc.softDeleteParty(pc.allPartiesForBackup().single { it.name == "Bilal" }.id)
        pc.updateProduct(pc.allProductsForBackup().single { it.name == "Old Tea" }.copy(isDeleted = true, deletedAt = 5L))
        assertTrue(BookMerge.plan(pc, copyOf(phone), "Al-Noor").none)
        sell(phone, phone.allPartiesForBackup().single { it.name == "Hina" }.id, phone.allProductsForBackup().single { it.name == "Soap" }.id, 1.0)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(1, pc.allPartiesForBackup().count { it.name == "Bilal" })
        assertTrue("still in the bin", pc.allProductsForBackup().single { it.name == "Old Tea" }.isDeleted)
    }

    @Test fun `but it does when the other copy worked with it`() = runBlocking {
        pc.updateProduct(pc.allProductsForBackup().single { it.name == "Old Tea" }.copy(isDeleted = true, deletedAt = 5L))
        pc.softDeleteParty(pc.allPartiesForBackup().single { it.name == "Bilal" }.id)
        sell(phone, phone.allPartiesForBackup().single { it.name == "Bilal" }.id, phone.allProductsForBackup().single { it.name == "Old Tea" }.id, 4.0)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertFalse(pc.allProductsForBackup().single { it.name == "Old Tea" }.isDeleted)
        assertEquals("he owes 400 in an account that is there to see", 400.0, pc.partiesWithBalanceOnce().single { it.name == "Bilal" }.balance, 0.0)
    }
}
