package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * J2 (7 Dec 2026, the review of 71e8de8, D1): `SentKind.PDF` was never written. Invoice, debit-note and credit-note PDFs shared from
 * their screens (InvoicesActivity's Share, WhatsApp send and previews, EntryDetailActivity's debit note, CounterSaleActivity's credit
 * note) never reached the send log, so "aaj kis ko PDF bheji" counted none. BC-753's lesson: a log is only as true as its every write
 * path. Two halves:
 *  - the pure rule that finds a document's customer ([HudhudSendLog.partyOfDocument]): the khata entry it was made from, back through
 *    the documents it was converted from, never a loop, never a guess from the typed name;
 *  - a SOURCE check of the phone's code (it compiles only in CI): every PDF the app hands on — PdfShare.open / present /
 *    presentStatement, a raw ACTION_SEND of "application/pdf" — either names its customer for the log or is a whole-book report.
 * Invented ids.
 */
class HudhudSendLogPathsTest {

    private val docs = mapOf(
        1L to HudhudSendLog.DocLink(sourceEntryId = 501L, sourceDocId = null),   // an invoice made from a khata sale
        2L to HudhudSendLog.DocLink(sourceEntryId = null, sourceDocId = 1L),     // a challan made from it
        3L to HudhudSendLog.DocLink(sourceEntryId = null, sourceDocId = 2L),     // and on again
        4L to HudhudSendLog.DocLink(sourceEntryId = null, sourceDocId = null),   // typed from scratch: a name snapshot only
        5L to HudhudSendLog.DocLink(sourceEntryId = null, sourceDocId = 6L),     // a damaged loop
        6L to HudhudSendLog.DocLink(sourceEntryId = null, sourceDocId = 5L),
        7L to HudhudSendLog.DocLink(sourceEntryId = 777L, sourceDocId = null)    // its entry has no customer any more
    )
    private val entries = mapOf(501L to 42L, 777L to null)

    private fun party(doc: Long) = HudhudSendLog.partyOfDocument(doc, { docs[it] }, { entries[it] })

    @Test fun `a document made from a khata entry is that customer's, through every step of its chain`() {
        assertEquals(42L, party(1L))
        assertEquals(42L, party(2L))
        assertEquals(42L, party(3L))
    }

    @Test fun `a document typed from scratch, a loop, a missing row or an entry without a customer is nobody's`() {
        assertEquals(0L, party(4L))
        assertEquals(0L, party(5L))
        assertEquals(0L, party(99L))
        assertEquals(0L, party(7L))
        assertEquals(0L, party(0L))
    }

    @Test fun `a chain longer than MAX_CHAIN is not followed for ever`() {
        val long = (1L..100L).associateWith { HudhudSendLog.DocLink(if (it == 100L) 501L else null, if (it == 100L) null else it + 1) }
        assertEquals(0L, HudhudSendLog.partyOfDocument(1L, { long[it] }, { entries[it] }))
        assertEquals(42L, HudhudSendLog.partyOfDocument(100L - HudhudSendLog.MAX_CHAIN + 1, { long[it] }, { entries[it] }))
    }

    // ---- BC-796: a PDF sent to a number is logged for the document's customer only when it is his number ----

    @Test fun `the same number written any way is the same man, and a blank or short one is nobody`() {
        assertTrue(HudhudSendLog.samePhone("0300 1234567", "+92 300-1234567"))
        assertTrue(HudhudSendLog.samePhone("03001234567", "923001234567"))
        // Urdu's own digits, as a keyboard may type them.
        assertTrue(HudhudSendLog.samePhone("۰۳۰۰۱۲۳۴۵۶۷", "03001234567"))
        assertTrue(!HudhudSendLog.samePhone("03001234567", "0300 0000001"))
        assertTrue(!HudhudSendLog.samePhone("03001234567", "0300 7654321"))
        assertTrue(!HudhudSendLog.samePhone(null, null))
        assertTrue(!HudhudSendLog.samePhone("", ""))
        assertTrue(!HudhudSendLog.samePhone("123", "123"))
        assertTrue(!HudhudSendLog.samePhone("03001234567", null))
        assertEquals("3001234567", HudhudSendLog.phoneKey("+92 (300) 123-4567"))
    }

    @Test fun `a document sent to another number than its customer's is logged for nobody, never the wrong man`() {
        assertEquals(42L, HudhudSendLog.partyIfSentTo(42L, "0300 1234567", "+923001234567"))
        // The invoice's customer was changed to another man (another number) after it was made from 42's sale.
        assertEquals(0L, HudhudSendLog.partyIfSentTo(42L, "0300 1234567", "0300 7654321"))
        // The customer has no number saved: the chat cannot be shown to be his.
        assertEquals(0L, HudhudSendLog.partyIfSentTo(42L, null, "0300 7654321"))
        assertEquals(0L, HudhudSendLog.partyIfSentTo(0L, "0300 1234567", "0300 1234567"))
    }

    @Test fun `the WhatsApp send of an invoice logs through the number it went to`() {
        val text = sources.getValue("com/innovation313/roshankhata/InvoicesActivity.kt")
        val start = text.indexOf("private fun sendPdfToCustomer(")
        assertTrue(start >= 0)
        val fn = text.substring(start, text.indexOf("\n    /**", start))
        assertTrue("the WhatsApp send logs by the number it went to: $fn", fn.contains("logSent(sentPartyTo(invoiceId, full.customerPhone))"))
        assertTrue("the WhatsApp send never logs the source's party unchecked", !fn.contains("logSent(sentPartyOf("))
        val helper = text.substring(text.indexOf("private suspend fun sentPartyTo("))
        assertTrue(helper.substringBefore("\n    }").contains("HudhudSendLog.partyIfSentTo(party, saved, sentTo)"))
    }

    // ---- the phone's share paths ----

    private val root: File = listOf("../app/src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val sources: Map<String, String> = root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }
        .associate { it.relativeTo(root).path.replace('\\', '/') to it.readText() }

    /** A call's `sentParty = <something other than 0L>` argument. */
    private val NAMES_PARTY = Regex("\\bsentParty\\s*=(?!=)\\s*(?!0L\\b)")

    /** Reports of the whole book, no customer's paper: nothing to log. */
    private val wholeBook = setOf("LedgerReportActivity.kt", "InspectorReportActivity.kt", "RegisterReportActivity.kt")

    private fun isWholeBook(path: String) = path.substringAfterLast('/') in wholeBook

    /** The text of a call's arguments, from its "(" to the matching ")". */
    private fun argsAt(text: String, open: Int): String {
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                '(' -> depth++
                ')' -> { depth--; if (depth == 0) return text.substring(open, i + 1) }
            }
        }
        return text.substring(open)
    }

    /** Every call of [call] outside PdfShare itself, as (file, its arguments). */
    private fun calls(call: String): List<Pair<String, String>> = sources.flatMap { (path, text) ->
        if (path.endsWith("ui/PdfShare.kt")) emptyList()
        else Regex(Regex.escape(call) + "\\(").findAll(text).map { m -> path to argsAt(text, m.range.last) }.toList()
    }

    @Test fun `every PDF opened, presented or shared for a customer names him for the send log`() {
        var checked = 0
        for (call in listOf("PdfShare.open", "PdfShare.present", "PdfShare.presentStatement")) {
            for ((path, args) in calls(call)) {
                if (isWholeBook(path)) continue
                checked++
                // The named argument itself, never 0L: "takeIf { sentParty > 0L }" or a misspelt name is no customer passed.
                assertTrue("$path: $call$args does not pass sentParty to the send log", NAMES_PARTY.containsMatchIn(args))
            }
        }
        // Invoices (one open, every way through openPdf), the debit note, the credit note, two statements: the scan is not empty.
        assertTrue("only $checked customer PDF paths found", checked >= 5)
    }

    @Test fun `a PDF shared straight to another app is only a whole-book report or the preview that logs it`() {
        for ((path, _) in calls("PdfShare.shareDirect")) {
            if (isWholeBook(path)) continue
            assertTrue("$path shares a PDF straight to another app", path.endsWith("PdfPreviewActivity.kt"))
            val text = sources.getValue(path)
            val after = text.substring(text.indexOf("PdfShare.shareDirect("))
            assertTrue("the preview's Share does not log", after.substringBefore("\n            }").contains("SendLog.record("))
            // BC-753's guard: the customer travels to the preview in these extras.
            assertTrue(text.contains("EXTRA_SENT_PARTY") && text.contains("EXTRA_SENT_KIND"))
        }
    }

    @Test fun `every raw ACTION_SEND of a PDF writes the send log in the same function`() {
        var checked = 0
        for ((path, text) in sources) {
            if (path.endsWith("ui/PdfShare.kt") || isWholeBook(path)) continue
            for (m in Regex("Intent\\(Intent\\.ACTION_SEND\\)").findAll(text)) {
                val rest = text.substring(m.range.first)
                if (!rest.take(300).contains("\"application/pdf\"")) continue
                checked++
                val fn = rest.substring(0, listOf("\n    private fun ", "\n    fun ", "\n    private suspend fun ", "\n    /**")
                    .map { rest.indexOf(it).let { i -> if (i < 0) rest.length else i } }.minOrNull()!!)
                assertTrue("$path: a PDF sent with ACTION_SEND is not logged", fn.contains("logSent(") || fn.contains("SendLog.record("))
            }
        }
        assertTrue("only $checked raw PDF sends found (InvoicesActivity has two)", checked >= 2)
    }
}
