package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-251: a cheque that was not cleared or bounced simply let its list go, and was believed done. */
class ChequeRefusalSaidTest {

    @Test
    fun `written says nothing, refused and failed each say their own words`() {
        assertNull(settleRefusal(Result.success(true)))
        assertEquals(W.cheque_edit_not_pending, settleRefusal(Result.success(false)))
        assertEquals(W.save_failed_not_saved, settleRefusal(Result.failure(IllegalStateException("locked"))))
    }

    @Test
    fun `no settle hides its own failure from the stamp`() {
        val s = paneSource("ChequesPane.kt")
        assertFalse(s.contains("runCatching { dao.settleCheque(ch.id, status) }.getOrDefault(false)"))
        assertTrue(s.contains("if (refused != null) notSettled = words.text(refused)"))
        assertTrue("putting one back is said too", s.contains("if (!back) notSettled ="))
    }
}
