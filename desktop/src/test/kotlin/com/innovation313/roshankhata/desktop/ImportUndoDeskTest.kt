package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CsvImport
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.words.desktopWords
import java.nio.file.Files
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2414: the computer takes the last import back as the phone does: PIN, count, question, then the one shared write. */
class ImportUndoDeskTest {

    @Test
    fun `on the computer's own book the last import goes to the bin and its file comes in again`() {
        val dir = Files.createTempDirectory("rk-import-undo").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            runBlocking {
                val dao = db.khataDao()
                val rows = listOf(CsvImport.Row("Ali Test", null, 1_500.0), CsvImport.Row("Hina Test", null, -700.0))
                assertEquals(2, dao.importOpeningBalances(rows, "Opening balance"))
                assertEquals(2, dao.lastImportCount())
                assertEquals(2 to 0, dao.undoImport())
                assertEquals("no longer offered", 0, dao.lastImportCount())
                assertTrue(dao.partiesWithBalanceOnce().isEmpty())
                val again = CsvImport.incoming(rows, dao.partiesWithBalanceOnce(), dao.partiesHoldingImport())
                assertEquals(listOf("Ali Test", "Hina Test"), again.fresh.map { it.name })
            }
        } finally { db.close(); dir.deleteRecursively() }
    }

    @Test
    fun `the result says who went, and who stayed only when someone did`() {
        val words = desktopWords(Locale.ENGLISH)
        assertEquals("Sent to the Recycle Bin: 3", importUndoneText(words, 3, 0))
        assertEquals("Sent to the Recycle Bin: 2\n\nKept in the khata, they have newer entries: 1", importUndoneText(words, 2, 1))
    }

    @Test
    fun `the PIN comes first, then the question, and only its yes writes`() {
        val main = DeskSource.of("Main.kt")
        val ask = main.between("fun askUndoImport()", "fun openBackup(")
        assertTrue(ask.indexOf("Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK)") in 0 until ask.indexOf("undoing = people to by"))
        assertFalse("asking writes nothing", ask.contains("dao.undoImport("))
        assertEquals("one place writes it", 1, Regex("""dao\.undoImport\(""").findAll(main).count())
        assertTrue(main.between("undoing?.let { (people, by) ->", "told?.let {").contains("dao.undoImport(allowedBy = by)"))
        val dialogs = DeskSource.of("ImportCsv.kt")
        assertTrue(dialogs.substringAfter("fun UndoImportDialog(").substringBefore("\n\n").let { it.contains("W.import_undo_body, people") && it.contains("danger = true") })
    }

    @Test
    fun `offered when an import ends, and in the list's menu while there is one to undo`() {
        val main = DeskSource.of("Main.kt")
        assertTrue(main.contains("ImportDoneDialog(added, onUndo = { imported = null; askUndoImport() }"))
        assertTrue(main.contains("onUndoImport = if (undoable > 0) ({ askUndoImport() }) else null"))
        assertTrue("an undone import does not hold its own file back", main.contains("dao.partiesHoldingImport())"))
        val done = DeskSource.of("ImportCsv.kt").substringAfter("fun ImportDoneDialog(").substringBefore("\n}\n")
        assertTrue("Enter is OK, never the undo", done.contains("word(W.import_undo), onUndo, kind = ButtonKind.STANDARD") && done.contains("word(W.ok), onClose, kind = ButtonKind.ACCENT"))
        assertTrue(DeskSource.of("KhataList.kt").contains("word(W.import_undo)"))
    }
}
