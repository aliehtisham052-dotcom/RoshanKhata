package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-108 (22 Dec 2026), the shared styles part: the seven styles that sized a control to fit a row now reach 48 dp
 * to touch, and keep the size they were DRAWN at through insets, so no row looks different. Before: EntryChip,
 * SheetToggleButton, SheetQuickButton, ProfileRowButton, ProfileRemoveButton (40x40) and LedgerReportChip were 40,
 * FilterSegment 42 (X3-11, X1-16, P1-22, P4-26, P5-33, P2-29). A device must still look at the entry form at 640 dp tall.
 */
class TouchTargetGuardTest {
    private fun item(style: String, name: String): String? = ThemeRes.styles.getValue(style)["android:$name"]

    /** The height the finger gets: a fixed layout_height, else minHeight. */
    private fun touchHeight(style: String): Double =
        ThemeRes.dp(item(style, "layout_height")) ?: ThemeRes.dp(item(style, "minHeight")) ?: error("$style has no height")

    private fun inset(style: String, side: String): Double = ThemeRes.dp(item(style, "inset$side")) ?: 0.0

    private val drawnHeights = mapOf(
        "EntryChip" to 40.0, "SheetToggleButton" to 40.0, "SheetQuickButton" to 40.0, "ProfileRowButton" to 40.0,
        "ProfileRemoveButton" to 40.0, "FilterSegment" to 42.0
    )

    @Test
    fun theSevenSharedStylesAreFortyEightDpToTouch() {
        for (s in listOf("EntryChip", "SheetToggleButton", "SheetQuickButton", "ProfileRowButton", "ProfileRemoveButton", "FilterSegment", "LedgerReportChip")) {
            assertTrue("$s: ${touchHeight(s)} dp to touch, needs 48", touchHeight(s) >= 48.0)
        }
        assertEquals(48.0, ThemeRes.dp(item("ProfileRemoveButton", "layout_width"))!!, 0.0)
    }

    @Test
    fun theDrawnSizeIsWhatItWasBeforeBecauseTheInsetsTakeTheDifference() {
        for ((s, drawn) in drawnHeights) {
            assertEquals("$s drawn height", drawn, touchHeight(s) - inset(s, "Top") - inset(s, "Bottom"), 0.0)
        }
        assertEquals("ProfileRemoveButton drawn width", 40.0, 48.0 - inset("ProfileRemoveButton", "Left") - inset("ProfileRemoveButton", "Right"), 0.0)
    }

    @Test
    fun theLedgerChipsKeepTheirPillAndTheirSidePaddingThroughALayerListNotAnInset() {
        for (d in listOf("bg_lr_chip_on", "bg_lr_chip_off")) {
            val t = ThemeRes.text("drawable/$d.xml")
            assertTrue("$d is a layer-list (an <inset> would make the chip drop its own start and end padding)", t.contains("<layer-list") && !t.contains("<inset"))
            assertTrue("$d has 4 dp above and below", t.contains("""android:top="4dp"""") && t.contains("""android:bottom="4dp""""))
        }
        assertEquals(48.0, touchHeight("LedgerReportChip"), 0.0)
    }

    @Test
    fun noLayoutShrinksOneOfTheSevenAgain() {
        val sevens = setOf("EntryChip", "SheetToggleButton", "SheetQuickButton", "ProfileRowButton", "ProfileRemoveButton", "FilterSegment", "LedgerReportChip")
        val shrunk = ArrayList<String>()
        for (f in ThemeRes.layouts()) for (e in ThemeRes.all(ThemeRes.parse(f))) {
            if (e.getAttribute("style").removePrefix("@style/") !in sevens) continue
            for (attr in listOf("layout_height", "minHeight", "layout_width")) {
                val v = ThemeRes.dp(ThemeRes.android(e, attr))
                if (v != null && v in 1.0..47.99) shrunk += "${f.name}|${ThemeRes.idOf(e)}|$attr=$v"
            }
        }
        assertTrue("a layout sets one of the seven under 48 dp: $shrunk", shrunk.isEmpty())
    }
}
