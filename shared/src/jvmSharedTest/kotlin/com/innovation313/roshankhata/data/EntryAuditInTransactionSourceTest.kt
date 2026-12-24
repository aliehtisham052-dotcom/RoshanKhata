package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, L3 (BC-1576): a screen wrote a khata entry's row in Who did what as a second call after the
 * entry's transaction (dao.audit after insert / edit / undo / bin / advice, on the phone and the computer). The DAO's
 * audited writes do both in one @Transaction; this holds the screens to them by reading their sources (the
 * behaviour, a failed row rolling the entry back, is EntryAuditInTransactionTest's, desktopTest, CI only).
 */
class EntryAuditInTransactionSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }

    private fun kotlinUnder(path: String): List<File> {
        assumeTrue("the app's sources are not beside this module", root != null)
        return File(root, path).walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    @Test fun noScreenWritesAnEntrysAuditRowOnItsOwn() {
        val screens = kotlinUnder("app/src/main/java") + kotlinUnder("desktop/src/main/kotlin")
        val split = screens.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, l -> if (l.contains("dao.audit(")) "${f.name}:${i + 1}" else null }
        }
        assertEquals("audit rows written apart from their write", emptyList<String>(), split)
    }

    @Test fun theAuditedWritesAreOneTransactionEach() {
        val dao = File(root ?: return, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt").readText().replace("\r\n", "\n")
        for ((fn, action) in listOf(
            "insertEntryWithItemsAudited" to "ENTRY_ADDED", "updateEntryWithItemsAudited" to "ENTRY_EDITED",
            "undoCashForSaleAudited" to "ENTRY_DELETED", "setLineAdviceAudited" to "ENTRY_EDITED")) {
            val at = dao.indexOf("suspend fun $fn(")
            assertTrue("missing $fn", at > 0)
            val head = dao.substring(dao.lastIndexOf("\n\n", at), at)
            assertTrue("$fn is a @Transaction", head.contains("@Transaction"))
            val body = dao.substring(at, dao.indexOf("\n    }\n", at))
            assertTrue("$fn writes its $action row inside", body.contains("log(AuditAction.$action, user,"))
        }
    }

    @Test fun thePhoneAndTheComputerUseThem() {
        val party = File(root ?: return, "app/src/main/java/com/innovation313/roshankhata/PartyDetailActivity.kt").readText().replace("\r\n", "\n")
        assertTrue(party.contains("dao.insertEntryWithItemsAudited(entry, items, paidNow)"))
        assertTrue(party.contains("dao.editEntryAudited(editing.entry, editing.orderedItems(), updated, items)"))
        assertTrue(party.contains("dao.undoCashForSaleAudited(saleId, gotId, amount)"))
        assertTrue(party.contains("dao.deleteEntryAudited(id, amount)"))
        val desk = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/Main.kt").readText().replace("\r\n", "\n")
        assertTrue(desk.contains("dao.insertEntryWithItemsAudited(entry, lines, d.paidNow)"))
        assertTrue(desk.contains("dao.editEntryAudited("))
    }
}
