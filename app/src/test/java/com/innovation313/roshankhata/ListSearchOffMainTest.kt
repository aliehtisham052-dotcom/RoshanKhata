package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, M3: a customer's screen searched, sorted and wrote out every line at each key (and worked
 * out each line's balance on every change of the book), and the counter's Recent sales and Returns lists did the same
 * with 60 days of tickets — all on the main thread, 0.1-1 s a key on a wholesaler's book. A SOURCE check, as
 * KhataVoiceOffMainTest (Robolectric's main looper is the test thread). Holds that each list is worked out in a function
 * that reads only its arguments and runs through LatestRender (off the main thread, the newest asking only, LatestRenderTest)
 * or on Dispatchers.Default, and that the main thread only shows the answer. The Windows customer page, which filtered
 * the same way on the thread that draws, is held to produceState on Dispatchers.Default.
 */
class ListSearchOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val repo: File = root.absoluteFile.parentFile.parentFile.parentFile.let { if (File(it, "desktop").isDirectory) it else it.parentFile }
    private val detail = File(root, "com/innovation313/roshankhata/PartyDetailActivity.kt").readText()
    private val counter = File(root, "com/innovation313/roshankhata/CounterSaleActivity.kt").readText()
    private val latest = File(root, "com/innovation313/roshankhata/ui/LatestRender.kt").readText()

    /** A member function's text, from its declaration to the closing brace at the class's member indent. */
    private fun body(source: String, name: String, indent: String = "    "): String {
        val start = source.indexOf("fun $name(").let { if (it >= 0) it else source.indexOf("fun <T> $name(") }
        assertTrue("no fun $name", start >= 0)
        val end = source.indexOf("\n$indent}\n", start)
        assertTrue("$name has no end", end > start)
        return source.substring(start, end)
    }

    /** What a function run off the main thread must never touch: the screen, its words, its fields. */
    private val screen = listOf(
        "getString(", "findViewById", "adapter", "Toast", "tvNoEntries", "etSearchEntries", "currentRows", "selectedEntryIds",
        "allRows", "entryDateRange", "entrySortMode", "box.text", "runOnUiThread"
    )

    @Test fun `the customer screen's search and sort run off the main thread and only the newest is shown`() {
        val render = body(detail, "renderEntries")
        assertTrue("renderEntries does not hand the work to LatestRender", render.contains("entryRender.show(compute = { arrangeEntries(rows, query, range, sort) })"))
        for (work in listOf(".filter", "sortedBy", "Format.money(", "UnitWords.label(", "adapter.submit(")) {
            assertFalse("renderEntries does $work on the main thread", render.contains(work))
        }
        assertTrue(detail.contains("private val entryRender by lazy { com.innovation313.roshankhata.ui.LatestRender(lifecycleScope) }"))
        // Every whole-list search of the screen is inside arrangeEntries.
        val arrange = body(detail, "arrangeEntries")
        assertTrue(arrange.contains("EntrySearch.matches(e, goods, query)") && arrange.contains("sortedByDescending"))
        assertFalse("Format.money(e.amount) is searched outside arrangeEntries", detail.replace(arrange, "").contains("listOfNotNull(e.note, e.entryNumber, Format.money(e.amount))"))
        for (touch in screen) assertFalse("arrangeEntries touches $touch off the main thread", arrange.contains(touch))
        // Shown only while the screen is there, from the rows the search was made of.
        val show = body(detail, "showEntries")
        assertTrue(show.contains("if (isFinishing || isDestroyed) return"))
        assertTrue(show.contains("adapter.submit(sorted)") && show.contains("if (rows.isEmpty())"))
    }

    @Test fun `each line's balance is worked out off the main thread when the book changes`() {
        val observe = body(detail, "observeEntries")
        assertTrue("the collector does not hop to Dispatchers.Default", observe.contains("withContext(Dispatchers.Default) { ledgerRows(newestFirst) }"))
        assertTrue("the collector no longer drops a reading a newer one replaced", observe.contains("collectLatest"))
        assertFalse("the collector sums the whole book on the main thread", observe.substringAfter("collectLatest").contains("running +="))
        val rows = body(detail, "ledgerRows")
        assertTrue(rows.contains("running +=") && rows.contains("orderedItems()"))
        for (touch in screen) assertFalse("ledgerRows touches $touch off the main thread", rows.contains(touch))
    }

    @Test fun `the counter's ticket and return lists are searched and written out off the main thread`() {
        for ((list, lines, search) in listOf(
            Triple("showRecent", "ticketLines", "SaleSearch.matching("),
            Triple("showReturns", "returnLines", "SaleSearch.matchingReturns(")
        )) {
            val shown = body(counter, list)
            assertTrue("$list does not write the first list out off the main thread", shown.contains("withContext(Dispatchers.Default) { $lines("))
            assertTrue("$list does not search as typed through LatestRender", shown.contains("searchAsTyped(box, render, find = { q -> $lines("))
            assertTrue("$list's search goes on after its list is closed", shown.contains(".setOnDismissListener { render.cancel() }"))
            assertTrue(shown.contains("if (isFinishing || isDestroyed) return@launch"))
            for (work in listOf(search, "Format.money(", "fun refresh(")) assertFalse("$list does $work on the main thread", shown.contains(work))
            val off = body(counter, lines)
            assertTrue(off.contains(search) && off.contains("Format.money("))
            for (touch in screen) assertFalse("$lines touches $touch off the main thread", off.contains(touch))
        }
        val typed = body(counter, "searchAsTyped")
        assertTrue(typed.contains("render.show(SEARCH_PAUSE_MS, compute = { find(query) }, shown = show)"))
        // The words are read off the box on the main thread, before the work is handed over.
        assertTrue(typed.indexOf("val query = box.text.toString()") in 0 until typed.indexOf("render.show("))
    }

    @Test fun `LatestRender cancels the search before it and shows only the newest`() {
        val show = latest.substring(latest.indexOf("fun <T> show("), latest.indexOf("fun cancel("))
        assertTrue(show.contains("job?.cancel()"))
        assertTrue(show.contains("val mine = ++asked"))
        assertTrue("a search's answer is shown without checking it is the newest", show.contains("if (mine != asked) return@launch"))
        assertTrue(show.contains("withContext(work) { compute() }"))
        assertTrue(latest.contains("private val work: CoroutineDispatcher = Dispatchers.Default"))
        val cancel = latest.substring(latest.indexOf("fun cancel("))
        assertTrue(cancel.contains("asked++") && cancel.contains("job?.cancel()"))
    }

    @Test fun `the Windows customer page filters its entries off the thread that draws`() {
        val pane = File(repo, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/KhataCustomer.kt").readText()
        assertTrue(pane.contains("produceState<LedgerShown?>(null, entries, goodsOf, query, oldestFirst, days)"))
        assertTrue(pane.contains("withContext(Dispatchers.Default) { ledgerShown(entries, goodsOf, window, query, oldestFirst) }"))
        assertTrue("an account's rows could show under another's head", pane.contains("key(party.id) {"))
        val helper = pane.substring(pane.indexOf("internal fun ledgerShown("))
        assertFalse("the entries are filtered on the thread that draws", pane.replace(helper, "").contains("entries.filter {"))
        assertFalse("the days are grouped on the thread that draws", pane.replace(helper, "").contains("shown.groupBy"))
    }
}
