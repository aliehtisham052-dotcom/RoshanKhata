// NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest is its first run.
// IT NEEDS the MONEY batch: topProductsBetween grouped by the product under its present name (H5-15b). Before that merge it fails.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** H4-15 with H5-15b (22 Dec 2026, BC-1611): what was sold under a product's old name is still that product's. Invented goods. */
class HudhudSoldAfterRenameTest {

    private lateinit var dir: File
    private lateinit var db: KhataDatabase

    @Before
    fun open() {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-renamed").toFile()
        db = DesktopDatabase.open(dir.resolve("khata.db"))
    }

    @After
    fun close() {
        Access.resetForTest()
        db.close()
        dir.deleteRecursively()
    }

    @Test
    fun salesFromBeforeARenameAreCounted() = runBlocking {
        val dao = db.khataDao()
        val now = System.currentTimeMillis()
        // Sold as "Urea", then renamed to "Urea Gold", then sold again: 2 + 3 bags of one product.
        val urea = dao.insertProduct(Product(name = "Urea Gold", nameKey = ProductName.key("Urea Gold"), normalisedName = ProductName.normalised("Urea Gold"), defaultUnit = "bag"))
        val hina = dao.insertParty(Party(name = "Hina"))
        for ((name, qty) in listOf("Urea" to 2.0, "Urea Gold" to 3.0)) dao.insertEntryWithItems(
            LedgerEntry(partyId = hina, amount = qty * 4_000.0, isGiven = true, entryNumber = "", timestamp = now),
            listOf(EntryItem(entryId = 0, itemName = name, quantity = qty, unit = "bag", rate = 4_000.0, productId = urea))
        )
        val card = AnswerBook.answer(HudhudRolesEnv(now + 1_000, viewer = false), dao,
            Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_YEAR), dao.partiesWithBalanceOnce())
        assertEquals(Format.qty(5.0, "bag"), card.figure)
    }
}
