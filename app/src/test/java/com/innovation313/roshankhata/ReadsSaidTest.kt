package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A read that fails is said, with a way to try again: never a closed app, an empty page or a "0" (23 Dec 2026, BC-3150 to BC-3152). */
class ReadsSaidTest {

    private val root: File = listOf(File("."), File("..")).first { File(it, "shared/src").isDirectory }
    private fun text(rel: String) = PhoneSources.code(File(root, rel).readText())
    private val shared = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata"

    @Test fun `the screens' own reads are caught the one way`() {
        fun body(file: String, name: String) = PhoneSources.body(PhoneSources.kt(file), name)
        for (name in listOf("countStock", "adjustStock", "showValuation", "refresh"))
            assertTrue(name, body("ProductsActivity.kt", name).contains("ReadFailed.read("))
        assertTrue(body("DuplicateCustomersActivity.kt", "refresh").contains("ReadFailed.read("))
        assertTrue(body("ui/BatchBuyersDialog.kt", "show").contains("ReadFailed.read("))
        assertTrue(body("ChequesActivity.kt", "observe").split("catch { failed(it) }").size == 4)
        assertTrue(body("FollowUpActivity.kt", "observeDebtors").contains("ReadFailed.say("))
    }

    @Test fun `orders say it on the phone and the computer, and no empty order stands for an unread one`() {
        for (f in listOf("$shared/screens/OrdersScreen.kt", "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/OrdersPane.kt")) {
            val s = text(f)
            assertTrue(f, s.contains("readOrSay { Automations.reorder(") || s.contains("readOrSay { com.innovation313.roshankhata.data.Automations.reorder("))
            assertFalse(f, s.contains("getOrDefault(emptyList()) }\n                val (supplier"))
            assertFalse(f, s.contains("withContext(Dispatchers.IO) { dao.orderWithLines("))
        }
    }

    @Test fun `an expiry count that was not read is no figure`() {
        val fefo = text("$shared/data/Fefo.kt")
        assertTrue(fefo.contains("fun observeExpiringCount(dao: KhataDao, cutoff: Long): Flow<Int?>"))
        assertTrue(PhoneSources.kt("BillsActivity.kt").contains("if (count == null) \"—\""))
    }

    @Test fun `notes not read are not no notes, and saved is said only once on disk`() {
        val store = PhoneSources.code(PhoneSources.kt("data/NotebookStore.kt"))
        assertFalse(store.contains(".apply()"))
        assertTrue(PhoneSources.kt("NotebookActivity.kt").contains("if (notesFailed) ReadFailedRow.add(list)"))
    }

    @Test fun `a writer of an entry that cannot be checked does not open it`() {
        val s = PhoneSources.body(PhoneSources.kt("ui/LinkedEntry.kt"), "check")
        assertTrue(s.indexOf("ReadFailed.say(") in 0 until s.indexOf("go(); return@withContext"))
        assertFalse(s.contains("getOrNull() }"))
    }
}
