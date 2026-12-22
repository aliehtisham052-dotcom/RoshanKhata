package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.VariantLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A quick or careless save does not cut a variant off its main product (22 Dec 2026, P3-08). */
class VariantLinkKeptTest {
    private val mains = listOf(7L to "Demo Spray", 8L to "Demo Urea")

    @Test fun `not loaded or not touched keeps the link`() {
        assertEquals(VariantLink.Answer(7L), VariantLink.of(false, "", "", 7L, emptyList()))
        assertEquals(VariantLink.Answer(7L), VariantLink.of(true, "Demo Spray", "Demo Spray", 7L, mains))
        assertEquals("its main product is in the bin", VariantLink.Answer(9L), VariantLink.of(true, "", "", 9L, mains))
    }

    @Test fun `emptied lets go and another name moves it`() {
        assertEquals(VariantLink.Answer(null), VariantLink.of(true, "Demo Spray", " ", 7L, mains))
        assertEquals(VariantLink.Answer(8L), VariantLink.of(true, "Demo Spray", "demo urea", 7L, mains))
    }

    @Test fun `a name that is no product is said`() {
        assertTrue(VariantLink.of(true, "Demo Spray", "Demo Spry", 7L, mains).unmatched)
    }
}
