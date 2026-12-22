package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-189: a refusal that failed says it is not refused; "the book could not be opened" read as safely closed. */
class WarisRefuseFailedWordsTest {

    private val src = BatchSource.code("WarisActivity.kt")

    @Test fun `a refusal carries its own failure through both ways it can fail`() {
        val refuse = BatchSource.body(src, "refuse")
        assertEquals("the exception and the relays' answer", 2, Regex("R\\.string\\.waris_refuse_failed").findAll(refuse).count())
        assertFalse(refuse.contains("waris_open_failed"))
    }

    @Test fun `no action but opening the book says the book could not be opened`() {
        assertFalse(BatchSource.body(src, "act").contains("waris_open_failed"))
        assertFalse(BatchSource.body(src, "whyWord").contains("waris_open_failed"))
        assertTrue(src.contains("failed: Int = R.string.waris_action_failed, done:"))
        val open = src.substringAfter("private fun askOpen(").substringBefore("private fun askForget(")
        assertTrue(open.contains("waris_open_failed"))
        assertEquals(Regex("waris_open_failed").findAll(open).count(), Regex("waris_open_failed").findAll(src).count())
    }

    @Test fun `removing an heir who has asked says the request is still open`() {
        assertTrue(src.contains("if (asked) R.string.waris_refuse_failed else R.string.waris_action_failed"))
    }

}
