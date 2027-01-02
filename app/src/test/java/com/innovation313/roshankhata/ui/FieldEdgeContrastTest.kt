package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-107 (22 Dec 2026, default awaiting the owner's pictures): the edge of a text box or an outlined button is a
 * control edge, 3:1 against what it sits on (WCAG 1.4.11), by day and by night. editor_field_stroke was 1.60-1.73:1
 * by day and 2.34-2.67 at night. Windows has held this since 1.8.3 (LookContrastTest); this is the phone's own.
 */
class FieldEdgeContrastTest {
    @Test
    fun aFieldAndAButtonEdgeReachThreeToOneOnThePageAndOnACardByDayAndByNight() {
        for ((mode, pal) in listOf("day" to ThemeRes.day, "night" to ThemeRes.night)) {
            for (edge in listOf("editor_field_stroke", "control_stroke")) {
                for (ground in listOf("page_bg", "surface")) {
                    val r = ThemeRes.ratio(pal.getValue(edge), pal.getValue(ground))
                    assertTrue("$edge on $ground by $mode: %.2f:1, needs 3.0".format(r), r >= 3.0)
                }
            }
        }
    }

    @Test
    fun controlStrokeIsTheSameColourAsTheFieldEdgeAndPageLineStaysForDividers() {
        assertEquals(ThemeRes.day.getValue("editor_field_stroke"), ThemeRes.day.getValue("control_stroke"))
        assertEquals(ThemeRes.night.getValue("editor_field_stroke"), ThemeRes.night.getValue("control_stroke"))
        // A divider may stay quiet: page_line is a shade of the page, not a control's edge.
        assertEquals("#D3E6D1", ThemeRes.day.getValue("page_line").uppercase())
    }
}
