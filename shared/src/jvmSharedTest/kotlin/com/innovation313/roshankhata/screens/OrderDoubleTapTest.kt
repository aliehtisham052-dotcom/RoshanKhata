package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-213, RK-004: Save waits from the tap until the write ends, and a rebuilt screen is not offered what is being written. */
class OrderDoubleTapTest {
    private val code = SharedScreenSource.all.getValue("OrdersScreen.kt")

    @Test
    fun theLatchIsSetBeforeTheWriteAndClearedAfterIt() {
        val write = SharedScreenSource.between(code, "fun write(", "var startedLow")
        val on = write.indexOf("setSaving(true)")
        assertTrue(on in 0 until write.indexOf("AppScope.launch"))
        assertTrue(write.indexOf("setSaving(false)") > write.indexOf("block()"))
        assertTrue(write.indexOf("keep?.write(null)") in on until write.indexOf("AppScope.launch"))
    }

    @Test
    fun everySaveAsksTheLatch() {
        assertTrue(code.contains("!draft.saving && draft.problem() == null"))
        assertTrue(code.contains("!goods.saving && goods.problem() == null"))
        assertTrue(Regex("""enabled = [^\n]*&& !draft\.saving""").findAll(code).count() == 2)
        val count = SharedScreenSource.all.getValue("StockCountForm.kt")
        assertTrue(count.contains("if (!draft.saving) onSave()") && count.contains("&& !draft.saving"))
        assertTrue("nothing is kept while it is written", code.contains("if (goods.saving) null") && code.contains("if (order.saving) null"))
    }
}
