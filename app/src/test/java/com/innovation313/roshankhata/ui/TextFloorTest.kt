package com.innovation313.roshankhata.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-279 (22 Dec 2026): no floor in the type scale let words shrink to 8-10 sp. Floor 11 sp for words (12 for money,
 * which a unit test cannot tell apart: the batches that own the layouts check long totals at 360 dp). Shared styles
 * are already clean and must stay so; the layouts that are under 11 sp today are named in
 * src/test/resources/theme_allow_text.txt, a list that only shrinks.
 */
class TextFloorTest {
    @Test
    fun noStyleSetsTextUnder11Sp() {
        val small = ThemeRes.styles.flatMap { (style, items) ->
            items.filter { (k, v) -> k.endsWith("textSize") || k.endsWith("autoSizeMinTextSize") }
                .filter { (_, v) -> (ThemeRes.sp(v) ?: 99.0) < 11.0 }.map { "$style ${it.key}=${it.value}" }
        }
        assertTrue("styles under 11 sp: $small", small.isEmpty())
    }

    @Test
    fun noLayoutTextOrAutoSizeFloorIsUnder11SpUnlessItIsOnTheShrinkingList() {
        val extra = ThemeRes.beyond(ThemeRes.smallText(), ThemeRes.allowList("theme_allow_text.txt"))
        assertTrue("text under 11 sp that is not on the list: $extra", extra.isEmpty())
    }
}
