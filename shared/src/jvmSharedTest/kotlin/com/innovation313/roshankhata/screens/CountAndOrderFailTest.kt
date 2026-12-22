package com.innovation313.roshankhata.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-085, RK-216: an order is closed only after a question, marked sent only by the owner, and each failure is said. */
class CountAndOrderFailTest {
    private val code = SharedScreenSource.all.getValue("OrdersScreen.kt")

    @Test
    fun closingAsksFirst() {
        assertTrue(SharedScreenSource.between(code, "closing?.let", "ReadBox(").contains("W.order_close_ask"))
        assertTrue(code.contains("gated { closing = o }"))
    }

    @Test
    fun handingOverIsNotSending() {
        val send = SharedScreenSource.between(code, "onSend(suppliers", "W.po_send")
        assertFalse(send.contains("setOrderStatus"))
        assertTrue(code.contains("W.order_mark_sent"))
    }

    @Test
    fun aStatusThatWasNotWrittenIsSaid() {
        val writes = Regex("""setOrderStatusAudited\(""").findAll(code).count()
        assertTrue(writes == 2 && Regex("""if \(ok\) null else words\.text\(W\.save_failed_not_saved\)""").findAll(code).count() == writes)
    }
}
