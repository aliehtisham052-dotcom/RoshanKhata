package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudStages.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The stage classifier of the baseline's report (invented readings only; no sentence anywhere). */
class HudhudStagesTest {
    private fun c(expected: String, got: String, exact: Boolean = false) = HudhudStages.classify(expected.split('|'), got, exact)

    @Test fun rightReadingHasNoStage() {
        assertNull(c("Figure:TO_GET|Figure:NOT_PAID", "Figure:NOT_PAID"))
        assertNull(c("Cashbook", "Cashbook:TODAY"))
        assertNull(c("Entry", "Entry", exact = true))
    }

    @Test fun askedBackOrUnknownIsHeld() {
        assertEquals(Stage.HELD, c("Figure:TO_GET", "Unsure:SIDE"))
        assertEquals(Stage.HELD, c("Figure:TO_GET", "Unknown"))
        assertEquals(Stage.HELD, c("Goods:STOCK", "NeedName:STOCK"))
        // asking for the name is the right thing when the row accepts it
        assertNull(c("Goods|NeedName", "NeedName:STOCK"))
    }

    @Test fun otherSideOfTheMoneyIsSlotSide() {
        assertEquals(Stage.SLOT_SIDE, c("Figure:TO_GET", "Figure:TO_GIVE"))
        assertEquals(Stage.SLOT_SIDE, c("Collected", "PaidOut"))
    }

    @Test fun otherSpanIsSpan() {
        assertEquals(Stage.SPAN, c("Count:ENTRIES:TODAY", "Count:ENTRIES:THIS_WEEK"))
    }

    @Test fun sameFamilyOtherFacet() {
        assertEquals(Stage.SAME_FAMILY, c("Figure:SALES_TODAY", "Figure:SALES"))
        assertEquals(Stage.SAME_FAMILY, c("Goods:PRICE", "Goods:STOCK", exact = true))
    }

    @Test fun anotherMeaning() {
        assertEquals(Stage.KIND_OR_MEANING, c("Drawer", "Parties"))
        assertEquals(Stage.KIND_OR_MEANING, c("Help:screen_zakat", "Figure:SALES"))
    }

    @Test fun heldOutLabelsUseTheirOwnSides() {
        val side = mapOf("entry_gave" to HudhudEntities.Side.OUT, "entry_got" to HudhudEntities.Side.IN)
        assertEquals(Stage.SLOT_SIDE, HudhudStages.classify(listOf("entry_gave"), "entry_got", true, { side[it] }, { null }))
        assertEquals(Stage.HELD, HudhudStages.classify(listOf("entry_gave"), "needs_name", true, { side[it] }, { null }))
        assertEquals(Stage.HELD, HudhudStages.classify(listOf("hello"), "(none)", true, { null }, { null }))
        assertEquals(Stage.KIND_OR_MEANING, HudhudStages.classify(listOf("hello"), "salaam", true, { null }, { null }))
    }

    @Test fun degenerateInput() {
        assertEquals(Stage.OTHER, HudhudStages.classify(emptyList(), "Drawer"))
        assertEquals(Stage.OTHER, c("Drawer", ""))
    }

    @Test fun slotsKeepOrder() {
        assertEquals(listOf(HudhudStages.Slot.SIDE, HudhudStages.Slot.PRODUCT),
            HudhudStages.wrongSlots(setOf(HudhudStages.Slot.PRODUCT, HudhudStages.Slot.SIDE)))
    }
}
