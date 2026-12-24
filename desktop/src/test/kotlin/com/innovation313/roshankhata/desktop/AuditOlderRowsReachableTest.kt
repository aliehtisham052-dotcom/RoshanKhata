package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** H5-05b: the rows of Who did what older than the newest 500 can be reached. */
class AuditOlderRowsReachableTest {

    @Test
    fun `a full page offers the next rows`() {
        val t = DeskSource.text("AccessDialogs.kt")
        assertTrue(t.contains("remember(again, limit) { dao.observeAudit(limit)"))
        assertTrue(t.contains("if (rows.size >= limit) item(key = \"more\")") && t.contains("limit += AUDIT_PAGE"))
    }
}
