package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PlanRefused
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.Locale

/** RK-252 (H4-06): a supplier's name typed on a bill went to the first account of that name, a customer's too, unsaid. */
class BillTypedNameTest {

    private fun <T> withBook(block: suspend (com.innovation313.roshankhata.data.KhataDao) -> T): T {
        val dir = Files.createTempDirectory("rk-typedname").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        return try { runBlocking { block(db.khataDao()) } } finally { db.close(); dir.deleteRecursively() }
    }

    @Test
    fun `two of one name are asked about, one is that party, none is new`() = withBook { dao ->
        dao.insertParty(Party(name = "Shahbaz Ahmed", phone = "0300 0000001", isCustomer = false))
        dao.insertParty(Party(name = "shahbaz ahmed ", phone = "0300 0000002", isCustomer = true))
        val kamran = dao.insertParty(Party(name = "Kamran", phone = "0300 1234567", isCustomer = true))
        val parties = dao.partiesWithBalanceOnce()
        assertTrue(PartyPick.resolve(parties, "Shahbaz Ahmed", null) is PartyPick.Found.Many)
        val one = PartyPick.resolve(parties, "kamran", null) as PartyPick.Found.One
        assertEquals(kamran, one.party.id)
        assertTrue("a customer: the form warns before it saves", one.party.isCustomer)
        assertEquals(PartyPick.Found.None, PartyPick.resolve(parties, "Hina Seeds", null))
    }

    @Test
    fun `the form takes the one rule and stops on a customer's name`() {
        val s = paneSource("BillForm.kt").between("fun saveNow(apart: Boolean = false) {", "DialogFrame(")
        assertTrue("a way to a supplier's own account of that name", paneSource("BillForm.kt").contains("saveNow(apart = true)"))
        assertTrue(s.contains("PartyPick.resolve(parties, typed, null)"))
        assertTrue(s.contains("supplierId = who.party.id; if (who.party.isCustomer) return"))
        assertTrue(s.contains("W.pick_which_party"))
        assertFalse("no first-of-that-name of its own", s.contains("parties.firstOrNull { it.name"))
    }

    /** RK-002: whose plan it may be, by the same book. */
    @Test
    fun `a plan is for who owes, or a customer who owes nothing yet`() = withBook { dao ->
        fun entry(id: Long, amount: Double, gave: Boolean) = com.innovation313.roshankhata.data.LedgerEntry(partyId = id, amount = amount, isGiven = gave, entryNumber = "")
        val hina = dao.insertParty(Party(name = "Hina Seeds", phone = null, isCustomer = false))
        val kamran = dao.insertParty(Party(name = "Kamran", phone = null, isCustomer = true))
        val asad = dao.insertParty(Party(name = "Asad", phone = null, isCustomer = true))
        val nida = dao.insertParty(Party(name = "Nida Traders", phone = null, isCustomer = false))
        dao.insertEntryNumbered(entry(hina, 50_000.0, false))
        dao.insertEntryNumbered(entry(asad, 200.0, false))
        val may = dao.partiesWithBalanceOnce().associate { it.id to mayHavePlan(it) }
        assertEquals("the shop owes her", false, may[hina])
        assertEquals("he owes nothing yet", true, may[kamran])
        assertEquals("paid ahead: the shop owes him", false, may[asad])
        assertEquals("a settled supplier", false, may[nida])
        assertTrue(Money.isZero(dao.partiesWithBalanceOnce().single { it.id == nida }.balance))
    }

    @Test
    fun `a refused plan says who owes whom`() {
        val words = desktopWords(Locale.ENGLISH)
        assertTrue(planFailText(words, PlanRefused(PlanRefused.Why.YOU_OWE), -50_000.0).contains("50,000"))
        assertEquals(words.text(W.save_failed_not_saved), planFailText(words, IllegalStateException("disk full"), 0.0))
    }
}
