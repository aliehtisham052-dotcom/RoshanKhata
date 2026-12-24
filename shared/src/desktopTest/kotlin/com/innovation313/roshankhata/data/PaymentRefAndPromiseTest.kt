package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3210 and BC-3211 (23 Dec 2026). Invented figures. */
class PaymentRefAndPromiseTest {

    @Test
    fun `a reference found in the cashbook brings its amount, so another amount is another payment`() = moneyBook { dao, _ ->
        dao.insertCashEntry(CashEntry(amount = 700.0, isIncome = true, category = "Sale", timestamp = MONEY_DAY, paymentRef = "TEST778899"))
        val use = dao.cashWithPaymentRef(" test778899", MONEY_DAY - 1)!!
        assertEquals(PaymentRefUse(MONEY_DAY, null, 700.0), use)
        assertNull(dao.cashWithPaymentRef("TEST778899", MONEY_DAY + 1))
    }

    @Test
    fun `a promised day and its history are written together, or not at all`() = moneyBook { dao, db ->
        val ali = dao.party("Ali Test")
        dao.promiseDay(ali, MONEY_DAY)
        dao.promiseDay(ali, MONEY_DAY)
        dao.promiseDay(ali, null)
        dao.promiseDay(ali, null)
        assertEquals(listOf("$MONEY_DAY", "0"), dao.auditInOrder().filter { it.action == AuditAction.PROMISE_SET }.map { it.detail })
        // The log cannot be written: the day is not either.
        db.syncSql().write { exec("CREATE TRIGGER no_log BEFORE INSERT ON audit_log BEGIN SELECT RAISE(ABORT, 'full'); END") }
        assertTrue(runCatching { runBlocking { dao.promiseDay(ali, MONEY_DAY + 5) } }.isFailure)
        assertNull(dao.getParty(ali)!!.harvestPromise)
    }
}
