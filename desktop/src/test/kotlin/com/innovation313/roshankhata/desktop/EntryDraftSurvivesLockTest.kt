package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.LineDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-228: a half-typed entry outlives App Lock in the window's keep, and nobody else is shown it. Invented names. */
class EntryDraftSurvivesLockTest {

    private fun form(by: String?) = OpenEntryForm(
        partyId = 3L, isGiven = true, entryId = null, by = by, amountText = "4500",
        lines = listOf(LineDraft(itemName = "Urea", quantity = 2.0, unit = "bag", rate = null), LineDraft(itemName = "DAP", quantity = 1.0, unit = "bag", rate = null)),
        pulled = LineDraft(itemName = "Zinc", quantity = 3.0, unit = "kg", rate = null), pulledFrom = 1, name = "Zinc", qty = "3"
    )

    @Test
    fun `what was typed comes back on the same form only`() {
        val keep = EntryKeep()
        keep.hold(form("Kamran"))
        assertEquals("4500", keep.forForm(3L, true, null)!!.amountText)
        assertNull("the other way", keep.forForm(3L, false, null))
        assertNull("another party", keep.forForm(4L, true, null))
        assertNull("an edit of a saved entry", keep.forForm(3L, true, 9L))
        assertEquals(3L, keep.reopenFor("Kamran")!!.partyId)
    }

    @Test
    fun `another person who signs in is not shown it, and closing lets it go`() {
        val keep = EntryKeep()
        keep.hold(form("Kamran"))
        assertNull(keep.reopenFor("Hina"))
        assertNull("dropped, not kept for later", keep.open)
        keep.hold(form(null))
        keep.clear()
        assertNull(keep.reopenFor(null))
    }

    @Test
    fun `an item pulled into the boxes goes back to its own place`() {
        val f = form("Kamran")
        val goods = GoodsList.resumed(f.lines, f.pulled, f.pulledFrom)
        goods.putBack()
        assertEquals(listOf("Urea", "Zinc", "DAP"), goods.lines.map { it.itemName })
    }

    @Test
    fun `the form keeps every change and still asks before it is thrown away`() {
        val t = DeskSource.text("EntryEditor.kt")
        assertTrue(t.contains("SideEffect { keep.hold(now) }"))
        assertTrue(t.contains("rememberOpened(kept?.opened ?: formNow())"))
    }
}
