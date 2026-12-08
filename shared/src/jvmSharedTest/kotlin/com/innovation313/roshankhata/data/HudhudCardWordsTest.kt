package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The card words the 8 Dec 2026 goldens showed wrong, held where the harness can read them (the behaviour over a real book is
 * HudhudRolesMatrixTest's, desktop, CI only):
 *
 *  - BC-819: money to "the supplier" asks "which supplier?", never "which customer?"; a book with none still says to add one (BC-802);
 *  - BC-820: a list of spans says an empty span on one line in its siblings' shape, and a refusal for the role once, not per part;
 *  - BC-821: an account to delete: the how-to only to who may delete (EDIT_BOOK, the Khata list's own Delete gate).
 *
 * Drift protection, not proof (lesson 125): each reads the function's source, comment lines left out.
 */
class HudhudCardWordsTest {

    private val dir = File(HudhudRealPages.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data")

    private fun fn(file: String, head: String): String {
        val text = File(dir, file).readText().replace("\r\n", "\n")
        assertTrue("$file has no '$head'", head in text)
        return text.substringAfter(head).substringBefore("\n    private fun ").substringBefore("\n    fun ").substringBefore("\n    internal fun ")
            .split("\n").filterNot { it.trim().startsWith("//") || it.trim().startsWith("*") }.joinToString("\n")
    }

    @Test fun `money to the supplier asks which supplier and a book with none says to add one`() {
        val entry = fn("AnswerBook.kt", "private fun entry(context: AnswerEnv")
        assertTrue("the picker's question follows the side said",
            "if (ask.suppliers) W.voice_which_supplier else W.voice_which_party" in entry)
        assertTrue("a book with no supplier is still told to add one (BC-802)", "W.hudhud_entry_no_supplier" in entry)
        val strings = File(HudhudRealPages.root, "app/src/main/res/values/strings.xml").readText()
        assertTrue("the words name a supplier", "<string name=\"voice_which_supplier\">%1\$s — which supplier?</string>" in strings)
    }

    @Test fun `a list of spans says an empty span in one line and a refusal once`() {
        val both = fn("AnswerBook.kt", "private suspend fun both(context: AnswerEnv")
        assertTrue("every part refused: the refusal once",
            "halves.all { refusedOnly(context, it) == refusal }" in both && "lines = listOf(refusal), ask = ask)" in both)
        assertTrue("an empty part beside parts with a figure is one line in their shape",
            "if (shaped && one) {" in both && "lines += h.label + \": \" + h.lines.first()" in both)
        assertTrue("only beside parts with a figure", "val shaped = halves.any { it.figure != null }" in both)
        assertTrue("a refusal keeps its own line", "refusedOnly(context, h) == null" in both)
        val refused = fn("AnswerBook.kt", "private fun refusedOnly(context: AnswerEnv")
        for (w in listOf("W.hudhud_owner_only)", "W.hudhud_owner_only_exact)")) assertTrue("refusedOnly knows $w", w in refused)
    }

    @Test fun `the how-to of a delete goes only to who may delete`() {
        val remove = fn("AnswerFacts.kt", "fun remove(c: AnswerEnv")
        val order = listOf("c.viewer() -> W.viewer_refused", "AnswerGate.editBook() -> W.hudhud_remove_party", "else -> W.hudhud_remove_party_limited")
        for (o in order) assertTrue("remove: '$o'", o in remove)
        assertEquals("in this order: a read-only copy, who may, the rest", order, order.sortedBy { remove.indexOf(it) })
        val gate = File(dir, "AnswerGate.kt").readText()
        assertTrue("editBook() is Access's EDIT_BOOK", "fun editBook() = Access.can(Access.Permission.EDIT_BOOK)" in gate)
        // The Khata list's Delete asks EDIT_BOOK (AccessUi.may's default): the card follows the very gate of the screen.
        val khata = File(HudhudRealPages.root, "app/src/main/java/com/innovation313/roshankhata/KhataActivity.kt").readText()
        assertTrue("the Khata list's Delete is gated", "AccessUi.may(this, dao) { confirmDeleteSelected() }" in khata)
        val ui = File(HudhudRealPages.root, "app/src/main/java/com/innovation313/roshankhata/ui/AccessUi.kt").readText()
        assertTrue("AccessUi.may's default is EDIT_BOOK", "p: Access.Permission = Access.Permission.EDIT_BOOK" in ui)
        assertFalse("the limited words carry no how-to", Regex("""name="hudhud_remove_party_limited">[^<]*Khata list""")
            .containsMatchIn(File(HudhudRealPages.root, "app/src/main/res/values/strings.xml").readText()))
    }
}
