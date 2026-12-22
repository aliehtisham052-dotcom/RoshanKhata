// NOT COMPILED OR RUN where it was written (Room and the desktop words need Gradle): CI's :shared:desktopTest is its first run.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * F-02 (22 Dec 2026, BC-1613): the phone's sheet read the balances once, when it opened. Kamran owed 5,000; 2,000 came in from another device
 * while the sheet stood open; asked again, Hudhud still said 5,000. Each question reads the book now, card and voice from one reading.
 */
class HudhudSheetFreshBalanceTest {

    private lateinit var dir: File
    private lateinit var db: KhataDatabase

    @Before
    fun open() {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-fresh").toFile()
        db = DesktopDatabase.open(dir.resolve("khata.db"))
    }

    @After
    fun close() {
        Access.resetForTest()
        db.close()
        dir.deleteRecursively()
    }

    @Test
    fun aPaymentTakenWhileTheSheetIsOpenIsInTheNextAnswer() = runBlocking {
        val dao = db.khataDao()
        val now = System.currentTimeMillis()
        val kamran = dao.insertParty(Party(name = "Kamran"))
        dao.insertEntry(LedgerEntry(partyId = kamran, amount = 5_000.0, isGiven = true, entryNumber = "", timestamp = now - 60_000))
        val env = HudhudRolesEnv(now, viewer = false)
        val ask = Hudhud.Ask.Parties(listOf(kamran))
        // As the sheet does it: a reading of its own for each question.
        suspend fun asked() = AnswerBook.answer(env, dao, ask, dao.partiesWithBalanceOnce()).figure
        assertEquals(AnswerBook.money(5_000.0), asked())
        dao.insertEntry(LedgerEntry(partyId = kamran, amount = 2_000.0, isGiven = false, entryNumber = "", timestamp = now))
        assertEquals(AnswerBook.money(3_000.0), asked())
    }

    @Test
    fun theSheetReadsTheBookForEveryQuestion() {
        val sheet = File(listOf("../app/src/main/java", "app/src/main/java").map(::File).first { it.isDirectory },
            "com/innovation313/roshankhata/ui/HudhudSheet.kt").readText()
        val answer = sheet.substring(sheet.indexOf("private fun answer("), sheet.indexOf("private fun sessionOver("))
        assertTrue(answer.indexOf("parties = readParties()") in 0 until answer.indexOf("val known = parties.await()"))
    }
}
