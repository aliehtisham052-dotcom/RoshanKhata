package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-004: a double click on Save wrote the money twice. Two presses, one row; invented names only. */
class EntrySaveOnceTest {

    @Test
    fun `two presses while the first is being written make one entry`() = runBlocking {
        val dir = Files.createTempDirectory("rk-once").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            val dao = db.khataDao()
            val kamran = dao.insertParty(Party(name = "Kamran"))
            val saving = Saving()
            val gate = CompletableDeferred<Unit>()
            coroutineScope {
                val press = { saving.run(this) { gate.await(); dao.insertEntry(LedgerEntry(partyId = kamran, amount = 5_000.0, isGiven = true, entryNumber = "RK-1")); Unit } }
                press()
                assertTrue("set in the click itself", saving.busy)
                press()
                gate.complete(Unit)
            }
            assertEquals(1, dao.allEntriesForBackup().size)
            assertFalse("let go when it is over", saving.busy)
        } finally {
            db.close(); dir.deleteRecursively()
        }
    }

    @Test
    fun `both forms wait while the window writes, and last time's goods are added once`() {
        val editor = DeskSource.text("EntryEditor.kt")
        assertTrue(editor.contains("enabled = amount != null && !busy && !checking.busy"))
        assertTrue(editor.contains("if (busy || checking.busy) return"))
        assertTrue(editor.contains("repeating.run(scope) {") && editor.contains("enabled = !repeating.busy"))
        assertTrue(DeskSource.text("PartyForm.kt").contains("!phoneRefused && !busy && !saving.busy"))
    }
}
