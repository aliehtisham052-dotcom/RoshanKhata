package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * The small truths of the reader's R2a on the phone's screens (BC-3112 to BC-3114), held by their source: no phone runs here. And the
 * places where a fault was planted for the reader and no test would have caught it (it stood in his copy only).
 */
class PhoneTellsTheTruthSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }
    @Before fun sources() = assumeTrue("the app's sources are not beside this module", root != null)
    private fun kt(name: String) = File(root, "app/src/main/java/com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")
    private fun desk(name: String) = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$name").readText().replace("\r\n", "\n")

    /** From [declaration] to the closing brace at its own indent. */
    private fun body(text: String, declaration: String): String {
        val at = text.indexOf(declaration); assertTrue("no $declaration", at >= 0)
        val indent = text.substring(text.lastIndexOf('\n', at) + 1).takeWhile { it == ' ' }
        return text.substring(at, text.indexOf("\n$indent}\n", at))
    }

    // ---- BC-3112

    @Test fun `a delete backed out of deletes nothing, and its undo is written down`() {
        val party = kt("PartyDetailActivity.kt")
        assertTrue(body(party, "private suspend fun askDeletePair(").contains("setOnCancelListener { if (cont.isActive) cont.resume(null) }"))
        assertTrue(party.contains("askDeletePair(pair.entryNumber) ?: return@launch"))
        assertTrue(party.contains("AppScope.launch { dao.undoEntryDelete(entryIds) }"))
        assertTrue("oldest first within one moment too", party.contains("filtered.asReversed().sortedBy { it.entry.timestamp }"))
        assertTrue(party.contains("if (Money.isNegative(currentBalance)) R.string.limit_warning_message_credit"))
    }

    @Test fun `an owner that could not be read changes nothing`() {
        val check = kt("ui/LinkedEntry.kt")
        assertTrue(check.indexOf("read.exceptionOrNull()?.let") in 1 until check.indexOf("if (owner == null) { go()"))
        assertFalse(desk("EntryReceipt.kt").contains("entryOwner(e.id) }.getOrNull()"))
        assertFalse(desk("Main.kt").contains("entryOwner(e.id) }.getOrNull()"))
    }

    @Test fun `the khata list says and asks what is so`() {
        val khata = kt("KhataActivity.kt")
        assertEquals("count and filter by one rule", 2, Regex("\\.isSettled\\b").findAll(khata).count())
        assertTrue(khata.contains("is CsvRead.Failed -> getString(R.string.import_csv_not_read)"))
        assertFalse("a failed read is not an empty file", khata.contains("getOrDefault(CsvRead.Empty)"))
        assertFalse("a side nobody said is asked, never I gave", khata.contains("isGiven ?: true") || khata.contains("safeSide ?: true"))
        assertTrue(khata.contains("read.isGiven?.let(open) ?: askSide("))
    }

    @Test fun `a bill keeps his day and his supplier, and the bin says what became of a row`() {
        val bills = kt("BillsActivity.kt")
        assertTrue(bills.contains("bill.billDate?.takeIf { android.text.format.DateUtils.isToday(draft.billDate) } ?: draft.billDate"))
        assertTrue(bills.contains("parties.firstOrNull { !it.isCustomer && it.name == name }"))
        assertFalse(kt("RecycleBinActivity.kt").contains("|| item !is BinItem.DeletedParty"))
    }

    @Test fun `an old sale's paper goes by what he was`() {
        assertTrue(kt("EntryDetailActivity.kt").contains("EntryKind.asCustomer(e.entryKind, party.isCustomer)"))
        assertTrue(desk("EntryReceipt.kt").contains("EntryKind.asCustomer(e.entryKind, isCustomer)"))
    }

    /** BC-3113 (R2a-42, decided 23 Dec 2026). */
    @Test fun `a written sale's season asks the right, on both`() {
        val season = body(kt("EntryDetailActivity.kt"), "private fun renderSeason(")
        assertTrue(season.indexOf("AccessUi.edit(this, dao)") in 1 until season.indexOf("dao.setEntrySeasonAudited("))
        assertTrue(season.contains("(R.id.btnSeason).visibility = if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) View.GONE"))
        assertTrue(desk("EntryReceipt.kt").contains("Gates.edit { choosingSeason = true }"))
    }

    /** BC-3114 (R2a-38, decided 23 Dec 2026): the bill's photo is on the screen and in no picture that leaves. */
    @Test fun `the receipt picture leaves the bill's photo out`() {
        val picture = body(kt("EntryDetailActivity.kt"), "private fun receiptPicture(): Bitmap")
        assertTrue("the live card is drawn only without one", picture.contains("if (!night && !billPhoto) return Bitmap"))
        val hidden = picture.indexOf("copy.findViewById<View>(R.id.blockBillPhoto).visibility = View.GONE")
        assertTrue(hidden > picture.indexOf("mirrorReceipt(card, copy)") && hidden < picture.indexOf("copy.measure("))
    }

    // ---- the planted places

    @Test fun `deleting several entries asks the right first`() {
        val several = body(kt("PartyDetailActivity.kt"), "private fun confirmDeleteSelectedEntries()")
        assertTrue(several.indexOf("AccessUi.may(this, dao) { confirmDeleteSelectedEntries() }) return") in 1 until several.indexOf("MaterialAlertDialogBuilder"))
    }

    @Test fun `suppliers are counted as suppliers`() {
        for (f in listOf("KhataActivity.kt", "LedgerReportActivity.kt")) {
            val counted = Regex("R\\.plurals\\.(\\w+), (customers|customersOnly|suppliers|it), \\2").findAll(kt(f)).map { it.groupValues[2] to it.groupValues[1] }.toList()
            assertTrue("$f: $counted", counted.isNotEmpty() && counted.all { (who, word) -> word == if (who.startsWith("customers")) "customer_count" else "supplier_count" })
        }
    }

    @Test fun `Restored is said after the row came back, once`() {
        val restore = body(kt("RecycleBinActivity.kt"), "private fun restore(item: BinItem)")
        assertEquals(1, Regex("R\\.string\\.restored\\b").findAll(restore).count())
        assertTrue(restore.indexOf("dao.restoreFromBin(") < restore.indexOf("if (reason == null)") && restore.indexOf("if (reason == null)") < restore.indexOf("R.string.restored"))
    }

    @Test fun `a refused or failed change of kind is said`() {
        val kind = body(kt("EntryDetailActivity.kt"), "private fun renderKind(")
        assertTrue(kind.contains("runCatching { dao.setEntryKind(e.id, to, allowedBy = by) }.getOrElse { com.innovation313.roshankhata.data.EntryKind.Refusal.LINKED }"))
        assertTrue(kind.contains("if (refused != null") && kind.contains("R.string.entry_kind_refused"))
    }

    @Test fun `a picked day is the phone's own midnight on every form`() {
        for (f in listOf("PlansActivity.kt", "BillsActivity.kt", "ChequesActivity.kt")) {
            val s = kt(f)
            assertFalse(f, s.contains("TimeZone.getTimeZone(") || s.contains("Calendar.getInstance(java.util.TimeZone") || s.contains("ZoneOffset.UTC"))
        }
        assertTrue(body(kt("PlansActivity.kt"), "private fun askNextDue(").contains("Calendar.getInstance().apply {"))
    }

    @Test fun `the kept bill picture is read off the main thread`() {
        val show = body(kt("BillsActivity.kt"), "private fun showBillPhoto(")
        assertTrue(show.contains("withContext(Dispatchers.IO) { BillPhoto.load(path) }"))
        assertEquals("and only there", 1, Regex("BillPhoto\\.load\\(|BitmapFactory").findAll(show).count())
    }
}
