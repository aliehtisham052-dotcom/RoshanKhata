// NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest is its first run.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** H4-15 (22 Dec 2026, BC-1611): "Urea kitna bika" told one unit's row alone; a product sold in two units lost the other. Invented goods. */
class HudhudSoldTwoUnitsTest {

    private lateinit var dir: File
    private lateinit var db: KhataDatabase

    @Before
    fun open() {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-sold").toFile()
        db = DesktopDatabase.open(dir.resolve("khata.db"))
    }

    @After
    fun close() {
        Access.resetForTest()
        db.close()
        dir.deleteRecursively()
    }

    private fun stat(qty: Double, unit: String?) = ProductStat("Urea", qty, unit, 1)

    @Test
    fun rowsOfOneProductAreAddedByTheUnitsContract() {
        val packed = Product(name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"), defaultUnit = "kg", packUnit = "bag", packSize = 50.0)
        // Two bags and ten kilos of a product whose bag is 50 kg: 110 kg.
        assertEquals(listOf(110.0 to "kg"), AnswerFacts.soldByUnit(listOf(stat(2.0, "bag"), stat(10.0, "kg")), packed, "kg"))
        // No pack set: the two are told apart, the shelf's unit first, never added.
        val plain = Product(name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"), defaultUnit = "bag")
        assertEquals(listOf(2.0 to "bag", 10.0 to "kg"), AnswerFacts.soldByUnit(listOf(stat(10.0, "kg"), stat(2.0, "bag")), plain, "bag"))
        // A line with no unit written counts in the shelf's own.
        assertEquals(listOf(5.0 to "bag"), AnswerFacts.soldByUnit(listOf(stat(2.0, "bag"), stat(3.0, null)), plain, "bag"))
        // One unit alone is told as it was sold, and nothing sold is nothing.
        assertEquals(listOf(2.0 to "bag"), AnswerFacts.soldByUnit(listOf(stat(2.0, "bag")), packed, "kg"))
        assertTrue(AnswerFacts.soldByUnit(emptyList(), plain, "bag").isEmpty())
        assertTrue(AnswerFacts.soldByUnit(listOf(stat(0.0, "bag")), plain, "bag").isEmpty())
    }

    @Test
    fun theAnswerCarriesBothUnits() = runBlocking {
        val dao = db.khataDao()
        val now = System.currentTimeMillis()
        val urea = dao.insertProduct(Product(name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"), defaultUnit = "bag"))
        val kamran = dao.insertParty(Party(name = "Kamran"))
        dao.insertEntryWithItems(
            LedgerEntry(partyId = kamran, amount = 9_000.0, isGiven = true, entryNumber = "", timestamp = now),
            listOf(EntryItem(entryId = 0, itemName = "Urea", quantity = 2.0, unit = "bag", rate = 4_000.0, productId = urea),
                EntryItem(entryId = 0, itemName = "Urea", quantity = 10.0, unit = "kg", rate = 100.0, productId = urea))
        )
        val card = AnswerBook.answer(HudhudRolesEnv(now + 1_000, viewer = false), dao,
            Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_YEAR), dao.partiesWithBalanceOnce())
        assertTrue(card.figure, card.figure!!.contains(Format.qty(2.0, "bag")) && card.figure!!.contains(Format.qty(10.0, "kg")))
    }
}
