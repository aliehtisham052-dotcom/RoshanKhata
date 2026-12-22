package com.innovation313.roshankhata.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-108 (22 Dec 2026), the layouts part: no NEW control may declare a touch side under 48 dp. The controls that do
 * today (the audit's list D, minus what the shared styles and the batches already fixed) are named in
 * src/test/resources/theme_allow_touch.txt. That list only shrinks: whoever raises a control deletes its line, and a
 * line whose control is gone or fixed is simply ignored. The rule is the audit's own: a Button, MaterialButton,
 * ImageButton, checkbox, switch, chip or clickable view with a fixed layout_height under 48 dp, or a wrap_content
 * height with a minHeight under 48 dp (a style's value counts), and a fixed width under 48 dp for an icon button.
 */
class TouchTargetFloorTest {
    @Test
    fun noControlDeclaresATouchSideUnder48DpThatIsNotOnTheShrinkingList() {
        val extra = ThemeRes.beyond(ThemeRes.smallTouchTargets(), ThemeRes.allowList("theme_allow_touch.txt"))
        assertTrue("controls under 48 dp that are not on the list (raise them, or if truly needed add a reason): $extra", extra.isEmpty())
    }

    @Test
    fun theSevenStylesAndTheBinButtonsAreNotOnTheList() {
        val allowed = ThemeRes.allowList("theme_allow_touch.txt").joinToString("\n")
        for (id in listOf("btnMoreDetails", "btnAddBill", "btnEntryDate", "btnDiscountPercent", "btnPickLogo", "btnRemoveLogo", "optTypeAll", "chipLrToday")) {
            assertTrue("$id is fixed by its shared style and must not be on the list", !allowed.contains("|$id|"))
        }
    }
}
