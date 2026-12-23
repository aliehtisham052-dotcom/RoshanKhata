package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.auditCodeWord
import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-248: the codes the receipt writes in Who did what are read in the reader's words. */
class AuditDetailWordsTest {

    @Test
    fun `each code this page writes has its word`() {
        val t = DeskSource.text("EntryReceipt.kt")
        assertTrue(t.contains("e.id, \"signature\")") && t.contains("dao.setEntrySeasonAudited(e.id,"))   // the season's row is written with it, in the book (BC-2503)
        assertEquals(W.sig_label, auditCodeWord("signature"))
        assertEquals(W.tile_seasons, auditCodeWord("season"))
        assertNull(auditCodeWord("Kamran"))
    }
}
