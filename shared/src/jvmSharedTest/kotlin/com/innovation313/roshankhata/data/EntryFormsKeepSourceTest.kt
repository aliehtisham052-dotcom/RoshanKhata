package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** The phone's two entry forms, held by their source (no phone runs here): what a turned screen gives back, and what an item is tied to. */
class EntryFormsKeepSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }
    @Before fun sources() = assumeTrue("the app's sources are not beside this module", root != null)
    private fun kt(name: String) = File(root, "app/src/main/java/com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")
    private val party by lazy { kt("PartyDetailActivity.kt") }
    private val entry by lazy { kt("EntryDetailActivity.kt") }

    /** BC-3108 (R2a-09, 10): the supplier's questions, their way and their reference come back with a rebuilt form. */
    @Test fun `what waits for the customer to be known is never thrown away`() {
        val sets = Regex("onCustomerKnown = ([^\n]+)").findAll(party).map { it.groupValues[1] }.toList()
        assertTrue("found ${sets.size}", sets.size >= 4)
        assertEquals("each link of the chain calls the one before", emptyList<String>(), sets.filter { !it.startsWith("{ prevKnown(); ") })
        val restore = party.substringAfter("cgRateType.check(if (restore.getBoolean(F_CASH))").substringBefore("amountOwn = restore")
        val way = restore.indexOf("checkMethod(restore.getString(F_METHOD))")
        assertTrue(way > 0 && restore.indexOf("etPaymentRef.putWhole(restore.getString(F_REF))") > way)
        assertFalse("for an I gave too", restore.substring(restore.lastIndexOf("}?.let", way), way).contains("if (!isGiven)"))
        assertTrue("the app's own Cash does not land on a kept form", party.contains("if (editing == null && restore == null) {\n                val prevKnown"))
        assertTrue(party.contains("if (restore != null) restore.getString(F_METHOD) == null else editing != null && editing.entry.paymentMethod == null"))
    }

    /** BC-3109 (R2a-11, 12): a name that changed lets go of the old product at once, and Save asks about a name nobody asked about. */
    @Test fun `the full form ties an item to the name in the box`() {
        val watcher = party.substringAfter("if (matchedFor == null || ProductName.key(s.toString()) == matchedFor) return").substringBefore("refreshRateSuggestion()")
        for (gone in listOf("matchedProductId = null", "matchedProduct = null", "selectedBatch = null", "pendingBatchId = null")) assertTrue(gone, watcher.contains(gone))
        val save = party.substringAfter("fun trySave(")
        val asks = save.indexOf("all.any { unasked(it) }")
        assertTrue("before the items are made", asks > 0 && asks < save.indexOf("val items = all.mapNotNull"))
        assertTrue("goods list, both ways", save.contains("if ((isGiven || isReturn()) && all.any { unasked(it) })"))
        assertTrue("its own batch stays when it is no longer offered", party.contains("billItemId = selectedBatch?.id ?: pendingBatchId"))
    }

    /** BC-3110 (R2a-34, 35, 36): the small Edit form changes the product and batch only with the name or a pick. */
    @Test fun `the small form keeps what was not changed`() {
        val lookup = entry.substringAfter("fun refreshBatchButton(typed: String)").substringBefore("return\n")
        assertFalse("a return's product is not dropped", lookup.contains("matchedProductId = null"))
        assertTrue(entry.contains("productId = (if (sameItem) line?.productId else null) ?: matchedProductId.takeIf { answered }"))
        assertTrue(entry.contains("sameItem -> line?.billItemId"))
        assertTrue("a new name is looked up as it is saved", entry.contains("item.copy(productId = dao.liveProductByName("))
    }

    /** BC-3109: every form asks for a product still on the list; the raw look-up, removed ones too, is the name rules' own. */
    @Test fun `no form ties goods to a removed product`() {
        val raw = listOf("app/src/main/java", "desktop/src/main/kotlin").flatMap { d ->
            File(root, d).walkTopDown().filter { it.isFile && it.extension == "kt" && it.readText().contains("productByKey(") }.map { it.name }.toList()
        }.sorted()
        // Both ask whether a new name is taken, by a removed product too.
        assertEquals(listOf("ProductDetailsDialog.kt", "ProductEdit.kt"), raw)
    }
}
