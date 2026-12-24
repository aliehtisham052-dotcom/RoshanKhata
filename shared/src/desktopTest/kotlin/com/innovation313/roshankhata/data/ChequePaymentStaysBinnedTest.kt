package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-3103 (the reader's R2a-04): a cheque's clearing taken back put its "I got" in the bin, and the bin offered it alone. Brought back,
 * and the cheque then cleared for real, 50,000 was received twice. Invented names and sums.
 */
class ChequePaymentStaysBinnedTest {
    private suspend fun cleared(dao: KhataDao, who: Long): Pair<Long, Long> {
        val id = dao.insertCheque(Cheque(partyId = who, amount = 50_000.0, isReceived = true, chequeNumber = "000123", dueDate = MONEY_DAY))
        return id to dao.clearCheque(id, "Cheque", now = MONEY_DAY)!!
    }

    @Test fun `the payment is not offered, not brought back, and the cheque clears once`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); dao.gave(hina, 50_000.0)
        val (cheque, pay) = cleared(dao, hina)
        assertTrue(dao.takeBackClearing(cheque, bounced = false))
        assertEquals("not in the bin's list", emptyList<Long>(), dao.observeDeletedEntries().first().map { it.id })
        assertFalse("refused, and said so by false", dao.restoreFromBin(BinTable.ENTRIES, pay))
        assertEquals(50_000.0, dao.liveBalance(hina), 0.0)
        assertNotNull(dao.clearCheque(cheque, "Really"))
        assertFalse("nor after it cleared for real", dao.restoreFromBin(BinTable.ENTRIES, pay))
        assertEquals("received once", 0.0, dao.liveBalance(hina), 0.0)
        // The thirty days end it, as any other row of the bin.
        dao.purgeOldEntries(System.currentTimeMillis() + 1_000L)
        assertEquals(null, dao.getEntry(pay))
    }

    @Test fun `a cheque payment he deleted himself comes back as before`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val (cheque, _) = cleared(dao, hina)
        val own = dao.got(hina, 50_000.0, method = PaymentMethod.CHEQUE)
        dao.softDeleteOwnEntries(listOf(own), now = MONEY_DAY + 5)
        dao.takeBackClearing(cheque, bounced = true, now = MONEY_DAY + 9)
        assertEquals(listOf(own), dao.observeDeletedEntries().first().map { it.id })
        assertTrue(dao.restoreFromBin(BinTable.ENTRIES, own))
        // Two things of one moment: only the cheque's own payment is held back.
        val cash = dao.got(hina, 10.0, method = PaymentMethod.CASH); dao.softDeleteOwnEntries(listOf(cash), now = MONEY_DAY + 9)
        assertTrue(dao.restoreFromBin(BinTable.ENTRIES, cash))
    }
}
