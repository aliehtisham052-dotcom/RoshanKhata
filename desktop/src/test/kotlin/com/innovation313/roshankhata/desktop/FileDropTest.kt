package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BackupSeal
import com.innovation313.roshankhata.desktop.FileDrop.Kind
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a dropped file is, by what is in it; and that the drop goes through the same PINs and questions as the buttons. */
class FileDropTest {
    private fun kind(name: String, text: String) = FileDrop.kindOf(name, text.toByteArray())

    @Test
    fun `a backup by its first bytes, whatever it is called`() {
        assertEquals(Kind.BACKUP, kind("RoshanKhata_Backup_2026-12-22.txt", "{\"version\":46"))
        assertEquals("a mark an editor put first", Kind.BACKUP, kind("copy (2).json", "\uFEFF\n {\"version\":46"))
        assertEquals("locked", Kind.BACKUP, kind("a_locked.txt", "RKX1....")); assertEquals(Kind.BACKUP, kind("b.txt", "RKX2...."))
        val sealedHead = "RKX2".toByteArray()
        assertTrue("the seal's own marks", BackupSeal.isSealed(sealedHead) && FileDrop.kindOf("c", sealedHead) == Kind.BACKUP)
    }

    @Test
    fun `a list, an Excel file to be told about, and what is neither`() {
        assertEquals(Kind.LIST, kind("customers.CSV", "Name,Phone\nHina Test,0300 1234567"))
        assertEquals(Kind.LIST, kind("list.xlsx", "PK\u0003\u0004"))
        assertEquals(Kind.UNKNOWN, kind("letter.txt", "Dear Hina")); assertEquals(Kind.UNKNOWN, kind("photo.jpg", "\u0000\u0001"))
        assertEquals(Kind.UNKNOWN, kind("empty.txt", ""))
        val dir = Files.createTempDirectory("rk-drop").toFile()
        assertEquals("a folder", Kind.UNKNOWN, FileDrop.kindOf(dir)); assertEquals(Kind.UNKNOWN, FileDrop.kindOf(File(dir, "gone.csv")))
        dir.deleteRecursively()
    }

    @Test
    fun `the files of a drop, and none for words dragged in`() {
        val f = File("Test.csv").absoluteFile
        assertEquals(listOf(f), FileDrop.files(CopiedFile(f)))
        assertEquals(emptyList<File>(), FileDrop.files(StringSelection("words")))
    }

    @Test
    fun `a drop asks the button's own PIN and writes nothing itself`() {
        val s = DeskSource.part("Main.kt", "fun dropped(files", "LaunchedEffect(section)")
        assertTrue(s.contains("Permission.BACKUP) { openBackup(file) }") && s.contains("Permission.EDIT_BOOK) { readCustomers(file) }"))
        assertTrue(!s.contains("restoreLedger") && !s.contains("importOpeningBalances"))
        assertTrue(DeskSource.of("RecordsPanes.kt").contains("Permission.PRICE_EDIT) { readProducts(f) }"))
    }
}
